// Adapted from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/client/renderer/machine and src/main/java/com/gtocore/client/renderer/fx
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: preserve the machine dimensions and timing from the port. Draw original procedural meshes and colors.
package dev.gtoceum.core.client.effect;

import com.gregtechceu.gtceu.client.renderer.MachineLight;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Visible-light passes for the stars, miniature solar system and black hole. All lengths are in blocks. */
final class StellarEffects {

    private static final Surface[] WORLDS = { Surface.NETHER, Surface.OVERWORLD, Surface.END };
    private static final int[] TRAILS = { 0xff7d49, 0x73d8ff, 0xe2acff };

    private StellarEffects() {}

    /** The XZ plane faces the camera. A thin hot rim sits inside a cooler, irregular envelope. */
    static void corona(PoseStack.Pose pose, VertexConsumer glow, float radius, int color, float phase) {
        int rim = Shapes.mix(0.52F, color, 0xfff6ec);
        Shapes.glowDisc(pose, glow, radius * 0.99F, radius * 1.4F, 0, 7, 96, (a, t) -> {
            float turn = Mth.TWO_PI * t;
            float rays = 0.60F + 0.20F * Mth.sin(11 * turn + phase) + 0.20F * Mth.sin(23 * turn - phase * 1.7F);
            float envelope = (1 - a) * (1 - a) * (1 - a);
            return Shapes.color(Shapes.mix(4 * a, rim, color), envelope * (0.32F + 0.68F * rays));
        });
        for (int i = 0; i < 7; i++) {
            float center = i / 7F + 0.023F * Mth.sin(i * 3.5F + phase * 0.32F);
            float heat = 0.5F + 0.5F * Mth.sin(phase + 2.3F * i);
            Shapes.ribbon(pose, glow, 16, (p, at, t, side) -> {
                float lift = Mth.sin(t * Mth.PI) * (0.06F + 0.15F * heat);
                Shapes.point(p, at, radius * (0.985F + lift + side * 0.012F), center + t * 0.052F, 0);
            }, (t, side) -> Shapes.color(side == 0 ? rim : color, (0.35F + 0.35F * heat) * (1 - 0.55F * side)));
        }
    }

    @FunctionalInterface
    private interface Orbit {
        void draw(int index, float scale, float orbit, float turn);
    }

    /** Solids and trails use the same orbit but are submitted in separate batches. */
    private static void orbits(PoseStack stack, float tick, Orbit draw) {
        for (int i = 0; i < WORLDS.length; i++) {
            int a = i + 1;
            float scale = 0.007F + 0.003F * a;
            float orbit = (a * 100 + 160) * scale, turn = tick * a / 80 + 0.4F;
            stack.pushPose();
            stack.mulPose(new Quaternionf().rotationAxis(tick * 1.5F / a % 360 * Mth.DEG_TO_RAD,
                    0.70710677F, 0, 0.70710677F));
            draw.draw(i, scale, orbit, turn);
            stack.popPose();
        }
    }

    static void planets(PoseStack stack, MachineLight.Strip solid, float tick) {
        orbits(stack, tick, (i, scale, orbit, turn) -> {
            stack.translate(orbit * Mth.sin(turn), 0, orbit * Mth.cos(turn));
            float spin = tick * 0.017F / (i + 1);
            stack.mulPose(new Quaternionf().rotationY(spin));
            Shapes.sphere(stack.last(), solid, 74 * scale, WORLDS[i], turn - spin);
        });
    }

    static void trails(PoseStack stack, VertexConsumer glow, float tick) {
        orbits(stack, tick, (i, scale, orbit, turn) ->
                Shapes.ribbon(stack.last(), glow, 44, (p, at, t, side) -> {
                    float angle = turn - 2.5F * (1 - t);
                    float r = orbit + (side - 0.5F) * 0.095F;
                    p[at] = r * Mth.sin(angle);
                    p[at + 1] = 0;
                    p[at + 2] = r * Mth.cos(angle);
                }, (t, side) -> Shapes.color(TRAILS[i], 0.75F * t * t)));
    }

    static void stars(PoseStack.Pose pose, VertexConsumer glow, Quaternionf camera, float tick) {
        var right = new Vector3f(1, 0, 0).rotate(camera);
        var up = new Vector3f(0, 1, 0).rotate(camera);
        for (int star = 0; star < 400; star++) {
            float height = 1 - 2 * (star + 0.5F) / 400, turn = star * 2.3999632F;
            float out = Mth.sqrt(1 - height * height) * 12.95F;
            float shine = 0.55F + 0.45F * Mth.sin(tick / 20 + star * 1.7F);
            int rgb = switch (star % 7) {
                case 0 -> 0xffc485;
                case 1, 2 -> 0x8ecfff;
                default -> 0xe2eaff;
            };
            Shapes.spark(pose, glow, out * Mth.cos(turn), height * 12.95F, out * Mth.sin(turn), right, up,
                    0.03F + 0.04F * (star * 7 % 10) / 10, Shapes.color(rgb, shine));
        }
    }

    /** The silhouette stays round from every viewpoint, even at grazing angles to the accretion disc. */
    static void lens(PoseStack.Pose pose, VertexConsumer glow, float tick) {
        Shapes.glowDisc(pose, glow, 2.49F, 2.63F, 0, 2, 80, (a, t) ->
                Shapes.color(Shapes.mix(a, 0xffffeb, 0xff993d), 0.96F - 0.55F * a));
        Shapes.glowDisc(pose, glow, 2.58F, 3.52F, 0, 6, 80, (a, t) -> {
            float side = 0.5F + 0.5F * Mth.cos(Mth.TWO_PI * t - 0.3F);
            float strand = 0.45F + 0.17F * Mth.sin(13 * a + 2 * Mth.TWO_PI * t + tick * 0.09F);
            return Shapes.color(Shapes.mix(side, 0xe45b2c, 0xffca78), strand * (1 - a) * (0.48F + side));
        });
    }

    static void accretion(PoseStack.Pose pose, VertexConsumer glow, float tick) {
        Shapes.glowDisc(pose, glow, 2.57F, 4.5F, 0, 15, 96, (a, t) -> {
            float turn = Mth.TWO_PI * t;
            float stripe = Mth.sin(3 * turn + 23 * a + tick * 0.25F);
            float hot = 0.53F + 0.28F * stripe + 0.19F * Mth.sin(5 * turn - 16 * a + tick * 0.19F);
            int color = Shapes.mix(a, 0xffdf8a, 0xd33219);
            return Shapes.color(Shapes.mix(hot * hot, color, 0xfff6d2), (0.22F + 0.76F * hot) * (1 - a * a));
        });
    }
}
