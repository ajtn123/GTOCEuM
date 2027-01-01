// SPDX-License-Identifier: MIT
package dev.gtoceum.core.client.building;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.gregtechceu.gtceu.api.block.MaterialBlock;
import dev.gtoceum.core.common.building.BuildingFamily.Entry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceProvider;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Side, cap and underside for ordinary blocks. GT's layers come from its current resource pack. */
record BuildingSurface(List<Layer> layers) {
    record Layer(String side, String top, String bottom, int tint) {
        Layer(String all, int tint) {
            this(all, all, all, tint);
        }
    }

    String side() {
        return layers.getFirst().side();
    }

    /** Vanilla glass models request a translucent layer even when a pack uses only binary alpha. */
    static void bind(JsonObject slots, String name, String sprite) {
        if (sprite.matches("gtoceum_core:block/building/(cracked_|mossy_)?(polished_)?ice_bricks") ||
                sprite.equals("minecraft:block/glass") || sprite.equals("gtoceum_core:block/chromatic_glass") ||
                sprite.equals("gtceu:block/material_sets/glass/block") ||
                (sprite.startsWith("minecraft:block/") && sprite.endsWith("_stained_glass"))) {
            var value = new JsonObject();
            value.addProperty("sprite", sprite);
            value.addProperty("force_translucent", true);
            slots.add(name, value);
        } else {
            slots.addProperty(name, sprite);
        }
    }

    static JsonObject read(ResourceProvider provider, Identifier file) {
        try (var in = provider.openAsReader(file)) {
            return JsonParser.parseReader(in).getAsJsonObject();
        } catch (IOException ex) {
            throw new UncheckedIOException("Cannot read building source " + file, ex);
        }
    }

    static final class Resolver {
        private final ResourceProvider resources;
        private final Map<Identifier, BuildingSurface> models = new HashMap<>();
        private final Map<Identifier, JsonObject> files = new HashMap<>();

        Resolver(ResourceProvider resources) {
            this.resources = resources;
        }

        BuildingSurface resolve(Entry entry) {
            if (entry.source() instanceof MaterialBlock material && entry.family().surface().equals("material")) {
                var id = BuiltInRegistries.BLOCK.getKey(material);
                // Mineralogy can replace GT's normal icon-set model on every reload.
                var state = resources.getResource(id.withPrefix("blockstates/").withSuffix(".json"));
                if (state.isPresent()) {
                    var definition = read(resources, id.withPrefix("blockstates/").withSuffix(".json"));
                    if (definition.has("variants")) {
                        var variant = definition.getAsJsonObject("variants").entrySet().iterator().next().getValue();
                        if (variant.isJsonArray()) variant = variant.getAsJsonArray().get(0);
                        if (variant.getAsJsonObject().has("model")) {
                            return model(Identifier.parse(variant.getAsJsonObject().get("model").getAsString()));
                        }
                    }
                }
                var icon = material.tagPrefix.materialIconType();
                return model(icon.getBlockModelPath(material.material.getMaterialIconSet(), true));
            }
            String[] slots = entry.family().surface().split(",");
            var surface = slots.length == 1 ? new Layer(slots[0], -1) : new Layer(slots[0], slots[1], slots[2], -1);
            return new BuildingSurface(List.of(surface));
        }

        private BuildingSurface model(Identifier id) {
            return models.computeIfAbsent(id, key -> {
                var layers = new ArrayList<Layer>();
                collect(file(key), new HashMap<>(), layers, 0);
                if (layers.isEmpty()) throw new IllegalStateException("No building material layers in " + key);
                return new BuildingSurface(List.copyOf(layers));
            });
        }

        private JsonObject file(Identifier model) {
            return files.computeIfAbsent(model, key -> read(resources, key.withPrefix("models/").withSuffix(".json")));
        }

        /** Follow child overrides, inherited slots and tinted faces, including the secondary raw-ore layer. */
        private void collect(JsonObject json, Map<String, String> slots, List<Layer> out, int depth) {
            if (depth > 24) throw new IllegalStateException("Building material parent cycle");
            if (json.has("textures")) json.getAsJsonObject("textures").entrySet().forEach(e -> {
                if (e.getValue().isJsonPrimitive()) slots.putIfAbsent(e.getKey(), e.getValue().getAsString());
            });
            if (json.has("children")) {
                for (var child : json.getAsJsonObject("children").entrySet()) {
                    collect(child.getValue().getAsJsonObject(), new HashMap<>(slots), out, depth + 1);
                }
            } else if (json.has("elements")) {
                for (var element : json.getAsJsonArray("elements")) {
                    var faces = element.getAsJsonObject().getAsJsonObject("faces");
                    var face = faces.has("north") ? faces.getAsJsonObject("north")
                            : faces.entrySet().iterator().next().getValue().getAsJsonObject();
                    String texture = face.get("texture").getAsString();
                    for (int i = 0; i < 16 && texture.startsWith("#"); i++) {
                        texture = slots.getOrDefault(texture.substring(1), texture);
                    }
                    if (texture.startsWith("#")) throw new IllegalStateException("Unresolved material texture " + texture);
                    out.add(new Layer(texture, face.has("tintindex") ? face.get("tintindex").getAsInt() : -1));
                }
            } else if (json.has("parent")) {
                collect(file(Identifier.parse(json.get("parent").getAsString())), slots, out, depth + 1);
            }
        }
    }
}
