// SPDX-License-Identifier: MIT
package dev.gtoceum.core.client;

import appeng.client.render.model.QuartzGlassModel;
import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import com.gregtechceu.gtceu.client.model.ctm.ConnectedTextures;
import com.gregtechceu.gtceu.client.util.quad.transformers.GTQuadTransformers;
import com.supermartijn642.fusion.api.model.custom.quad.EmittableQuad;
import com.supermartijn642.fusion.api.model.custom.quad.MutableQuad;
import com.supermartijn642.fusion.api.texture.DefaultTextureTypes;
import com.supermartijn642.fusion.api.texture.SpriteHelper;
import com.supermartijn642.fusion.api.texture.custom.BlockStateQuadProcessor;
import com.supermartijn642.fusion.api.texture.custom.SpriteInstance;
import com.supermartijn642.fusion.api.util.PropertyStore;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

import java.util.function.Consumer;

/** Fusion processes the final casing or frame, after the machine and glass models choose their layers. */
final class FusionFaces {
    // Machine models can also emit one-off quads. Never keep an unbounded cache of their geometry.
    private static final Cache<BakedQuad, Face<?>> FACES = CacheBuilder.newBuilder().maximumSize(8192).build();

    private FusionFaces() {}

    static void install() {
        ConnectedTextures.setRenderer(
                sprite -> sprite.contents().name().getNamespace().equals("gtceu")
                        && SpriteHelper.getTextureType(sprite) == DefaultTextureTypes.CONNECTING,
                (level, pos, state, quad, output) -> render(level, pos, state, quad,
                        result -> output.add(GTQuadTransformers.copyMetadata(quad, result))));
        QuartzGlassModel.setFrameRenderer(
                frame -> SpriteHelper.getTextureType(frame.sprite()) == DefaultTextureTypes.CONNECTING,
                FusionFaces::render);
    }

    static void clear() {
        FACES.invalidateAll();
    }

    private static void render(BlockAndTintGetter level, BlockPos pos, BlockState state, BakedQuad quad,
                               Consumer<BakedQuad> output) {
        FACES.asMap().computeIfAbsent(quad, FusionFaces::prepare).emit(level, pos, state, output);
    }

    private static Face<?> prepare(BakedQuad quad) {
        var face = MutableQuad.create(quad);
        var sprite = SpriteHelper.getSpriteInstance(face.sprite());
        var processor = sprite.getTexture().initializeBlockStateModelQuad(face, sprite, PropertyStore.create());
        return new Face<>(face, sprite, processor);
    }

    private record Face<S>(MutableQuad face, SpriteInstance sprite, BlockStateQuadProcessor<S> processor) {
        void emit(BlockAndTintGetter level, BlockPos pos, BlockState state, Consumer<BakedQuad> output) {
            // Fusion caches world-dependent data in this store. It must be local to the current block.
            var properties = PropertyStore.create();
            var neighbors = processor.extractState(level, pos, state, RandomSource::create, properties);
            var emitter = EmittableQuad.create(q -> output.accept(q.toBakedQuad()));
            emitter.copyFrom(face);
            processor.processQuad(emitter, sprite, neighbors, properties);
        }
    }
}
