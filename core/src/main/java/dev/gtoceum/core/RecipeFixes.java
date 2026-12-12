// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.ModifyRecipeJsonsEvent;

import java.util.List;

/**
 * Adds the conditions that pinned mods' optional recipes are missing.
 */
@EventBusSubscriber(modid = GtoceumCore.ID)
public final class RecipeFixes {
    private static final List<Identifier> CHIPPED_RECIPES = List.of(
            Identifier.fromNamespaceAndPath("factory_blocks", "mason_table"),
            Identifier.fromNamespaceAndPath("factory_blocks", "mason_table_old"));

    private RecipeFixes() {}

    @SubscribeEvent
    public static void onModifyRecipeJsons(ModifyRecipeJsonsEvent event) {
        // Factory Blocks' Chipped workbench recipes need Chipped's recipe serializers.
        for (Identifier id : CHIPPED_RECIPES) {
            if (event.getRecipeJsons().get(id) instanceof JsonObject recipe && !recipe.has("neoforge:conditions")) {
                recipe.add("neoforge:conditions",
                        JsonParser.parseString("[{\"type\":\"neoforge:mod_loaded\",\"modid\":\"chipped\"}]"));
            }
        }
    }
}
