// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.client.util.FakeBlockTintGetter;
import com.gregtechceu.gtceu.client.util.ModelEventHelper;
import com.supermartijn642.fusion.api.texture.DefaultTextureTypes;
import com.supermartijn642.fusion.api.texture.SpriteHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.ArrayList;
import java.util.List;

/** Run with -Pverify_fusion=true in the staged pack. Uses the client's real atlas without opening a world. */
@EventBusSubscriber(modid = GtoceumCore.ID, value = Dist.CLIENT)
public final class FusionModelsTest {
    private static boolean enabled = Boolean.getBoolean("gtoceum.verify.fusion");
    private static final Direction[] SIDES = {Direction.UP, Direction.EAST, Direction.DOWN, Direction.WEST};

    private FusionModelsTest() {}

    @SubscribeEvent
    public static void check(ClientTickEvent.Post event) {
        if (!enabled) return;
        var mc = Minecraft.getInstance();
        if (!mc.isGameLoadFinished() || mc.getOverlay() != null) return;
        enabled = false;
        var atlas = mc.getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS);
        int casings = 0, animated = 0;
        for (var id : ModelEventHelper.CTM_SPRITE_CACHE.keySet()) {
            if (!id.getNamespace().equals("gtceu")) continue;
            requireConnected(atlas, id);
            if (atlas.getSprite(id).contents().isAnimated()) animated++;
            casings++;
        }
        if (casings != 143) throw new AssertionError("Expected 143 GT textures, got " + casings);
        if (animated != 3) throw new AssertionError("Expected 3 animated GT connections, got " + animated);
        requireConnected(atlas, Identifier.parse("ae2:block/glass/quartz_glass_frame1111"));
        var glass = block("ae2:quartz_glass");
        var vibrant = block("ae2:quartz_vibrant_glass");
        for (int mask = 0; mask < 16; mask++) {
            BlockAndTintGetter view = BlockAndTintGetter.EMPTY;
            for (int i = 0; i < SIDES.length; i++) {
                if ((mask & 1 << i) == 0) view = with(view, BlockPos.ZERO.relative(SIDES[i]), vibrant);
            }
            var faces = south(view, glass);
            if (faces.size() != (mask == 0 ? 1 : 2)) throw new AssertionError("AE2 frame count for " + mask);
            if (mask == 0) continue;
            var actual = faces.getLast().materialInfo().sprite().contents().getOriginalImage();
            String bits = Integer.toBinaryString(mask | 16).substring(1);
            var expected = atlas.getSprite(Identifier.parse("ae2:block/glass/quartz_glass_frame" + bits))
                    .contents().getOriginalImage();
            for (int y = 0; y < expected.getHeight(); y++) {
                for (int x = 0; x < expected.getWidth(); x++) {
                    if (actual.getPixel(x, y) != expected.getPixel(x, y)) throw new AssertionError("AE2 frame " + bits);
                }
            }
        }
        if (!south(with(BlockAndTintGetter.EMPTY, BlockPos.ZERO.south(), glass), vibrant).isEmpty()) {
            throw new AssertionError("AE2 internal glass face");
        }
        var casing = block("gtceu:tempered_glass");
        var empty = south(BlockAndTintGetter.EMPTY, casing);
        var edge = south(with(BlockAndTintGetter.EMPTY, BlockPos.ZERO.east(), casing), casing);
        if (empty.size() != 1 || edge.size() <= 1) {
            throw new AssertionError("GT isolated/connected faces " + empty.size() + "/" + edge.size());
        }
        var corner = with(with(BlockAndTintGetter.EMPTY, BlockPos.ZERO.east(), casing), BlockPos.ZERO.above(), casing);
        var filled = with(corner, BlockPos.ZERO.east().above(), casing);
        if (sprites(south(corner, casing)).equals(sprites(south(filled, casing)))) {
            throw new AssertionError("GT ignored the diagonal neighbor");
        }
        GtoceumCore.LOGGER.info("Verified {} Fusion GT textures, animations, edge, corner and 16 AE2 glass masks", casings);
        mc.stop();
    }

    private static List<Identifier> sprites(List<BakedQuad> faces) {
        return faces.stream().map(q -> q.materialInfo().sprite().contents().name()).toList();
    }

    private static void requireConnected(TextureAtlas atlas, Identifier id) {
        if (SpriteHelper.getTextureType(atlas.getSprite(id)) != DefaultTextureTypes.CONNECTING) {
            throw new AssertionError("No Fusion sprite for " + id);
        }
    }

    private static BlockState block(String id) {
        return BuiltInRegistries.BLOCK.getOptional(Identifier.parse(id)).orElseThrow().defaultBlockState();
    }

    private static BlockAndTintGetter with(BlockAndTintGetter parent, BlockPos pos, BlockState state) {
        var view = new FakeBlockTintGetter();
        view.parent = parent;
        view.pos = pos;
        view.state = state;
        return view;
    }

    private static List<BakedQuad> south(BlockAndTintGetter view, BlockState state) {
        var model = Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(state);
        var parts = new ArrayList<BlockStateModelPart>();
        model.collectParts(with(view, BlockPos.ZERO, state), BlockPos.ZERO, state, RandomSource.create(7), parts);
        return parts.stream().flatMap(part -> part.getQuads(Direction.SOUTH).stream()).toList();
    }
}
