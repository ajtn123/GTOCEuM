// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.resources.Identifier;

/** Handles legacy global loot modifier lists during data loading. */
public final class LegacyDataFixes {
    private static final Identifier GLOBAL_LOOT_MODIFIERS = Identifier.fromNamespaceAndPath("neoforge", "global_loot_modifiers");

    private LegacyDataFixes() {}

    public static JsonElement upgrade(String directory, Identifier id, JsonElement json) {
        // NeoForge 26.1 loads every file in loot_modifiers as a modifier, including the old list file.
        if ("loot_modifiers".equals(directory) && id.equals(GLOBAL_LOOT_MODIFIERS) && json instanceof JsonObject) {
            return disabled();
        }
        return json;
    }

    private static JsonElement disabled() {
        return JsonParser.parseString("{\"neoforge:conditions\":[{\"type\":\"neoforge:never\"}]}");
    }
}
