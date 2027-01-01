// SPDX-License-Identifier: MIT
package dev.gtoceum.core.client;

import com.gregtechceu.gtceu.client.model.ctm.GTTextureMetadata;
import com.mojang.serialization.MapCodec;
import dev.gtoceum.core.GtoceumCore;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.metadata.MetadataSectionType;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceMetadata;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterSpriteSourcesEvent;

import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageOutputStream;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

/** Assemble Fusion sheets from the active pack, retaining the original sprite IDs and animation metadata. */
@EventBusSubscriber(modid = GtoceumCore.ID, value = Dist.CLIENT)
public final class ConnectedSprites implements SpriteSource {
    private static final MapCodec<ConnectedSprites> CODEC = MapCodec.unit(new ConnectedSprites());
    private static final Identifier FRAME = Identifier.parse("ae2:block/glass/quartz_glass_frame1111");
    // Each bit is a visible border in AE2's filenames (top, right, bottom, left).
    private static final int[] BORDERS = {15, 0, 11, 7, 5, 10, 13, 14, 8, 1, 9, 3, 4, 2, 12, 6};
    private static final String GLASS = """
            {"fusion":{"type":"fusion:connecting","layout":"simple","connections":{
              "type":"fusion:match_block","blocks":["ae2:quartz_glass","ae2:quartz_vibrant_glass"]}}}
            """;
    private static final String CASING = """
            {"fusion":{"type":"fusion:connecting","layout":"pieced","connections":{
              "type":"fusion:and","predicates":[{"type":"fusion:is_same_state"},{"type":"fusion:is_face_visible"}]}}}
            """;

    @SubscribeEvent
    public static void register(RegisterSpriteSourcesEvent event) {
        event.register(GtoceumCore.id("connected_sprites"), CODEC);
    }

    @Override public MapCodec<ConnectedSprites> codec() { return CODEC; }

    @Override
    public void run(ResourceManager resources, Output output) {
        if (!ModList.get().isLoaded("fusion")) return;
        FusionFaces.clear();
        resources.getResource(TEXTURE_ID_CONVERTER.idToFile(FRAME)).ifPresent(frame ->
                add(output, FRAME, frame, GLASS, () -> frames(resources, frame)));
        var candidates = resources.listResources("textures/block",
                path -> path.getNamespace().equals("gtceu") && path.getPath().endsWith(".png"));
        candidates.forEach((path, base) -> {
            try {
                base.metadata().getSection(GTTextureMetadata.TYPE).flatMap(GTTextureMetadata::connectionTexture)
                        .map(TEXTURE_ID_CONVERTER::idToFile).flatMap(resources::getResource)
                        .ifPresent(tiles -> add(output, TEXTURE_ID_CONVERTER.fileToId(path), base, CASING,
                                () -> casing(base, tiles)));
            } catch (IOException | RuntimeException e) {
                GtoceumCore.LOGGER.warn("Cannot read connection metadata for {}", path, e);
            }
        });
    }

    @FunctionalInterface
    private interface Sheet {
        BufferedImage create() throws IOException;
    }

    private static void add(Output output, Identifier id, Resource base, String json, Sheet sheet) {
        output.add(id, loader -> {
            try {
                var image = sheet.create();
                var bytes = new ByteArrayOutputStream();
                try (var stream = new MemoryCacheImageOutputStream(bytes)) {
                    ImageIO.write(image, "png", stream);
                }
                var original = base.metadata();
                var fusion = ResourceMetadata.fromJsonStream(new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8)));
                var metadata = new ResourceMetadata() {
                    @Override public <T> Optional<T> getSection(MetadataSectionType<T> type) {
                        return type.name().equals("fusion") ? fusion.getSection(type) : original.getSection(type);
                    }
                };
                var resource = new Resource(base.source(), () -> new ByteArrayInputStream(bytes.toByteArray()), () -> metadata);
                var sprite = loader.loadSprite(id, resource);
                if (sprite != null) return sprite;
            } catch (IOException | RuntimeException e) {
                GtoceumCore.LOGGER.warn("Using original sprite for {} after Fusion conversion failed", id, e);
            }
            return loader.loadSprite(id, base);
        });
    }

    private static BufferedImage read(Resource source) throws IOException {
        try (var stream = source.open()) {
            var image = ImageIO.read(stream);
            if (image == null) throw new IOException("Invalid texture in " + source.sourcePackId());
            return image;
        }
    }

    private static BufferedImage casing(Resource base, Resource tiles) throws IOException {
        var single = read(base);
        var connected = read(tiles);
        int size = single.getWidth();
        if (single.getHeight() % size != 0 || connected.getWidth() != size * 2
                || connected.getHeight() != single.getHeight() * 2) {
            throw new IOException("Expected a 2 by 2 set of GT tiles per frame");
        }
        var strip = new BufferedImage(size * 5, single.getHeight(), BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < single.getHeight(); y += size) {
            copy(single, 0, y, strip, 0, y, size);
            // Inner, vertical, horizontal, corners, in row-major order in GT's companion sprite.
            for (int i = 0; i < 4; i++) {
                copy(connected, i % 2 * size, y * 2 + i / 2 * size, strip, (i + 1) * size, y, size);
            }
        }
        return strip;
    }

    private static BufferedImage frames(ResourceManager resources, Resource frame) throws IOException {
        var full = read(frame);
        int size = full.getWidth();
        var sheet = new BufferedImage(size * 4, size * 4, BufferedImage.TYPE_INT_ARGB);
        for (int i = 0; i < BORDERS.length; i++) {
            if (BORDERS[i] == 0) continue;
            String bits = Integer.toBinaryString(16 | BORDERS[i]).substring(1);
            var id = Identifier.parse("ae2:block/glass/quartz_glass_frame" + bits);
            var tile = i == 0 ? full : read(resources.getResourceOrThrow(TEXTURE_ID_CONVERTER.idToFile(id)));
            if (tile.getWidth() != size || tile.getHeight() != size) throw new IOException("Mismatched AE2 frame " + id);
            copy(tile, 0, 0, sheet, i % 4 * size, i / 4 * size, size);
        }
        return sheet;
    }

    private static void copy(BufferedImage source, int x, int y, BufferedImage target, int u, int v, int size) {
        target.setRGB(u, v, size, size, source.getRGB(x, y, size, size, null, 0, size), 0, size);
    }
}
