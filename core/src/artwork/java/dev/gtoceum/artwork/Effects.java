// SPDX-License-Identifier: MIT
package dev.gtoceum.artwork;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.image.BufferedImage;

import static dev.gtoceum.artwork.Artwork.*;
import static java.lang.Math.*;

/** Small looping atlas strips using fixed silhouettes and local light, so item outlines stay stable between frames. */
final class Effects {
    private static final int SIZE = 64, FRAMES = 24;
    private static final double TAU = PI * 2;
    private static final int WHITE = 0xf2fcff, SUN = 0xffca68, CYAN = 0x68fcff;
    private static final int[] RINGS = {
            0x4be5be, 0xf49858, 0x768dff, 0xfe5787, 0xade34f, 0xa283ff, 0xf0d350, 0x5fbafd,
            0xe284e3, 0x83ff93, 0xe87153, 0x4bdbec, 0xffaccf, 0xa7adff, 0xffdfa8, 0xcefff4
    };

    static BufferedImage sprite(String key, boolean mask) {
        String name = key.substring(key.lastIndexOf('/') + 1);
        var shape = key.contains("/cosmic") && !name.equals("cosmic_singularity") ? shape(name) : null;
        int variant = name.startsWith("combined_") ? Integer.parseInt(name.substring(name.lastIndexOf('_') + 1)) : -1;
        int frames = mask ? 1 : FRAMES;
        var result = new BufferedImage(SIZE, SIZE * frames, BufferedImage.TYPE_INT_ARGB);
        for (int frame = 0; frame < frames; frame++) {
            double t = TAU * frame / frames;
            for (int y = 0; y < SIZE; y++) for (int x = 0; x < SIZE; x++) {
                int pixel = shape == null
                        ? halo(name, variant, (x - 31.5) / 32, (y - 31.5) / 32, t)
                        : material(shape, mask, x, y, t);
                result.setRGB(x, frame * SIZE + y, pixel);
            }
        }
        return result;
    }

    private static int halo(String name, int variant, double x, double y, double t) {
        double r = hypot(x, y);
        double a = atan2(y, x);
        if (name.startsWith("halo_")) return rim(name, r, a, t);
        double ramp = .5 + .5 * cos(2 * a - t);
        int base = switch (name) {
            case "neutron_coin" -> SUN;
            case "eternity_catalyst" -> 0x5997ff;
            case "infinity_catalyst" -> hue(t / TAU + a / TAU, .55, 1);
            case "spacetime_catalyst" -> 0xa85fff;
            case "cosmic_singularity" -> 0x685dff;
            case "entangled_singularity" -> blend(0x66f1ff, 0xfb73cb, ramp);
            default -> RINGS[variant];
        };
        double halo = exp(-pow((r - .59) / .21, 2)) * (.62 + .38 * ramp);
        double tilted = y + x * .32;
        double orbit = hypot(x * 1.06, tilted * 4.1);
        double streak = exp(-pow((orbit - .88) / .09, 2));
        double core = exp(-pow((r - .5) / .055, 2));
        double arc = abs(r - .73) < .021 && cos(a * 3 - t) > -.46 ? .82 : 0;
        if (r > .97) return 0;
        if (name.equals("neutron_coin") && r < .68) {
            int gold = blend(0x854520, SUN, .45 + .46 * sin(a + t) - y * .24);
            if (r > .62 || r > .53 && r < .57) return opaque(blend(gold, WHITE, ramp * .83));
            if (r > .46) return opaque(blend(gold, 0x471935, .65));
            boolean mark = abs(y) < .29 && (abs(abs(x) - .2) < .046 || abs(x - y * .72) < .047);
            return opaque(mark ? 0xfff8ce : blend(gold, 0x562640, .48));
        }
        if (name.endsWith("_catalyst")) {
            double sector = (a + TAU + PI / 6) % (PI / 3) - PI / 6;
            double hex = r * cos(sector);
            if (hex < .53) {
                double face = .25 + .26 * cos(a * 3) + .23 * sin(t + 3 * (x + y)) - y * .55;
                int color = blend(0x12162e, base, face + .27);
                if (hex > .46) color = blend(base, WHITE, .44 + .44 * ramp);
                if (r < .32 - .2 * abs(sin(a * 3))) color = blend(WHITE, base, .23);
                return opaque(color);
            }
            if (r < .86 && r > .65 && abs(sector) < .09) return opaque(blend(base, WHITE, .66));
        }
        if (variant >= 0) {
            // Four marks around the rim encode the variant even when two palette colors look similar.
            int bit = floorMod((int) round(a * 2 / PI), 4);
            if (r > .76 && r < .91 && cos(4 * a) > .91 && (variant & (1 << bit)) != 0)
                return opaque(blend(base, WHITE, .68));
        }
        if (name.equals("entangled_singularity")) {
            double x1 = x * cos(t) + y * sin(t), y1 = -x * sin(t) + y * cos(t);
            double d = hypot(abs(x1) - .306, y1);
            if (d < .286) {
                int tint = x1 < 0 ? 0x41eafc : 0xfa83d5;
                return opaque(blend(0x101126, tint, pow(d / .282, 3)));
            }
        }
        if (r < .5 && !(streak > .2 && tilted > 0)) {
            double spiral = sin(3 * a - t + 7 * r);
            int color = blend(0x06061b, base, pow(2 * r, 3) * (.47 + .19 * spiral));
            return opaque(blend(color, WHITE, core * .83));
        }
        double energy = max(max(streak, arc), max(core, halo));
        if (energy < .10) return 0;
        return alpha(blend(base, WHITE, max(core, max(streak * .86, arc * .84))), min(1, energy * 1.55));
    }

    /** Keep the material visible. The trefoil sectors distinguish active nuclear items even without color. */
    private static int rim(String name, double r, double a, double t) {
        if (r > .99 || r < .65) return 0;
        int base = switch (name) {
            case "halo_white" -> WHITE;
            case "halo_quantum" -> hue(t / TAU + a / TAU, .71, 1);
            case "halo_cosmic" -> 0x628aff;
            case "halo_chaos" -> 0xcf42f0;
            case "halo_neutron" -> 0xb6d7ef;
            case "halo_star" -> 0xff572c;
            case "halo_infinite" -> 0x7b62f5;
            case "halo_magmatter" -> 0xffac33;
            case "halo_astral" -> blend(0xee595a, 0x31bad5, .5 + .5 * cos(t));
            case "halo_asteroid" -> blend(0xd39632, 0xe6af5b, .5 + .5 * sin(t));
            case "halo_radioactive" -> 0x68f363;
            default -> throw new IllegalArgumentException(name);
        };
        double pulse = .5 + .5 * cos(t * 2 - a * 3);
        double radius = .83 + .025 * sin(3 * a + t);
        double brightness = exp(-pow((r - radius) / .104, 2)) * (.44 + pulse * .49);
        if (name.equals("halo_radioactive")) {
            if (sin(3 * a) > .48 && r >= .77 && r <= .944) brightness = .85 + pulse * .15;
            else brightness *= .55;
        } else if (abs(r - radius) < .026 && cos(2 * a - t) > .15) {
            brightness = 1;
        }
        return brightness < .18 ? 0 : alpha(blend(base, WHITE, brightness * brightness * .64), brightness);
    }

    private static int opaque(int rgb) { return 0xff000000 | rgb; }

    private static int alpha(int rgb, double alpha) {
        return ((int) round(255 * clamp(alpha, 0, 1)) << 24) | rgb;
    }

    private static int material(BufferedImage shape, boolean mask, int x, int y, double t) {
        int pixel = shape.getRGB(x, y);
        if (pixel == 0) return 0;
        double shade = (pixel & 255) / 255.0;
        if (mask) return opaque(blend(0x444444, 0xffffff, shade));
        boolean edge = shape.getRGB(x - 1, y) == 0 || shape.getRGB(x + 1, y) == 0
                || shape.getRGB(x, y - 1) == 0 || shape.getRGB(x, y + 1) == 0;
        double cloud = sin(.115 * x + .195 * y + t) + cos(.217 * x - .085 * y - t) + sin(y * .43 + 1.2 * sin(x * .3));
        int space = blend(0x161544, 0x9353cc, .42 + .22 * cloud);
        space = blend(space, 0x4be2ff, .27 + .27 * sin((x + y) * .18 + t));
        int color = blend(0x080d27, space, .15 + .94 * shade);
        int hash = mix(3571 * x + 661 * y);
        if ((hash & 63) == 1) color = blend(color, WHITE, .64 + .35 * sin(t + (hash & 255)));
        double sweep = pow(max(0, cos(TAU * (x + .75 * y) / 91 - t)), 18);
        if (edge) color = y < 32 ? blend(0x91ceff, WHITE, sweep) : 0x20224a;
        return opaque(blend(color, CYAN, sweep * .34));
    }

    private static void facet(Graphics2D g, int value, int... points) {
        var polygon = new Polygon();
        for (int i = 0; i < points.length; i += 2) polygon.addPoint(points[i], points[i + 1]);
        g.setColor(new Color(value, value, value));
        g.fillPolygon(polygon);
    }

    private static void plate(Graphics2D g, int dy) {
        facet(g, 90, 3, 34 + dy, 39, 16 + dy, 61, 26 + dy, 61, 31 + dy, 26, 49 + dy, 3, 40 + dy);
        facet(g, 206, 3, 34 + dy, 39, 16 + dy, 61, 26 + dy, 26, 44 + dy);
        facet(g, 245, 9, 36 + dy, 44, 18 + dy, 49, 21 + dy, 14, 39 + dy);
    }

    private static BufferedImage shape(String name) {
        var image = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
        var g = image.createGraphics();
        try {
            switch (name) {
                case "ingot" -> {
                    facet(g, 180, 4, 38, 9, 24, 40, 10, 55, 17, 60, 34, 27, 53);
                    facet(g, 255, 9, 24, 40, 10, 55, 17, 26, 32);
                    facet(g, 100, 26, 32, 55, 17, 60, 34, 27, 53);
                }
                case "nugget" -> {
                    facet(g, 140, 12, 36, 19, 20, 39, 14, 50, 25, 49, 43, 26, 51);
                    facet(g, 250, 19, 20, 39, 14, 50, 25, 29, 32);
                    facet(g, 88, 29, 32, 50, 25, 49, 43, 26, 51);
                }
                case "plate" -> plate(g, 0);
                case "plate_double" -> { plate(g, 6); plate(g, -5); }
                case "foil" -> {
                    facet(g, 200, 6, 12, 45, 6, 58, 17, 52, 48, 19, 57, 10, 47);
                    facet(g, 90, 6, 12, 20, 23, 19, 57, 10, 47);
                    facet(g, 255, 6, 12, 45, 6, 58, 17, 20, 23);
                    facet(g, 158, 37, 51, 52, 35, 52, 48);
                }
                case "rod", "rod_long" -> {
                    int offset = name.equals("rod") ? 9 : 0;
                    g.translate(32, 32);
                    g.rotate(-PI / 4);
                    g.setColor(Color.GRAY);
                    g.fillRoundRect(-35 + offset, -6, 70 - 2 * offset, 12, 7, 7);
                    g.setColor(Color.WHITE);
                    g.fillRoundRect(-34 + offset, -5, 67 - 2 * offset, 5, 4, 4);
                }
                case "wire_fine" -> {
                    for (int i = 0; i < 3; i++) {
                        g.setColor(new Color(100 + 66 * i, 100 + 66 * i, 100 + 66 * i));
                        g.setStroke(new java.awt.BasicStroke(3.6f));
                        g.drawOval(8 + 3 * i, 10 + 4 * i, 39, 34);
                    }
                    g.drawLine(41, 46, 58, 56);
                }
                case "dust", "dust_small", "dust_tiny" -> {
                    double scale = name.equals("dust") ? 1 : name.equals("dust_small") ? .75 : .52;
                    g.translate(32, 36);
                    g.scale(scale, scale);
                    facet(g, 85, -28, 10, -16, -3, -6, -15, 8, -18, 26, 6, 20, 15, -9, 17);
                    for (int i = 0; i < 104; i++) {
                        int hash = mix(i + 2763);
                        int x = floorMod(hash, 46) - 23;
                        int y = floorMod(hash >> 9, 19) - 20 + abs(x);
                        int v = 90 + (hash >> 18 & 127);
                        g.setColor(new Color(v, v, v));
                        g.fillRect(x - 3, y - 3, 6, 6);
                    }
                }
                default -> throw new IllegalArgumentException("Unknown cosmic form " + name);
            }
        } finally {
            g.dispose();
        }
        return image;
    }
}
