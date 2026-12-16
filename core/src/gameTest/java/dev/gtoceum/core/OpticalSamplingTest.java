// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.common.item.behavior.IntCircuitBehaviour;
import dev.gtoceum.core.common.data.GTOItems;
import dev.gtoceum.core.common.data.GTOMachines;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import dev.gtoceum.core.common.data.machines.ExResearchMachines;
import dev.gtoceum.core.common.recipe.condition.BeamCondition;
import dev.gtoceum.core.common.machine.multiblock.part.AccelerateHatchPartMachine;
import dev.gtoceum.core.common.machine.multiblock.part.OverclockPartMachine;
import dev.gtoceum.core.api.recipe.DimensionRecords;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;
import net.minecraft.world.level.Level;
import dev.gtoceum.core.common.machine.electric.beam.BeamAccessPartMachine;
import dev.gtoceum.core.common.machine.electric.beam.AdjustableSemiReflector;
import dev.gtoceum.core.common.machine.electric.beam.BeamRedirector;
import dev.gtoceum.core.common.machine.electric.beam.BeamPolarizerMachine;
import dev.gtoceum.core.common.machine.electric.beam.CrystalExciterMachine;
import dev.gtoceum.core.common.machine.electric.beam.BeamGeneratorMachine;
import dev.gtoceum.core.common.machine.multiblock.electric.assembly.CircuitAssemblyLineMachine;
import dev.gtoceum.core.common.machine.multiblock.electric.research.LaserComputationTestingPlatformMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;

final class OpticalSamplingTest {
    static void check(GameTestHelper helper) {
        var map = helper.getLevel().recipeAccess().recipeMap();
        var gas = map.byType(GTORecipeTypes.LARGE_GAS_COLLECTOR_RECIPES.get());
        var cap = ItemRecipeCapability.CAP;
        for (var world : java.util.List.of(Level.OVERWORLD, Level.NETHER, Level.END)) {
            var marker = DimensionRecords.stack(world);
            helper.assertTrue(gas.stream().filter(h -> h.value().getInputContents(cap).stream().anyMatch(c ->
                    c.chance() == 0 && cap.of(c.content()).ingredient().test(marker))).count() == 2,
                    "A dimension record matches exactly its own gas and liquid air recipes " + world);
        }
        helper.assertTrue(map.byType(GTORecipeTypes.BIO_RESEARCH_RECIPES.get()).stream()
                .map(h -> h.value().data.getIntOr("biology_points", 0)).sorted().toList()
                .equals(java.util.List.of(16, 256, 4096)), "Biology sample rewards");
        var slot = new BlockPos(3, 2, 4);
        helper.setBlock(slot, GTOMachines.ACCELERATE_HATCH[GTValues.IV].get().getBlock());
        var boost = (AccelerateHatchPartMachine) MetaMachine.getMachine(helper.getLevel(), helper.absolutePos(slot));
        var viewer = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(helper.getLevel());
        helper.assertTrue(dev.gtoceum.core.integration.jade.MachineReadings.read(boost, viewer)
                .getIntOr("accelerator", 0) == 42, "Jade distinguishes base duration from the recipe's tier penalty");
        var job = GTRecipeBuilder.ofRaw().duration(100).EUt(GTValues.VA[GTValues.LuV]).build();
        helper.assertTrue(boost.modifyRecipe(job).duration == 62 && job.duration == 100, "One tier penalty");
        helper.setBlock(slot, GTOMachines.OVERCLOCK_HATCH[GTValues.UEV].get().getBlock());
        var overclock = (OverclockPartMachine) MetaMachine.getMachine(helper.getLevel(), helper.absolutePos(slot));
        job.ocLevel = 2;
        helper.assertTrue(overclock.modifyRecipe(job).duration == 25 && job.duration == 100, "Two UEV overclocks");
        var robots = GTOItems.PRECISION_CIRCUIT_ASSEMBLY_ROBOT_MK2.asStack(5);
        helper.assertTrue(CircuitAssemblyLineMachine.robotParallel(robots, GTValues.VA[GTValues.UHV]) == 10 &&
                CircuitAssemblyLineMachine.robotParallel(robots, GTValues.VA[GTValues.UV]) == 1,
                "Circuit assembly robots must match the recipe voltage");
        var origin = new BlockPos(2, 2, 2);
        var target = origin.east(3);
        helper.setBlock(origin, GTOMachines.BEAM_GENERATOR[GTValues.UHV].get().getBlock());
        helper.setBlock(target, GTOMachines.BEAM_ACCESS_HATCH.get().getBlock());
        var laser = (BeamGeneratorMachine) MetaMachine.getMachine(helper.getLevel(), helper.absolutePos(origin));
        var port = (BeamAccessPartMachine) MetaMachine.getMachine(helper.getLevel(), helper.absolutePos(target));
        laser.setFrontFacing(Direction.EAST);
        laser.importItems.setStackInSlot(0, GTOItems.LOW_FREQUENCY_LASER.asStack());
        laser.importItems.setStackInSlot(1, IntCircuitBehaviour.stack(2));
        laser.energyContainer.changeEnergy(laser.energyContainer.getEnergyCapacity());
        helper.runAfterDelay(24, () -> {
            long intensity = port.intensity(749, 751);
            helper.assertTrue(intensity == 128 && port.intensity(999, 1001) == 0,
                    "A powered UHV source should double only the selected 750 nm beam, got " + intensity);
            helper.assertTrue(LaserComputationTestingPlatformMachine.points(63) == 0 &&
                    LaserComputationTestingPlatformMachine.points(64) == 2 &&
                    LaserComputationTestingPlatformMachine.points(256) == 3, "Optical point thresholds");
            helper.setBlock(origin.east(), Blocks.STONE);
            helper.assertTrue(port.intensity(749, 751) == 0, "A solid obstruction must block the beam");
            helper.setBlock(origin.east(), GTOMachines.EXCITATION_CRYSTAL.get().getBlock());
            helper.assertTrue(port.intensity(749, 751) == 128, "An excitation crystal must transmit");
            var pump = origin.east().above();
            helper.setBlock(pump, GTOMachines.CRYSTAL_EXCITER[GTValues.UV].get().getBlock());
            var exciter = (CrystalExciterMachine) MetaMachine.getMachine(helper.getLevel(), helper.absolutePos(pump));
            exciter.buffer.addEnergy(128 * 2048L);
            var split = origin.east(2);
            var second = split.south(2);
            helper.setBlock(split, GTOMachines.ADJUSTABLE_SEMI_REFLECTOR.get().getBlock());
            helper.setBlock(second, GTOMachines.BEAM_ACCESS_HATCH.get().getBlock());
            var mirror = (AdjustableSemiReflector) MetaMachine.getMachine(helper.getLevel(), helper.absolutePos(split));
            var receiver = (BeamAccessPartMachine) MetaMachine.getMachine(helper.getLevel(), helper.absolutePos(second));
            mirror.aim(Direction.SOUTH);
            mirror.setPercent(25);
            helper.assertTrue(receiver.intensity(749, 751) == 64 && port.intensity(749, 751) == 192 &&
                    exciter.buffer.getEnergyStored() == 0, "Split one paid crystal pass between two receivers");
            helper.setBlock(split, GTOMachines.BEAM_REDIRECTOR.get().getBlock());
            var turn = (BeamRedirector) MetaMachine.getMachine(helper.getLevel(), helper.absolutePos(split));
            turn.aim(Direction.SOUTH);
            helper.assertTrue(receiver.intensity(749, 751) == 256 && port.intensity(749, 751) == 0,
                    "Redirect all of the power without passing light ahead");
            helper.setBlock(split.south(), GTOMachines.RAY_BEAM_POLARIZER.get().getBlock());
            var polarizer = (BeamPolarizerMachine) MetaMachine.getMachine(helper.getLevel(), helper.absolutePos(split.south()));
            var angles = helper.getLevel().getServer().getRecipeManager().recipeMap()
                    .byType(GTORecipeTypes.BEAM_POLARIZE_RECIPES.get());
            helper.assertTrue(!angles.isEmpty(), "Polarizer selector recipe");
            var angle = angles.iterator().next().value();
            polarizer.importItems.setStackInSlot(0, IntCircuitBehaviour.stack(1));
            polarizer.importFluids.setFluidInTank(0,
                    com.gregtechceu.gtceu.api.recipe.RecipeHelper.getInputFluids(angle).getFirst().copy());
            helper.runAfterDelay(6, () -> {
                var light = receiver.signal(749, 751);
                helper.assertTrue(light.power() == 128 && Math.abs(light.q()) < 0.001 && Math.abs(light.u() - 128) < 0.001,
                        "Rotate polarization by 45 degrees without changing power " + light + " " + polarizer.getRecipeLogic().getStatus());
                helper.setBlock(split, Blocks.AIR);
                laser.setFrontFacing(Direction.WEST);
                helper.assertTrue(port.intensity(749, 751) == 0, "A reversed generator cannot supply the hatch");
                checkPlatform(helper);
            });
        });
    }

    private static void checkPlatform(GameTestHelper helper) {
        var host = (LaserComputationTestingPlatformMachine) MachinePortTest.form(helper,
                ExResearchMachines.LASER_COMPUTATION_TESTING_PLATFORM.get(), new BlockPos(20, 6, 18));
        helper.assertTrue(host.isFormed(), "Optical platform structure");
        var ports = host.getParts().stream().filter(BeamAccessPartMachine.class::isInstance).toList();
        helper.assertTrue(ports.size() == 2, "Two optical access ports");
        var pos = ports.getFirst().getBlockPos();
        var delta = pos.subtract(ports.getLast().getBlockPos());
        var outward = Direction.getApproximateNearest(delta.getX(), delta.getY(), delta.getZ());
        var level = helper.getLevel();
        var generator = pos.relative(outward, 2);
        level.setBlockAndUpdate(generator, GTOMachines.BEAM_GENERATOR[GTValues.UV].get().getBlock().defaultBlockState());
        var source = (BeamGeneratorMachine) MetaMachine.getMachine(level, generator);
        source.setFrontFacing(outward.getOpposite());
        source.importItems.setStackInSlot(0, GTOItems.LOW_FREQUENCY_LASER.asStack());
        source.importItems.setStackInSlot(1, IntCircuitBehaviour.stack(2));
        source.energyContainer.changeEnergy(source.energyContainer.getEnergyCapacity());
        var recipe = level.recipeAccess().recipeMap().byType(GTORecipeTypes.BEAM_GUIDED_COMPUTATION_TESTING_RECIPES.get())
                .iterator().next().value();
        var beam = recipe.conditions.stream().filter(BeamCondition.class::isInstance).findFirst().orElseThrow();
        helper.runAfterDelay(24, () -> {
            helper.assertTrue(beam.check(recipe, host.getRecipeLogic()), "The platform sees the powered beam");
            level.setBlockAndUpdate(pos.relative(outward), Blocks.STONE.defaultBlockState());
            helper.assertFalse(beam.check(recipe, host.getRecipeLogic()), "Obstruction revokes the recipe");
            helper.succeed();
        });
    }
}
