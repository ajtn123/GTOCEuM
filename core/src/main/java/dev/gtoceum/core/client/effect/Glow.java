// SPDX-License-Identifier: MIT
package dev.gtoceum.core.client.effect;

import com.gregtechceu.gtceu.client.renderer.GTRenderTypes;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.neoforged.fml.ModList;

import java.lang.reflect.Method;

/**
 * The buffer for glowing quads. Without a shader pack they are additive, like lightning. Shader packs may paint
 * everything additive as white lightning, so with one the quads are bright, see-through entity quads, which keep their
 * colour.
 */
final class Glow implements VertexConsumer {

    private static final RenderType TINTED =
            RenderTypes.entityTranslucent(Identifier.withDefaultNamespace("textures/misc/white.png"));

    private final VertexConsumer quads;

    private Glow(VertexConsumer quads) {
        this.quads = quads;
    }

    static VertexConsumer buffer(MultiBufferSource buffer) {
        return ShaderPack.active() ? tinted(buffer) : buffer.getBuffer(GTRenderTypes.assemblyLine());
    }

    /** See-through quads of one colour that look the same with and without a shader pack. Both sides are drawn. */
    static VertexConsumer tinted(MultiBufferSource buffer) {
        return new Glow(buffer.getBuffer(TINTED));
    }

    @Override
    public VertexConsumer addVertex(float x, float y, float z) {
        // The caller sets the colour. A buffer keeps the first one it gets.
        quads.addVertex(x, y, z).setUv(0.5F, 0.5F).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(0, 1, 0);
        return this;
    }

    @Override
    public VertexConsumer setColor(int red, int green, int blue, int alpha) {
        quads.setColor(red, green, blue, alpha);
        return this;
    }

    @Override
    public VertexConsumer setColor(int color) {
        quads.setColor(color);
        return this;
    }

    @Override
    public VertexConsumer setUv(float u, float v) {
        return this;
    }

    @Override
    public VertexConsumer setUv1(int u, int v) {
        return this;
    }

    @Override
    public VertexConsumer setUv2(int u, int v) {
        return this;
    }

    @Override
    public VertexConsumer setNormal(float x, float y, float z) {
        return this;
    }

    @Override
    public VertexConsumer setLineWidth(float width) {
        return this;
    }

    /** Asks Iris through its API, by reflection: core runs without Iris too. */
    private static final class ShaderPack {

        private static final Object IRIS;
        private static final Method IN_USE;

        static {
            Object iris = null;
            Method inUse = null;
            if (ModList.get().isLoaded("iris")) {
                try {
                    var api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
                    iris = api.getMethod("getInstance").invoke(null);
                    inUse = api.getMethod("isShaderPackInUse");
                } catch (ReflectiveOperationException | LinkageError e) {
                    dev.gtoceum.core.GtoceumCore.LOGGER.warn("Could not ask Iris whether a shader pack is in use", e);
                }
            }
            IRIS = iris;
            IN_USE = inUse;
        }

        static boolean active() {
            if (IN_USE == null) return false;
            try {
                return (boolean) IN_USE.invoke(IRIS);
            } catch (ReflectiveOperationException e) {
                return false;
            }
        }
    }
}
