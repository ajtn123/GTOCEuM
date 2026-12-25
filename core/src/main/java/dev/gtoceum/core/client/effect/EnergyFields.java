// Adapted from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/client/renderer/machine and src/main/java/com/gtocore/client/renderer/fx
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: preserve the machine dimensions and timing from the port. Draw original procedural meshes and colors.
package dev.gtoceum.core.client.effect;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.Mth;

/** Light around machine beams and confined plasma. Callers submit the opaque cores before changing buffers. */
final class EnergyFields {

    private static final float[] FIELD_RADIUS = { 2.12F, 4.2F, 6.8F };
    private static final float[] FIELD_ALPHA = { 0.75F, 0.34F, 0.18F };

    private EnergyFields() {}

    /** Narrow scanning band with a dimmer afterglow. */
    static void engraving(PoseStack.Pose pose, VertexConsumer glow, int rgb, float tick) {
        float center = Mth.frac(tick / 45);
        Shapes.glowTube(pose, glow, 0.68F, 8, 24, 12, (t, side) -> {
            float distance = Math.abs(center - t);
            float hot = Math.max(0, 1 - 9 * Math.min(distance, 1 - distance));
            return Shapes.color(Shapes.mix(hot, rgb, 0xfffeec), (0.16F + 0.64F * hot * hot) * ends(t, 8));
        });
    }

    static void plasma(PoseStack.Pose pose, VertexConsumer glow, float strength, float tick) {
        for (int layer = 0; layer < FIELD_RADIUS.length; layer++) {
            float alpha = strength * FIELD_ALPHA[layer];
            float speed = 0.35F - 0.08F * layer;
            int turns = 2 + layer;
            Shapes.glowTube(pose, glow, FIELD_RADIUS[layer], 71, 48, 24, (a, t) -> {
                float wave = 0.5F + 0.5F * Mth.sin(Mth.TWO_PI * (a * 9 + t * turns) - tick * speed);
                float arc = wave * wave * wave;
                return Shapes.color(Shapes.mix(arc, 0x5921df, 0xdeb4ff), alpha * (0.18F + 0.82F * arc) * ends(a, 8));
            });
        }
        for (int i = 0; i < 3; i++) {
            float offset = i / 3F - tick / 110;
            Shapes.ribbon(pose, glow, 100, (p, at, a, side) ->
                    Shapes.point(p, at, 2.33F + 0.44F * Mth.sin(a * 22 + tick * 0.09F),
                            offset + a * 4 + side * 0.032F, 71 * a),
                    (a, side) -> Shapes.color(side == 0 ? 0x7bdfff : 0xfbeefe, 0.87F * strength * ends(a, 12)));
        }
    }

    static void vortex(PoseStack.Pose pose, VertexConsumer glow, float strength, float tick) {
        Shapes.glowDisc(pose, glow, 0.5F, 48, 5.5F, 32, 96, (a, t) -> {
            // Keep the inner 32 blocks visible and fade to zero at 48.
            float edge = Mth.clamp(3 * (1 - a), 0, 1);
            float phase = Mth.TWO_PI * (4 * t + a * (4.5F - 1.0F * a)) - tick * 0.12F;
            float arm = 0.5F + 0.5F * Mth.sin(phase);
            float dust = 0.5F + 0.5F * Mth.sin(3 * phase + 17 * a - tick * 0.075F);
            float knot = arm * arm * arm * (0.6F + 0.4F * dust);
            int hue = Shapes.mix(1.5F * a, 0xffd27c, 0x5520d9);
            return Shapes.color(Shapes.mix(knot * 0.81F, hue, 0xafeeff), strength * edge * (0.13F + 0.84F * knot));
        });
        for (int i = 0; i < 4; i++) {
            float offset = i * 0.25F + tick * (0.12F / (4 * Mth.TWO_PI)) + 0.0625F;
            Shapes.ribbon(pose, glow, 72, (p, at, a, side) -> {
                float angle = offset - a * (4.5F - a) / 4;
                Shapes.point(p, at, 0.5F + 47.5F * a + side * (0.24F + 0.52F * a), angle,
                        5.5F * a * (2 - a) + 0.12F);
            }, (a, side) -> Shapes.color(Shapes.mix(a, 0xffefac, 0x9981fc),
                    strength * (0.82F - 0.52F * side) * ends(a, 4)));
        }
    }

    static void solar(PoseStack.Pose pose, VertexConsumer glow, float strength, float tick) {
        Shapes.glowTube(pose, glow, 2.2F, 256.5F, 64, 20, (a, t) -> {
            float wave = 0.5F + 0.5F * Mth.sin(a * 120 - tick * 0.5F + Mth.TWO_PI * t);
            float streak = 0.5F + 0.5F * Mth.sin(4 * Mth.TWO_PI * t + tick * 0.08F);
            return Shapes.color(Shapes.mix(wave * streak, 0xf86811, 0xffed80),
                    strength * (0.22F + 0.51F * wave) * (1 - a * a));
        });
    }

    static void fusion(PoseStack.Pose pose, VertexConsumer glow, int rgb, int modules, float strength, float tick) {
        float phase = tick * (0.2F + 0.04F * modules);
        int core = Shapes.color(Shapes.mix(0.64F, rgb, 0xffffff), strength);
        Shapes.glowCoil(pose, glow, 8, 0.5F, 0, 1, 64, 8, (a, t) -> core);
        Shapes.glowCoil(pose, glow, 8, 1.4F, 0, 1, 96, 12, (a, t) -> {
            float wave = 0.5F + 0.5F * Mth.sin(Mth.TWO_PI * (a * 10 + t * 2) - phase);
            return Shapes.color(Shapes.mix(0.38F * wave, rgb, 0xffffff), strength * (0.16F + 0.4F * wave * wave));
        });
        // Two thin strands cross on opposite sides of the torus. The field speed tracks the installed modules.
        for (int i = 0; i < 2; i++) {
            float offset = i * Mth.PI - phase * 0.5F;
            Shapes.ribbon(pose, glow, 160, (p, at, a, side) -> {
                float twist = Mth.TWO_PI * 6 * a + offset + side * 0.145F;
                Shapes.point(p, at, 8 + 1.45F * Mth.cos(twist), a, 1.45F * Mth.sin(twist));
            }, (a, side) -> Shapes.color(Shapes.mix(side * 0.68F, rgb, 0xffffff), 0.9F * strength));
        }
    }

    static void helix(PoseStack.Pose pose, VertexConsumer glow, int rgb, float strength, float tick) {
        Shapes.glowCoil(pose, glow, 4.6F, 0.45F, 18.3F, 3, 120, 8, (a, t) -> {
            float wave = 0.5F + 0.5F * Mth.sin(Mth.TWO_PI * a * 12 - tick * 0.35F);
            return Shapes.color(Shapes.mix(0.2F + 0.6F * wave, rgb, 0xffffff),
                    strength * (0.25F + 0.75F * wave) * ends(a, 10));
        });
    }

    private static float ends(float t, float scale) {
        return Math.min(1, scale * Math.min(t, 1 - t));
    }
}
