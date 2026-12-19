// SPDX-License-Identifier: MIT
package dev.gtoceum.core.client.effect;

import net.minecraft.util.Mth;

/**
 * The coloured surfaces of the stars and planets, as a colour for each vertex of a sphere. The colours come from
 * noise, so no textures are needed.
 */
enum Surface {
    STAR(48, 96, 3.2F, 0xff7a1500, 0xffd24a05, 0xffff8c1a, 0xffffc040, 0xfffff0a8),
    BLUE_STAR(32, 64, 3.2F, 0xff0a2a8c, 0xff1c62d8, 0xff3fa0ff, 0xff9ad8ff, 0xfff0fbff),
    NEUTRON_STAR(48, 96, 4F, 0xff2a5cc0, 0xff5aa8f0, 0xffa0dcff, 0xffe0f6ff, 0xffffffff),
    NETHER(16, 32, 2.6F, 0xff2a0606, 0xff5c1010, 0xff8a1e14, 0xffc8400e, 0xffffa030),
    OVERWORLD(16, 32, 2F, 0xff0c2c78, 0xff1a52b0, 0xff2f7a34, 0xff5a9a3c, 0xfff4f8ff),
    END(16, 32, 2.6F, 0xff2c2440, 0xff8a8660, 0xffc8c890, 0xffe2e2ac, 0xfff6f6d4);

    final int rows, columns;
    final float[] x, y, z;
    final int[] color;

    Surface(int rows, int columns, float detail, int... colors) {
        this.rows = rows;
        this.columns = columns;
        int size = (rows + 1) * (columns + 1);
        x = new float[size];
        y = new float[size];
        z = new float[size];
        color = new int[size];
        for (int row = 0; row <= rows; row++) {
            for (int column = 0; column <= columns; column++) {
                double tilt = Math.PI * row / rows, turn = 2 * Math.PI * (column % columns) / columns;
                int at = index(row, column);
                x[at] = (float) (Math.sin(tilt) * Math.cos(turn));
                y[at] = (float) Math.cos(tilt);
                z[at] = (float) (Math.sin(tilt) * Math.sin(turn));
                // The middle of the noise is the most common, so it is stretched over all colours.
                float level = Mth.clamp((noise(x[at], y[at], z[at], detail) - 0.5F) * 2.2F + 0.5F, 0, 1) *
                        (colors.length - 1);
                int stop = Math.min((int) level, colors.length - 2);
                color[at] = Shapes.mix(level - stop, colors[stop], colors[stop + 1]);
            }
        }
    }

    int index(int row, int column) {
        return row * (columns + 1) + column;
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
