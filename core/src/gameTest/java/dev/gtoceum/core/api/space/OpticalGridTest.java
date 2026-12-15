// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.space;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableComputationContainer;
import com.gregtechceu.gtceu.common.blockentity.OpticalPipeBlockEntity;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.machines.GTResearchMachines;
import com.gregtechceu.gtceu.common.machine.multiblock.electric.research.HPCAMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.electric.research.NetworkSwitchMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.EnergyHatchPartMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.FluidHatchPartMachine;
import dev.gtoceum.core.MachinePortTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** Exercise the live tick scheduler, including hatch auto-IO and optical allocation reset. */
public final class OpticalGridTest {
    private static final int LOAD_TICKS = 400;
    private static final int CAPACITY = 2 * 49152;

    public static void check(GameTestHelper helper) {
        var pos = new BlockPos(12, 7, 12);
        var station = (DysonReceiver) MachinePortTest.form(helper, DysonMachines.RECEIVER.get(), pos);
        var front = station.getFrontFacing();
        var input = station.getParts().stream().filter(p -> p.getDefinition() ==
                GTResearchMachines.COMPUTATION_HATCH_RECEIVER.get()).findFirst().orElseThrow();
        input.setFrontFacing(front);
        int height = input.getBlockPos().getY() - station.getBlockPos().getY();
        var hub = pos.relative(front, 4);
        var network = buildSwitch(helper, hub, front, height);
        pipe(helper, input.getBlockPos().relative(front), front.getOpposite(), front);
        var left = branch(helper, hub, front, front.getClockWise(), height);
        var right = branch(helper, hub, front, front.getCounterClockWise(), height);
        var port = input.getTrait(NotifiableComputationContainer.class);
        int demand = SpaceBody.MARS.receiverCWU(100000);
        helper.assertTrue(demand > CAPACITY / 2 && demand <= CAPACITY, "Mars must require both arrays");
        helper.runAfterDelay(70, () -> left.array.setWorkingEnabled(false));
        helper.runAfterDelay(75, () -> {
            helper.assertTrue(port.requestCWUt(demand, true) == CAPACITY / 2,
                    "A disabled branch must take its capacity offline");
            left.array.setWorkingEnabled(true);
        });
        for (int tick = 0; tick < LOAD_TICKS; tick++) {
            int index = tick;
            helper.runAfterDelay(80 + tick, () -> {
                int available = port.requestCWUt(Integer.MAX_VALUE, true);
                helper.assertTrue(available == CAPACITY, "Tick " + index + " available " + available +
                        ", switch " + network.isActive() + " capacity " + network.getMaxCWUt() +
                        ", arrays " + left.array.getMaxCWUt() + "/" + right.array.getMaxCWUt());
                helper.assertTrue(port.requestCWUt(demand, false) == demand, "Mars workload");
                helper.assertTrue(port.requestCWUt(CAPACITY, false) == CAPACITY - demand &&
                        port.requestCWUt(1, true) == 0, "Competing load must stop at combined capacity");
            });
        }
        helper.runAfterDelay(80 + LOAD_TICKS, () -> {
            left.verify(helper);
            right.verify(helper);
            helper.succeed();
        });
    }

    private static NetworkSwitchMachine buildSwitch(GameTestHelper helper, BlockPos hub, Direction front, int height) {
        var level = helper.getLevel();
        var center = helper.absolutePos(hub);
        var side = front.getClockWise();
        for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) for (int z = 0; z <= 2; z++) {
            var pos = center.relative(side, x).above(y).relative(front, -z);
            var block = GTBlocks.COMPUTER_CASING.get().defaultBlockState();
            if (x == 0 && y == 0 && z == 0) block = GTResearchMachines.NETWORK_SWITCH.get().getBlock().defaultBlockState();
            if (x == 0 && y == 0 && z == 1) block = GTBlocks.ADVANCED_COMPUTER_CASING.get().defaultBlockState();
            if (x == 0 && y == height && z == 2)
                block = GTResearchMachines.COMPUTATION_HATCH_TRANSMITTER.get().getBlock().defaultBlockState();
            if (x != 0 && y == height && z == 0)
                block = GTResearchMachines.COMPUTATION_HATCH_RECEIVER.get().getBlock().defaultBlockState();
            if (x == 1 && y == 0 && z == 0) block = GTMachines.ENERGY_INPUT_HATCH[GTValues.UV].get().getBlock().defaultBlockState();
            if (x == -1 && y == 0 && z == 0) block = GTMachines.AUTO_MAINTENANCE_HATCH.get().getBlock().defaultBlockState();
            level.setBlockAndUpdate(pos, block);
            var part = MetaMachine.getMachine(level, pos);
            if (part != null) part.setFrontFacing(z == 2 ? front.getOpposite() : front);
        }
        var network = (NetworkSwitchMachine) MetaMachine.getMachine(level, center);
        network.checkAndFormStructure();
        helper.assertTrue(network.isFormed() && network.getEnergyUsage() == 3 * NetworkSwitchMachine.EUT_PER_HATCH,
                "Switch must form with two inputs and one output");
        var power = ((EnergyHatchPartMachine) MetaMachine.getMachine(level, center.relative(side))).energyContainer;
        power.changeEnergy(power.getEnergyCapacity());
        return network;
    }

    private static Feed branch(GameTestHelper helper, BlockPos hub, Direction front, Direction side, int height) {
        var pos = hub.relative(front, 4).relative(side, 4);
        var array = MachinePortTest.formArray(helper, pos, OrbitalComputing.STELLAR);
        helper.assertTrue(array.isFormed(), "Bridged Stellar array must form");
        var output = array.getParts().stream().filter(p -> p.getDefinition() ==
                GTResearchMachines.COMPUTATION_HATCH_TRANSMITTER.get()).findFirst().orElseThrow();
        output.setFrontFacing(front.getOpposite());
        var corner = helper.absolutePos(hub).above(height).relative(front);
        for (int i = 1; i <= 4; i++) pipe(helper, corner.relative(side, i),
                i == 1 ? front.getOpposite() : side.getOpposite(), i == 4 ? front : side);
        for (int i = 1; i <= 2; i++) pipe(helper, corner.relative(side, 4).relative(front, i), front.getOpposite(), front);
        helper.assertTrue(corner.relative(side, 4).relative(front, 3).equals(output.getBlockPos()), "Transmitter alignment");

        var level = helper.getLevel();
        var energy = array.getParts().stream().filter(EnergyHatchPartMachine.class::isInstance).findFirst().orElseThrow();
        energy.setFrontFacing(front.getOpposite());
        var dynamoPos = energy.getBlockPos().relative(front.getOpposite());
        level.setBlockAndUpdate(dynamoPos, GTMachines.ENERGY_OUTPUT_HATCH_16A[GTValues.MAX].get().getBlock().defaultBlockState());
        var dynamo = (EnergyHatchPartMachine) MetaMachine.getMachine(level, dynamoPos);
        dynamo.setFrontFacing(front);
        var coolant = (FluidHatchPartMachine) array.getParts().stream().filter(FluidHatchPartMachine.class::isInstance)
                .findFirst().orElseThrow();
        coolant.setFrontFacing(front);
        var tankPos = coolant.getBlockPos().relative(front);
        level.setBlockAndUpdate(tankPos, GTMachines.FLUID_EXPORT_HATCH[GTValues.UV].get().getBlock().defaultBlockState());
        var tank = (FluidHatchPartMachine) MetaMachine.getMachine(level, tankPos);
        tank.setFrontFacing(front.getOpposite());
        helper.runAfterDelay(4, () -> {
            dynamo.energyContainer.changeEnergy(dynamo.energyContainer.getEnergyCapacity());
            helper.assertTrue(tank.tank.fillInternal(GTMaterials.PCBCoolant.getFluid(1000000),
                    IFluidHandler.FluidAction.EXECUTE) == 1000000, "Stock the external coolant supply");
        });
        return new Feed(array, dynamo, coolant, tank);
    }

    private record Feed(HPCAMachine array, EnergyHatchPartMachine dynamo, FluidHatchPartMachine coolant,
                        FluidHatchPartMachine tank) {
        void verify(GameTestHelper helper) {
            var power = dynamo.energyContainer;
            long used = power.getEnergyCapacity() - power.getEnergyStored() - array.getEnergyContainer().getEnergyStored();
            int fluid = 1000000 - tank.tank.getFluidInTank(0).getAmount() - coolant.tank.getFluidInTank(0).getAmount();
            helper.assertTrue(used > 8 * array.getEnergyContainer().getEnergyCapacity(), "Array did not cycle power " + used);
            helper.assertTrue(fluid > 2 * coolant.tank.getTankCapacity(0) && array.getTemperature() < 300,
                    "Array did not sustain cooling " + fluid + " at " + array.getTemperature());
        }
    }

    private static void pipe(GameTestHelper helper, BlockPos pos, Direction in, Direction out) {
        var level = helper.getLevel();
        helper.assertTrue(level.isEmptyBlock(pos), "Blocked optical path at " + pos);
        level.setBlockAndUpdate(pos, GTBlocks.OPTICAL_PIPES[0].get().defaultBlockState());
        var pipe = (OpticalPipeBlockEntity) level.getBlockEntity(pos);
        helper.runAfterDelay(5, () -> {
            pipe.setConnection(in, true, false);
            pipe.setConnection(out, true, false);
        });
    }
}
