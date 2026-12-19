// SPDX-License-Identifier: MIT
package dev.gtoceum.core.integration.magic;

import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.crafting.RecipeHolder;
import velrondevs.botania.api.recipe.ElvenTradeRecipe;

import java.util.List;
import java.util.function.Consumer;

/** Gives the portal machines whatever elven trades the pack has. Loaded only with Botania installed. */
public final class ElvenTrades {
    /** Botania's portal takes this from its pools for each trade. */
    private static final int MANA = 500, TICKS = 10;

    private ElvenTrades() {}

    public static int register(List<RecipeHolder<?>> recipes, Consumer<RecipeHolder<?>> output) {
        int count = 0;
        for (var holder : recipes) {
            // Return trades hand an item straight back, and the lexicon's trade only opens its elven pages.
            if (!(holder.value() instanceof ElvenTradeRecipe trade) || trade.isReturnRecipe()) continue;
            var inputs = trade.getIngredients();
            var outputs = trade.getOutputs();
            if (inputs.isEmpty() || outputs.size() != 1 || outputs.getFirst().isEmpty() ||
                    inputs.stream().distinct().count() != 1) continue;
            var id = holder.id().identifier();
            var recipe = GTORecipeTypes.ELVEN_PORTAL_RECIPES
                    .recipeBuilder(GtoceumCore.id(id.getNamespace() + "/" + id.getPath()))
                    .inputItems(inputs.getFirst(), inputs.size())
                    .outputItems(outputs.getFirst().copy())
                    .duration(TICKS).MANAt(MANA / TICKS).build();
            output.accept(new RecipeHolder<>(ResourceKey.create(Registries.RECIPE, recipe.id), recipe));
            count++;
        }
        return count;
    }
}
