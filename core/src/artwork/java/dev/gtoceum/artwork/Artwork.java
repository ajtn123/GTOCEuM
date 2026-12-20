// SPDX-License-Identifier: MIT
package dev.gtoceum.artwork;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static java.lang.Math.*;

/** Build-time art only. No desktop classes, source images, custom shaders or procedural work in the game. */
public final class Artwork {
    private static final int STEEL = 0x728995;
    private static final int DARK = 0x162432;
    private static final int EDGE = 0x0a131d;
    private static final int LIGHT = 0xdaf6ff;
    private static final double TAU = PI * 2;

    public static void main(String[] args) throws IOException {
        ImageIO.setUseCache(false);
        var paths = Files.readAllLines(Path.of(args[0]));
        Path output = Path.of(args[1]);
        Files.createDirectories(output.getParent());
        int animated = 0;
        try (var zip = new ZipOutputStream(Files.newOutputStream(output))) {
            for (String key : paths) {
                if (!key.matches("(block|item)/[a-z0-9_./-]+") || key.contains(".."))
                    throw new IOException("Invalid sprite key " + key);
                boolean effect = key.startsWith("item/effects/");
                boolean mask = key.startsWith("item/effects/cosmic_base/");
                var image = effect ? Effects.sprite(key, mask) : paint(key);
                var png = new ByteArrayOutputStream();
                ImageIO.write(image, "png", png);
                var file = "assets/gtoceum_core/textures/" + key + ".png";
                put(zip, file, png.toByteArray());
                if (effect && !mask) {
                    put(zip, file + ".mcmeta", "{\"animation\":{\"frametime\":3,\"interpolate\":true}}\n"
                            .getBytes(java.nio.charset.StandardCharsets.UTF_8));
                    animated++;
                }
            }
        }
        System.out.printf("Built %d original pack sprites including %d animated items%n", paths.size(), animated);
    }

    private static void put(ZipOutputStream zip, String name, byte[] data) throws IOException {
        var entry = new ZipEntry(name);
        entry.setTime(0);
        zip.putNextEntry(entry);
        zip.write(data);
        zip.closeEntry();
    }

    static int blend(int a, int b, double factor) {
        double f = clamp(factor, 0, 1);
        int value = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            int start = a >> shift & 255;
            int end = b >> shift & 255;
            value |= (int) round(start + (end - start) * f) << shift;
        }
        return value;
    }

    static int hue(double t, double saturation, double value) {
        return Color.HSBtoRGB((float) t, (float) saturation, (float) value) & 0xffffff;
    }

    private static BufferedImage paint(String key) {
        if (key.contains("/arcade/")) return Arcade.paint(key.substring(key.lastIndexOf('/') + 1));
        var image = new BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB);
        var art = new Artwork(image);
        try {
            if (key.startsWith("item/isotopes/")) art.isotope(key.substring("item/isotopes/".length()));
            else if (key.startsWith("item/")) art.part(key.substring(5));
            else if (key.startsWith("block/basin/")) art.basin(key.substring(12));
            else if (key.contains("/overlay_")) art.overlay(key);
            else art.panel(key);
        } finally {
            art.g.dispose();
        }
        return image;
    }

    private final Graphics2D g;

    private Artwork(BufferedImage image) {
        g = image.createGraphics();
    }

    private void box(int rgb, int x, int y, int w, int h) {
        g.setColor(new Color(rgb));
        g.fillRect(x, y, w, h);
    }

    private void circle(int rgb, int x, int y, int r) {
        g.setColor(new Color(rgb));
        g.fillOval(x - r, y - r, r * 2, r * 2);
    }

    private void polygon(int rgb, int... points) {
        var shape = new Polygon();
        for (int i = 0; i < points.length; i += 2) shape.addPoint(points[i], points[i + 1]);
        g.setColor(new Color(rgb));
        g.fillPolygon(shape);
    }

    private void frame(int x, int y, int w, int h, int color) {
        box(EDGE, x, y, w, h);
        box(blend(color, LIGHT, .35), x + 1, y + 1, w - 2, h - 2);
        box(blend(color, DARK, .65), x + 2, y + 2, w - 3, h - 3);
        box(color, x + 2, y + 2, w - 4, h - 4);
    }

    /** The neutral hardware uses its own layer, so a dark isotope cannot hide the rod ends or alignment marks. */
    private void isotope(String name) {
        boolean hardware = name.endsWith("_frame");
        if (hardware) name = name.substring(0, name.length() - 6);
        if (name.equals("breeder_rod")) {
            g.rotate(-PI / 4, 16, 16);
            if (!hardware) {
                box(0x454545, 3, 12, 26, 8);
                box(0xeeeeee, 4, 13, 24, 5);
                box(0xffffff, 4, 13, 24, 2);
            } else {
                for (int x : new int[]{2, 24}) {
                    frame(x, 11, 6, 10, STEEL);
                    box(LIGHT, x + 1, 12, 4, 3);
                }
                box(0x94bfca, 8, 12, 16, 1);
                box(0x57818f, 8, 19, 16, 1);
            }
            return;
        }
        if (!hardware) {
            circle(0x737373, 16, 16, 9);
            circle(0xfefefe, 16, 15, 8);
            circle(0xffffff, 14, 13, 3);
            return;
        }
        int frame = switch (name) {
            case "beryllium_target" -> 0x87dfca;
            case "stainless_steel_target" -> 0xbfd4e2;
            case "zirconium_carbide_target" -> 0xf3af6d;
            case "particle_source" -> 0xf9d357;
            default -> throw new IllegalArgumentException(name);
        };
        if (name.equals("beryllium_target")) {
            polygon(EDGE, 5, 10, 16, 3, 27, 10, 27, 22, 16, 29, 5, 22);
            polygon(frame, 7, 11, 16, 5, 25, 11, 25, 21, 16, 27, 7, 21);
        } else if (name.equals("stainless_steel_target")) {
            frame(6, 6, 20, 20, frame);
        } else if (name.equals("zirconium_carbide_target")) {
            polygon(EDGE, 16, 2, 30, 16, 16, 30, 2, 16);
            polygon(frame, 16, 4, 28, 16, 16, 28, 4, 16);
        } else {
            circle(EDGE, 16, 16, 11);
            circle(frame, 16, 16, 10);
            box(DARK, 3, 13, 26, 6);
            box(LIGHT, 4, 14, 24, 2);
        }
        circle(DARK, 16, 16, 8);
        g.setComposite(java.awt.AlphaComposite.Clear);
        g.fillOval(10, 10, 12, 12);
    }

    private int accent(String id) {
        if (id.contains("black")) return 0x647789;
        if (id.contains("white")) return 0xe1e8f7;
        if (id.contains("red_") || id.contains("fire") || id.contains("hot_")) return 0xec5446;
        if (id.contains("cyan") || id.contains("optical")) return 0x5aebdd;
        if (id.contains("blue") || id.contains("water") || id.contains("cooler")) return 0x438de3;
        if (id.contains("green") || id.contains("bio") || id.contains("living")) return 0x66d991;
        if (id.contains("gold") || id.contains("yellow") || id.contains("solar")) return 0xffcf63;
        if (id.contains("cosmic") || id.contains("purple")) return 0xac8cff;
        if (id.contains("exotic") || id.contains("pink")) return 0xf47ac3;
        if (id.contains("supracausal") || id.contains("orange")) return 0xff8e4b;
        return hue(floorMod(mix(id.hashCode()), 360) / 360.0, .55, .95);
    }

    static int mix(int seed) {
        int x = (seed ^ seed >>> 16) * 0x7feb352d;
        x = (x ^ x >>> 15) * 0x846ca68b;
        return x ^ x >>> 16;
    }

    /** Repeated motifs let players distinguish classes and variants even with the same color. */
    private void stamp(String key, int x, int y, int color) {
        int bits = mix(key.hashCode());
        for (int i = 0; i < 9; i++) {
            if (i != 4 && (bits & 1 << i) == 0) continue;
            box(color, x + i % 3 * 3, y + i / 3 * 3, 2, 2);
        }
    }

    private void panel(String key) {
        boolean bloom = key.endsWith("_bloom") || key.endsWith("_emissive") || key.endsWith("_glow");
        String base = key.replaceFirst("_(bloom|emissive|glow|active)$", "");
        int accent = accent(base.replaceFirst("_(still|flowing|flow)$", ""));
        int skin = blend(STEEL, accent, .32);
        if (base.contains("glass") || base.contains("transparent")) {
            for (int edge : new int[]{0, 30}) {
                box(skin, edge, 0, 2, 32);
                box(skin, 0, edge, 32, 2);
            }
            for (int i = 0; i < 5; i++) {
                box(LIGHT, i + 4, 9 - i, 2, 1);
                box(blend(LIGHT, skin, .4), i + 23, 27 - i, 2, 1);
            }
            return;
        }
        if (base.contains("/stone/") || base.contains("/sand/") || base.contains("/fluid/") || base.contains("/fluids/")) {
            boolean fluid = base.contains("/fluid/") || base.contains("/fluids/");
            int color = fluid ? accent : blend(0x948679, accent, .25);
            int seed = base.hashCode();
            for (int y = 0; y < 32; y++) for (int x = 0; x < 32; x++) {
                int grain = mix(seed + x + y * 41);
                double wave = fluid ? sin(TAU * y / 16 + sin(TAU * x / 32)) : 0;
                double value = wave * .13 + ((grain & 31) - 16) * .008;
                box(blend(color, value > 0 ? LIGHT : DARK, abs(value)), x, y, 1, 1);
            }
            return;
        }
        boolean coil = base.contains("coil");
        if (!bloom) {
            frame(0, 0, 32, 32, skin);
            for (int x : new int[]{3, 26}) for (int y : new int[]{3, 26}) {
                box(DARK, x, y, 3, 3);
                box(STEEL, x, y, 2, 2);
                box(LIGHT, x, y, 1, 1);
            }
            frame(5, 6, 22, 20, blend(skin, DARK, .27));
            if (coil) {
                for (int y = 8; y <= 22; y += 4) {
                    box(DARK, 6, y, 20, 4);
                    box(blend(0xc88347, accent, .25), 7, y, 18, 3);
                    box(0xffdaa0, 8, y, 15, 1);
                }
            } else if (base.contains("vent") || base.contains("filter") || base.contains("cooling")) {
                for (int y = 9; y <= 22; y += 3) {
                    box(EDGE, 8, y, 16, 2);
                    box(skin, 8, y + 2, 16, 1);
                }
            } else {
                frame(9, 9, 14, 14, blend(skin, DARK, .64));
                stamp(base, 12, 12, blend(skin, LIGHT, .38));
            }
        }
        int signal = bloom ? blend(accent, 0xffffff, .48) : accent;
        if (coil && bloom) {
            for (int y = 9; y <= 22; y += 4) box(0xffc257, 7, y, 18, 2);
        } else {
            box(signal, 8, 3, 16, 1);
            box(signal, 8, 28, 16, 1);
            if (bloom) stamp(base, 12, 12, signal);
        }
    }

    /** Pale stone with metal bands. Dyes multiply these colors, so they stay light. */
    private void basin(String id) {
        for (int y = 0; y < 32; y++) for (int x = 0; x < 32; x++) {
            int grain = mix(x / 2 + y / 2 * 97 + 1709) & 31;
            box(blend(0xd3cfc3, grain > 15 ? 0xf2efe6 : 0xa9a498, abs(grain - 16) / 30.0), x, y, 1, 1);
        }
        if (id.equals("stone")) return;
        int metal = id.startsWith("laureril") ? 0xf5e2b3 : id.startsWith("fluix") ? 0x9a7fd1 : 0x6fd07a;
        if (id.endsWith("_top")) {
            band(metal, 0, 32);
        } else {
            boolean low = id.endsWith("_low"); // Only the lower half shows on an eight pixel high wall.
            band(metal, low ? 16 : 0, low ? 4 : 6);
            band(metal, low ? 28 : 26, low ? 4 : 6);
            for (int x = 7; x < 32; x += 16) box(blend(metal, DARK, .25), x, low ? 22 : 13, 2, low ? 4 : 6);
        }
    }

    private void band(int metal, int y, int height) {
        box(blend(metal, DARK, .35), 0, y, 32, height);
        box(metal, 0, y + 1, 32, height - 2);
        box(blend(metal, 0xffffff, .5), 0, y + 1, 32, 1);
        for (int x = 3; x < 32; x += 8) box(blend(metal, DARK, .3), x, y + height / 2, 2, 1);
    }

    private void overlay(String key) {
        String id = key.substring(0, key.lastIndexOf('/'));
        int color = accent(id);
        boolean front = key.contains("overlay_front");
        boolean active = key.contains("_active");
        boolean paused = key.contains("_paused");
        boolean glow = key.endsWith("_emissive");
        int lamp = active ? 0x68ffb4 : paused ? 0xffac4f : blend(color, DARK, .58);
        if (!glow && front) {
            frame(3, 3, 26, 26, STEEL);
            frame(6, 6, 20, 15, DARK);
            stamp(id, 12, 9, active ? color : blend(color, STEEL, .27));
            box(DARK, 7, 23, 18, 3);
            for (int x = 7; x < 18; x += 3) box(color, x, 23, 2, 2);
        } else if (!glow) {
            frame(6, 8, 20, 16, blend(STEEL, DARK, .32));
            for (int y = 11; y < 22; y += 3) box(DARK, 9, y, 14, 2);
        }
        if (front) {
            box(lamp, 20, 23, 4, 2);
            if (active && glow) stamp(id, 12, 9, color);
        } else box(lamp, 19, 9, 4, 1);
    }

    private void part(String id) {
        int color = accent(id);
        int dark = blend(DARK, color, .32);
        int bright = blend(color, LIGHT, .53);
        if (id.contains("wafer") || id.contains("disc") || id.contains("coin") || id.contains("disk")) {
            circle(EDGE, 16, 16, 14);
            circle(bright, 16, 16, 13);
            circle(dark, 16, 16, 11);
            if (id.contains("wafer")) {
                for (int i = 0; i < 4; i++) {
                    box(color, 9 + 4 * i, 8, 1, 16);
                    box(color, 8, 9 + 4 * i, 16, 1);
                }
            } else {
                circle(color, 16, 16, 8);
                circle(DARK, 16, 16, 4);
                circle(STEEL, 16, 16, 2);
            }
            return;
        }
        if (id.contains("circuit") || id.contains("chip") || id.contains("_processor") ||
                id.contains("_computer") || id.endsWith("_assembly") || id.endsWith("_mainframe") ||
                id.contains("component") || id.contains("module") || id.contains("_smd") || id.startsWith("smd_")) {
            boolean board = id.contains("board");
            boolean mainframe = id.endsWith("_mainframe");
            int n = mainframe ? 4 : id.endsWith("_computer") ? 3 : id.endsWith("_assembly") ? 2 : 1;
            int top = n >= 3 || board ? 3 : 6;
            for (int x = 6; x < 27; x += 4) box(0xffce7d, x, top - 2, 2, 36 - 2 * top);
            frame(3, top, 26, 32 - top * 2, dark);
            for (int y = top + 4; y <= 26 - top; y += 4) {
                box(color, 5, y, 22, 1);
                box(bright, 6, y, 2, 2);
            }
            if (board) {
                for (int x = 9; x < 27; x += 5) box(color, x, 6, 1, 20);
                stamp(id, 12, 12, 0xffd685);
            } else if (n == 1) {
                frame(10, 9, 14, 14, DARK);
                stamp(id, 13, 12, bright);
            } else {
                for (int i = 0; i < n; i++) {
                    int x = 7 + i % 2 * 10, y = (n == 2 ? 12 : 7) + i / 2 * 10;
                    frame(x, y, 8, 8, DARK);
                    box(bright, x + 2, y + 2, 4, 1);
                }
            }
            return;
        }
        if (id.contains("essence") || id.contains("cell") || id.contains("battery") ||
                id.contains("tube") || id.contains("rod") || id.contains("tank") || id.contains("sample")) {
            boolean vial = id.contains("essence") || id.contains("sample");
            int x = vial ? 10 : 7;
            frame(x + 2, 1, 28 - 2 * x, 5, STEEL);
            frame(x, 5, 32 - x * 2, 24, STEEL);
            frame(x + 2, 8, 28 - x * 2, 17, DARK);
            for (int y = 11; y < 23; y++) box(blend(color, dark, (y - 11) / 16.0), x + 4, y, 24 - x * 2, 1);
            box(bright, x + 3, 9, 2, 12);
            if (!vial) {
                for (int y = 12; y <= 22; y += 4) box(DARK, 16, y, 6, 2);
            }
            return;
        }
        if (id.contains("crystal") || id.contains("shard") || id.contains("gem") || id.contains("jewel")
                || id.contains("lens") || id.contains("diamond")) {
            polygon(EDGE, 2, 12, 9, 3, 23, 3, 30, 12, 16, 30);
            polygon(color, 4, 12, 10, 5, 22, 5, 28, 12, 16, 27);
            polygon(bright, 4, 12, 10, 5, 16, 5, 11, 12, 16, 27);
            polygon(dark, 20, 12, 28, 12, 16, 27);
            polygon(LIGHT, 11, 12, 16, 5, 20, 12);
            return;
        }
        if (id.contains("singularity") || id.contains("particle") || id.contains("matter")
                || id.contains("nucleus") || id.endsWith("core") || id.contains("sphere")) {
            circle(EDGE, 16, 16, 13);
            circle(color, 16, 16, 12);
            circle(dark, 16, 16, 10);
            circle(DARK, 17, 15, 8);
            circle(bright, 12, 10, 3);
            polygon(color, 1, 20, 13, 19, 31, 10, 29, 15, 18, 21, 4, 23);
            box(LIGHT, 6, 20, 6, 1);
            return;
        }
        if (id.contains("book") || id.contains("card") || id.contains("print") || id.contains("data")
                || id.contains("pattern") || id.contains("template")) {
            frame(6, 2, 20, 28, dark);
            box(bright, 9, 6, 14, 9);
            for (int y = 18; y <= 24; y += 3) box(color, 9, y, 12 - (y - 18), 1);
            stamp(id, 12, 6, DARK);
            return;
        }
        if (id.contains("dust") || id.contains("powder") || id.contains("algae") || id.contains("flake")) {
            for (int i = 0; i < 44; i++) {
                int r = mix(id.hashCode() + i);
                int x = 4 + floorMod(r, 24), y = 18 + abs(16 - x) / 2 - floorMod(r >> 8, 12);
                box(EDGE, x - 2, y - 1, 5, 5);
                box(blend(color, LIGHT, (r & 31) / 50.0), x - 1, y, 3, 3);
            }
            return;
        }
        if (id.contains("wand") || id.contains("stick") || id.contains("knife") || id.contains("screwdriver")) {
            polygon(EDGE, 1, 26, 21, 6, 26, 11, 6, 31);
            polygon(STEEL, 3, 26, 21, 8, 24, 11, 6, 29);
            circle(DARK, 23, 9, 7);
            circle(color, 23, 9, 5);
            box(bright, 21, 5, 3, 3);
            return;
        }
        // Machined housings with a stamped part number. A silhouette and socket pattern distinguish related parts.
        polygon(EDGE, 3, 10, 10, 3, 22, 3, 29, 10, 29, 22, 22, 29, 10, 29, 3, 22);
        polygon(STEEL, 5, 11, 11, 5, 21, 5, 27, 11, 27, 21, 21, 27, 11, 27, 5, 21);
        box(LIGHT, 11, 5, 10, 1);
        frame(8, 8, 16, 16, dark);
        stamp(id, 12, 12, bright);
        box(color, 4, 13, 3, 6);
        box(color, 25, 13, 3, 6);
    }
}
