// SPDX-License-Identifier: MIT
package dev.gtoceum.core.client.building;

import com.google.gson.JsonObject;
import com.gregtechceu.gtceu.api.data.chemical.material.event.PostMaterialEvent;
import com.gregtechceu.gtceu.api.data.chemical.material.properties.PropertyKey;
import com.gregtechceu.gtceu.api.fluids.store.FluidStorageKeys;
import com.gregtechceu.gtceu.api.item.TagPrefixItem;
import com.gregtechceu.gtceu.data.pack.GTDynamicResourcePack;
import com.gregtechceu.gtceu.data.pack.event.RegisterDynamicResourcesEvent;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.common.data.GTOMaterials;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.client.resources.metadata.animation.AnimationFrame;
import net.minecraft.client.resources.metadata.animation.AnimationMetadataSection;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.client.resources.metadata.texture.TextureMetadataSection;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.metadata.MetadataSectionType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.ARGB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterSpriteSourcesEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.stream.IntStream;

/** Animate private copies of the active GT masks. A changing block tint would be frozen into the chunk mesh. */
@EventBusSubscriber(modid = GtoceumCore.ID, value = Dist.CLIENT)
public record ChromaticGlass(boolean items) implements SpriteSource {
    private static final MapCodec<ChromaticGlass> CODEC = Codec.BOOL.fieldOf("items")
            .xmap(ChromaticGlass::new, ChromaticGlass::items);
    private static final Identifier GLASS = GtoceumCore.id("block/chromatic_glass");
    private static final Identifier LIQUID = GLASS.withSuffix("_liquid");
    private static final Identifier PLASMA = GLASS.withSuffix("_plasma");
    private static final int[] COLORS = {0xffff586e, 0xffffd84b, 0xff66f78d, 0xff45e4ff, 0xff7774ff, 0xfff470dc};
    private static final int STEP = 60;
    private static final int PERIOD = COLORS.length * STEP;

    @SubscribeEvent
    public static void register(RegisterSpriteSourcesEvent event) {
        event.register(GtoceumCore.id("chromatic_glass"), CODEC);
    }

    /** Set these once before GT registers the fluids. Buckets, tanks and ingredient displays share the model. */
    @SubscribeEvent
    public static void fluids(PostMaterialEvent event) {
        var fluids = GTOMaterials.ChromaticGlass.value().getProperty(PropertyKey.FLUID);
        fluids.getQueuedBuilder(FluidStorageKeys.LIQUID).sprites(LIQUID, LIQUID);
        fluids.getQueuedBuilder(FluidStorageKeys.PLASMA).sprites(PLASMA, PLASMA);
    }

    @Override public MapCodec<ChromaticGlass> codec() { return CODEC; }

    @Override
    public void run(ResourceManager resources, Output output) {
        if (items) {
            itemModels(resources, (id, source) -> add(resources, output, id, source), (id, model) -> {});
        } else {
            add(resources, output, GLASS, Identifier.parse("gtceu:block/material_sets/glass/block"));
            add(resources, output, LIQUID, Identifier.parse("gtceu:block/material_sets/dull/liquid"));
            add(resources, output, PLASMA, Identifier.parse("gtceu:block/material_sets/dull/plasma"));
        }
    }

    private static void add(ResourceManager resources, Output output, Identifier id, Identifier source) {
        if (resources.getResource(TEXTURE_ID_CONVERTER.idToFile(id)).isPresent()) return;
        resources.getResource(TEXTURE_ID_CONVERTER.idToFile(source)).ifPresent(resource ->
                output.add(id, loader -> loader.loadSprite(id, resource, ChromaticGlass::animate)));
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void models(RegisterDynamicResourcesEvent event) {
        GTDynamicResourcePack.addNamespace(GtoceumCore.ID);
        var id = GtoceumCore.id("chromatic_glass_block");
        var model = new JsonObject();
        model.addProperty("parent", "minecraft:block/cube_all");
        var slots = new JsonObject();
        BuildingSurface.bind(slots, "all", GLASS.toString());
        model.add("textures", slots);
        GTDynamicResourcePack.addBlockModel(GLASS, model);
        GTDynamicResourcePack.addSimpleBlockState(BuiltInRegistries.BLOCK.getValue(id), GLASS);
        GTDynamicResourcePack.addClientItem(id, GLASS);
        itemModels(Minecraft.getInstance().getResourceManager(), (target, source) -> {},
                GTDynamicResourcePack::addItemModel);
    }

    /** Keep GT's uncolored highlights and any resource pack overrides. The two atlases load independently. */
    private static void itemModels(ResourceManager resources, BiConsumer<Identifier, Identifier> sprite,
                                   BiConsumer<Identifier, JsonObject> model) {
        var glass = GTOMaterials.ChromaticGlass.value();
        for (var item : BuiltInRegistries.ITEM) {
            if (!(item instanceof TagPrefixItem form) || form.material != glass) continue;
            var id = BuiltInRegistries.ITEM.getKey(item);
            var icon = form.tagPrefix.materialIconType().name();
            // Resolve against this reload's resources without writing to GT's shared model cache on the atlas worker.
            for (var set = glass.getMaterialIconSet(); set != null;
                 set = set.parentIconset == null ? null : set.parentIconset.value()) {
                var parent = set.id.withPath("item/material_sets/" + set.getName() + "/" + icon);
                var file = GTDynamicResourcePack.MODEL_ID_CONVERTER.idToFile(parent);
                if (resources.getResource(file).isEmpty()) continue;
                var original = BuildingSurface.read(resources, file).getAsJsonObject("textures");
                if (original == null) break;
                var slots = new JsonObject();
                for (String layer : List.of("layer0", "layer1")) {
                    if (!original.has(layer) || !original.get(layer).isJsonPrimitive()) continue;
                    var source = Identifier.tryParse(original.get(layer).getAsString());
                    if (source == null) continue;
                    var target = id.withPrefix("item/").withSuffix("_" + layer);
                    sprite.accept(target, source);
                    slots.addProperty(layer, target.toString());
                }
                var result = new JsonObject();
                result.addProperty("parent", parent.toString());
                result.add("textures", slots);
                model.accept(id, result);
                break;
            }
        }
    }

    /** Static masks need just six interpolated keyframes. Keep motion in GT's liquid and exquisite gem masks. */
    private static SpriteContents animate(Identifier id, FrameSize size, NativeImage source,
                                           Optional<AnimationMetadataSection> animation,
                                           List<MetadataSectionType.WithValue<?>> metadata,
                                           Optional<TextureMetadataSection> texture) {
        try (source) {
            int width = size.width(), height = size.height(), columns = source.getWidth() / width;
            int count = columns * (source.getHeight() / height);
            int[] frames = animation.map(a -> timeline(a, count)).orElseGet(() -> new int[PERIOD]);
            var ticks = IntStream.range(0, PERIOD).filter(t -> t % STEP == 0 || frames[t] != frames[t - 1]).toArray();
            var strip = new NativeImage(width, height * ticks.length, false);
            try {
                var sequence = new ArrayList<AnimationFrame>(ticks.length);
                for (int i = 0; i < ticks.length; i++) {
                    int t = ticks[i], step = t / STEP;
                    int color = ARGB.srgbLerp((t % STEP) / (float) STEP, COLORS[step], COLORS[(step + 1) % COLORS.length]);
                    int left = frames[t] % columns * width, top = frames[t] / columns * height;
                    for (int y = 0; y < height; y++) {
                        for (int x = 0; x < width; x++) {
                            strip.setPixel(x, i * height + y, ARGB.multiply(source.getPixel(left + x, top + y), color));
                        }
                    }
                    int next = i + 1 < ticks.length ? ticks[i + 1] : PERIOD;
                    sequence.add(new AnimationFrame(i, Optional.of(next - t)));
                }
                var cycle = new AnimationMetadataSection(Optional.of(sequence), Optional.empty(), Optional.empty(), STEP, true);
                return new SpriteContents(id, size, strip, Optional.of(cycle), metadata, texture);
            } catch (RuntimeException | Error ex) {
                strip.close();
                throw ex;
            }
        }
    }

    private static int[] timeline(AnimationMetadataSection animation, int count) {
        var frames = animation.frames().orElseGet(() -> IntStream.range(0, count).mapToObj(AnimationFrame::new).toList());
        int[] result = new int[PERIOD];
        int time = 0;
        for (var frame : frames) {
            if (frame.index() < 0 || frame.index() >= count) continue;
            int duration = frame.timeOr(animation.defaultFrameTime());
            for (int i = 0; i < duration && time < PERIOD; i++) result[time++] = frame.index();
            if (time == PERIOD) break;
        }
        if (time > 0) for (int i = time; i < PERIOD; i++) result[i] = result[i % time];
        return result;
    }
}
