// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.space;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import dev.gtoceum.core.GtoceumCore;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackResources;

import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * Give the normal Overworld its own continentalness curve. Terralith uses this signal for both
 * biome placement and terrain, including preliminary height and aquifers. Other planets reuse
 * its density functions, so overriding the global function would change their terrain too.
 */
final class PelaraTerrain {
    private static final Identifier CONTINENTS = Identifier.withDefaultNamespace("overworld/continents");
    private static final Identifier SETTINGS = Identifier.withDefaultNamespace("worldgen/noise_settings/overworld.json");
    private final PackResources vanilla;
    private final BiConsumer<Identifier, JsonObject> output;
    private final Map<Identifier, Identifier> remapped = new HashMap<>();

    PelaraTerrain(PackResources vanilla, BiConsumer<Identifier, JsonObject> output) {
        this.vanilla = vanilla;
        this.output = output;
    }

    void build(JsonObject curve) {
        var local = GtoceumCore.id("pelara/continents");
        remapped.put(CONTINENTS, local);
        output.accept(file(local), curve);
        var settings = PelaraTerrainPack.terrain(SETTINGS, vanilla);
        if (!redirect(settings.getAsJsonObject("noise_router"))) {
            throw new IllegalStateException("Terralith's Overworld no longer uses " + CONTINENTS);
        }
        output.accept(SETTINGS, settings);
    }

    private static Identifier file(Identifier id) {
        return id.withPrefix("worldgen/density_function/").withSuffix(".json");
    }

    // Walk only named density references. Retain all shared branches independent of continentalness.
    private Identifier local(Identifier id) {
        var found = remapped.get(id);
        if (found != null) return found;
        var function = PelaraTerrainPack.terrain(file(id), vanilla);
        var replacement = id;
        if (redirect(function)) {
            replacement = GtoceumCore.id("pelara/" + id.getNamespace() + "/" + id.getPath());
            output.accept(file(replacement), function);
        }
        remapped.put(id, replacement);
        return replacement;
    }

    private boolean redirect(JsonElement node) {
        boolean changed = false;
        if (node.isJsonArray()) {
            for (var child : node.getAsJsonArray()) changed |= redirect(child);
        } else if (node.isJsonObject()) {
            for (var entry : node.getAsJsonObject().entrySet()) {
                if (entry.getKey().equals("type") || entry.getKey().equals("noise")) continue;
                var child = entry.getValue();
                if (child instanceof JsonPrimitive primitive && primitive.isString()) {
                    var id = Identifier.tryParse(primitive.getAsString());
                    if (id == null || !id.getPath().startsWith("overworld/")) continue;
                    var replacement = local(id);
                    if (!replacement.equals(id)) {
                        entry.setValue(new JsonPrimitive(replacement.toString()));
                        changed = true;
                    }
                } else {
                    changed |= redirect(child);
                }
            }
        }
        return changed;
    }
}
