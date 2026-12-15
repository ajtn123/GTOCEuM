// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.space;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.common.blockentity.OpticalPipeBlockEntity;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.machines.GTResearchMachines;
import com.gregtechceu.gtceu.common.machine.multiblock.electric.research.HPCAMachine;
import dev.gtoceum.core.MachinePortTest;
import dev.gtoceum.core.common.data.GTOFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.fluids.FluidStack;

public final class DysonTest {
    public static void check(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = new BlockPos(16, 7, 16);
        var station = (DysonReceiver) MachinePortTest.form(helper, DysonMachines.RECEIVER.get(), pos);
        var front = station.getFrontFacing();
        var array = (HPCAMachine) MachinePortTest.form(helper, GTResearchMachines.HIGH_PERFORMANCE_COMPUTING_ARRAY.get(),
                pos.relative(front, 2));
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
        });
        helper.runAfterDelay(100, () -> {
            helper.assertTrue(station.isFormed() && array.isFormed(), "Receiver and HPCA must stay formed");
            var spheres = DysonSphere.get(level);
            var saved = spheres.state(level);
            try {
                spheres.update(level, new DysonSphere.State(1, 0));
                var logic = station.getRecipeLogic();
                logic.findAndHandleRecipe();
                helper.assertFalse(logic.isWorking(), "Dry receiver started");
                SatelliteCenterTest.fill(station, new FluidStack(GTOFluids.GELID_CRYOTHEUM.get().getSource(), 1));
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
            } finally {
                spheres.update(level, saved);
            }
            helper.succeed();
        });
    }
}
