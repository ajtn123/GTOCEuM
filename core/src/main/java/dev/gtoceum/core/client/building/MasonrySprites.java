// SPDX-License-Identifier: MIT
package dev.gtoceum.core.client.building;

import com.mojang.serialization.MapCodec;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.common.building.BuildingBlocks;
import dev.gtoceum.core.common.building.BuildingFamily;
import dev.gtoceum.core.common.building.BuildingFamily.Form;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterSpriteSourcesEvent;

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
                var layer = new Layer(previous == null ? parent : previous.base, finish, previous != null, name);
                finishes.put(id, layer);
                layer.add(resources, output, id);
            }
        }
    }

    private record Layer(Identifier base, Masonry.Finish finish, boolean polishFirst, String name) {
        void add(ResourceManager resources, Output output, Identifier target) {
            var source = resources.getResource(TEXTURE_ID_CONVERTER.idToFile(base)).orElseThrow(
                    () -> new IllegalStateException("Missing masonry base " + base + " for " + target));
            output.add(target, loader -> loader.loadSprite(target, source, (id, size, image, animation, metadata, texture) -> {
                try {
                    int w = size.width(), h = size.height();
                    var art = new Masonry(w, h, name, finish);
                    var frame = new int[w * h];
                    for (int top = 0; top + h <= image.getHeight(); top += h) {
                        for (int left = 0; left + w <= image.getWidth(); left += w) {
                            for (int y = 0; y < h; y++) {
                                for (int x = 0; x < w; x++) frame[y * w + x] = image.getPixel(left + x, top + y);
                            }
                            if (polishFirst) art.apply(Masonry.Finish.POLISHED, frame);
                            art.apply(finish, frame);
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
