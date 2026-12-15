// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/api/research/recipe/{EnergyResearchRecipeExtension,CatalysisResearchRecipeExtension}.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use successful GregTech recipe output, normal warm-up and the original recipe's tier.
package dev.gtoceum.core.api.research.scanning;

import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.api.recipe.ingredient.SizedIngredientExtensions;
import dev.gtoceum.core.api.research.ResearchTag;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import dev.gtoceum.core.common.machine.multiblock.part.CatalystHatchPartMachine;
import dev.gtoceum.core.common.machine.multiblock.part.research.SimpleResearchTagPartMachine;

public final class ProductionSamples {
    private ProductionSamples() {}

    public static void finish(RecipeLogic logic, GTRecipe recipe) {
        if (!(logic.getMachine() instanceof MultiblockControllerMachine controller)) return;
        if (recipe.recipeType == GTORecipeTypes.LARGE_CHEMICAL_RECIPES.get() ||
                recipe.recipeType == GTORecipeTypes.POLYMERIZATION_REACTOR_RECIPES.get()) {
            var base = logic.getLastOriginRecipe();
            if (base == null || !usesCatalyst(base)) return;
            double energy = recipe.duration * (double) recipe.getInputEUt().getTotalEU();
            double original = base.duration * (double) base.getInputEUt().getTotalEU();
            if (energy <= 0 || original <= 0) return;
            double amount = RecipeHelper.getRecipeEUtTier(base) * original / energy * recipe.parallels;
            SimpleResearchTagPartMachine.collect(controller, ResearchTag.CATALYSIS, amount);
        } else if (logic.getTotalContinuousRunningTime() > 900) {
            long output = recipe.getOutputEUt().getTotalEU();
            if (output <= 4_194_304L) return;
            int power = (63 - Long.numberOfLeadingZeros(output)) / 2 - 10;
            SimpleResearchTagPartMachine.collect(controller, ResearchTag.ENERGY, power * power);
        }
    }

    private static boolean usesCatalyst(GTRecipe recipe) {
        for (var input : recipe.getInputContents(ItemRecipeCapability.CAP)) {
            var ingredient = ItemRecipeCapability.CAP.of(input.content());
            for (var stack : SizedIngredientExtensions.getItems(ingredient)) {
                if (CatalystHatchPartMachine.isCatalyst(stack)) return true;
            }
        }
        return false;
    }
}
