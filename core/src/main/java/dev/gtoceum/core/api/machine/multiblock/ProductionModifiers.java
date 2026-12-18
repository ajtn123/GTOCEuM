// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// Ported from GTOCore-Main a5e871ef, common/data/machines and common/data/translation/GTOMachineTooltips.
// Changes: Compose public controller bonuses with Modern recipe modifiers and native hatch limits.
package dev.gtoceum.core.api.machine.multiblock;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.ManaRecipeCapability;
import com.gregtechceu.gtceu.api.fluids.store.FluidStorageKeys;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.api.registry.registrate.entry.MaterialRegistryEntry;
import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;
import com.gregtechceu.gtceu.api.recipe.modifier.ModifierFunction;
import com.gregtechceu.gtceu.api.recipe.modifier.RecipeModifier;
import com.gregtechceu.gtceu.common.data.GTRecipeModifiers;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import dev.gtoceum.core.common.data.GTOMaterials;
import dev.gtoceum.core.common.data.GTORecipeDataKeys;
import dev.gtoceum.core.common.data.GTORecipeTypes;

public final class ProductionModifiers {
    private ProductionModifiers() {}

    private static ModifierFunction duration(GTRecipe recipe, double factor) {
        if (ManaRecipeCapability.hasTickMana(recipe)) return ModifierFunction.IDENTITY;
        return ModifierFunction.builder().durationMultiplier(factor).build();
    }

    public static final RecipeModifier PRESS = (machine, recipe) ->
            duration(recipe, Math.pow(0.9, ((ITierCasingMachine) machine).getCasingTier(GTORecipeDataKeys.HERMETIC_CASING_TIER)));

    public static final RecipeModifier PHYSICAL_DEPOSITION = (machine, recipe) ->
            duration(recipe, 1 / Math.sqrt(Math.max(1, ((ITierCasingMachine) machine).getCasingTier(GTORecipeDataKeys.GLASS_TIER))));

    public static final RecipeModifier PLASMA = (machine, recipe) ->
            duration(recipe, Math.pow(1 / 1.1, ((ITierCasingMachine) machine).getCasingTier(GTORecipeDataKeys.GLASS_TIER)));

    public static final RecipeModifier CHEMICAL_DEPOSITION = (machine, recipe) ->
            duration(recipe, depositionDuration(((CoilMultiblockMachine) machine).getTemperature()));

    public static double depositionDuration(int temperature) {
        return Math.max(0.2, 0.8 * Math.pow(0.4, (temperature - 5400) / 9000.0));
    }

    public static RecipeModifier coilDiscount(double minimum) {
        return (machine, recipe) -> {
            double factor = Math.max(minimum, 1 - 0.05 * ((CoilMultiblockMachine) machine).getCoilTier());
            return ModifierFunction.builder().durationMultiplier(ManaRecipeCapability.hasTickMana(recipe) ? 1 : factor)
                    .eutMultiplier(factor).build();
        };
    }

    public static final RecipeModifier LASER = (machine, recipe) -> {
        boolean weld = recipe.recipeType == GTORecipeTypes.LASER_WELDER_RECIPES.get();
        if (!weld && recipe.recipeType != GTRecipeTypes.LASER_ENGRAVER_RECIPES.get()) return ModifierFunction.IDENTITY;
        var parallel = IParallelMachine.PARALLEL_OR_HATCH.getModifier(machine, recipe);
        return weld ? parallel.andThen(duration(recipe, 0.2)) : parallel;
    };

    public static final RecipeModifier DRYER = (machine, recipe) ->
            recipe.recipeType == GTORecipeTypes.DEHYDRATOR_RECIPES.get()
                    ? GTRecipeModifiers.OC_NON_PERFECT_SUBTICK.getModifier(machine, recipe)
                    : GTRecipeModifiers.ebfOverclock(machine, recipe);

    public static final RecipeModifier VOID_MINER = (machine, recipe) -> {
        if (recipe.recipeType != GTORecipeTypes.RANDOM_ORE_RECIPES.get()) return ModifierFunction.IDENTITY;
        int tier = ((ElectricMultiblockMachine) machine).getTier();
        return IParallelMachine.accurateParallel(oreLimit(tier)).getModifier(machine, recipe);
    };

    public static long oreLimit(int tier) {
        return 1L << (2 * Math.clamp(tier - GTValues.ZPM, 0, 15));
    }

    public static final RecipeModifier SWARM = (machine, recipe) -> duration(recipe, 0.05);

    /** GTOLib's overclocking(0.5, 1, 0.5): half the duration before the ordinary overclock. */
    public static final RecipeModifier HALF_DURATION = (machine, recipe) -> duration(recipe, 0.5);

    public static final RecipeModifier SCANNING = (machine, recipe) -> duration(recipe, 0.75);

    /** Reserve one extra mB per boosted operation after scaling the base fuel. Never drain a quoted recipe. */
    public static final RecipeModifier HYPER = (machine, recipe) -> {
        var controller = (ElectricMultiblockMachine) machine;
        long rate = recipe.getOutputEUt().getTotalEU();
        long capacity = controller.getMaxVoltage();
        if (rate <= 0 || rate > capacity) return ModifierFunction.NULL;
        boolean advanced = recipe.recipeType == GTORecipeTypes.ADVANCED_HYPER_REACTOR_RECIPES.get();
        MaterialRegistryEntry plasma = null;
        int limit = 16;
        if (advanced) {
            if (hasPlasma(controller, GTOMaterials.DenseNeutron)) plasma = GTOMaterials.DenseNeutron;
            else if (hasPlasma(controller, GTOMaterials.Starmetal)) {
                plasma = GTOMaterials.Starmetal;
                limit = 8;
            }
        } else {
            var candidate = reactorPlasma(rate);
            if (candidate != null && hasPlasma(controller, candidate)) plasma = candidate;
        }
        if (plasma == null) return ModifierFunction.IDENTITY;
        var booster = GTRecipeBuilder.ofRaw().inputFluids(plasma.getFluid(FluidStorageKeys.PLASMA, 1)).build();
        var parallel = IParallelMachine.accurateParallel(Math.min(limit, capacity / rate)).getModifier(machine, recipe);
        return original -> {
            var result = parallel.apply(original);
            if (result == null || result.getOutputEUt().getTotalEU() <= rate) return result;
            var inputs = new java.util.ArrayList<>(result.getInputContents(FluidRecipeCapability.CAP));
            inputs.addAll(booster.getInputContents(FluidRecipeCapability.CAP));
            result.inputs.put(FluidRecipeCapability.CAP, inputs);
            return result;
        };
    };

    public static MaterialRegistryEntry reactorPlasma(long rate) {
        if (rate == GTValues.V[GTValues.UEV]) return GTOMaterials.Orichalcum;
        if (rate == GTValues.V[GTValues.UXV]) return GTOMaterials.Enderium;
        if (rate == GTValues.V[GTValues.OpV]) return GTOMaterials.Infuscolium;
        if (rate == GTValues.V[GTValues.MAX]) return GTOMaterials.MetastableHassium;
        return null;
    }

    private static boolean hasPlasma(ElectricMultiblockMachine machine, MaterialRegistryEntry material) {
        var request = GTRecipeBuilder.ofRaw().inputFluids(material.getFluid(FluidStorageKeys.PLASMA, 1)).build();
        return RecipeHelper.matchRecipe(machine, request).isSuccess();
    }

    public static final RecipeModifier GENERATOR = (machine, recipe) -> {
        long rate = recipe.getOutputEUt().getTotalEU();
        long capacity = ((ElectricMultiblockMachine) machine).getMaxVoltage();
        if (rate <= 0 || rate > capacity) return ModifierFunction.NULL;
        return IParallelMachine.accurateParallel(capacity / rate).getModifier(machine, recipe);
    };
}
