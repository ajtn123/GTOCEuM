// SPDX-License-Identifier: MIT
package dev.gtoceum.core.client.effect;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

/**
 * The shapes the machine effects are made of. {@code strip} is a triangle strip buffer drawn opaque; strips are joined
 * by repeated vertices, so several shapes can share it. {@code glow} comes from {@link Glow}. Its additive quads cull
 * back faces, so those are written in both windings.
 */
final class Shapes {

    private Shapes() {}

    private static void strip(VertexConsumer strip, PoseStack.Pose pose, float x, float y, float z, int color,
                              boolean edge) {
        strip.addVertex(pose, x, y, z).setColor(color);
        if (edge) strip.addVertex(pose, x, y, z).setColor(color);
    }

    private static void glow(VertexConsumer glow, PoseStack.Pose pose, float[] p, int c0, int c1, int c2, int c3) {
        glow.addVertex(pose, p[0], p[1], p[2]).setColor(c0);
        glow.addVertex(pose, p[3], p[4], p[5]).setColor(c1);
        glow.addVertex(pose, p[6], p[7], p[8]).setColor(c2);
        glow.addVertex(pose, p[9], p[10], p[11]).setColor(c3);
        if (glow instanceof Glow) return;
        glow.addVertex(pose, p[9], p[10], p[11]).setColor(c3);
        glow.addVertex(pose, p[6], p[7], p[8]).setColor(c2);
        glow.addVertex(pose, p[3], p[4], p[5]).setColor(c1);
        glow.addVertex(pose, p[0], p[1], p[2]).setColor(c0);
    }

    /** A sphere around the origin with the surface's colours. */
    static void sphere(PoseStack.Pose pose, VertexConsumer strip, float radius, Surface surface) {
        int rows = surface.rows, columns = surface.columns;
        for (int row = 0; row < rows; row++) {
            for (int column = 0; column <= columns; column++) {
                for (int side = 0; side < 2; side++) {
                    int at = surface.index(row + side, column);
                    strip(strip, pose, surface.x[at] * radius, surface.y[at] * radius, surface.z[at] * radius,
                            surface.color[at], column == 0 && side == 0 || column == columns && side == 1);
                }
            }
        }
    }

    /** A sphere of one colour. */
    static void sphere(PoseStack.Pose pose, VertexConsumer strip, float radius, int rows, int columns, int color) {
        for (int row = 0; row < rows; row++) {
            for (int column = 0; column <= columns; column++) {
                float turn = Mth.TWO_PI * column / columns;
                for (int side = 0; side < 2; side++) {
                    float tilt = Mth.PI * (row + side) / rows;
                    strip(strip, pose, radius * Mth.sin(tilt) * Mth.cos(turn), radius * Mth.cos(tilt),
                            radius * Mth.sin(tilt) * Mth.sin(turn), color,
                            column == 0 && side == 0 || column == columns && side == 1);
                }
            }
        }
    }

    /** An open tube up the Y axis from the origin. */
    static void tube(PoseStack.Pose pose, VertexConsumer strip, float bottom, float top, float height, int sides,
                     int color) {
        for (int side = 0; side <= sides; side++) {
            float turn = Mth.TWO_PI * side / sides;
            float x = Mth.cos(turn), z = Mth.sin(turn);
            strip(strip, pose, x * bottom, 0, z * bottom, color, side == 0);
            strip(strip, pose, x * top, height, z * top, color, side == sides);
        }
    }

    /** The colour of a point of a glowing shape; both coordinates run from 0 to 1. */
    @FunctionalInterface
    interface Tint {
        int at(float along, float around);
    }

    /** A glowing open tube up the Y axis from the origin. */
    static void glowTube(PoseStack.Pose pose, VertexConsumer glow, float radius, float height, int steps, int sides,
                         Tint tint) {
        var p = new float[12];
        for (int step = 0; step < steps; step++) {
            float a = step / (float) steps, b = (step + 1) / (float) steps;
            for (int side = 0; side < sides; side++) {
                float s = side / (float) sides, t = (side + 1) / (float) sides;
                point(p, 0, radius, s, height * a);
                point(p, 3, radius, t, height * a);
                point(p, 6, radius, t, height * b);
                point(p, 9, radius, s, height * b);
                glow(glow, pose, p, tint.at(a, s), tint.at(a, t), tint.at(b, t), tint.at(b, s));
            }
        }
    }

    /** A glowing disc around the Y axis. {@code along} runs outwards; {@code slope} lifts it with the radius. */
    static void glowDisc(PoseStack.Pose pose, VertexConsumer glow, float inner, float outer, float slope, int rings,
                         int sides, Tint tint) {
        var p = new float[12];
        for (int ring = 0; ring < rings; ring++) {
            float a = ring / (float) rings, b = (ring + 1) / (float) rings;
            float from = Mth.lerp(a, inner, outer), to = Mth.lerp(b, inner, outer);
            for (int side = 0; side < sides; side++) {
                float s = side / (float) sides, t = (side + 1) / (float) sides;
                point(p, 0, from, s, from * slope);
                point(p, 3, from, t, from * slope);
                point(p, 6, to, t, to * slope);
                point(p, 9, to, s, to * slope);
                glow(glow, pose, p, tint.at(a, s), tint.at(a, t), tint.at(b, t), tint.at(b, s));
            }
        }
    }

    private static void point(float[] p, int at, float radius, float turn, float y) {
        p[at] = radius * Mth.cos(Mth.TWO_PI * turn);
        p[at + 1] = y;
        p[at + 2] = radius * Mth.sin(Mth.TWO_PI * turn);
    }

    /** A glowing tube along a circle around the Y axis, or along a helix when it rises. */
    static void glowCoil(PoseStack.Pose pose, VertexConsumer glow, float radius, float tube, float rise, float turns,
                         int steps, int sides, Tint tint) {
        var p = new float[12];
        for (int step = 0; step < steps; step++) {
            float a = step / (float) steps, b = (step + 1) / (float) steps;
            for (int side = 0; side < sides; side++) {
                float s = side / (float) sides, t = (side + 1) / (float) sides;
                coil(p, 0, radius, tube, rise, turns, a, s);
                coil(p, 3, radius, tube, rise, turns, a, t);
                coil(p, 6, radius, tube, rise, turns, b, t);
                coil(p, 9, radius, tube, rise, turns, b, s);
                glow(glow, pose, p, tint.at(a, s), tint.at(a, t), tint.at(b, t), tint.at(b, s));
            }
        }
    }

    private static void coil(float[] p, int at, float radius, float tube, float rise, float turns, float along,
                             float around) {
        float out = radius + tube * Mth.cos(Mth.TWO_PI * around);
        float turn = Mth.TWO_PI * turns * along;
        p[at] = out * Mth.cos(turn);
        p[at + 1] = rise * along + tube * Mth.sin(Mth.TWO_PI * around);
        p[at + 2] = out * Mth.sin(turn);
    }

    /** A glowing square around the origin, in the XY plane. */
    static void spark(PoseStack.Pose pose, VertexConsumer glow, float x, float y, float z, org.joml.Vector3f right,
                      org.joml.Vector3f up, float size, int color) {
        var p = new float[] {
                x - (right.x + up.x) * size, y - (right.y + up.y) * size, z - (right.z + up.z) * size,
                x + (right.x - up.x) * size, y + (right.y - up.y) * size, z + (right.z - up.z) * size,
                x + (right.x + up.x) * size, y + (right.y + up.y) * size, z + (right.z + up.z) * size,
                x - (right.x - up.x) * size, y - (right.y - up.y) * size, z - (right.z - up.z) * size };
        glow(glow, pose, p, color, color, color, color);
    }

    /** A lit box with a block texture on every face, written as entity quads. */
    static void box(PoseStack.Pose pose, VertexConsumer quads, TextureAtlasSprite sprite, int light, float x0, float y0,
                    float z0, float x1, float y1, float z1) {
        face(pose, quads, sprite, light, 0, 1, 0, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0);
        face(pose, quads, sprite, light, 0, -1, 0, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1);
        face(pose, quads, sprite, light, 0, 0, 1, x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1);
        face(pose, quads, sprite, light, 0, 0, -1, x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0);
        face(pose, quads, sprite, light, 1, 0, 0, x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0);
        face(pose, quads, sprite, light, -1, 0, 0, x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1);
    }

    private static void face(PoseStack.Pose pose, VertexConsumer quads, TextureAtlasSprite sprite, int light, float nx,
                             float ny, float nz, float... p) {
        for (int i = 0; i < 4; i++) {
            quads.addVertex(pose, p[i * 3], p[i * 3 + 1], p[i * 3 + 2]).setColor(-1)
                    .setUv(i < 2 ? sprite.getU0() : sprite.getU1(), i == 0 || i == 3 ? sprite.getV0() : sprite.getV1())
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        }
    }

    static int color(int rgb, float alpha) {
        return ARGB.color(Mth.clamp((int) (alpha * 255), 0, 255), rgb);
    }

    static int mix(float amount, int from, int to) {
        amount = Mth.clamp(amount, 0, 1);
        return ARGB.color(255, Mth.lerpInt(amount, ARGB.red(from), ARGB.red(to)),
                Mth.lerpInt(amount, ARGB.green(from), ARGB.green(to)),
                Mth.lerpInt(amount, ARGB.blue(from), ARGB.blue(to)));
    }
}
