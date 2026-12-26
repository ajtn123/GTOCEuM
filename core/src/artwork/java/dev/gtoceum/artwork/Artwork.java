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

    public static void main(String[] args) throws IOException {
        ImageIO.setUseCache(false);
        var paths = Files.readAllLines(Path.of(args[0]));
        // Recipe layouts ask for full UI textures directly, outside the block and item model graph.
        for (String id : ProgressBars.NAMES) {
            String key = ProgressBars.PREFIX + id;
            if (args.length < 3 || !Files.isRegularFile(Path.of(args[2], key + ".png"))) paths.add(key);
        }
        for (String id : RecipeGlyph.MARKS.keySet()) {
            String key = RecipeGlyph.PREFIX + id;
            if (args.length < 3 || !Files.isRegularFile(Path.of(args[2], key + ".png"))) paths.add(key);
        }
        Path output = Path.of(args[1]);
        Path overrides = args.length >= 3 ? Path.of(args[2]) : null;
        Files.createDirectories(output.getParent());
        int animated = 0, fluids = 0, materials = 0;
        try (var zip = new ZipOutputStream(Files.newOutputStream(output))) {
            for (String key : paths) {
                if (!key.matches("(block|item|entity/equipment|gui/progress_bar|gui/recipe)/[a-z0-9_./-]+") || key.contains(".."))
                    throw new IOException("Invalid sprite key " + key);
                boolean effect = key.startsWith("item/effects/");
                boolean mask = key.startsWith("item/effects/cosmic_base/");
                boolean fluid = key.startsWith("block/fluid/") || key.startsWith("block/fluids/");
                var image = fluid ? FluidArt.sprite(key) : effect ? Effects.sprite(key, mask)
                        : key.startsWith("entity/equipment/") ? Equipment.insulation(key) : paint(key);
                sprite(zip, key, image);
                if (BlockMaterials.supports(key)) {
                    var maps = new BlockMaterials(key, image);
                    if (maps.normals != null) materials += companion(zip, key + "_n", maps.normals, overrides);
                    materials += companion(zip, key + "_s", maps.specular, overrides);
                }
                if (fluid || effect && !mask) {
                    String timing = "{\"animation\":{\"frametime\":" + (fluid ? 2 : 3) + ",\"interpolate\":true}}\n";
                    put(zip, "assets/gtoceum_core/textures/" + key + ".png.mcmeta",
                            timing.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                    if (fluid) fluids++;
                    else animated++;
                }
            }
        }
        System.out.printf("Built %d original sprites including %d animated items and %d fluid sheets, plus %d LabPBR maps%n",
                paths.size(), animated, fluids, materials);
    }

    private static int companion(ZipOutputStream zip, String key, BufferedImage image, Path overrides) throws IOException {
        if (overrides != null && Files.isRegularFile(overrides.resolve(key + ".png"))) return 0;
        sprite(zip, key, image);
        return 1;
    }

    private static void sprite(ZipOutputStream zip, String key, BufferedImage image) throws IOException {
        var png = new ByteArrayOutputStream();
        ImageIO.write(image, "png", png);
        put(zip, "assets/gtoceum_core/textures/" + key + ".png", png.toByteArray());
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
        if (key.startsWith(RecipeGlyph.PREFIX)) return RecipeGlyph.MARKS.get(key.substring(RecipeGlyph.PREFIX.length())).slot();
        if (key.startsWith(ProgressBars.PREFIX)) return ProgressBars.sprite(key.substring(ProgressBars.PREFIX.length()));
        if (key.contains("/arcade/")) return Arcade.paint(key.substring(key.lastIndexOf('/') + 1));
        var image = new BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB);
        var art = new Artwork(image);
        try {
            if (key.startsWith("item/isotopes/")) art.isotope(key.substring("item/isotopes/".length()));
            else if (key.startsWith("item/")) art.part(key.substring(5));
            else if (key.equals("block/basin/laureril_jar_bands")) art.jarBands();
            else if (key.startsWith("block/basin/")) Basins.draw(key.substring(12), art.g);
            else if (key.startsWith("block/parts/")) PartFaces.draw(key.substring(12), art.g);
            else if (key.startsWith(ControllerFaces.PREFIX)) ControllerFaces.draw(key, art.g);
            else if (key.contains("/overlay_")) MachineFaces.draw(key, art.g);
            else if (key.startsWith("block/cover/")) new Covers(art.g).mounted(key.substring(12));
            else if (key.startsWith("block/ae/")) new NetworkIcons(art.g).face(key.substring(9));
            else if (BlockMaterials.terrain(key)) art.grain(key);
            else IndustrialBlocks.draw(key, art.g);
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

    static int mix(int seed) {
        int x = (seed ^ seed >>> 16) * 0x7feb352d;
        x = (x ^ x >>> 15) * 0x846ca68b;
        return x ^ x >>> 16;
    }

    /** Repeated motifs let players distinguish classes and variants even with the same color. */
    private void grain(String key) {
        int color = switch (key) {
            case "block/ender_obsidian" -> 0x224151;
            case "block/reinforced_obsidian" -> 0x332f46;
            case "block/infused_obsidian" -> 0x462f6a;
            case "block/shining_obsidian" -> 0x693e59;
            case "block/star_stone" -> 0xa39764;
            case "block/polished_andesite" -> 0x8c8b89;
            default -> blend(0x948679, hue(floorMod(mix(key.hashCode()), 360) / 360.0, .55, .95), .25);
        };
        int seed = key.hashCode();
        for (int y = 0; y < 32; y++) for (int x = 0; x < 32; x++) {
            int grain = mix(seed + x + y * 41);
            double value = ((grain & 31) - 16) * .008;
            box(blend(color, value > 0 ? LIGHT : DARK, abs(value)), x, y, 1, 1);
        }
    }

    /** A four-texel belt at the top, with separate side and cap regions for the clasps. */
    private void jarBands() {
        int brass = 0xb38856, gold = 0xffe7ac, shadow = 0x543749;
        box(brass, 0, 0, 32, 32);
        box(0xfff5cb, 0, 0, 32, 1);
        box(gold, 0, 1, 32, 1);
        box(shadow, 0, 3, 32, 1);
        for (int x : new int[]{4, 14, 24}) {
            box(shadow, x, 0, 4, 4);
            box(gold, x, 0, 4, 1);
            box(0x77dbdb, x + 1, 1, 2, 2);
        }
        for (int y : new int[]{6, 20}) {
            int h = y == 6 ? 12 : 10;
            box(shadow, 0, y, 10, h);
            box(gold, 0, y, 10, 2);
            box(brass, 1, y + 2, 8, h - 3);
            box(gold, 1, y + 2, 1, h - 4);
            int cy = y + h / 2;
            polygon(0x463659, 1, cy, 5, y + 1, 9, cy, 5, y + h - 1);
            polygon(0x359f9b, 2, cy, 5, y + 3, 8, cy, 5, y + h - 2);
            box(0xb2fff2, 4, cy - 1, 2, 2);
        }
    }

    private void part(String id) {
        if (new Covers(g).draw(id) || new NetworkIcons(g).draw(id) || new Equipment(g).draw(id)
                || new SpaceIcons(g).draw(id) || new Electronics(g).draw(id)) return;
        if (new Workshop(g).draw(id) || new Materials(g).draw(id) || new Optics(g).draw(id)
                || new Specimens(g).draw(id) || new Relics(g).draw(id)) return;
        if (new ProcessParts(g).draw(id) || new Crystals(g).draw(id) || new ExoticMatter(g).draw(id)) return;
        throw new IllegalArgumentException("No item drawing for " + id);
    }
}
