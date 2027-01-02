// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import appeng.api.config.Actionable;
import appeng.api.config.PowerMultiplier;
import appeng.api.config.PowerUnit;
import appeng.api.networking.GridHelper;
import appeng.api.networking.IGridNode;
import appeng.blockentity.misc.ChargerBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.capability.GTCapabilityHelper;
import com.gregtechceu.gtceu.api.capability.IElectricItem;
import com.gregtechceu.gtceu.api.capability.compat.FeCompat;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.TieredEnergyMachine;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.api.transfer.item.CustomItemStackHandler;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.machine.electric.BatteryBufferMachine;
import com.gregtechceu.gtceu.common.machine.electric.WirelessChargerMachine;
import dev.gtoceum.core.common.machine.multiblock.electric.EnergyInjectorMachine;
import dev.gtoceum.core.common.machine.multiblock.storage.WirelessEnergySubstationMachine;
import dev.gtoceum.core.common.wireless.energy.MEGridSupply;
import dev.gtoceum.core.common.wireless.energy.WirelessGrid;
import dev.gtoceum.core.common.wireless.energy.WirelessReceivers;
import dev.gtoceum.core.common.wireless.energy.WirelessEnergyInterfaceMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
            long inA = WirelessGrid.transfer(remote.getNode(), GTValues.LV, 512, true, now);
            long inB = WirelessGrid.transfer(b, GTValues.LV, 768, true, now);
            long outA = WirelessGrid.transfer(a, GTValues.LV, 768, false, now);
            long outB = WirelessGrid.transfer(b, GTValues.LV, 768, false, now);
            if (inA != 512 || inB != 768 || outA != 512 || outB != 768)
                helper.fail("ME isolation tick " + elapsed + " A=" + inA + "/" + outA + " B=" + inB + "/" + outB
                        + " active " + a.isActive() + "/" + b.isActive() + "/" + remote.isActive());
        }

        @Override public void close() { remote.destroy(); }
    }

    private static void checkPackConversion(GameTestHelper helper) {
        helper.assertTrue(FeCompat.toFe(1, FeCompat.ratio(false)) == 1 &&
                FeCompat.toEu(1, FeCompat.ratio(true)) == 1 &&
                PowerUnit.FE.convertTo(PowerUnit.AE, 1) == 1,
                "The pack must use 1 EU = 1 FE = 1 AE");
        var pos = new BlockPos(1, 2, 1);
        helper.setBlock(pos, AEBlocks.CHARGER.block());
        var absolute = helper.absolutePos(pos);
        var charger = (ChargerBlockEntity) helper.getLevel().getBlockEntity(absolute);
        var input = GTCapabilityHelper.getEnergyContainer(helper.getLevel(), absolute, Direction.UP);
        helper.assertTrue(input != null && input.acceptEnergyFromNetwork(Direction.UP, 32, 1) == 1 &&
                charger.getAECurrentPower() == 32, "A 32 EU packet must charge an AE2 Charger by 32 AE through FE");
    }

    private static void checkPackItemCharging(GameTestHelper helper) {
        var terminal = AEItems.WIRELESS_TERMINAL.stack();
        var handler = GTCapabilityHelper.getForgeEnergyItem(terminal);
        var battery = GTCapabilityHelper.getElectricItem(GTItems.BATTERY_LV_LITHIUM.asStack());
        helper.assertTrue(handler != null && handler.getAmountAsLong() == 0 && battery != null,
                "Start with an uncharged AE2 terminal and an LV battery");
        battery.charge(64, GTValues.LV, true, false);
        helper.assertTrue(IElectricItem.chargeForgeEnergyItem(32, battery, handler, true, false, true) == 32 &&
                handler.getAmountAsLong() == 0 && battery.getCharge() == 64, "A charging quote moves no power");
        helper.assertTrue(IElectricItem.chargeItemStack(32, battery, terminal) == 32 &&
                battery.getCharge() == 32 && AEItems.WIRELESS_TERMINAL.get().getAECurrentPower(terminal) == 32,
                "The battery pays exactly what the terminal receives");

        var pos = new BlockPos(1, 2, 7);
        helper.setBlock(pos, GTMachines.MACERATOR[GTValues.LV].get().getBlock());
        var machine = (TieredEnergyMachine) MetaMachine.getMachine(helper.getLevel(), helper.absolutePos(pos));
        var energy = machine.energyContainer;
        long capacity = energy.getEnergyCapacity();
        energy.setEnergyStored(capacity);
        WirelessChargerMachine.chargeItem(terminal, 16, GTValues.LV, energy);
        helper.assertTrue(energy.getEnergyStored() == capacity - 16 && handler.getAmountAsLong() == 48,
                "Wireless charging debits the machine and updates the live stack");
        var slot = new CustomItemStackHandler(terminal);
        helper.assertTrue(energy.dischargeOrRechargeEnergyContainers(slot, 0, true) &&
                energy.getEnergyStored() == capacity - 16 && handler.getAmountAsLong() == 48,
                "Machine slot simulation leaves both sides alone");
        helper.assertTrue(energy.dischargeOrRechargeEnergyContainers(slot, 0, false) &&
                energy.getEnergyStored() == capacity - 48, "Machine slot charges once at LV");
        terminal = slot.getStackInSlot(0);
        helper.assertTrue(GTCapabilityHelper.getForgeEnergyItem(terminal).getAmountAsLong() == 80,
                "The charged stack was written back");

        helper.setBlock(pos, GTMachines.BATTERY_BUFFER_4[GTValues.LV].get().getBlock());
        var buffer = (BatteryBufferMachine) MetaMachine.getMachine(helper.getLevel(), helper.absolutePos(pos));
        buffer.getBatteryInventory().setStackInSlot(0, terminal);
        helper.assertTrue(buffer.energyContainer.getEnergyStored() == 80 &&
                buffer.energyContainer.acceptEnergyFromNetwork(null, 32, 1) == 1 &&
                buffer.energyContainer.getEnergyStored() == 112, "The buffer charges the installed FE item");
        var input = buffer.getBatteryInventory().getStackInSlot(0);
        var recipe = EnergyInjectorMachine.charge(input, GTValues.LV, 32);
        helper.assertTrue(recipe != null && buffer.energyContainer.getEnergyStored() == 112,
                "The injector quotes a charge on a copy");
        var filled = RecipeHelper.getOutputItems(recipe).getFirst();
        var charged = GTCapabilityHelper.getForgeEnergyItem(filled);
        helper.assertTrue(charged.getAmountAsLong() == charged.getCapacityAsLong() &&
                EnergyInjectorMachine.charge(filled, GTValues.LV, 32) == null, "A full terminal cannot be billed twice");
    }

    static void ports(GameTestHelper helper) {
        if (Boolean.getBoolean("gtoceum.smoke.reload")) {
            checkPackConversion(helper);
            checkPackItemCharging(helper);
        }
        CraftedEnergyCellTest.check(helper);
        var level = helper.getLevel();
        var input = new BlockPos(3, 2, 3);
        var output = input.east();
        var tower = MachinePortTest.buildTower(level, helper.absolutePos(new BlockPos(10, 2, 5)), UUID.randomUUID());
        tower.store(java.math.BigInteger.valueOf(1_000_000));
        helper.setBlock(new BlockPos(11, 1, 5), AEBlocks.ENERGY_CELL.block());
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
            helper.assertTrue(tower.getMainNode().isActive() && tower.stored().longValueExact() < 1_000_000 &&
                    tower.stored().signum() > 0, "ME grid supply must cold-start from array charge");
            helper.assertTrue(sender.energyContainer.getEnergyStored() == 0 &&
                    receiver.energyContainer.getEnergyStored() == 512 && low.energyContainer.getEnergyStored() == 388,
                    "Direct transfer must respect port priority and the LV 16 A limit");
            var view = WirelessGrid.overview(sender.getMainNode().getNode());
            helper.assertTrue(view.towers().isEmpty() && view.input().equals("900") && view.output().equals("900"),
                    "Direct transfers must appear once on each side of the grid meter");
            var supply = (MEGridSupply) MetaMachine.getMachine(level, helper.absolutePos(new BlockPos(10, 1, 5)));
            checkSupplyConversion(helper, tower, supply);
        });
    }

    private static void checkSupplyConversion(GameTestHelper helper, WirelessEnergySubstationMachine tower,
                                              MEGridSupply supply) {
        var energy = supply.getMainNode().getNode().getGrid().getEnergyService();
        double rate = PowerUnit.FE.convertTo(PowerUnit.AE, FeCompat.toFeLong(1, FeCompat.ratio(false)));
        helper.assertTrue(PowerUnit.AE.convertTo(PowerUnit.EU, rate * 32) == 32,
                "EU display must invert the configured EU export rate");
        long tick = helper.getLevel().getGameTime() + 1;
        energy.extractAEPower(1_000_000, Actionable.MODULATE, PowerMultiplier.ONE);
        supply.supply(tick);
        supply.supply(tick);
        helper.assertTrue(energy.extractAEPower(1_000_000, Actionable.MODULATE, PowerMultiplier.ONE) == 1024,
                "Supply must deliver exactly 1024 AE per tick to an empty cell");
        energy.injectPower(1_000_000, Actionable.MODULATE);
        tick++;
        long before = tower.stored().longValueExact();
        // Together the two fractional requests should consume exactly 16 EU, including any carry.
        for (double eu : new double[] { 8.25, 7.75 }) {
            double ae = eu * rate;
            helper.assertTrue(energy.extractAEPower(ae, Actionable.MODULATE, PowerMultiplier.ONE) == ae,
                    "Supply test needs a charged ME network");
            supply.supply(tick);
            helper.assertTrue(energy.getEnergyDemand(1) < 1e-8, "Supply must refill the missing AE");
        }
        helper.assertTrue(before - tower.stored().longValueExact() == 16,
                "Grid supply must follow the EU to FE to AE rate and retain fractional charge");
    }

    static void check(GameTestHelper helper, WirelessEnergySubstationMachine tower, UUID owner, long tick) {
        var main = tower.getMainNode().getNode();
        var other = MachinePortTest.buildTower(helper.getLevel(), helper.absolutePos(new BlockPos(10, 2, 5)), owner);
        var isolated = MEGridFixture.node(other);
        helper.assertTrue(WirelessGrid.transfer(isolated, GTValues.LV, 1, true, tick) == 0, "Unpowered ME array");
        var member = net.neoforged.neoforge.common.util.FakePlayerFactory.get(helper.getLevel(),
                new com.mojang.authlib.GameProfile(owner, "GridOwner"));
        var outside = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(helper.getLevel());
        var link = GridHelper.createConnection(main, isolated);
        MEGridFixture.boot(main);
        helper.assertTrue(WirelessGrid.overview(main).towers().size() == 2 &&
                WirelessGrid.transfer(main, GTValues.LV, 4352, true, tick) == 4352, "Merged tower budgets");
        helper.assertTrue(WirelessGrid.inspect(tower, member) == main && WirelessGrid.inspect(tower, outside) == null,
                "Grid maps must check ownership before disclosing array locations");
        var readout = dev.gtoceum.core.integration.jade.MachineReadings.read(tower, member);
        helper.assertTrue(readout.getIntOr("arrays", 0) == 2 &&
                readout.getStringOr("stored", "").equals(tower.stored().add(other.stored()).toString()) &&
                readout.getStringOr("capacity", "").equals(tower.capacity().add(other.capacity()).toString()) &&
                !dev.gtoceum.core.integration.jade.MachineReadings.read(tower, outside).contains("nodes"),
                "Only the owner can inspect pooled grid energy");
        link.destroy();
        MEGridFixture.boot(main);
        MEGridFixture.boot(isolated);
        helper.assertTrue(WirelessGrid.overview(main).towers().size() == 1 &&
                WirelessGrid.transfer(isolated, GTValues.LV, 1, false, tick) == 0 &&
                WirelessGrid.transfer(main, GTValues.LV, 1, true, tick) == 0, "Split must preserve budgets and cut power");
        helper.assertTrue(dev.gtoceum.core.integration.jade.MachineReadings.read(tower, member)
                .getIntOr("arrays", 0) == 1, "The Jade readout follows a split grid");
        var reconnect = GridHelper.createConnection(main, isolated);
        MEGridFixture.boot(main);
        helper.assertTrue(WirelessGrid.transfer(main, GTValues.LV, 4352, false, tick) == 4352,
                "Reconnected arrays retain exact charge");
        reconnect.destroy();
        MEGridFixture.boot(main);
    }
}
