// SPDX-License-Identifier: MIT
package dev.gtoceum.artwork;

import javax.imageio.ImageIO;
import java.io.IOException;
import java.nio.IntBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.TreeSet;
import java.util.zip.ZipFile;

/** Checks the packaged PNGs without Minecraft, native libraries or a graphics device. */
public final class CheckArtwork {
    private static final String ROOT = "assets/gtoceum_core/textures/";

    public static void main(String[] args) throws IOException {
        ImageIO.setUseCache(false);
        var drawings = new HashMap<IntBuffer, String>();
        var small = new HashMap<IntBuffer, String>();
        var families = new TreeSet<String>();
        var fluidFrames = new HashSet<IntBuffer>();
        int surfaces = 0, lights = 0;
        int icons = 0, layers = 0, masks = 0, animations = 0, parts = 0, fronts = 0;
        try (var zip = new ZipFile(args[0])) {
            var entries = zip.entries();
            while (entries.hasMoreElements()) {
                String path = entries.nextElement().getName();
                if (!path.startsWith(ROOT) || !path.endsWith(".png")) continue;
                String key = path.substring(ROOT.length(), path.length() - 4);
                if (key.endsWith("_n") || key.endsWith("_s")) {
                    String source = key.substring(0, key.length() - 2);
                    if (!BlockMaterials.supports(source) || zip.getEntry(ROOT + source + ".png") == null
                            || key.endsWith("_n") && BlockMaterials.light(source))
                        throw new IOException("Orphaned material map " + key);
                    continue;
                }
                if (key.startsWith(RecipeGlyph.PREFIX)) {
                    if (!RecipeGlyph.MARKS.containsKey(key.substring(RecipeGlyph.PREFIX.length())))
                        throw new IOException("Unknown recipe mark " + key);
                    continue;
                }
                if (key.startsWith(ProgressBars.PREFIX)) {
                    String id = key.substring(ProgressBars.PREFIX.length());
                    if (!ProgressBars.NAMES.contains(id)) throw new IOException("Unknown progress bar " + key);
                    continue;
                }
                if (key.startsWith("block/fluid/") || key.startsWith("block/fluids/")) {
                    checkAnimation(zip, key, 32, FluidArt.FRAMES, fluidFrames);
                    animations++;
                    continue;
                }
                if (key.startsWith("item/effects/") && !key.startsWith("item/effects/cosmic_base/")) {
                    checkAnimation(zip, key, Effects.SIZE, Effects.FRAMES, null);
                    animations++;
                    continue;
                }
                int width = key.startsWith("entity/equipment/") || key.startsWith("item/effects/") ? 64 : 32;
                int height = key.startsWith("entity/equipment/") ? 32 : width;
                int[] pixels = read(zip, key, args[1], width, height);
                if (BlockMaterials.supports(key)) {
                    boolean lit = BlockMaterials.light(key);
                    checkSurface(zip, key, args[1], pixels, lit);
                    if (lit) lights++;
                    else surfaces++;
                }
                String previous = drawings.putIfAbsent(IntBuffer.wrap(pixels), key);
                // Isotope frames and payloads are composed with a material tint at runtime.
                if (previous != null && !(key.startsWith("item/isotopes/") && previous.startsWith("item/isotopes/")))
                    throw new IOException(key + " duplicates " + previous);
                if (key.startsWith("item/")) icons++;
                boolean part = key.startsWith("block/parts/");
                if (part) parts++;
                boolean controller = key.startsWith(ControllerFaces.PREFIX);
                if (controller && key.endsWith("/overlay_front")) fronts++;
                if (part || controller || key.startsWith("block/ae/") || key.startsWith("block/cover/")
                        || (key.startsWith("item/") && !key.startsWith("item/arcade/") &&
                        !key.startsWith("item/isotopes/") && !key.startsWith("item/effects/")))
                    checkSmall(key, pixels, small);
                boolean overlay = key.contains("/overlay_");
                boolean bloom = key.endsWith("_bloom");
                boolean emissive = overlay && key.endsWith("_emissive");
                if (overlay) {
                    layers++;
                    families.add(key.substring(0, key.lastIndexOf('/') + 1));
                }
                int[] base = null;
                if (key.startsWith("block/parts/signal/")) {
                    masks++;
                    base = read(zip, key.replace("/signal/", "/"), args[1], width, height);
                } else if (emissive || bloom) {
                    masks++;
                    String suffix = bloom ? "_bloom" : "_emissive";
                    base = read(zip, key.substring(0, key.length() - suffix.length()), args[1], width, height);
                }
                // A 16 px preview may sample any one of the four positions in each 2x2 cell.
                int samples = 0;
                for (int i = 0; i < pixels.length; i++) {
                    int color = pixels[i];
                    if ((color >>> 24) == 0) continue;
                    int x = i % width, y = i / width;
                    samples |= 1 << (2 * (y & 1) + (x & 1));
                    if (key.startsWith("block/generators/") && key.contains("/overlay_front")
                            && x >= 8 && x < 24 && y >= 8 && y < 24)
                        throw new IOException(key + " overlaps GregTech's energy port at " + x + "," + y);
                    if (base != null && base[i] != (bloom ? IndustrialBlocks.unlit(color) | 0xff000000 : color))
                        throw new IOException(key + " misses the base drawing at " + x + "," + y);
                }
                if (samples == 0) throw new IOException("Empty drawing " + key);
                if (base != null && samples != 0b1111)
                    throw new IOException("Glow can disappear at 16 pixels: " + key);
            }
            for (String family : families) checkFaces(zip, family, args[1]);
            checkProgress(zip, args[1]);
            checkRecipeMarks(zip, args[1]);
            if (args.length >= 3) checkParts(zip, args[1], Path.of(args[2]));
        }
        if (icons == 0 || layers == 0 || masks == 0 || parts == 0 || fronts == 0 || surfaces == 0 || lights == 0)
            throw new IOException("Missing artwork in " + args[0]);
        System.out.printf("Checked %d LabPBR surfaces and %d emissive decals%n", surfaces, lights);
        System.out.printf("Checked four states on %d individual and %d shared machine designs at four sampling offsets%n",
                fronts, families.size() - fronts);
        System.out.printf("Checked %d distinct static sprites, %d item layers, %d machine layers, %d glow masks, " +
                        "%d animations, %d fluid frames, %d part layers, %d progress bars and %d inventory-size samples%n",
                drawings.size(), icons, layers, masks, animations, fluidFrames.size(), parts, ProgressBars.NAMES.size(),
                small.size());
    }

    private static void checkSurface(ZipFile zip, String key, String resources, int[] pixels, boolean lit)
            throws IOException {
        int[] specular = read(zip, key + "_s", resources, 32, 32);
        int[] normal = lit ? null : read(zip, key + "_n", resources, 32, 32);
        for (int i = 0; i < pixels.length; i++) {
            int n = lit ? BlockMaterials.FLAT : normal[i], s = specular[i];
            if ((pixels[i] >>> 24) == 0) {
                if (n != BlockMaterials.FLAT || s != 0) throw new IOException("Material outside " + key);
                continue;
            }
            int dx = 2 * (n >> 16 & 255) - 255, dy = 2 * (n >> 8 & 255) - 255;
            int emission = s >>> 24;
            if (dx * dx + dy * dy > 255 * 255 || n >>> 24 != 255 || (n & 255) < 192)
                throw new IOException("Invalid tangent normal, height or occlusion for " + key);
            if ((s >> 16 & 255) == 0 || (s >> 8 & 255) == 0 || emission == 255 || (emission > 0) != lit)
                throw new IOException("Wrong finish or light mask for " + key);
        }
    }

    private static void checkParts(ZipFile zip, String resources, Path manifest) throws IOException {
        var layers = new HashMap<String, int[]>();
        var small = new HashMap<IntBuffer, String>();
        var rows = Files.readAllLines(manifest);
        if (rows.isEmpty()) throw new IOException("No machine parts in " + manifest);
        for (String row : rows) {
            String[] part = row.split("\t");
            int[] composite = new int[32 * 32];
            for (int i = 2; i < part.length; i++) {
                String key = part[i];
                if (!layers.containsKey(key)) layers.put(key, read(zip, key, resources, 32, 32));
                int[] pixels = layers.get(key);
                for (int j = 0; j < pixels.length; j++) {
                    if ((pixels[j] >>> 24) == 0) continue;
                    if (key.startsWith("block/parts/signal/") && composite[j] != pixels[j])
                        throw new IOException("Signal obscures a marking on " + part[0]);
                    if (key.equals("block/parts/pattern_frame") && composite[j] != 0)
                        throw new IOException("Pattern frame overlaps the card on " + part[0]);
                    composite[j] = pixels[j];
                }
            }
            if (part[1].matches("gtoceum_core:block/parts/(optic|instrument|drive|vent)")) {
                // The central 12 units have real walls. There is no casing directly behind them.
                for (int y = 4; y < 28; y++) for (int x = 4; x < 28; x++)
                    if ((composite[32 * y + x] >>> 24) != 255)
                        throw new IOException("Open socket on " + part[0] + " at " + x + "," + y);
            }
            checkSmall(part[0], composite, small);
        }
        System.out.printf("Checked %d assembled machine parts at four sampling offsets%n", rows.size());
    }

    private static void checkRecipeMarks(ZipFile zip, String resources) throws IOException {
        var seen = new HashSet<IntBuffer>();
        for (String id : RecipeGlyph.MARKS.keySet()) {
            int[] pixels = read(zip, RecipeGlyph.PREFIX + id, resources, 18, 18);
            if (!seen.add(IntBuffer.wrap(pixels))) throw new IOException("Duplicate recipe mark " + id);
            int samples = 0;
            for (int i = 0; i < pixels.length; i++) {
                if ((pixels[i] >>> 24) == 0) continue;
                int x = i % 18, y = i / 18;
                if (x == 0 || y == 0 || x == 17 || y == 17) throw new IOException("Mark covers slot rim " + id);
                samples |= 1 << (2 * (y & 1) + (x & 1));
            }
            if (samples != 15) throw new IOException("Mark can disappear at half scale " + id);
        }
        System.out.printf("Checked %d recipe marks and slot margins%n", seen.size());
    }

    private static void checkProgress(ZipFile zip, String resources) throws IOException {
        var stencils = new HashSet<IntBuffer>();
        var active = new HashSet<IntBuffer>();
        for (String id : ProgressBars.NAMES) {
            int[] sheet = read(zip, ProgressBars.PREFIX + id, resources, 20, 40);
            if (!stencils.add(IntBuffer.wrap(sheet, 0, 400)) || !active.add(IntBuffer.wrap(sheet, 400, 400)))
                throw new IOException("Duplicate progress glyph " + id);
            // ModularUI clips the lower half from left to right over the upper half.
            for (int x = 1; x < 19; x++) {
                boolean changes = false;
                for (int i = x; i < 400; i += 20) {
                    if ((sheet[i] >>> 24) != (sheet[i + 400] >>> 24))
                        throw new IOException("Progress layers misaligned for " + id);
                    changes |= sheet[i] != sheet[i + 400];
                }
                if (!changes) throw new IOException("Progress stalls in column " + x + " of " + id);
            }
        }
    }

    /** A tier digit or variant mark must survive any of the four nearest-neighbor sampling offsets. */
    private static void checkSmall(String key, int[] pixels, HashMap<IntBuffer, String> seen) throws IOException {
        for (int offset = 0; offset < 4; offset++) {
            int[] sample = new int[257];
            sample[256] = offset;
            boolean visible = false;
            for (int i = 0; i < 256; i++) {
                int x = 2 * (i % 16) + offset % 2, y = 2 * (i / 16) + offset / 2;
                sample[i] = pixels[y * 32 + x];
                visible |= (sample[i] >>> 24) != 0;
            }
            if (!visible) throw new IOException(key + " disappears at 16 pixels");
            String previous = seen.putIfAbsent(IntBuffer.wrap(sample), key);
            if (previous != null) throw new IOException(key + " matches " + previous + " at 16 pixels");
        }
    }

    private static void checkAnimation(ZipFile zip, String key, int size, int frames, HashSet<IntBuffer> fluidFrames)
            throws IOException {
        String path = ROOT + key + ".png";
        if (zip.getEntry(path + ".mcmeta") == null) throw new IOException("Missing animation metadata for " + key);
        try (var input = zip.getInputStream(zip.getEntry(path))) {
            var image = ImageIO.read(input);
            if (image == null || image.getWidth() != size || image.getHeight() != size * frames)
                throw new IOException("Expected " + frames + " frames of size " + size + " for " + key);
            boolean changed = false;
            IntBuffer first = null;
            for (int f = 0; f < frames; f++) {
                int[] pixels = image.getRGB(0, f * size, size, size, null, 0, size);
                boolean visible = false;
                for (int pixel : pixels) if ((pixel >>> 24) != 0) {
                    visible = true;
                    break;
                }
                if (!visible) throw new IOException("Empty frame " + f + " in " + key);
                var frame = IntBuffer.wrap(pixels);
                if (fluidFrames != null && !fluidFrames.add(frame))
                    throw new IOException("Duplicate fluid frame " + f + " in " + key);
                if (f == 0) first = frame;
                else if (!frame.equals(first)) changed = true;
            }
            if (!changed) throw new IOException("Static animation " + key);
        }
    }

    private static void checkFaces(ZipFile zip, String family, String resources) throws IOException {
        boolean controller = family.startsWith(ControllerFaces.PREFIX);
        String id = controller ? family.substring(ControllerFaces.PREFIX.length(), family.length() - 1) : "";
        String[] states = {"", "_active", "_waiting", "_paused"};
        boolean port = family.startsWith("block/generators/");
        for (String side : new String[]{"front", "back", "side", "top", "bottom"}) {
            // A controller has only the auxiliary panels present on its actual casing.
            if (controller && !side.equals("front") && !ControllerFaces.hasFitting(id, side)) continue;
            for (String state : states) {
                for (String glow : new String[]{"", "_emissive"}) {
                    String path = ROOT + family + "overlay_" + side + state + glow + ".png";
                    if (zip.getEntry(path) == null && !Files.isRegularFile(Path.of(resources, path)))
                        throw new IOException("Missing machine layer " + path);
                }
            }
            if (!controller || side.equals("front")) {
                String key = family + "overlay_" + side;
                if (controller) checkIndicators(zip, key, resources, states, 20, 24);
                else switch (side) {
                    case "front" -> checkIndicators(zip, key, resources, states, port ? 21 : 22, port ? 25 : 23);
                    case "back" -> checkIndicators(zip, key, resources, states, port ? 22 : 21, port ? 23 : 5);
                    case "side" -> checkIndicators(zip, key, resources, states, 22, 22);
                    case "top" -> checkIndicators(zip, key, resources, states, 5, 5);
                    case "bottom" -> checkIndicators(zip, key, resources, states, 13, 13);
                }
            }
        }
    }

    private static void checkIndicators(ZipFile zip, String face, String resources, String[] states, int left, int top)
            throws IOException {
        // Compare only the silhouette of the 6 by 6 status light, ignoring its colour and the adjacent meter.
        var seen = new HashSet<Integer>();
        for (String state : states) {
            String key = face + state + "_emissive";
            int[] pixels = read(zip, key, resources, 32, 32);
            for (int offset = 0; offset < 4; offset++) {
                int mask = 0;
                for (int y = top + offset / 2; y < top + 6; y += 2)
                    for (int x = left + offset % 2; x < left + 6; x += 2)
                        mask = (mask << 1) | (pixels[y * 32 + x] >>> 31);
                if (mask == 0 || !seen.add((mask << 2) | offset))
                    throw new IOException("Indistinct status light at 16 pixels on " + key);
            }
        }
    }

    private static int[] read(ZipFile zip, String key, String resources, int width, int height) throws IOException {
        String path = ROOT + key + ".png";
        var entry = zip.getEntry(path);
        // The artwork task omits a sprite if a checked-in PNG takes its place.
        try (var input = entry == null ? Files.newInputStream(Path.of(resources, path)) : zip.getInputStream(entry)) {
            var image = ImageIO.read(input);
            if (image == null || image.getWidth() != width || image.getHeight() != height)
                throw new IOException("Expected " + width + " by " + height + " PNG for " + key);
            return image.getRGB(0, 0, width, height, null, 0, width);
        }
    }
}
