// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import com.supermartijn642.fusion.api.texture.SpriteHelper;
import com.supermartijn642.fusion.texture.types.connecting.StitchedConnectingTextureData;
import net.irisshaders.iris.pbr.loader.AtlasPBRLoader;
import net.irisshaders.iris.pbr.loader.PBRTextureLoader;
import net.irisshaders.iris.pbr.texture.SpriteContentsExtension;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import xaero.lib.client.level.block.NeoForgeBlockUtils;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import static dev.gtoceum.core.FusionModelsTest.block;
import static dev.gtoceum.core.FusionModelsTest.quads;
import static dev.gtoceum.core.FusionModelsTest.sprites;
import static dev.gtoceum.core.FusionModelsTest.with;

/** Run with -Pverify_fusion=true -Pverify_pastoral=true and both client packs. */
final class PastoralModelsTest {
    private PastoralModelsTest() {}

    /** Check each pass against its direct parent, including the second pass on polished bricks. */
    static void checkPaint(Minecraft mc, SpriteContents parent, SpriteContents result) {
        var id = result.name().withPath(path -> path.replace("block/building/", "masonry/") + ".png");
        var before = parent.getOriginalImage();
        var after = result.getOriginalImage();
        try (var stream = mc.getResourceManager().open(id); var mask = NativeImage.read(stream)) {
            for (int y = 0; y < before.getHeight(); y++) {
                for (int x = 0; x < before.getWidth(); x++) {
                    int a = before.getPixel(x, y), b = after.getPixel(x, y);
                    if ((a >>> 24) == 0) continue;
                    int color = mask.getPixel(x % parent.width() * 16 / parent.width(), y % parent.height() * 16 / parent.height());
                    float opacity = (color >>> 24) / 255f;
                    for (int shift = 0; shift < 24; shift += 8) {
                        int source = a >>> shift & 255;
                        int expected = Math.round(source + opacity * ((color >>> shift & 255) - source));
                        if (expected != (b >>> shift & 255)) {
                            throw new AssertionError("Wrong stroke for " + id + " at " + x + ", " + y);
                        }
                    }
                }
            }
        } catch (IOException e) {
            throw new AssertionError("Could not read " + id, e);
        }
    }

    static void check(Minecraft mc, TextureAtlas atlas) {
        // Exercise the real shader loader without requiring a shader or a saved world.
        var textures = new ArrayList<AbstractTexture>();
        try {
            new AtlasPBRLoader().load(atlas, mc.getResourceManager(), new PBRTextureLoader.PBRTextureConsumer() {
                @Override public void acceptNormalTexture(AbstractTexture texture) { textures.add(texture); }
                @Override public void acceptSpecularTexture(AbstractTexture texture) { textures.add(texture); }
            });
            int sources = 0, sheets = 0, pieces = 0;
            var maps = mc.getResourceManager().listResources("textures/block", id -> id.getPath().endsWith("_n.png"));
            var issues = new ArrayList<String>();
            for (var entry : maps.entrySet()) {
                if (!entry.getValue().sourcePackId().contains("pastoral-compat")) continue;
                sources++;
                var id = entry.getKey().withPath(path -> path.substring("textures/".length(), path.length() - 6));
                var sprite = atlas.getSprite(id);
                if (!sprite.contents().name().equals(id)) {
                    issues.add("Missing " + id);
                    continue;
                }
                var fusion = SpriteHelper.getTextureInstance(sprite);
                if (fusion != null && fusion.getCustomData() instanceof StitchedConnectingTextureData sheet) {
                    sheets++;
                    for (var tile : sheet.getTiles()) {
                        if (tile == null) continue;
                        checkPair(tile.getDefaultSprite().getSprite().contents(), issues);
                        pieces++;
                    }
                } else {
                    checkPair(sprite.contents(), issues);
                }
            }
            checkConnections(issues);
            int rocks = checkLandscape(mc, issues);
            checkGlassMasks(atlas, "minecraft:glass", "glass", issues);
            checkGlassMasks(atlas, "minecraft:blue_stained_glass", "blue_stained_glass", issues);
            checkGlassMasks(atlas, "gtoceum_core:chromatic_glass_block", "chromatic_glass", issues);
            for (String glass : List.of("tempered_glass", "cleanroom_glass", "laminated_glass", "fusion_glass")) {
                checkGlassMasks(atlas, "gtceu:" + glass, "casings/transparent/" + glass, issues);
            }
            if (sources < 3200 || sheets != 56 || !issues.isEmpty()) {
                throw new AssertionError("Pastoral " + sources + " sources, " + sheets + " sheets, " + pieces + " pieces, issues " +
                        issues.stream().limit(12).toList());
            }
            GtoceumCore.LOGGER.info("Verified {} Pastoral sprite sources, {} Fusion sheets, {} pieces, " +
                    "1792 glass masks, {} modded landscape targets and both Iris maps", sources, sheets, pieces, rocks);
        } finally {
            textures.forEach(AbstractTexture::close);
        }
    }

    /** Sample all four quadrants. A transparent centre can omit a quad altogether. */
    private static void checkGlassMasks(TextureAtlas atlas, String name, String texture, List<String> issues) {
        var glass = block(name);
        var sprite = atlas.getSprite(Identifier.parse(name).withPath("block/" + texture));
        var sheet = (StitchedConnectingTextureData) SpriteHelper.getTextureInstance(sprite).getCustomData();
        var sides = List.of(Direction.UP, Direction.EAST, Direction.DOWN, Direction.WEST);
        for (int mask = 0; mask < 256; mask++) {
            var view = BlockAndTintGetter.EMPTY;
            for (int i = 0; i < 4; i++) {
                var side = BlockPos.ZERO.relative(sides.get(i));
                if ((mask & 1 << i) != 0) view = with(view, side, glass);
                if ((mask & 16 << i) != 0) view = with(view, side.relative(sides.get((i + 1) % 4)), glass);
            }
            var faces = quads(view, glass, Direction.SOUTH);
            for (int i = 0; i < 4; i++) {
                float x = i < 2 ? .75f : .25f;
                float y = i == 0 || i == 3 ? .75f : .25f;
                boolean vertical = (mask & (y > .5f ? 1 : 4)) != 0;
                boolean horizontal = (mask & (x > .5f ? 2 : 8)) != 0;
                boolean corner = (mask & 16 << i) != 0;
                int tile = vertical && horizontal ? (corner ? 1 : 4) : vertical ? 2 : horizontal ? 3 : 0;
                var piece = sheet.getTiles().get(tile);
                var expected = piece == null ? List.of() : List.of(piece.getDefaultSprite().getSprite().contents().name());
                var actual = sprites(faces.stream().filter(face -> {
                    var a = face.position0();
                    var b = face.position2();
                    return x > Math.min(a.x(), b.x()) && x < Math.max(a.x(), b.x()) &&
                            y > Math.min(a.y(), b.y()) && y < Math.max(a.y(), b.y());
                }).toList());
                if (!actual.equals(expected)) {
                    issues.add(name + " mask " + mask + " quadrant " + i + " expected " + expected + " got " + actual);
                    return;
                }
            }
        }
    }

    private static int checkLandscape(Minecraft mc, List<String> issues) {
        var empty = BlockAndTintGetter.EMPTY;
        var maps = new NeoForgeBlockUtils().getModelUtils();
        var path = Identifier.parse("pastoral_compat:fusion/model_modifiers/blocks/grass.json");
        int tested = 0;
        try (var reader = mc.getResourceManager().openAsReader(path)) {
            var targets = JsonParser.parseReader(reader).getAsJsonObject().getAsJsonArray("targets");
            var grass = with(empty, BlockPos.ZERO.east(), block("minecraft:grass_block"));
            var dirt = with(empty, BlockPos.ZERO.east(), block("minecraft:dirt"));
            for (var target : targets) {
                if (!target.isJsonPrimitive() || target.getAsString().startsWith("minecraft:")) continue;
                var rock = block(target.getAsString());
                var top = sprites(quads(empty, rock, Direction.UP));
                var side = sprites(quads(empty, rock, Direction.SOUTH));
                var model = mc.getModelManager().getBlockStateModelSet().get(rock);
                for (var view : List.of(grass, dirt)) {
                    var quad = maps.getBiggestQuad(model, with(view, BlockPos.ZERO, rock), BlockPos.ZERO, rock, Direction.UP);
                    // Botania chooses among weighted face textures. The map has its
                    // own random source, so it may see a different base variant.
                    var selected = quad == null ? null : quad.materialInfo().sprite().contents().name();
                    if (selected == null || top.stream().noneMatch(id -> id.getNamespace().equals(selected.getNamespace()))) {
                        issues.add("Map chose " + selected + " instead of the surface on " + target);
                    }
                }
                if (top.equals(sprites(quads(grass, rock, Direction.UP))) ||
                        !side.equals(sprites(quads(grass, rock, Direction.SOUTH))) ||
                        side.equals(sprites(quads(dirt, rock, Direction.SOUTH)))) {
                    issues.add("Bad grass or dirt border on " + target);
                }
                tested++;
            }
        } catch (IOException e) {
            throw new AssertionError("Missing terrain rule " + path, e);
        }
        if (tested == 0) issues.add("Missing modded landscape targets");
        return tested;
    }

    private static void checkPair(SpriteContents color, List<String> issues) {
        var pbr = ((SpriteContentsExtension) (Object) color).getPBRHolder();
        if (pbr == null || pbr.getNormalSprite() == null || pbr.getSpecularSprite() == null) {
            issues.add("Missing maps for " + color.name());
            return;
        }
        for (var layer : List.of(pbr.getNormalSprite(), pbr.getSpecularSprite())) {
            var data = layer.contents();
            if (color.width() != data.width() || color.height() != data.height() ||
                    !color.getUniqueFrames().equals(data.getUniqueFrames())) {
                issues.add("Sheet mismatch " + color.name() + " / " + data.name());
            }
        }
    }

    private static void checkConnections(List<String> issues) {
        var empty = BlockAndTintGetter.EMPTY;
        var pos = BlockPos.ZERO.east();
        for (String id : List.of("minecraft:glass", "minecraft:red_stained_glass", "minecraft:tinted_glass",
                "gtoceum_core:chromatic_glass_block", "botania:mana_glass", "gregtech_chemistry:titanium_borosilicate_glass")) {
            var glass = block(id);
            var alone = sprites(quads(empty, glass, Direction.SOUTH));
            var same = sprites(quads(with(empty, pos, glass), glass, Direction.SOUTH));
            var other = sprites(quads(with(empty, pos, block("minecraft:blue_stained_glass")), glass, Direction.SOUTH));
            if (same.equals(alone) || !other.equals(alone)) issues.add("Unexpected join on " + id);
        }
        var stone = block("minecraft:stone");
        var grass = block("minecraft:grass_block");
        var snowy = grass.setValue(BlockStateProperties.SNOWY, true);
        var earth = block("minecraft:dirt");
        for (var face : List.of(Direction.UP, Direction.SOUTH)) {
            var plain = sprites(quads(empty, stone, face));
            var border = sprites(quads(with(empty, pos, grass), stone, face));
            var winter = sprites(quads(with(empty, pos, snowy), stone, face));
            var soil = sprites(quads(with(empty, pos, earth), stone, face));
            boolean hasGrass = !plain.equals(border);
            if (plain.equals(soil) || !plain.equals(winter) || hasGrass != (face == Direction.UP)) {
                issues.add("Unexpected landscape transition on " + face);
            }
        }
        for (String id : List.of("minecraft:farmland", "minecraft:dirt_path")) {
            var lowered = quads(with(empty, pos, grass), block(id), null).stream().filter(face ->
                    face.direction() == Direction.UP && face.materialInfo().sprite().contents().name()
                            .getNamespace().equals("pastoral_compat")).findFirst();
            if (lowered.isEmpty() || Math.abs(lowered.get().position0().y() - 15f / 16) > .003f) {
                issues.add("Wrong grass height on " + id);
            }
        }
    }
}
