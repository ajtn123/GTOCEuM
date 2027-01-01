// SPDX-License-Identifier: MIT
package dev.gtoceum.core.client.building;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.gregtechceu.gtceu.api.block.MaterialBlock;
import com.gregtechceu.gtceu.client.color.GTBlockTint;
import com.gregtechceu.gtceu.client.color.GTItemTints;
import com.gregtechceu.gtceu.data.pack.GTDynamicResourcePack;
import com.gregtechceu.gtceu.data.pack.event.RegisterDynamicResourcesEvent;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.common.building.BuildingBlocks;
import dev.gtoceum.core.common.building.BuildingFamily;
import dev.gtoceum.core.common.building.BuildingFamily.Entry;
import dev.gtoceum.core.common.building.BuildingFamily.Form;
import dev.gtoceum.core.common.building.BuildingSigns;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.world.level.block.SignBlock;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceProvider;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Rebuild after GT and Mineralogy. Only IDs are stored in the mod, so resource packs still own the pixels. */
@EventBusSubscriber(modid = GtoceumCore.ID, value = Dist.CLIENT)
public final class BuildingModels {
    private final ResourceProvider vanilla = Minecraft.getInstance().getVanillaPackResources().asProvider();
    private final BuildingSurface.Resolver resolver = new BuildingSurface.Resolver(Minecraft.getInstance().getResourceManager());
    private final Map<BuildingFamily, BuildingSurface> surfaces = new HashMap<>();
    private final Map<String, JsonObject> templates = new HashMap<>();
    private final Map<Model, Identifier> models = new HashMap<>();

    private record Model(BuildingSurface surface, String shape) {}

    private BuildingModels() {}

    @SubscribeEvent
    public static void colors(RegisterColorHandlersEvent.BlockTintSources event) {
        for (var entry : BuildingBlocks.entries()) {
            if (entry.source() instanceof MaterialBlock material && entry.family().surface().equals("material")) {
                GTBlockTint tint = (state, level, pos, index) -> material.material.getLayerARGB(index);
                event.register(tint.toSources(), entry.block());
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void generate(RegisterDynamicResourcesEvent event) {
        GTDynamicResourcePack.addNamespace(GtoceumCore.ID);
        var generator = new BuildingModels();
        for (var entry : BuildingBlocks.entries()) {
            if (entry.source() instanceof MaterialBlock material && entry.family().surface().equals("material")) {
                GTItemTints.register((stack, index) -> material.material.getLayerARGB(index), entry.block());
            }
            generator.emit(entry);
        }
        GtoceumCore.LOGGER.info("Loaded {} shared building models for {} families", generator.models.size(),
                generator.surfaces.size());
    }

    private void emit(Entry entry) {
        var surface = surfaces.computeIfAbsent(entry.family(), family -> resolver.resolve(entry));
        // A storage block may use an opaque metal icon. Its pane needs GT's clear mask and the material's tint.
        if (entry.form() == Form.PANE && entry.family().surface().equals("material")) {
            surface = new BuildingSurface(List.of(new BuildingSurface.Layer("gtceu:block/material_sets/glass/block", 0)));
        }
        if (entry.block() instanceof SignBlock sign) {
            // Sheets can initialize before mod registration. Also use Ars' original sign art when available.
            Sheets.addWoodType(sign.type());
            if (entry.family().name().equals("archwood")) {
                Sheets.SIGN_SPRITES.put(sign.type(), Sheets.SIGN_MAPPER.apply(Identifier.parse("ars_nouveau:archwood")));
            }
            var particle = new JsonObject();
            var textures = new JsonObject();
            textures.addProperty("particle", surface.side());
            particle.add("textures", textures);
            var id = entry.id().withPrefix("block/building/");
            GTDynamicResourcePack.addBlockModel(id, particle);
            var variants = new JsonObject();
            variants.add("", variant(id, 0));
            var state = new JsonObject();
            state.add("variants", variants);
            GTDynamicResourcePack.addBlockState(entry.id(), state);
            GTDynamicResourcePack.addBlockState(BuildingSigns.wallId(entry), state);
            icon(entry);
            return;
        }
        if (entry.form() == Form.DOOR || entry.form() == Form.TRAPDOOR) {
            var path = entry.id().withPrefix("block/building/").toString();
            var layer = entry.form() == Form.DOOR
                    ? new BuildingSurface.Layer(path + "_bottom", path + "_top", path + "_bottom", -1)
                    : new BuildingSurface.Layer(path, -1);
            surface = new BuildingSurface(List.of(layer));
        }
        if (entry.form() == Form.VERTICAL_SLAB) {
            var half = model(surface, entry, "vertical_slab");
            var variants = new JsonObject();
            variants.add("double=true", variant(model(surface, entry, "cube_bottom_top"), 0));
            int turn = 0;
            for (String facing : new String[] {"north", "east", "south", "west"}) {
                variants.add("double=false,facing=" + facing, variant(half, turn));
                turn += 90;
            }
            var state = new JsonObject();
            state.add("variants", variants);
            GTDynamicResourcePack.addBlockState(entry.id(), state);
            GTDynamicResourcePack.addClientItem(entry.id(), half);
            return;
        }
        String reference = switch (entry.form()) {
            // Stone randomly mirrors faces. Use a fixed cube for reliefs, parquet and continuous brick joints.
            case BLOCK -> entry.family().name().equals("glazed_terracotta") ? "white_glazed_terracotta" : "stone_bricks";
            case LOG -> "oak_log";
            case DOOR -> "oak_door";
            case TRAPDOOR -> "oak_trapdoor";
            case BARK, PILLAR -> "oak_wood";
            case STAIRS, QUARTER_SLAB -> "stone_stairs";
            case SLAB -> "stone_slab";
            case WALL -> "stone_brick_wall";
            case FENCE -> "oak_fence";
            case FENCE_GATE -> "oak_fence_gate";
            case BUTTON -> "stone_button";
            case PRESSURE_PLATE -> "stone_pressure_plate";
            case PANE -> "glass_pane";
            case SHELF -> "oak_shelf";
            default -> throw new IllegalStateException("Missing profile for " + entry.id());
        };
        // Match the installed version's rotations, UV locks, multipart joins and powered selectors.
        JsonObject state = template("blockstates/" + reference).deepCopy();
        bind(state, entry, surface);
        GTDynamicResourcePack.addBlockState(entry.id(), state);
        if (entry.form() == Form.DOOR) {
            icon(entry);
            return;
        }
        String inventory = switch (entry.form()) {
            case WALL, BUTTON, FENCE, SHELF -> reference + "_inventory";
            case PANE -> "glass_pane_side";
            case TRAPDOOR -> "oak_trapdoor_bottom";
            default -> reference;
        };
        var item = entry.form() == Form.PANE ? model(surface, entry, "pane_inventory")
                : resolve(surface, entry, inventory);
        GTDynamicResourcePack.addClientItem(entry.id(), item);
    }

    private static void icon(Entry entry) {
        var id = entry.id().withPrefix("item/");
        var texture = entry.id().getPath().equals("archwood_sign") ? Identifier.parse("ars_nouveau:item/archwood_sign") : id;
        var json = new JsonObject();
        var slots = new JsonObject();
        slots.addProperty("layer0", texture.toString());
        json.addProperty("parent", "minecraft:item/generated");
        json.add("textures", slots);
        GTDynamicResourcePack.addModel(id, json);
        GTDynamicResourcePack.addClientItem(entry.id(), id);
    }

    private JsonObject template(String path) {
        return templates.computeIfAbsent(path, p -> BuildingSurface.read(vanilla,
                Identifier.withDefaultNamespace(p + ".json")));
    }

    private void bind(JsonElement element, Entry entry, BuildingSurface surface) {
        if (element.isJsonArray()) {
            for (var item : element.getAsJsonArray()) bind(item, entry, surface);
        } else if (element.isJsonObject()) {
            var json = element.getAsJsonObject();
            if (json.has("model")) {
                String path = Identifier.parse(json.get("model").getAsString()).getPath();
                json.addProperty("model", resolve(surface, entry, path.substring("block/".length())).toString());
            } else {
                for (var child : json.entrySet()) bind(child.getValue(), entry, surface);
            }
        }
    }

    private Identifier resolve(BuildingSurface surface, Entry entry, String path) {
        String shape;
        if (entry.form() == Form.PILLAR) shape = "pillar";
        // Both a full block and a double slab must retain the original end faces.
        else if (path.equals("stone") || path.equals("stone_bricks")) shape = "cube_bottom_top";
        else {
            var parent = template("models/block/" + path).get("parent").getAsString();
            shape = Identifier.parse(parent).getPath().substring("block/".length());
            if (entry.form() == Form.QUARTER_SLAB) shape = "quarter_" + shape;
        }
        return model(surface, entry, shape);
    }

    private static JsonObject variant(Identifier id, int rotation) {
        var json = new JsonObject();
        json.addProperty("model", id.toString());
        if (rotation != 0) json.addProperty("y", rotation);
        return json;
    }

    /** Hundreds of materials use the same two grey sprites. Bake the geometry once per surface, not per color. */
    private Identifier model(BuildingSurface surface, Entry entry, String shape) {
        return models.computeIfAbsent(new Model(surface, shape), key -> {
            var id = GtoceumCore.id("block/building/" + entry.family().name() + "/" + shape);
            var first = surface.layers().getFirst();
            JsonObject json;
            if (entry.form() == Form.PANE) {
                json = pane(first, shape);
            } else if (shape.equals("pillar") || shape.equals("vertical_slab") || shape.startsWith("quarter_")
                    || (entry.form() == Form.WALL && (!first.side().equals(first.top()) || !first.side().equals(first.bottom())))
                    || surface.layers().size() > 1 || first.tint() >= 0) {
                json = entry.form() == Form.BUTTON || entry.form() == Form.PRESSURE_PLATE
                        ? layeredControl(surface, shape) : BuildingGeometry.make(surface, shape);
            } else {
                json = new JsonObject();
                var textures = new JsonObject();
                json.addProperty("parent", "minecraft:block/" + shape);
                for (String slot : new String[] {"texture", "side", "wall", "all", "particle"}) {
                    BuildingSurface.bind(textures, slot, first.side());
                }
                if (shape.equals("template_glazed_terracotta")) textures.addProperty("pattern", first.side());
                BuildingSurface.bind(textures, "top", first.top());
                BuildingSurface.bind(textures, "end", first.top());
                BuildingSurface.bind(textures, "bottom", first.bottom());
                json.add("textures", textures);
            }
            GTDynamicResourcePack.addBlockModel(id, json);
            return id;
        });
    }

    /** Project each material tint mask onto the vanilla control, including its pressed and inventory models. */
    private JsonObject layeredControl(BuildingSurface surface, String shape) {
        var model = template("models/block/" + shape).deepCopy();
        var slots = model.getAsJsonObject("textures");
        BuildingSurface.bind(slots, "particle", surface.side());
        var elements = new JsonArray();
        for (int i = 0; i < surface.layers().size(); i++) {
            var layer = surface.layers().get(i);
            String slot = "layer" + i;
            BuildingSurface.bind(slots, slot, layer.side());
            for (var original : model.getAsJsonArray("elements")) {
                var element = original.getAsJsonObject().deepCopy();
                for (var face : element.getAsJsonObject("faces").entrySet()) {
                    var value = face.getValue().getAsJsonObject();
                    value.addProperty("texture", "#" + slot);
                    if (layer.tint() >= 0) value.addProperty("tintindex", layer.tint());
                }
                elements.add(element);
            }
        }
        model.add("elements", elements);
        return model;
    }

    private JsonObject pane(BuildingSurface.Layer layer, String shape) {
        if (shape.equals("pane_inventory")) {
            var item = new JsonObject();
            var textures = new JsonObject();
            item.addProperty("parent", "minecraft:item/generated");
            BuildingSurface.bind(textures, "layer0", layer.side());
            item.add("textures", textures);
            return item;
        }
        var pane = template("models/block/" + shape).deepCopy();
        var slots = pane.getAsJsonObject("textures");
        BuildingSurface.bind(slots, "pane", layer.side());
        BuildingSurface.bind(slots, "edge", layer.side());
        for (var element : pane.getAsJsonArray("elements")) {
            for (var value : element.getAsJsonObject().getAsJsonObject("faces").entrySet()) {
                var face = value.getValue().getAsJsonObject();
                if (layer.tint() >= 0) face.addProperty("tintindex", layer.tint());
                if ("#edge".equals(face.get("texture").getAsString())) {
                    // Vanilla has a separate edge sprite. Sample the rim, not the clear middle of the full block.
                    var uv = face.getAsJsonArray("uv");
                    uv.set(0, new com.google.gson.JsonPrimitive(0));
                    uv.set(2, new com.google.gson.JsonPrimitive(1));
                }
            }
        }
        return pane;
    }
}
