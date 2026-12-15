// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.space;

import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.api.recipe.ingredient.IntCircuitIngredient;
import com.gregtechceu.gtceu.api.recipe.ingredient.SizedIngredientExtensions;
import com.gregtechceu.gtceu.common.item.behavior.IntCircuitBehaviour;
import com.gregtechceu.gtceu.common.recipe.condition.DimensionCondition;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import dev.gtoceum.core.common.data.GTOItems;
import dev.gtoceum.core.common.recipe.condition.GalaxyCondition;
import net.minecraft.world.item.crafting.RecipeMap;

import java.util.List;

/** Query the active recipe map so datapack replacements are visible without a second mutable registry. */
public final class SpaceResources {
    private SpaceResources() {}

    public static List<GTRecipe> orbitalGases(RecipeMap recipes, SpaceBody body) {
        if (body.orbit() == null) return List.of();
        return recipes.byType(GTORecipeTypes.SPACE_GAS_COLLECTOR_RECIPES.get()).stream()
                .map(holder -> holder.value())
                .filter(recipe -> recipe.conditions.stream().anyMatch(condition ->
                        condition instanceof DimensionCondition dim && !dim.isReverse() && dim.getDimension() == body.orbit()))
                .sorted(java.util.Comparator.comparingInt(SpaceResources::circuit)).toList();
    }

    public static List<GTRecipe> debris(RecipeMap recipes, SpaceBody.Galaxy galaxy) {
        return recipes.byType(GTORecipeTypes.SPACE_DEBRIS_COLLECTION_RECIPES.get()).stream()
                .map(holder -> holder.value())
                .filter(recipe -> recipe.conditions.stream().anyMatch(condition ->
                        condition instanceof GalaxyCondition where && !where.isReverse() && where.galaxy() == galaxy))
                .toList();
    }

    public enum CollectionMode { MINING, DRILLING }

    public static List<GTRecipe> collection(RecipeMap recipes, CollectionMode mode, int tier, int circuit) {
        if (tier < 1 || tier > 6) return List.of();
        var drone = List.of(GTOItems.SPACE_DRONE_MK1, GTOItems.SPACE_DRONE_MK2, GTOItems.SPACE_DRONE_MK3,
                GTOItems.SPACE_DRONE_MK4, GTOItems.SPACE_DRONE_MK5, GTOItems.SPACE_DRONE_MK6).get(tier - 1).asItem();
        var type = mode == CollectionMode.MINING ? GTORecipeTypes.MINER_MODULE_RECIPES : GTORecipeTypes.DRILLING_MODULE_RECIPES;
        return recipes.byType(type.get()).stream().map(holder -> holder.value())
                .filter(recipe -> circuit(recipe) == circuit)
                .filter(recipe -> RecipeHelper.getInputContents(recipe, ItemRecipeCapability.CAP).stream()
                        .anyMatch(input -> input.ingredient().test(drone.getDefaultInstance())))
                .sorted(java.util.Comparator.comparing(recipe -> recipe.id)).toList();
    }

    public static int circuit(GTRecipe recipe) {
        for (var input : RecipeHelper.getInputContents(recipe, ItemRecipeCapability.CAP)) {
            if (input.ingredient().getCustomIngredient() instanceof IntCircuitIngredient) {
                return IntCircuitBehaviour.getCircuitConfiguration(SizedIngredientExtensions.getItems(input)[0]);
            }
        }
        return 0;
    }
}
