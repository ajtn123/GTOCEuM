// SPDX-License-Identifier: MIT
package dev.gtoceum.artwork;

import java.awt.Graphics2D;

import static dev.gtoceum.artwork.Artwork.blend;
import static dev.gtoceum.artwork.Artwork.mix;

/** Pale carved stone and contrasting inlays that remain legible under Botania's multiplicative dyes. */
final class Basins extends Icon {
    private enum Trim {
        FLUIX(0x433251, 0x725492, 0x9b76c6, 0xc9abf2, 0xf6e9ff, 0x87e8f7),
        LAURERIL(0x58404a, 0x946437, 0xc58f4c, 0xf1bf69, 0xffefbc, 0x32bfc3),
        TERRASTEEL(0x284e41, 0x387949, 0x60ac59, 0xa4dc69, 0xe7fbac, 0xffd671);

        final int edge, shade, base, light, gleam, gem;

        Trim(int edge, int shade, int base, int light, int gleam, int gem) {
            this.edge = edge;
            this.shade = shade;
            this.base = base;
            this.light = light;
            this.gleam = gleam;
            this.gem = gem;
        }
    }

    private static final int STONE = 0xe1d9c9, SHADOW = 0xa99e9a, CHALK = 0xfffae8;
    private final Trim m;

    private Basins(Graphics2D g, Trim trim) {
        super(g);
        m = trim;
    }

    static void draw(String id, Graphics2D g) {
        Trim metal = switch (id) {
            case "stone" -> null;
            case "fluix_low", "fluix_top" -> Trim.FLUIX;
            case "laureril_low", "laureril_top", "laureril_side" -> Trim.LAURERIL;
            case "terrasteel_side", "terrasteel_top" -> Trim.TERRASTEEL;
            default -> throw new IllegalArgumentException("Unknown basin texture " + id);
        };
        var basin = new Basins(g, metal);
        basin.stone();
        if (metal == null) return;
        if (id.endsWith("_top")) {
            var cap = (Graphics2D) g.create();
            try {
                var rim = new Basins(cap, metal);
                for (int i = 0; i < 4; i++) {
                    rim.rim();
                    cap.rotate(Math.PI / 2, 16, 16);
                }
            } finally {
                cap.dispose();
            }
        } else if (id.endsWith("_low")) basin.low();
        else basin.high();
    }

    private void stone() {
        // Short, low-contrast veins leave room for the catalyst mark on an empty pool's floor.
        for (int y = 0; y < 32; y += 2) for (int x = 0; x < 32; x += 2) {
            int grain = mix(x / 2 + y * 31);
            int vein = (x / 2 + y + ((grain >>> 9) & 3)) % 16;
            double value = (grain & 15) / 22.0;
            int c = blend(STONE, vein < 3 ? SHADOW : CHALK, value * (vein < 3 ? .75 : .52));
            box(c, x, y, 2, 2);
            if ((grain & 64) != 0) box(blend(c, SHADOW, .3), x, y, 2, 1);
        }
    }

    // Botania uses the outer four texels as a lip and the rest as the floor. The large pool
    // model reuses the first eight columns for a wall and an eight-by-eight corner for a post.
    private void rim() {
        box(m.edge, 4, 0, 24, 4);
        box(m.gleam, 4, 0, 24, 1);
        box(m.base, 4, 1, 24, 2);
        box(m.light, 7, 1, 18, 1);
        box(m.edge, 0, 0, 4, 4);
        box(m.gleam, 0, 0, 4, 1);
        box(m.light, 0, 1, 1, 3);
        box(m.gem, 1, 1, 2, 2);
        box(LIGHT, 1, 1, 1, 1);
        box(m.edge, 13, 0, 6, 4);
        box(m.light, 14, 0, 4, 4);
        box(m.gem, 15, 1, 2, 2);
        box(SHADOW, 4, 4, 4, 4);
        box(m.light, 4, 4, 3, 3);
        box(m.shade, 5, 5, 2, 2);
        pair(m.base, 8, 4, 3, 1);
        pair(m.shade, 11, 5, 2, 1);
        box(m.base, 13, 6, 6, 1);
        box(CHALK, 13, 7, 6, 1);
        if (m == Trim.FLUIX) {
            pair(m.shade, 7, 8, 2, 2);
            pair(m.base, 9, 9, 3, 1);
        } else if (m == Trim.TERRASTEEL) {
            pair(m.light, 9, 5, 2, 2);
            pair(m.base, 10, 6, 1, 1);
        } else {
            box(m.gem, 15, 5, 2, 2);
        }
    }

    private void pair(int color, int x, int y, int width, int height) {
        box(color, x, y, width, height);
        box(color, 32 - x - width, y, width, height);
    }

    private void rail(int y, int h) {
        box(m.edge, 0, y, 32, h);
        box(m.base, 0, y + 1, 32, h - 2);
        box(m.gleam, 1, y + 1, 30, 1);
        if (h > 4) box(m.shade, 0, y + h - 2, 32, 1);
        pair(m.edge, 2, y, 4, h);
        pair(m.light, 3, y, 2, h - 1);
        pair(m.gem, 3, y + h / 2 - 1, 2, 2);
    }

    private void low() {
        // The compact pool samples only rows 16–31, with a four-texel base.
        rail(16, 4);
        rail(28, 4);
        box(SHADOW, 0, 20, 32, 1);
        pair(m.shade, 0, 20, 2, 8);
        pair(m.light, 2, 20, 1, 8);
        if (m == Trim.FLUIX) {
            pair(m.edge, 3, 22, 5, 2);
            pair(m.edge, 7, 24, 5, 2);
            pair(0x6581bb, 5, 22, 2, 2);
            pair(m.gem, 8, 24, 3, 1);
            pair(m.light, 9, 20, 1, 2);
        } else {
            pair(m.base, 3, 23, 9, 2);
            pair(m.gleam, 3, 23, 9, 1);
            pair(m.shade, 5, 22, 2, 4);
            pair(m.gem, 5, 23, 2, 2);
        }
        jewel(24, 6);
    }

    private void high() {
        // The floor starts at row 26. A post can show just the first or last eight columns.
        rail(0, 6);
        rail(26, 6);
        box(SHADOW, 0, 6, 32, 2);
        box(CHALK, 0, 25, 32, 1);
        pair(m.edge, 0, 6, 3, 20);
        pair(m.light, 1, 6, 1, 20);
        pair(m.base, 2, 6, 1, 20);
        pair(m.shade, 3, 6, 4, 2);
        pair(m.base, 3, 8, 2, 2);
        pair(m.shade, 3, 24, 4, 2);
        pair(m.base, 3, 22, 2, 2);
        if (m == Trim.TERRASTEEL) {
            // A budding lotus with a pair of leaves arching out towards the corner posts.
            pair(m.shade, 3, 17, 2, 2);
            pair(m.base, 4, 18, 2, 2);
            pair(m.base, 5, 20, 3, 2);
            pair(m.shade, 8, 21, 4, 2);
            pair(m.gem, 5, 11, 2, 2);
            lotus();
        } else {
            pair(m.shade, 3, 14, 6, 4);
            pair(m.light, 3, 14, 6, 2);
            pair(m.gleam, 3, 14, 6, 1);
            pair(m.edge, 4, 13, 4, 6);
            pair(m.gem, 5, 14, 2, 4);
            pair(LIGHT, 5, 14, 1, 2);
            box(m.base, 14, 6, 4, 20);
            box(m.gleam, 15, 6, 2, 20);
            jewel(16, 8);
        }
    }

    private void lotus() {
        String[] petals = {
                "       #", "      #+", "     #++", "     #+g",
                "     #+g", "##   #go", "#+#  #go", "#++#  #o",
                "#+gg# #o", " #+gg##o", " #+ggg##", "  #+ggg#",
                "   ##goo", "     ###", "       g", "       #"
        };
        for (int y = 0; y < petals.length; y++) for (int x = 0; x < 8; x++) {
            int color = switch (petals[y].charAt(x)) {
                case '#' -> m.edge;
                case '+' -> m.gleam;
                case 'g' -> m.light;
                case 'o' -> m.base;
                default -> 0;
            };
            if (color != 0) pair(color, 8 + x, 8 + y, 1, 1);
        }
        box(m.gem, 15, 14, 2, 2);
    }

    /** Laureril has the Source Jar's turquoise cabochon. Fluix has a violet crystal and white fissure. */
    private void jewel(int cy, int radius) {
        for (int y = -radius; y < radius; y++) {
            int r = radius + Math.min(y + 1, -y);
            int left = 16 - r;
            box(m.edge, left, cy + y, 2 * r, 1);
            if (r > 1) box(y < 0 ? m.gleam : m.base, left + 1, cy + y, 2 * r - 2, 1);
            if (r > 2) box(m.shade, left + 2, cy + y, 2 * r - 4, 1);
            if (r <= 3) continue;
            int color = m == Trim.FLUIX ? m.base : m.gem;
            box(y < 0 ? hi(color) : color, left + 3, cy + y, 2 * r - 6, 1);
            box(lo(color), 16, cy + y, r - 3, 1);
        }
        box(m == Trim.FLUIX ? m.gem : 0xbfffee, 15, cy - 2, 2, 3);
        box(LIGHT, 14, cy - 2, 2, 1);
        if (m == Trim.FLUIX) box(LIGHT, 14, cy, 4, 1);
    }
}
