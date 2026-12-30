// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableElectricMultiblockMachine;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.common.data.GCYMBlocks;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import com.gregtechceu.gtceu.common.data.machines.GCYMMachines;
import com.gregtechceu.gtceu.common.machine.multiblock.part.FluidHatchPartMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.ItemBusPartMachine;
import com.gregtechceu.gtceu.common.machine.trait.CleanroomProviderTrait;
import com.gregtechceu.gtceu.config.ConfigHolder;
import dev.gtoceum.core.common.recipe.CoreReagents;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;

import java.util.List;

/** Exercise the pack-only two-item bath with the GT8 multiblock's actual ports and recipe modifiers. */
final class MembraneBathTest {
    private MembraneBathTest() {}

    static void run(GameTestHelper h) {
        var job = RetainedChemistryTest.nafion(h);
        var bath = (WorkableElectricMultiblockMachine) MachinePortTest.form(h, GCYMMachines.LARGE_CHEMICAL_BATH.get(),
                new BlockPos(8, 4, 8));
        h.assertTrue(bath.isFormed(), "Large Chemical Bath preview failed " + bath.getDefaultPatternState().getErrors());
        var ports = bath.getParts().stream().map(MetaMachine::getBlockPos).toList();
        var parts = List.of(GTMachines.ITEM_IMPORT_BUS[GTValues.HV], GTMachines.ITEM_EXPORT_BUS[GTValues.HV],
                GTMachines.FLUID_IMPORT_HATCH_4X[GTValues.IV], GTMachines.CLEANING_MAINTENANCE_HATCH,
                GTMachines.ENERGY_INPUT_HATCH[GTValues.ZPM]);
        h.assertTrue(ports.size() >= parts.size(), "The preview must offer five replaceable ports");
        var level = h.getLevel();
        bath.invalidateStructure();
        for (int i = 0; i < ports.size(); i++) {
            var block = i < parts.size() ? parts.get(i).getBlock() : GCYMBlocks.CASING_WATERTIGHT.get();
            level.setBlockAndUpdate(ports.get(i), block.defaultBlockState());
        }
        form(h, bath, GTValues.ZPM);
        // Both layouts are valid. A live hatch swap must not depend on breaking the structure first.
        var socket = bath.getDefaultPatternState().getCache().long2ObjectEntrySet().stream()
                .filter(e -> e.getValue().getBlockState().is(GCYMBlocks.CASING_WATERTIGHT.get()))
                .map(e -> BlockPos.of(e.getLongKey())).findFirst().orElseThrow();
        level.setBlockAndUpdate(socket, GCYMMachines.PARALLEL_HATCH[GTValues.IV].getBlock().defaultBlockState());
        var parallel = bath.getParallelHatch().orElseThrow();
        h.assertTrue(bath.isFormed() && parallel.getBlockPos().equals(socket) && parallel.getCurrentParallel() == 4,
                "The IV hatch must allow four parallel charges");
        level.setBlockAndUpdate(socket, GCYMBlocks.CASING_WATERTIGHT.get().defaultBlockState());
        h.assertTrue(bath.isFormed() && parallel.isRemoved() && bath.getParallelHatch().isEmpty(),
                "Replacing the parallel hatch with casing must remove its capacity from the formed bath");
        var bus = (ItemBusPartMachine) MetaMachine.getMachine(level, ports.get(0));
        var feed = bus.getInventory().storage;
        var product = ((ItemBusPartMachine) MetaMachine.getMachine(level, ports.get(1))).getInventory().storage;
        var tank = ((FluidHatchPartMachine) MetaMachine.getMachine(level, ports.get(2))).tank;
        var room = MetaMachine.getMachine(level, ports.get(3)).getTrait(CleanroomProviderTrait.class);
        h.assertTrue(bus.getInventory().getHandlerIO() == IO.IN && room != null && room.isActive(),
                "Expected an import bus and an active cleaning maintenance hatch");
        feed.setStackInSlot(0, RetainedChemistryTest.membraneFeed());
        tank.setFluidInTank(0, GTMaterials.DistilledWater.getFluid(1000));
        tank.setFluidInTank(1, GTMaterials.SulfuricAcid.getFluid(1000));
        h.assertTrue(!RecipeHelper.matchRecipe(bath, job).isSuccess(), "Nafion requires both solid inputs");
        feed.setStackInSlot(1, RetainedChemistryTest.amprosium());
        h.assertTrue(job.equals(bath.getRecipeType().db().find(bath)), "Both tanks and the bus must select Nafion");
        var logic = bath.getRecipeLogic();
        h.assertTrue(bath.fullModifyRecipe(job) == null &&
                        Component.translatable("gtceu.recipe_modifier.insufficient_voltage").equals(logic.getBestFailureReason()),
                "A single ZPM hatch must report insufficient voltage for the UV bath");

        bath.invalidateStructure();
        level.setBlockAndUpdate(ports.get(4), GTMachines.ENERGY_INPUT_HATCH[GTValues.UV].getBlock().defaultBlockState());
        form(h, bath, GTValues.UV);
        h.assertTrue(bath.fullModifyRecipe(job) != null, "A single UV hatch must admit the charge");
        if (ConfigHolder.INSTANCE.machines.enableCleanroom && !ConfigHolder.INSTANCE.machines.cleanMultiblocks) {
            room.setActive(false);
            h.assertTrue(!RecipeHelper.checkConditions(job, logic).isSuccess(), "The wet bath needs a cleanroom");
            room.setActive(true);
        }
        h.assertTrue(RecipeHelper.checkConditions(job, logic).isSuccess(), "An active cleaning hatch meets the room gate");
        logic.findAndHandleRecipe();
        h.assertTrue(logic.isWorking() && logic.getLastRecipe().id.equals(job.id)
                        && feed.getStackInSlot(0).isEmpty() && feed.getStackInSlot(1).isEmpty()
                        && tank.getFluidInTank(0).isEmpty() && tank.getFluidInTank(1).isEmpty(),
                "The UV bath must consume one complete charge");
        for (int i = 0; i <= job.duration && logic.isWorking(); i++) {
            var energy = bath.getEnergyContainer();
            energy.changeEnergy(energy.getEnergyCapacity());
            logic.serverTick();
        }
        var result = product.getStackInSlot(0);
        h.assertTrue(logic.isIdle() && result.is(CoreReagents.INSTANCE.nafion()) && result.getCount() == 1,
                "The export bus must receive one Nafion item");
        h.succeed();
    }

    private static void form(GameTestHelper h, WorkableElectricMultiblockMachine bath, int tier) {
        bath.checkAndFormStructure();
        h.assertTrue(bath.isFormed() && bath.getTier() == tier &&
                        bath.getRecipeType() == GTRecipeTypes.CHEMICAL_BATH_RECIPES.get(),
                "Expected the bath map at tier " + tier + " " + bath.getDefaultPatternState().getErrors());
        var energy = bath.getEnergyContainer();
        energy.changeEnergy(energy.getEnergyCapacity());
    }
}
