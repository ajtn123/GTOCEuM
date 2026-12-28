// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.space;

import cc.aoii.chemistry.material.ChemicalMaterials;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableLaserContainer;
import com.gregtechceu.gtceu.common.machine.multiblock.part.FluidHatchPartMachine;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import dev.gtoceum.core.common.data.GTOMachines;
import net.minecraft.core.Direction;
import com.gregtechceu.gtceu.common.blockentity.OpticalPipeBlockEntity;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.machines.GTResearchMachines;
import com.gregtechceu.gtceu.common.machine.multiblock.electric.research.HPCAMachine;
import dev.gtoceum.core.MachinePortTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.fluids.FluidStack;

public final class DysonTest {
    public static void check(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = new BlockPos(16, 7, 16);
        var station = (DysonReceiver) MachinePortTest.form(helper, DysonMachines.RECEIVER.get(), pos);
        var array = link(helper, pos, station);
        var foot = new BlockPos(7, 7, 7);
        var silo = (DysonSilo) MachinePortTest.form(helper, DysonMachines.SILO.get(), foot);
        var computer = link(helper, foot, silo);
        helper.runAfterDelay(100, () -> {
            helper.assertTrue(station.isFormed() && array.isFormed(), "Receiver and HPCA must stay formed");
            var spheres = DysonSphere.get(level);
            var saved = spheres.state(level);
            try {
                spheres.update(level, new DysonSphere.State(1, 0));
                var logic = station.getRecipeLogic();
                logic.findAndHandleRecipe();
                helper.assertFalse(logic.isWorking(), "Dry receiver started");
                SatelliteCenterTest.fill(station, new FluidStack(ChemicalMaterials.GELID_CRYOTHEUM.getFluid(), 1));
                var energy = station.getEnergyContainer();
                energy.changeEnergy(-energy.getEnergyStored());
                logic.findAndHandleRecipe();
                helper.assertTrue(logic.isWorking(), "Receiver start " + logic.getBestFailureReason());
                logic.handleRecipeWorking();
                helper.assertTrue(energy.getEnergyStored() == GTValues.V[GTValues.MAX],
                        "Expected one MAX tick, got " + energy.getEnergyStored() + " " + logic.getStatus() +
                                " with " + array.getMaxCWUt() + " CWU/t");
                logic.interruptRecipe();
                helper.assertTrue(spheres.state(level).damage() == 0, "Interrupted cycle damaged the sphere");
                launch(helper, silo, computer, spheres);
                throughput(helper, station, array, spheres);
            } finally {
                spheres.update(level, saved);
            }
            helper.succeed();
        });
    }

    private static HPCAMachine link(GameTestHelper helper, BlockPos pos,
                                    dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine station) {
        var level = helper.getLevel();
        var front = station.getFrontFacing();
        var array = MachinePortTest.formArray(helper, pos.relative(front, 2),
                station instanceof DysonSilo ? OrbitalComputing.GWCA : OrbitalComputing.STELLAR);
        helper.assertTrue(station.isFormed() && array.isFormed(), "Dyson station and HPCA must form");
        var input = station.getParts().stream().filter(part -> part.getDefinition() ==
                GTResearchMachines.COMPUTATION_HATCH_RECEIVER.get()).findFirst().orElseThrow();
        var output = array.getParts().stream().filter(part -> part.getDefinition() ==
                GTResearchMachines.COMPUTATION_HATCH_TRANSMITTER.get()).findFirst().orElseThrow();
        input.setFrontFacing(front);
        output.setFrontFacing(front.getOpposite());
        var pipePos = input.getBlockPos().relative(front);
        helper.assertTrue(pipePos.relative(front).equals(output.getBlockPos()) && level.isEmptyBlock(pipePos),
                "Clear optical link " + input.getBlockPos() + " to " + output.getBlockPos());
        level.setBlockAndUpdate(pipePos, GTBlocks.OPTICAL_PIPES[0].get().defaultBlockState());
        var pipe = (OpticalPipeBlockEntity) level.getBlockEntity(pipePos);
        helper.runAfterDelay(3, () -> {
            pipe.setConnection(front, true, false);
            pipe.setConnection(front.getOpposite(), true, false);
            var power = array.getEnergyContainer();
            power.changeEnergy(power.getEnergyCapacity());
            coolant(array).tank.fill(GTMaterials.PCBCoolant.getFluid(100000), IFluidHandler.FluidAction.EXECUTE);
        });
        return array;
    }

    private static FluidHatchPartMachine coolant(HPCAMachine array) {
        return array.getParts().stream().filter(FluidHatchPartMachine.class::isInstance)
                .map(FluidHatchPartMachine.class::cast).findFirst().orElseThrow();
    }

    private static void launch(GameTestHelper helper, DysonSilo silo, HPCAMachine computer, DysonSphere spheres) {
        var level = helper.getLevel();
        spheres.update(level, new DysonSphere.State(99999, 0));
        helper.assertTrue(computer.getMaxCWUt() == 3072, "GWCA grid capacity");
        long stored = computer.getEnergyContainer().getEnergyStored();
        int initialCoolant = coolant(computer).tank.getFluidInTank(0).getAmount();
        var bus = SatelliteCenterTest.bus(silo, com.gregtechceu.gtceu.api.capability.recipe.IO.IN).getInventory().storage;
        var modules = dev.gtoceum.core.common.data.GTOItems.DYSON_SWARM_MODULE;
        for (int i = 0; i < 2; i++) bus.insertItem(i, modules.asStack(64), false);
        var energy = silo.getEnergyContainer();
        energy.changeEnergy(energy.getEnergyCapacity());
        var logic = silo.getRecipeLogic();
        logic.findAndHandleRecipe();
        helper.assertTrue(logic.isWorking(), "Launch failed " + logic.getBestFailureReason());
        for (int tick = 0; tick < 200; tick++) {
            long before = energy.getEnergyStored();
            logic.serverTick();
            helper.assertTrue(before - energy.getEnergyStored() == 31457280L,
                    "Launch energy at " + tick + " " + logic.getStatus() + " " + logic.getBestFailureReason());
            computer.tick();
        }
        logic.findAndHandleRecipe();
        helper.assertTrue(spheres.state(level).launches() == 100000 && !logic.isWorking() &&
                bus.getStackInSlot(1).getCount() + bus.getStackInSlot(0).getCount() == 64,
                "Launch cap must preserve the second payload");
        helper.assertTrue(computer.getEnergyContainer().getEnergyStored() < stored &&
                coolant(computer).tank.getFluidInTank(0).getAmount() < initialCoolant &&
                computer.getTemperature() < 300, "Active cooling must consume PCB coolant and hold temperature");
    }

    private static void throughput(GameTestHelper helper, DysonReceiver station, HPCAMachine array, DysonSphere spheres) {
        var level = helper.getLevel();
        var source = station.getParts().stream().filter(p -> p.getDefinition() ==
                GTOMachines.LASER_OUTPUT_HATCH_1048576[GTValues.OpV].get()).findFirst().orElseThrow();
        var side = java.util.Arrays.stream(Direction.values()).filter(dir ->
                level.isEmptyBlock(source.getBlockPos().relative(dir))).findFirst().orElseThrow();
        source.setFrontFacing(side);
        var pos = source.getBlockPos().relative(side);
        level.setBlockAndUpdate(pos, GTOMachines.LASER_INPUT_HATCH_1048576[GTValues.OpV].get()
                .getBlock().defaultBlockState());
        var sink = MetaMachine.getMachine(level, pos);
        sink.setFrontFacing(side.getOpposite());
        var emitter = source.getTrait(NotifiableLaserContainer.class);
        var target = sink.getTrait(NotifiableLaserContainer.class);
        var logic = station.getRecipeLogic();
        helper.assertTrue(array.getMaxCWUt() == 49152, "Stellar grid capacity");
        long stored = array.getEnergyContainer().getEnergyStored();
        int initialCoolant = coolant(array).tank.getFluidInTank(0).getAmount();
        array.tick();
        SatelliteCenterTest.fill(station, new FluidStack(ChemicalMaterials.GELID_CRYOTHEUM.getFluid(), 316));
        emitter.changeEnergy(-emitter.getEnergyStored());
        helper.assertTrue(array.requestCWUt(9153, false) == 9153, "Reserve competing optical load");
        logic.findAndHandleRecipe();
        if (logic.isWorking()) logic.handleRecipeWorking();
        helper.assertTrue(emitter.getEnergyStored() == 0, "Insufficient computation produced power");
        array.tick();
        if (logic.isIdle()) logic.findAndHandleRecipe();
        long perTick = 214_748_364_800_000L;
        for (int tick = 1; tick <= 20; tick++) {
            logic.handleRecipeWorking();
            helper.assertTrue(emitter.getEnergyStored() == perTick, "Full sphere tick " + tick + " produced " +
                    emitter.getEnergyStored() + " " + logic.getStatus() + " " + logic.getBestFailureReason());
            target.serverTick();
            emitter.serverTick();
            helper.assertTrue(target.getEnergyStored() == perTick * tick && emitter.getEnergyStored() == 0,
                    "Laser transfer at tick " + tick + " stored " + target.getEnergyStored());
            array.tick();
        }
        logic.onRecipeFinish();
        helper.assertTrue(spheres.state(level).damage() == 1, "One full cycle should wear the sphere once");
        helper.assertTrue(array.getEnergyContainer().getEnergyStored() < stored &&
                coolant(array).tank.getFluidInTank(0).getAmount() < initialCoolant &&
                array.getTemperature() < 300, "Active cooling must consume PCB coolant and hold temperature");
    }
}
