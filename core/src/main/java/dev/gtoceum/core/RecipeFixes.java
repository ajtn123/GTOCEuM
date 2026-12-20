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
 * Applies pack recipe exclusions and missing conditions before deserialization.
 */
@EventBusSubscriber(modid = GtoceumCore.ID)
public final class RecipeFixes {
    private static final List<Identifier> CHIPPED_RECIPES = List.of(
            Identifier.fromNamespaceAndPath("factory_blocks", "mason_table"),
            Identifier.fromNamespaceAndPath("factory_blocks", "mason_table_old"));

    private RecipeFixes() {}

    @SubscribeEvent
    public static void onModifyRecipeJsons(ModifyRecipeJsonsEvent event) {
        // The Dimension Changer offers direct End travel before the End Remastered portal is unlocked.
        event.getRecipeJsons().remove(Identifier.fromNamespaceAndPath("world_of_silence", "dimension_changer_recipe"));

        // Keep Botania's module conditions, original mana costs and component-bearing tablet result.
        // Changing the input before decoding also covers recipe sync, JEI and automated plates.
        event.getRecipeJsons().forEach((id, json) -> {
            if (id.getNamespace().equals("botania") && id.getPath().startsWith("creative/terra_plate/")
                    && json instanceof JsonObject recipe && recipe.has("ingredients")) {
                var ingredients = recipe.getAsJsonArray("ingredients");
                var core = new com.google.gson.JsonPrimitive("gtoceum_core:max_integrated_control_core");
                if (!ingredients.contains(core)) ingredients.add(core);
            }
        });

        // The vacuum interface is the remaining consumer of ExtendedAE's retired interface tag.
        var vacuum = event.getRecipeJsons().get(Identifier.parse("extendedae:assembler/vacuum_interface"));
        if (vacuum instanceof JsonObject recipe && recipe.has("input_items")) {
            for (var input : recipe.getAsJsonArray("input_items")) {
                if (input instanceof JsonObject obj && obj.get("ingredient") instanceof com.google.gson.JsonPrimitive key
                        && key.getAsString().equals("#extendedae:extended_interface")) {
                    obj.addProperty("ingredient", "gtoceum_core:me_interface_ii");
                }
            }
        }

        // Factory Blocks' Chipped workbench recipes need Chipped's recipe serializers.
        for (Identifier id : CHIPPED_RECIPES) {
            if (event.getRecipeJsons().get(id) instanceof JsonObject recipe && !recipe.has("neoforge:conditions")) {
                recipe.add("neoforge:conditions",
                        JsonParser.parseString("[{\"type\":\"neoforge:mod_loaded\",\"modid\":\"chipped\"}]"));
            }
        }
    }
}
