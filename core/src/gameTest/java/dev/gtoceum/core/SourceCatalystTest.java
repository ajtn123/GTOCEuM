// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.WorkableTieredMachine;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import dev.gtoceum.core.api.machine.multiblock.CoilMultiblockMachine;
import dev.gtoceum.core.common.data.GTOMachines;
import dev.gtoceum.core.common.data.machines.MultiBlockG;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;

import static com.gregtechceu.gtceu.api.GTValues.MV;
import static com.gregtechceu.gtceu.api.fluids.store.FluidStorageKeys.GAS;
import static com.gregtechceu.gtceu.api.fluids.store.FluidStorageKeys.LIQUID;
import static dev.gtoceum.core.common.data.GTOItems.*;
import static dev.gtoceum.core.common.data.GTOMaterials.*;

final class SourceCatalystTest {
    static void check(GameTestHelper helper) {
        var gas = Mana.getFluid(GAS);
        var liquid = Mana.getFluid(LIQUID);
        var water = TheWaterFromTheWellOfWisdom.getFluid();
        helper.assertTrue(gas != liquid, "Gaseous and liquid mana are different recipe reagents");
        if (BuiltInRegistries.ITEM.getOptional(Identifier.parse("ars_nouveau:blue_archwood_log")).isPresent()) {
            for (String color : List.of("blue", "red", "green", "purple")) {
                for (String feed : List.of("nitrogen", "steam", "water")) {
                    assertFluid(helper, RecipeHelper.getOutputFluids(recipe(helper,
                            "wood_distillation/" + color + "_archwood_distillation_with_" + feed)), gas, 64);
                }
            }
        }
        var vacuum = recipe(helper, "vacuum_freezer/vacuum_mana_liquid");
        assertFluid(helper, RecipeHelper.getInputFluids(vacuum), gas, 100_000);
        assertFluid(helper, RecipeHelper.getOutputFluids(vacuum), liquid, 1_000);
        assertFluid(helper, RecipeHelper.getInputFluids(recipe(helper, "autoclave/mana_crystal_seed")), liquid, 500);
        var crystal = recipe(helper, "crystallization/mana_crystal");
        assertFluid(helper, RecipeHelper.getInputFluids(crystal), water, 500);
        helper.assertTrue(crystal.data.getIntOr("ebf_temp", 0) == 3200, "Mana Crystal recipe specifies 3200 K");
        var chamberPos = helper.absolutePos(new BlockPos(3, 1, 1));
        helper.getLevel().setBlockAndUpdate(chamberPos, MultiBlockG.CRYSTALLIZATION_CHAMBER.getBlock().defaultBlockState());
        var chamber = (CoilMultiblockMachine) MetaMachine.getMachine(helper.getLevel(), chamberPos);
        helper.assertTrue(chamber.rejectRecipe(crystal) != null, "Cold Crystallization Chamber rejects Mana Crystal");
        var extract = recipe(helper, "mixer/source_energy_extract");
        assertFluid(helper, RecipeHelper.getInputFluids(extract), liquid, 500);
        assertFluid(helper, RecipeHelper.getInputFluids(extract), water, 2_000);
        assertFluid(helper, RecipeHelper.getOutputFluids(extract), SourceEnergyExtract.getFluid(), 2_500);
        assertFluid(helper, RecipeHelper.getInputFluids(recipe(helper, "autoclave/source_energy_catalyst_embryo")),
                SourceEnergyExtract.getFluid(), 300);
        leylineCatalysts(helper, liquid, water);

        var pos = helper.absolutePos(new BlockPos(1, 1, 1));
        helper.getLevel().setBlockAndUpdate(pos, GTOMachines.DEHYDRATOR[MV].getBlock().defaultBlockState());
        var dehydrator = (WorkableTieredMachine) MetaMachine.getMachine(helper.getLevel(), pos);
        dehydrator.importItems.setStackInSlot(0, SOURCE_ENERGY_CATALYST_EMBRYO.asStack());
        dehydrator.importFluids.setFluidInTank(0, new FluidStack(water, 500));
        helper.onEachTick(() -> dehydrator.energyContainer.addEnergy(dehydrator.energyContainer.getEnergyCapacity()));
        helper.runAfterDelay(10, () -> {
            helper.assertTrue(dehydrator.importItems.getStackInSlot(0).is(SOURCE_ENERGY_CATALYST_EMBRYO.asItem()) &&
                    dehydrator.importFluids.getFluidInTank(0).getAmount() == 500,
                    "No partial consumption while liquid mana is missing");
            dehydrator.importFluids.setFluidInTank(1, new FluidStack(liquid, 500));
        });
        helper.succeedWhen(() -> {
            var output = dehydrator.exportItems.getStackInSlot(0);
            helper.assertTrue(output.is(SOURCE_ENERGY_CATALYST_CRYSTAL.asItem()) && output.getCount() == 1,
                    "MV Dehydrator produces one Source Energy Catalyst Crystal");
            helper.assertTrue(dehydrator.importItems.getStackInSlot(0).isEmpty() &&
                    dehydrator.importFluids.getFluidInTank(0).isEmpty() && dehydrator.importFluids.getFluidInTank(1).isEmpty(),
                    "MV Dehydrator spends the embryo and both reagents");
        });
    }

    // Upstream gives the reaction furnace and arc generator recipes the same name; their types keep the IDs apart.
    private static void leylineCatalysts(GameTestHelper helper, Fluid liquid, Fluid water) {
        assertFluid(helper, RecipeHelper.getOutputFluids(recipe(helper, "reaction_furnace/star_vein_fusion")),
                StarVeinFusion.getFluid(), 3_200);
        var harmony = recipe(helper, "arc_generator/star_vein_fusion");
        assertFluid(helper, RecipeHelper.getInputFluids(harmony), liquid, 500);
        assertFluid(helper, RecipeHelper.getOutputFluids(harmony), SoulThoughtHarmony.getFluid(), 2_200);
        helper.assertTrue(recipe(helper, "reaction_furnace/star_vein_base").data.getIntOr("ebf_temp", 0) == 3800 &&
                recipe(helper, "digestion_treatment/star_vein_active").data.getIntOr("ebf_temp", 0) == 4200,
                "Star vein reactions keep their 3800 K and 4200 K requirements");
        var catalyst = recipe(helper, "mixer/star_vein_catalyst");
        assertFluid(helper, RecipeHelper.getInputFluids(catalyst), liquid, 500);
        assertFluid(helper, RecipeHelper.getInputFluids(catalyst), water, 300);
        assertFluid(helper, RecipeHelper.getInputFluids(catalyst), StarVeinCatalystPrecursor.getFluid(), 1_500);
        assertFluid(helper, RecipeHelper.getOutputFluids(catalyst), StarVeinCatalyst.getFluid(), 1_600);
        var core = recipe(helper, "isostatic_pressing/soul_thought_catalyst_core");
        helper.assertTrue(RecipeHelper.getOutputItems(core).getFirst().is(SOUL_THOUGHT_CATALYST_CORE.asItem()),
                "Isostatic pressing makes the Soul Thought Catalyst Core");
        var embryo = recipe(helper, "chemical_reactor/remnant_erosion_catalyst_embryo");
        assertFluid(helper, RecipeHelper.getInputFluids(embryo), RemnantErosionActivate.getFluid(), 500);
        helper.assertTrue(RecipeHelper.getOutputItems(embryo).getFirst().is(REMNANT_EROSION_CATALYST_EMBRYO.asItem()),
                "The chemical reactor makes the Remnant Erosion Catalyst Embryo");
        boolean refining = dev.gtoceum.core.api.recipe.CoreRecipes.hasMods("botania", "masterfulbotany");
        for (String path : List.of("isostatic_pressing/recycle_soul_thought_catalyst_core",
                "mixer/recycle_star_vein_catalyst", "chemical_reactor/recycle_remnant_erosion_catalyst"))
            helper.assertValueEqual(helper.getLevel().getServer().getRecipeManager()
                    .byKey(ResourceKey.create(Registries.RECIPE, GtoceumCore.id(path))).isPresent(), refining,
                    "Recycling comes with the refining line that yields its inputs: " + path);
    }

    private static GTRecipe recipe(GameTestHelper helper, String path) {
        return (GTRecipe) helper.getLevel().getServer().getRecipeManager()
                .byKey(ResourceKey.create(Registries.RECIPE, GtoceumCore.id(path))).orElseThrow().value();
    }

    private static void assertFluid(GameTestHelper helper, List<FluidStack> fluids, Fluid fluid, int amount) {
        helper.assertTrue(fluids.stream().anyMatch(stack -> stack.is(fluid) && stack.getAmount() == amount),
                "Expected " + amount + " mB of " + BuiltInRegistries.FLUID.getKey(fluid));
    }
}
