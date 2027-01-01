// SPDX-License-Identifier: MIT
package dev.gtoceum.core.client.building;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.serialization.MapCodec;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.common.building.BuildingBlocks;
import dev.gtoceum.core.common.building.BuildingFamily;
import dev.gtoceum.core.common.building.BuildingFamily.Form;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterSpriteSourcesEvent;

import java.io.IOException;
import java.util.HashMap;

/** Derive masonry from its actual parent sprite at atlas load time, before mipmaps are built. */
@EventBusSubscriber(modid = GtoceumCore.ID, value = Dist.CLIENT)
public final class MasonrySprites implements SpriteSource {
    private static final MapCodec<MasonrySprites> CODEC = MapCodec.unit(new MasonrySprites());

    @SubscribeEvent
    public static void register(RegisterSpriteSourcesEvent event) {
        event.register(GtoceumCore.id("masonry"), CODEC);
    }

    @Override public MapCodec<MasonrySprites> codec() { return CODEC; }

    @Override
    public void run(ResourceManager resources, Output output) {
        var surfaces = new HashMap<Identifier, String>();
        var finishes = new HashMap<Identifier, Layer>();
        var paint = resources.listResources("masonry", id -> id.getNamespace().equals(GtoceumCore.ID) &&
                id.getPath().endsWith(".png"));
        // Families are registered in dependency order. Existing shapes name the original block's sprite,
        // including cases where a mod uses a different file name or separate caps.
        for (var family : BuildingBlocks.entries().stream().map(BuildingFamily.Entry::family).distinct().toList()) {
            boolean full = family.forms().contains(Form.BLOCK);
            var block = full ? family.id(Form.BLOCK) : family.source();
            surfaces.putIfAbsent(block, family.surface());
            if (!full || !family.surface().startsWith("gtoceum_core:block/building/")) continue;

            String name = family.name();
            Masonry.Finish finish;
            if (name.startsWith("cracked_")) finish = Masonry.Finish.CRACKED;
            else if (name.startsWith("mossy_")) finish = Masonry.Finish.MOSSY;
            else if (name.equals("chiseled_bricks") || name.equals("chiseled_mud_bricks")) finish = Masonry.Finish.CHISELED;
            else if (name.startsWith("polished_") && (name.endsWith("brick") || name.endsWith("bricks"))) {
                finish = Masonry.Finish.POLISHED;
            } else continue;

            var source = surfaces.get(family.source());
            var targets = family.surface().split(",");
            var originals = source == null ? new String[0] : source.split(",");
            if (originals.length != targets.length || "material".equals(source)) {
                throw new IllegalStateException("No matching masonry surface for " + name + " from " + family.source());
            }
            for (int i = 0; i < targets.length; i++) {
                var id = Identifier.parse(targets[i]);
                if (finishes.containsKey(id) || resources.getResource(TEXTURE_ID_CONVERTER.idToFile(id)).isPresent()) continue;
                var parent = Identifier.parse(originals[i]);
                // A polished brick may itself be cracked or mossy. Never depend on atlas worker order.
                var previous = finishes.get(parent);
                if (previous != null && previous.finish != Masonry.Finish.POLISHED) {
                    throw new IllegalStateException("Unsupported masonry parent " + parent + " for " + id);
                }
                var path = id.withPath("masonry/" + id.getPath().substring("block/building/".length()) + ".png");
                var layer = new Layer(previous == null ? parent : previous.base, finish, previous, name,
                        readPaint(paint.get(path), path));
                finishes.put(id, layer);
                layer.add(resources, output, id);
            }
        }
    }

    // A pack can supply just the strokes. Read them once per reload, outside the atlas, including
    // strokes shared by the polished surface and both of its weathered variants.
    private static int[] readPaint(Resource resource, Identifier path) {
        if (resource == null) return null;
        try (var in = resource.open(); var image = NativeImage.read(in)) {
            if (image.getWidth() != 16 || image.getHeight() != 16) throw new IOException("Expected a 16x16 overlay");
            var pixels = new int[256];
            for (int i = 0; i < pixels.length; i++) pixels[i] = image.getPixel(i % 16, i / 16);
            return pixels;
        } catch (IOException | RuntimeException ex) {
            GtoceumCore.LOGGER.warn("Cannot read {}, using the built-in masonry finish", path, ex);
            return null;
        }
    }

    private record Layer(Identifier base, Masonry.Finish finish, Layer previous, String name, int[] paint) {
        void add(ResourceManager resources, Output output, Identifier target) {
            var source = resources.getResource(TEXTURE_ID_CONVERTER.idToFile(base)).orElseThrow(
                    () -> new IllegalStateException("Missing masonry base " + base + " for " + target));
            output.add(target, loader -> loader.loadSprite(target, source, (id, size, image, animation, metadata, texture) -> {
                try {
                    int w = size.width(), h = size.height();
                    var brush = Masonry.brush(w, h, name, finish, paint);
                    if (previous != null) {
                        brush = Masonry.brush(w, h, previous.name, previous.finish, previous.paint).andThen(brush);
                    }
                    var frame = new int[w * h];
                    for (int top = 0; top + h <= image.getHeight(); top += h) {
                        for (int left = 0; left + w <= image.getWidth(); left += w) {
                            for (int y = 0; y < h; y++) {
                                for (int x = 0; x < w; x++) frame[y * w + x] = image.getPixel(left + x, top + y);
                            }
                            brush.accept(frame);
                            for (int y = 0; y < h; y++) {
                                for (int x = 0; x < w; x++) image.setPixel(left + x, top + y, frame[y * w + x]);
                            }
                        }
                    }
                    return new SpriteContents(id, size, image, animation, metadata, texture);
                } catch (RuntimeException | Error ex) {
                    image.close();
                    throw ex;
                }
            }));
        }
    }
}
