// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.resources.Identifier;

/**
 * Upgrades data files that pinned mods still ship in a pre-26.1 format, as they are read. Each fix is scoped to the
 * pack or file it was found in. {@link RecipeFixes} handles recipes.
 */
public final class LegacyDataFixes {
    private static final Identifier GLOBAL_LOOT_MODIFIERS = Identifier.fromNamespaceAndPath("neoforge", "global_loot_modifiers");

    private LegacyDataFixes() {}

    /**
     * @param directory the data directory the file is listed from, such as {@code advancement} or {@code tags/entity_type}
     * @param id        the file's ID within that directory
     * @param source    the ID of the pack the file comes from
     */
    public static JsonElement upgrade(String directory, Identifier id, String source, JsonElement json) {
        if (!(json instanceof JsonObject object)) {
            return json;
        }
        switch (directory) {
            case "loot_modifiers" -> {
                // NeoForge 26.1 loads every file in loot_modifiers as a modifier, so the old list file is not one.
                if (id.equals(GLOBAL_LOOT_MODIFIERS)) {
                    return disabled();
                }
            }
            case "advancement" -> {
                // Item icons are written as {"id": ...} since 1.20.5.
                if (source.equals("mod/dungeons_arise")
                        && object.get("display") instanceof JsonObject display
                        && display.get("icon") instanceof JsonObject icon
                        && !icon.has("id") && icon.has("item")) {
                    icon.add("id", icon.remove("item"));
                }
            }
            case "tags/entity_type" -> {
                // 1.21.5 split the potion entity into splash and lingering potions.
                if (source.equals("mod/dungeons_arise") && object.get("values") instanceof JsonArray values) {
                    JsonArray upgraded = new JsonArray();
                    for (JsonElement value : values) {
                        if (value.isJsonPrimitive() && value.getAsString().equals("minecraft:potion")) {
                            upgraded.add("minecraft:splash_potion");
                            upgraded.add("minecraft:lingering_potion");
                        } else {
                            upgraded.add(value);
                        }
                    }
                    object.add("values", upgraded);
                }
            }
            default -> {}
        }
        return json;
    }

    private static JsonElement disabled() {
        return JsonParser.parseString("{\"neoforge:conditions\":[{\"type\":\"neoforge:never\"}]}");
    }
}
