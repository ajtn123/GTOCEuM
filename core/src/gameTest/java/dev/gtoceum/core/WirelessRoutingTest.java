// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import appeng.api.networking.GridHelper;
import appeng.api.networking.IGridNode;
import com.gregtechceu.gtceu.api.GTValues;
import dev.gtoceum.core.common.machine.multiblock.storage.WirelessEnergySubstationMachine;
import dev.gtoceum.core.common.wireless.energy.WirelessGrid;
import dev.gtoceum.core.common.wireless.energy.WirelessReceivers;
import dev.gtoceum.core.common.wireless.energy.WirelessEnergyInterfaceMachine;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import java.util.UUID;

public final class WirelessRoutingTest {
    /** Separate ME grids owned by one player must stay isolated even under concurrent optical load. */
    public static final class LiveTeams implements AutoCloseable {
        private final IGridNode a, b;
        private final appeng.api.networking.IManagedGridNode remote =
                GridHelper.createManagedNode(this, (host, changed) -> {});
        private appeng.api.networking.IGridConnection bridge;

        public LiveTeams(GameTestHelper helper) {
            var level = helper.getLevel();
            var owner = UUID.randomUUID();
            a = MEGridFixture.power(level, MachinePortTest.buildTower(level, helper.absolutePos(new BlockPos(8, 4, 8)), owner));
            b = MEGridFixture.power(level, MachinePortTest.buildTower(level, helper.absolutePos(new BlockPos(20, 4, 8)), owner));
            remote.create(level.getServer().getLevel(net.minecraft.world.level.Level.END), BlockPos.ZERO);
            bridge = GridHelper.createConnection(a, remote.getNode());
            MEGridFixture.boot(a);
        }

        public void tick(GameTestHelper helper, int elapsed) {
            long now = helper.getLevel().getGameTime();
            if (elapsed % 20 == 0) {
                bridge.destroy();
                helper.assertTrue(WirelessGrid.transfer(remote.getNode(), GTValues.LV, 1, true, now) == 0,
                        "A severed cross-dimensional ME connection cannot reach the array");
                bridge = GridHelper.createConnection(a, remote.getNode());
                MEGridFixture.boot(a);
            }
            helper.assertTrue(WirelessGrid.transfer(remote.getNode(), GTValues.LV, 512, true, now) == 512 &&
                    WirelessGrid.transfer(b, GTValues.LV, 768, true, now) == 768 &&
                    WirelessGrid.transfer(a, GTValues.LV, 768, false, now) == 512 &&
                    WirelessGrid.transfer(b, GTValues.LV, 768, false, now) == 768, "ME grid isolation");
        }

        @Override public void close() { remote.destroy(); }
    }

    static void ports(GameTestHelper helper) {
        CraftedEnergyCellTest.check(helper);
        var level = helper.getLevel();
        var input = new BlockPos(3, 2, 3);
        var output = input.east();
        var tower = MachinePortTest.buildTower(level, helper.absolutePos(new BlockPos(10, 2, 5)), UUID.randomUUID());
        tower.store(java.math.BigInteger.valueOf(8192));
        helper.setBlock(new BlockPos(10, 1, 5),
                WirelessReceivers.SUPPLY.get().getBlock());
        helper.setBlock(input, WirelessReceivers.INTERFACE.get().getBlock());
        helper.setBlock(output, WirelessReceivers.OUTPUT[GTValues.LV].get().getBlock());
        var sender = (WirelessEnergyInterfaceMachine)
                MetaMachine.getMachine(level, helper.absolutePos(input));
        var receiver = (WirelessEnergyInterfaceMachine)
                MetaMachine.getMachine(level, helper.absolutePos(output));
        helper.setBlock(input.west(), WirelessReceivers.OUTPUT[GTValues.LV].get().getBlock());
        var low = (WirelessEnergyInterfaceMachine) MetaMachine.getMachine(level, helper.absolutePos(input.west()));
        low.priority(0);
        receiver.priority(4);
        helper.assertTrue(receiver.energyContainer.outputsEnergy(receiver.getFrontFacing()) &&
                !receiver.energyContainer.outputsEnergy(receiver.getFrontFacing().getOpposite()) &&
                receiver.energyContainer.getOutputVoltage() == GTValues.V[GTValues.LV], "LV output face and voltage");
        helper.assertTrue(sender.energyContainer.acceptEnergyFromNetwork(sender.getFrontFacing(), 100, 9) == 9,
                "The input front must accept GT packets");
        helper.runAfterDelay(35, () -> {
            helper.assertTrue(sender.energyContainer.getEnergyStored() == 900 && receiver.energyContainer.getEnergyStored() == 0,
                    "No transfers on unpowered ports");
            helper.setBlock(input.below(), appeng.core.definitions.AEBlocks.CREATIVE_ENERGY_CELL.block());
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(tower.getMainNode().isActive() && tower.stored().longValueExact() < 8192 &&
                    tower.stored().signum() > 0, "ME grid supply must cold-start from array charge");
            helper.assertTrue(sender.energyContainer.getEnergyStored() == 0 &&
                    receiver.energyContainer.getEnergyStored() == 512 && low.energyContainer.getEnergyStored() == 388,
                    "Direct transfer must respect port priority and the LV 16 A limit");
            var view = WirelessGrid.overview(sender.getMainNode().getNode());
            helper.assertTrue(view.towers().isEmpty() && view.input().equals("900") && view.output().equals("900"),
                    "Direct transfers must appear once on each side of the grid meter");
        });
    }

    static void check(GameTestHelper helper, WirelessEnergySubstationMachine tower, UUID owner, long tick) {
        var main = tower.getMainNode().getNode();
        var other = MachinePortTest.buildTower(helper.getLevel(), helper.absolutePos(new BlockPos(10, 2, 5)), owner);
        var isolated = MEGridFixture.node(other);
        helper.assertTrue(WirelessGrid.transfer(isolated, GTValues.LV, 1, true, tick) == 0, "Unpowered ME array");
        var link = GridHelper.createConnection(main, isolated);
        MEGridFixture.boot(main);
        helper.assertTrue(WirelessGrid.overview(main).towers().size() == 2 &&
                WirelessGrid.transfer(main, GTValues.LV, 4352, true, tick) == 4352, "Merged tower budgets");
        link.destroy();
        MEGridFixture.boot(main);
        MEGridFixture.boot(isolated);
        helper.assertTrue(WirelessGrid.overview(main).towers().size() == 1 &&
                WirelessGrid.transfer(isolated, GTValues.LV, 1, false, tick) == 0 &&
                WirelessGrid.transfer(main, GTValues.LV, 1, true, tick) == 0, "Split must preserve budgets and cut power");
        var reconnect = GridHelper.createConnection(main, isolated);
        MEGridFixture.boot(main);
        helper.assertTrue(WirelessGrid.transfer(main, GTValues.LV, 4352, false, tick) == 4352,
                "Reconnected arrays retain exact charge");
        reconnect.destroy();
        MEGridFixture.boot(main);
    }
}
