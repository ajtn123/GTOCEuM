// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Future;

import appeng.api.config.Actionable;
import appeng.api.networking.crafting.CalculationStrategy;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.blockentity.networking.WirelessAccessPointBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import com.gregtechceu.gtceu.api.capability.IEnergyContainer;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.MachinePortTest;
import dev.gtoceum.core.common.data.machines.MultiBlockG;
import dev.gtoceum.core.common.machine.multiblock.electric.SuperMolecularAssemblerMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Two real players share one assembler. Keep a restock job in flight across the requester's disconnect. */
public final class LiveCraftingTest {
    private record Job(IActionSource source, Future<ICraftingPlan> plan) {}
    private final AEItemKey oak = AEItemKey.of(Items.OAK_PLANKS);
    private final AEItemKey table = AEItemKey.of(Items.CRAFTING_TABLE);
    private final CraftPatternHatch hatch;
    private final IEnergyContainer energy;
    private final BlockPos access;
    private final List<Job> jobs = new ArrayList<>();
    private boolean restocking, powered, submitted, complete;
    private int waiting;
    private long initialEU;

    public LiveCraftingTest(ServerLevel level) {
        this(level, new BlockPos(56, 215, 48));
    }

    private LiveCraftingTest(ServerLevel level, BlockPos pos) {
        var definition = MultiBlockG.SUPER_MOLECULAR_ASSEMBLER.get();
        level.setBlockAndUpdate(pos, definition.getBlock().defaultBlockState());
        var machine = (SuperMolecularAssemblerMachine) MachinePortTest.formPlaced(level, definition, pos, false);
        if (!machine.isFormed()) throw new IllegalStateException("Multiplayer assembler formation");
        hatch = AssemblerTest.part(machine);
        AssemblerTest.install(level, hatch);
        AssemblerTest.connectDrive(level, hatch);
        var cpu = CraftingLoadTest.computer(level, hatch);
        access = cpu.above();
        level.setBlockAndUpdate(access, AEBlocks.WIRELESS_ACCESS_POINT.block().defaultBlockState()
                .setValue(BlockStateProperties.FACING, Direction.UP));
        var radio = (WirelessAccessPointBlockEntity) level.getBlockEntity(access);
        radio.getInternalInventory().setItemDirect(0, AEItems.WIRELESS_BOOSTER.stack(16));
        energy = machine.getEnergyContainer();
        energy.changeEnergy(-energy.getEnergyStored());
    }

    private long pending() {
        long result = 0;
        for (var cpu : hatch.getMainNode().getGrid().getCraftingService().getCpus()) {
            var status = cpu.getJobStatus();
            if (status != null && table.equals(status.crafting().what())) result += status.crafting().amount();
        }
        return result;
    }

    public boolean readyToDisconnect(ServerPlayer first, ServerPlayer second) {
        var grid = hatch.getMainNode().getGrid();
        var crafting = grid.getCraftingService();
        if (!restocking) {
            var radio = (WirelessAccessPointBlockEntity) first.level().getBlockEntity(access);
            if (!radio.isActive() || radio.getMainNode().getGrid() != grid
                    || !crafting.isCraftable(table) || !crafting.canOfferCpu(1024, IActionSource.empty()))
                throw new IllegalStateException("Missing wireless crafting route after datapack reload");
            if (grid.getStorageService().getInventory().insert(oak, 1200, Actionable.MODULATE, IActionSource.empty()) != 1200)
                throw new IllegalStateException("Cannot load multiplayer crafting inputs");
            TerminalTransferTest.restock(first, access);
            restocking = true;
        }
        long ordered = pending();
        if (ordered == 64) {
            TerminalTransferTest.restock(second, access);
            GtoceumCore.LOGGER.info("Disconnecting requester with a full wireless restock job pending");
            waiting = 0;
            return true;
        }
        if (++waiting > 240) {
            var stack = first.getInventory().getItem(12);
            var host = AEItems.WIRELESS_TERMINAL.get().getMenuHost(first,
                    appeng.menu.locator.MenuLocators.forInventorySlot(12), null);
            throw new IllegalStateException("Wireless crafting request stalled at " + ordered + " with " + stack
                    + ", radio " + host.getLinkStatus() + ", input " + grid.getStorageService().getInventory()
                    .getAvailableStacks().get(oak) + ", CPUs " + crafting.getCpus().size());
        }
        return false;
    }

    static void check(net.minecraft.gametest.framework.GameTestHelper h) {
        if (!net.neoforged.fml.ModList.get().isLoaded("ae2importexportcard")) {
            h.succeed();
            return;
        }
        var level = h.getLevel();
        var test = new LiveCraftingTest(level, h.absolutePos(new BlockPos(32, 12, 28)));
        var users = new ArrayList<ServerPlayer>();
        for (int i = 0; i < 2; i++) {
            var player = net.neoforged.neoforge.common.util.FakePlayerFactory.get(level,
                    new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "Restock-" + i));
            player.setPos(test.access.above(2).getCenter());
            users.add(player);
        }
        h.runAfterDelay(50, new Runnable() {
            int disconnected = -1;

            @Override public void run() {
                for (var player : users) {
                    if (player == users.getFirst() && disconnected > 0) continue;
                    var stack = player.getInventory().getItem(12);
                    if (!stack.isEmpty()) stack.getItem().inventoryTick(stack, level, player, null);
                }
                if (disconnected < 0) {
                    if (test.readyToDisconnect(users.getFirst(), users.getLast())) {
                        CardJobs.logout(users.getFirst().getUUID());
                        disconnected = 40;
                    }
                } else if (disconnected > 0) {
                    disconnected--;
                } else if (test.afterRejoin(users.getFirst(), users.getLast())) {
                    h.succeed();
                    return;
                }
                h.runAfterDelay(1, this::run);
            }
        });
    }

    public boolean afterRejoin(ServerPlayer first, ServerPlayer second) {
        if (complete) return true;
        var grid = hatch.getMainNode().getGrid();
        var crafting = grid.getCraftingService();
        if (!powered) {
            if (pending() != 64 || !first.getInventory().getItem(12).is(AEItems.WIRELESS_TERMINAL.asItem()))
                throw new IllegalStateException("Lost terminal or changed outstanding order during logout");
            energy.changeEnergy(300);
            initialEU = energy.getEnergyStored();
            if (initialEU < 256) throw new IllegalStateException("Insufficient power supplied for both batches");
            powered = true;
        }
        var stocks = grid.getStorageService().getInventory().getAvailableStacks();
        if (++waiting > 1800) throw new IllegalStateException("Multiplayer crafting stalled, stored " + stocks.get(table)
                + ", requested " + pending() + ", EU " + energy.getEnergyStored()
                + ", players " + first.getInventory().getItem(1) + " / " + second.getInventory().getItem(1));
        if (jobs.isEmpty()) {
            for (var player : List.of(first, second)) {
                var slot = player.getInventory().getItem(1);
                if (!slot.is(Items.CRAFTING_TABLE) || slot.getCount() != 64) return false;
            }
            if (crafting.isRequestingAny() || hatch.isBusy()) return false;
            if (stocks.get(table) != 0 || stocks.get(oak) != 688 || initialEU - energy.getEnergyStored() != 128)
                throw new IllegalStateException("Restock balance, tables=" + stocks.get(table) + ", planks="
                        + stocks.get(oak) + ", EU=" + energy.getEnergyStored() + ", CPU orders=" + pending());
            for (var player : List.of(first, second)) {
                long count = dev.gtoceum.core.integration.jade.WirelessStock.count(player, oak);
                if (count != 688) throw new AssertionError("Jade count after restock for " + player.getGameProfile().name()
                        + " expected 688 planks, got " + count);
            }
            for (int i = 0; i < 8; i++) {
                var player = i % 2 == 0 ? first : second;
                var source = IActionSource.ofPlayer(player, hatch);
                jobs.add(new Job(source, crafting.beginCraftingCalculation(player.level(), () -> source,
                        table, 16, CalculationStrategy.REPORT_MISSING_ITEMS)));
            }
            return false;
        }
        if (!submitted) {
            if (!jobs.stream().allMatch(job -> job.plan.isDone())) return false;
            for (var job : jobs) {
                var plan = job.plan.resultNow();
                var result = crafting.submitJob(plan, null, null, true, job.source);
                if (plan.simulation() || !result.successful())
                    throw new IllegalStateException("Live player craft failed " + result.errorCode());
            }
            submitted = true;
            return false;
        }
        if (crafting.isRequestingAny() || hatch.isBusy() || stocks.get(table) < 128) return false;
        if (stocks.get(oak) != 176 || stocks.get(table) != 128 || initialEU - energy.getEnergyStored() != 256)
            throw new IllegalStateException("Multiplayer balance, tables=" + stocks.get(table) + ", planks="
                    + stocks.get(oak) + ", EU=" + energy.getEnergyStored() + ", CPU orders=" + pending());
        GtoceumCore.LOGGER.info("Wireless restock and live crafting passed: 2 players, 8 CPU jobs, 256 paid crafts");
        complete = true;
        return true;
    }
}
