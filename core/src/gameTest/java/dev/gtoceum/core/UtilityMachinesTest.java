// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import appeng.me.service.TickManagerService;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import dev.gtoceum.core.common.data.GTOMachines;
import dev.gtoceum.core.common.machine.noenergy.CraftingStationMachine;
import dev.gtoceum.core.common.machine.noenergy.PerformanceMonitorMachine;
import dev.gtoceum.core.common.machine.noenergy.RedstoneTimerMachine;
import dev.gtoceum.core.common.wireless.energy.WirelessEnergyInterfaceMachine;
import dev.gtoceum.core.common.wireless.energy.WirelessReceivers;
import java.util.ArrayList;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

final class UtilityMachinesTest {
    private static MetaMachine place(GameTestHelper h, MachineDefinition def, int x, int z) {
        var pos = new BlockPos(x, 2, z);
        h.setBlock(pos, def.getBlock());
        return MetaMachine.getMachine(h.getLevel(), h.absolutePos(pos));
    }

    static void check(GameTestHelper h) {
        // A real server connection applies vanilla teleports. The headless test has no modded login handshake.
        var server = h.getLevel().getServer();
        var profile = new com.mojang.authlib.GameProfile(UUID.randomUUID(), "Utility-Tester");
        var player = new ServerPlayer(server, h.getLevel(), profile, net.minecraft.server.level.ClientInformation.createDefault());
        player.connection = new net.minecraft.server.network.ServerGamePacketListenerImpl(server,
                new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND),
                player, net.minecraft.server.network.CommonListenerCookie.createInitial(profile, false));
        var timer = (RedstoneTimerMachine) place(h, GTOMachines.REDSTONE_TIMER.get(), 2, 2);
        timer.setFrontFacing(Direction.NORTH);
        var monitor = (PerformanceMonitorMachine) place(h, GTOMachines.PERFORMANCE_MONITOR.get(), 4, 3);
        monitor.setFrontFacing(Direction.NORTH);
        var port = (WirelessEnergyInterfaceMachine) place(h, WirelessReceivers.INTERFACE.get(), 4, 4);
        var network = (PerformanceMonitorMachine) place(h, GTOMachines.PERFORMANCE_MONITOR.get(), 5, 4);
        network.setFrontFacing(Direction.EAST);
        var station = (CraftingStationMachine) place(h, GTOMachines.CRAFTING_STATION.get(), 7, 4);
        for (var machine : new MetaMachine[] {timer, station, monitor, network, port}) machine.setOwnerUUID(player.getUUID());
        var oldMonitoring = TickManagerService.MONITORING_ENABLED;
        h.runAfterDelay(4, () -> {
            MEGridFixture.power(h.getLevel(), port);
            monitor.start(player, false);
            network.start(player, true);
            h.assertTrue(monitor.sampling() && network.sampling(), "Both local and grid samples have started");
            timer.configure(3, 2, 9, 1, false);
        });
        h.runAfterDelay(10, () -> {
            h.assertTrue(timer.getOutputSignal(Direction.NORTH) == 0, "No input prevents the clock from advancing");
            h.setBlock(new BlockPos(2, 2, 1), Blocks.REDSTONE_BLOCK);
        });
        boolean[] pulse = new boolean[2];
        h.onEachTick(() -> {
            int output = timer.getOutputSignal(Direction.NORTH);
            if (output == 9) pulse[0] = true;
            if (output == 0 && pulse[0]) pulse[1] = true;
            h.assertTrue(timer.getOutputSignal(Direction.SOUTH) == 0, "No feedback on the input face");
        });
        h.runAfterDelay(24, () -> {
            h.assertTrue(pulse[0] && pulse[1], "The timer emitted and cleared the configured pulse");
            timer.setWorkingEnabled(false);
            h.assertTrue(timer.getOutputSignal(Direction.NORTH) == 0, "A disabled clock has no output");
            // FastWorkbench schedules a UI update on the next tick. Its recipient needs a headless packet sink.
            station(h, net.neoforged.neoforge.common.util.FakePlayerFactory.get(h.getLevel(),
                    new com.mojang.authlib.GameProfile(UUID.randomUUID(), "Station-Tester")), station);
            dev.gtoceum.core.common.wireless.energy.EndpointTest.local(h, player);
            if (net.neoforged.fml.ModList.get().isLoaded("ftbessentials"))
                CommandTravelTest.local(player);
        });
        h.runAfterDelay(50, () -> {
            h.assertTrue(!monitor.sampling() && monitor.results() >= 3 && !network.sampling() && network.results() == 1,
                    "Measure loaded machinery and a connected ME grid");
            h.assertTrue(TickManagerService.MONITORING_ENABLED == oldMonitoring, "Do not toggle global AE profiling");
            h.succeed();
        });
    }

    private static void station(GameTestHelper h, ServerPlayer player, CraftingStationMachine station) {
        var pos = station.getBlockPos();
        player.setPos(Vec3.atCenterOf(pos.above()));
        // Exercise the same server provider used when the player opens the menu.
        var menu = station.createMenu(1, player.getInventory(), player);
        h.assertTrue(menu != null && station.createMenu(2, player.getInventory(), player) == null, "Only one viewer at a time");
        menu.getSlot(1).set(new ItemStack(Items.OAK_PLANKS, 7));
        menu.removed(player);
        menu = station.createMenu(2, player.getInventory(), player);
        h.assertTrue(menu.getSlot(1).getItem().getCount() == 7
                && !player.getInventory().contains(new ItemStack(Items.OAK_PLANKS)), "Closing keeps ingredients in the station");
        menu.removed(player);
        var drops = new ArrayList<ItemStack>();
        station.modifyDrops(drops);
        h.assertTrue(drops.stream().filter(s -> s.is(Items.OAK_PLANKS)).mapToInt(ItemStack::getCount).sum() == 7,
                "A broken station drops its retained stacks once");
    }
}
