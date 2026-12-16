// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import appeng.api.config.Actionable;
import appeng.api.networking.crafting.CalculationStrategy;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import com.gregtechceu.gtceu.api.capability.IEnergyContainer;
import com.mojang.authlib.GameProfile;
import dev.gtoceum.core.common.data.GTOBlocks;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

import java.util.ArrayList;
import java.util.UUID;
import java.util.concurrent.Future;

/** Concurrent player calculations, submitted eight at a time to the live HV computer and GT craft hatch. */
final class CraftingLoadTest {
    private static final int PLAYERS = 32;
    private static final int EACH = 16;
    private static final int THREADS = 8;
    private record Request(IActionSource source, Future<ICraftingPlan> plan) {}

    static void start(GameTestHelper h, CraftPatternHatch hatch, IEnergyContainer energy) {
        var level = h.getLevel();
        var cpu = computer(level, hatch);
        run(h, hatch, energy, cpu);
    }

    static net.minecraft.core.BlockPos computer(net.minecraft.server.level.ServerLevel level, CraftPatternHatch hatch) {
        var face = hatch.getFrontFacing();
        // Drives expose no grid node on their front. Attach to the top on every hatch orientation.
        var cpu = hatch.getBlockPos().relative(face, 2).above();
        var controller = cpu.relative(face);
        level.setBlockAndUpdate(cpu, CoreAE.CPU.get().defaultBlockState());
        level.setBlockAndUpdate(controller, CoreAE.SUPER.get().defaultBlockState());
        level.setBlockAndUpdate(controller.above(), CoreAE.CORES.getFirst().get().defaultBlockState());
        level.setBlockAndUpdate(controller.relative(face.getClockWise()), GTOBlocks.BOROSILICATE_GLASS.get().defaultBlockState());
        return cpu;
    }

    private static void run(GameTestHelper h, CraftPatternHatch hatch, IEnergyContainer energy,
            net.minecraft.core.BlockPos cpu) {
        var level = h.getLevel();
        h.runAfterDelay(45, () -> {
            var grid = hatch.getMainNode().getGrid();
            var crafting = grid.getCraftingService();
            var store = grid.getStorageService().getInventory();
            var oak = AEItemKey.of(Items.OAK_PLANKS);
            var table = AEItemKey.of(Items.CRAFTING_TABLE);
            int input = 4 * PLAYERS * EACH;
            h.assertTrue(crafting.canOfferCpu(1024, IActionSource.empty()), "HV computer unavailable: "
                    + MachineCpus.Specs.scan(level, cpu) + ", devices=" + grid.getMachines(NetworkMachine.class).size());
            h.assertTrue(crafting.isCraftable(table), "ME craft hatch pattern unavailable");
            h.assertTrue(store.insert(oak, input, Actionable.MODULATE, IActionSource.empty()) == input, "Load planks");
            var requests = new ArrayList<Request>();
            for (int i = 0; i < PLAYERS; i++) {
                var profile = new GameProfile(UUID.randomUUID(), "Craft-" + i);
                var source = IActionSource.ofPlayer(FakePlayerFactory.get(level, profile), hatch);
                requests.add(new Request(source, crafting.beginCraftingCalculation(level, () -> source, table, EACH,
                        CalculationStrategy.REPORT_MISSING_ITEMS)));
            }
            h.runAfterDelay(1, new Runnable() {
                int sent;
                long beforeBatch;
                @Override public void run() {
                    var stocks = store.getAvailableStacks();
                    if (requests.stream().allMatch(r -> r.plan.isDone()) && !crafting.isRequestingAny()
                            && stocks.get(table) == 1L + sent * EACH) {
                        if (sent > 0) h.assertTrue(beforeBatch - energy.getEnergyStored() == THREADS * EACH,
                                "Each output must consume exactly one EU");
                        if (sent == PLAYERS) {
                            h.assertTrue(stocks.get(oak) == 0 && !hatch.isBusy(), "Exact plank balance and no stranded output");
                            dev.gtoceum.core.GtoceumCore.LOGGER.info("ME crafting passed: {} players, {} crafts at tick {}",
                                    PLAYERS, PLAYERS * EACH, h.getTick());
                            h.succeed();
                            return;
                        }
                        energy.changeEnergy(THREADS * EACH);
                        beforeBatch = energy.getEnergyStored();
                        for (int i = 0; i < THREADS; i++) {
                            var request = requests.get(sent++);
                            var plan = request.plan.resultNow();
                            h.assertTrue(!plan.simulation(), "Missing player job inputs: " + plan.missingItems().keySet());
                            var result = crafting.submitJob(plan, null, null, true, request.source);
                            h.assertTrue(result.successful(), "Player job " + sent + " failed: " + result.errorCode());
                        }
                        // AE2 refreshes its public CPU list on the next grid tick.
                        var host = (NetworkMachine) level.getBlockEntity(cpu);
                        h.assertTrue(host.cpus.getCraftingCpus().stream().filter(thread -> thread.isBusy()).count() == THREADS,
                                "Eight player jobs must be active concurrently");
                    }
                    if (h.getTick() > 4100) h.fail("Stalled with " + sent + " submitted, tables=" + stocks.get(table)
                            + ", planks=" + stocks.get(oak) + ", busy=" + crafting.isRequestingAny()
                            + ", EU=" + energy.getEnergyStored() + ", hatch=" + hatch.isBusy() + "/" + hatch.isFormed()
                            + ", cpus=" + crafting.getCpus().stream().filter(thread -> thread.isBusy()).count());
                    h.runAfterDelay(1, this::run);
                }
            });
        });
    }
}
