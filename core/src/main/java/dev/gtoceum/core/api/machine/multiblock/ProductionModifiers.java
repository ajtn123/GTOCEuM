// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// Ported from GTOCore-Main a5e871ef, common/data/machines and common/data/translation/GTOMachineTooltips.
// Changes: Compose public controller bonuses with Modern recipe modifiers and native hatch limits.
package dev.gtoceum.core.api.machine.multiblock;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.recipe.modifier.ModifierFunction;
import com.gregtechceu.gtceu.api.recipe.modifier.RecipeModifier;
import com.gregtechceu.gtceu.common.data.GTRecipeModifiers;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import dev.gtoceum.core.common.data.GTORecipeDataKeys;
import dev.gtoceum.core.common.data.GTORecipeTypes;

public final class ProductionModifiers {
    private ProductionModifiers() {}

    private static ModifierFunction duration(double factor) {
        return ModifierFunction.builder().durationMultiplier(factor).build();
    }

    public static final RecipeModifier PRESS = (machine, recipe) ->
            duration(Math.pow(0.9, ((ITierCasingMachine) machine).getCasingTier(GTORecipeDataKeys.HERMETIC_CASING_TIER)));

    public static final RecipeModifier PHYSICAL_DEPOSITION = (machine, recipe) ->
            duration(1 / Math.sqrt(Math.max(1, ((ITierCasingMachine) machine).getCasingTier(GTORecipeDataKeys.GLASS_TIER))));

    public static final RecipeModifier PLASMA = (machine, recipe) ->
            duration(Math.pow(1 / 1.1, ((ITierCasingMachine) machine).getCasingTier(GTORecipeDataKeys.GLASS_TIER)));

    public static final RecipeModifier CHEMICAL_DEPOSITION = (machine, recipe) ->
            duration(depositionDuration(((CoilMultiblockMachine) machine).getTemperature()));

    public static double depositionDuration(int temperature) {
        return Math.max(0.2, 0.8 * Math.pow(0.4, (temperature - 5400) / 9000.0));
    }

    public static RecipeModifier coilDiscount(double minimum) {
        return (machine, recipe) -> {
            double factor = Math.max(minimum, 1 - 0.05 * ((CoilMultiblockMachine) machine).getCoilTier());
            return ModifierFunction.builder().durationMultiplier(factor).eutMultiplier(factor).build();
        };
    }

    public static final RecipeModifier LASER = (machine, recipe) -> {
        boolean weld = recipe.recipeType == GTORecipeTypes.LASER_WELDER_RECIPES.get();
        if (!weld && recipe.recipeType != GTRecipeTypes.LASER_ENGRAVER_RECIPES.get()) return ModifierFunction.IDENTITY;
        var parallel = IParallelMachine.PARALLEL_OR_HATCH.getModifier(machine, recipe);
        return weld ? parallel.andThen(duration(0.2)) : parallel;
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

    public static final RecipeModifier SWARM = (machine, recipe) -> duration(0.05);

    public static final RecipeModifier GENERATOR = (machine, recipe) -> {
        long rate = recipe.getOutputEUt().getTotalEU();
        long capacity = ((ElectricMultiblockMachine) machine).getMaxVoltage();
        if (rate <= 0 || rate > capacity) return ModifierFunction.NULL;
        return IParallelMachine.accurateParallel(capacity / rate).getModifier(machine, recipe);
    };
}
