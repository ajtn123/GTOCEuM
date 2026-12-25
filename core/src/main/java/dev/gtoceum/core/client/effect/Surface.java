// SPDX-License-Identifier: MIT
package dev.gtoceum.core.client.effect;

import net.minecraft.util.Mth;

/** Spherical coordinates and the two lighting states of each sample, shared by every machine. */
enum Surface {
    STAR(Pattern.CELLS, 48, 96, 3.2F, 0x701402, 0xc33c08, 0xff8117, 0xffbf3c, 0xfff2ac),
    BLUE_STAR(Pattern.CELLS, 36, 72, 3.2F, 0x121457, 0x1d46bd, 0x318cfc, 0x79dfff, 0xf0fbff),
    NEUTRON_STAR(Pattern.BANDS, 48, 96, 4, 0x373096, 0x246ad0, 0x72d8ff, 0xcbf3ff, 0xffffff),
    NETHER(Pattern.LAVA, 24, 48, 2.6F, 0x1d1028, 0x52192b, 0x99251b, 0xfb6218, 0xffd05a),
    OVERWORLD(Pattern.SEA, 24, 48, 2, 0x112b69, 0x1b76bf, 0x2f7636, 0x93b84a, 0xf4f8ff),
    END(Pattern.ISLANDS, 24, 48, 2.6F, 0x150d31, 0x4c2672, 0x99865c, 0xdace88, 0xfff5c8);

    private enum Pattern { CELLS, BANDS, LAVA, SEA, ISLANDS }

    final int rows, columns;
    final float[] x, y, z;
    private final int[] base, lit;
    private final float[] pulseX, pulseZ;
    private final boolean planet;

    Surface(Pattern pattern, int rows, int columns, float detail, int... colors) {
        this.rows = rows;
        this.columns = columns;
        int size = (rows + 1) * (columns + 1);
        x = new float[size];
        y = new float[size];
        z = new float[size];
        base = new int[size];
        lit = new int[size];
        planet = pattern != Pattern.CELLS && pattern != Pattern.BANDS;
        pulseX = planet ? x : new float[size];
        pulseZ = planet ? z : new float[size];
        for (int row = 0; row <= rows; row++) {
            double tilt = Math.PI * row / rows;
            double width = row == rows ? 0 : Math.sin(tilt);
            for (int column = 0; column <= columns; column++) {
                double turn = 2 * Math.PI * (column % columns) / columns;
                int at = index(row, column);
                x[at] = (float) (width * Math.cos(turn));
                y[at] = (float) Math.cos(tilt);
                z[at] = (float) (width * Math.sin(turn));
                paint(pattern, at, detail, colors);
            }
        }
    }

    int index(int row, int column) {
        return row * (columns + 1) + column;
    }

    private void paint(Pattern pattern, int at, float detail, int[] colors) {
        float u = x[at], v = y[at], w = z[at];
        float terrain = noise(u, v, w, detail);
        float grain = noise(w, u, v, detail * 3);
        float band = Mth.sin(v * 21 + (terrain - 0.5F) * 11);
        float fault = Math.abs(terrain + grain * 0.14F - 0.55F);
        if (!planet) {
            // Hot cell boundaries and a travelling wave. The phase is continuous across the longitude seam.
            float arc = 1 - Mth.clamp(fault * 14, 0, 1);
            float level = (terrain - 0.5F) * 1.7F + (grain - 0.5F) * 0.95F + 0.43F;
            if (pattern == Pattern.BANDS) level = 0.53F + level * 0.38F + band * 0.18F;
            base[at] = ramp(colors, level - 0.13F);
            lit[at] = ramp(colors, level + 0.08F + arc * arc * 0.54F);
            float angle = terrain * 15 + u * 4 - w * 3 + grain * 5;
            pulseX[at] = Mth.cos(angle);
            pulseZ[at] = Mth.sin(angle);
            return;
        }
        switch (pattern) {
            case SEA -> {
                float coast = terrain + (grain - 0.5F) * 0.2F;
                int ground = coast < 0.5F ? Shapes.mix(6 * (coast - 0.32F), colors[0], colors[1]) :
                        Shapes.mix((coast - 0.5F) * 5, colors[2], colors[3]);
                float ice = (Math.abs(v) + grain * 0.2F - 0.92F) * 8;
                float cloud = (grain - 0.60F + band * 0.09F) * 4;
                lit[at] = Shapes.mix(Math.max(ice, cloud), ground, colors[4]);
                base[at] = Shapes.mix(0.19F, 0x060e25, lit[at]);
            }
            case LAVA -> {
                float lava = 1 - Mth.clamp(fault * 17, 0, 1);
                int rock = ramp(colors, (grain - 0.25F) * 0.9F);
                lit[at] = Shapes.mix(lava, rock, colors[4]);
                base[at] = Shapes.mix(lava * lava, 0x200e1c, 0xff7512);
            }
            case ISLANDS -> {
                float island = Mth.clamp((terrain + grain * 0.22F - 0.53F) * 8, 0, 1);
                lit[at] = ramp(colors, island * 0.72F + grain * 0.28F);
                base[at] = Shapes.mix(island, 0x351658, 0x454059);
            }
        }
    }

    /** Planet illumination follows the central star. Stars modulate the temperature instead. */
    int tint(int at, float sin, float cos) {
        float dot = pulseX[at] * sin + pulseZ[at] * cos;
        float amount = planet ? Mth.clamp(0.47F - 0.9F * dot, 0, 1) : 0.5F + 0.5F * dot;
        return Shapes.mix(smooth(amount), base[at], lit[at]);
    }

    private static int ramp(int[] colors, float t) {
        float p = Mth.clamp(t, 0, 1) * (colors.length - 1);
        int stop = Math.min((int) p, colors.length - 2);
        return Shapes.mix(p - stop, colors[stop], colors[stop + 1]);
    }

    private float noise(float x, float y, float z, float detail) {
        float sum = 0, weight = 0.5F;
        for (int octave = 0; octave < 4; octave++) {
            sum += weight * value(x * detail + 31, y * detail + 57, z * detail + 83);
            weight /= 2;
            detail *= 2;
        }
        return sum / 0.9375F;
    }

    private float value(float x, float y, float z) {
        int bx = Mth.floor(x), by = Mth.floor(y), bz = Mth.floor(z);
        float fx = smooth(x - bx), fy = smooth(y - by), fz = smooth(z - bz);
        return (float) Mth.lerp3(fx, fy, fz, corner(bx, by, bz), corner(bx + 1, by, bz), corner(bx, by + 1, bz),
                corner(bx + 1, by + 1, bz), corner(bx, by, bz + 1), corner(bx + 1, by, bz + 1),
                corner(bx, by + 1, bz + 1), corner(bx + 1, by + 1, bz + 1));
    }

    private static float smooth(float t) {
        return t * t * (3 - 2 * t);
    }

    private float corner(int x, int y, int z) {
        int hash = x * 374761393 + y * 668265263 + z * 1274126177 + ordinal() * 69069;
        hash = (hash ^ hash >>> 13) * 1274126177;
        return ((hash ^ hash >>> 16) & 0xffff) / 65535F;
    }
}
