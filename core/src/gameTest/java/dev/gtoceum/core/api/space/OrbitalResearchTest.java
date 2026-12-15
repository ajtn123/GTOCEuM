// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.space;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.ingredient.SizedIngredientExtensions;
import com.gregtechceu.gtceu.common.item.behavior.IntCircuitBehaviour;
import com.gregtechceu.gtceu.common.machine.multiblock.part.FluidHatchPartMachine;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.MachinePortTest;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import dev.gtoceum.core.api.research.DataCrystal;
import dev.gtoceum.core.api.research.ResearchTag;
import dev.gtoceum.core.common.data.GTOItems;
import dev.gtoceum.core.common.data.GTOMachines;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import dev.gtoceum.core.common.data.machines.ExResearchMachines;
import dev.gtoceum.core.common.machine.electric.beam.BeamAccessPartMachine;
import dev.gtoceum.core.common.machine.electric.beam.BeamGeneratorMachine;
import dev.gtoceum.core.common.machine.multiblock.electric.research.LaserComputationTestingPlatformMachine;
import dev.gtoceum.core.common.machine.multiblock.part.CreativeRadiationHatch;
import dev.gtoceum.core.common.machine.multiblock.part.research.SimpleResearchTagPartMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

import java.util.UUID;

final class OrbitalResearchTest {
    private static SimpleResearchTagPartMachine load(ElectricMultiblockMachine host, UUID owner, GTRecipe recipe) {
        var holder = host.getParts().stream().filter(SimpleResearchTagPartMachine.class::isInstance)
                .map(SimpleResearchTagPartMachine.class::cast).findFirst().orElseThrow();
        holder.setOwnerUUID(owner);
        holder.getInventory().setStackInSlot(0, GTOItems.DATA_CRYSTAL_MK5.asStack());
        var inventory = SatelliteCenterTest.bus(host, IO.IN).getInventory().storage;
        int i = 0;
        for (var item : recipe.getInputContents(ItemRecipeCapability.CAP)) {
            var stack = SizedIngredientExtensions.getItems(ItemRecipeCapability.CAP.of(item.content()))[0];
            if (!inventory.insertItem(i++, stack, false).isEmpty()) throw new IllegalStateException("Sample input " + stack);
        }
        var tanks = host.getParts().stream().filter(FluidHatchPartMachine.class::isInstance)
                .map(part -> ((FluidHatchPartMachine) part).tank).filter(t -> t.getHandlerIO() == IO.IN).toList();
        i = 0;
        for (var fluid : recipe.getInputContents(FluidRecipeCapability.CAP))
            tanks.get(i++).setFluidInTank(0, SizedIngredientExtensions.getFluids(FluidRecipeCapability.CAP.of(fluid.content()))[0]);
        host.getEnergyContainer().changeEnergy(host.getEnergyContainer().getEnergyCapacity());
        return holder;
    }

    private static void sample(SimpleResearchTagPartMachine holder, ResearchTag tag, int expected) {
        var crystal = DataCrystal.read(holder.getInventory().getStackInSlot(0));
        if (crystal == null || crystal.points().get(tag) != expected)
            throw new IllegalStateException("Expected " + expected + " " + tag + " points, got " + crystal);
        GtoceumCore.LOGGER.info("Orbital research collected {} {} points", expected, tag);
    }

    static void biology(ServerLevel orbit, OrbitalMachine host, UUID owner) {
        var recipe = orbit.recipeAccess().recipeMap().byType(GTORecipeTypes.BIO_RESEARCH_RECIPES.get()).stream()
                .map(h -> h.value()).filter(r -> r.data.getIntOr("biology_points", 0) == 16).findFirst().orElseThrow();
        host.setActiveRecipeType(2);
        var holder = load(host, owner, recipe);
        var hatch = host.getParts().stream().filter(CreativeRadiationHatch.class::isInstance)
                .map(CreativeRadiationHatch.class::cast).findFirst().orElseThrow();
        var logic = host.getRecipeLogic();
        logic.findAndHandleRecipe();
        if (logic.isWorking()) throw new IllegalStateException("Biology started without radiation");
        hatch.setRadioactivity(80);
        logic.findAndHandleRecipe();
        if (!logic.isWorking()) throw new IllegalStateException("Biology start " + logic.getBestFailureReason());
        int duration = logic.getMaxProgress();
        for (int tick = 0; tick < duration; tick++) {
            host.getEnergyContainer().changeEnergy(host.getEnergyContainer().getEnergyCapacity());
            logic.serverTick();
        }
        if (!logic.isWaiting() || DataCrystal.read(holder.getInventory().getStackInSlot(0)) != null)
            throw new IllegalStateException("Wrong final dose must hold biology research");
        hatch.setRadioactivity(120);
        for (int tick = 0; tick <= duration && DataCrystal.read(holder.getInventory().getStackInSlot(0)) == null; tick++) {
            host.getEnergyContainer().changeEnergy(host.getEnergyContainer().getEnergyCapacity());
            logic.serverTick();
        }
        sample(holder, ResearchTag.BIOLOGY, 16);
    }

    static Runnable optics(ServerLevel orbit, UUID owner) {
        var pos = new BlockPos(48, 150, 48);
        var definition = ExResearchMachines.LASER_COMPUTATION_TESTING_PLATFORM.get();
        orbit.setBlockAndUpdate(pos, definition.getBlock().defaultBlockState());
        var host = (LaserComputationTestingPlatformMachine) MachinePortTest.formPlaced(orbit, definition, pos, false);
        host.setOwnerUUID(owner);
        var ports = host.getParts().stream().filter(BeamAccessPartMachine.class::isInstance).toList();
        var delta = ports.getFirst().getBlockPos().subtract(ports.getLast().getBlockPos());
        var outward = Direction.getApproximateNearest(delta.getX(), delta.getY(), delta.getZ());
        var location = ports.getFirst().getBlockPos().relative(outward);
        var chunk = new net.minecraft.world.level.ChunkPos(location.getX() >> 4, location.getZ() >> 4);
        orbit.setChunkForced(chunk.x(), chunk.z(), true);
        orbit.setBlockAndUpdate(location, GTOMachines.BEAM_GENERATOR[GTValues.UV].get().getBlock().defaultBlockState());
        var source = (BeamGeneratorMachine) MetaMachine.getMachine(orbit, location);
        source.setFrontFacing(outward.getOpposite());
        // A single-block generator registers its recipe handlers on the next level tick.
        return () -> {
            try {
                runOptics(orbit, owner, host, source);
            } finally {
                orbit.setChunkForced(chunk.x(), chunk.z(), false);
            }
        };
    }

    private static void runOptics(ServerLevel orbit, UUID owner, LaserComputationTestingPlatformMachine host,
                                  BeamGeneratorMachine source) {
        source.importItems.setStackInSlot(0, GTOItems.LOW_FREQUENCY_LASER.asStack());
        source.importItems.setStackInSlot(1, IntCircuitBehaviour.stack(2));
        source.energyContainer.changeEnergy(source.energyContainer.getEnergyCapacity());
        source.getRecipeLogic().findAndHandleRecipe();
        var recipe = orbit.recipeAccess().recipeMap().byType(GTORecipeTypes.BEAM_GUIDED_COMPUTATION_TESTING_RECIPES.get())
                .iterator().next().value();
        var holder = load(host, owner, recipe);
        var logic = host.getRecipeLogic();
        logic.findAndHandleRecipe();
        if (!logic.isWorking()) throw new IllegalStateException("Optical start " + logic.getBestFailureReason() +
                ", beam " + host.intensity(749, 751) + ", source " + source.intensity(749, 751) +
                ", source state " + source.getRecipeLogic().getStatus() + " " + source.getRecipeLogic().getBestFailureReason());
        for (int t = 0; t < 3000 && DataCrystal.read(holder.getInventory().getStackInSlot(0)) == null; t++) {
            source.energyContainer.changeEnergy(source.energyContainer.getEnergyCapacity());
            source.getRecipeLogic().serverTick();
            if (!source.getRecipeLogic().isWorking()) source.getRecipeLogic().findAndHandleRecipe();
            host.getEnergyContainer().changeEnergy(host.getEnergyContainer().getEnergyCapacity());
            logic.serverTick();
        }
        sample(holder, ResearchTag.OPTICS, 2);
    }
}
