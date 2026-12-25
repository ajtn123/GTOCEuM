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
        int icons = 0, layers = 0, masks = 0, animations = 0;
        try (var zip = new ZipFile(args[0])) {
            var entries = zip.entries();
            while (entries.hasMoreElements()) {
                String path = entries.nextElement().getName();
                if (!path.startsWith(ROOT) || !path.endsWith(".png")) continue;
                String key = path.substring(ROOT.length(), path.length() - 4);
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
                String previous = drawings.putIfAbsent(IntBuffer.wrap(pixels), key);
                // Isotope frames and payloads are composed with a material tint at runtime.
                if (previous != null && !(key.startsWith("item/isotopes/") && previous.startsWith("item/isotopes/")))
                    throw new IOException(key + " duplicates " + previous);
                if (key.startsWith("item/")) icons++;
                if (key.startsWith("block/ae/") || key.startsWith("block/cover/")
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
                if (emissive || bloom) {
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
        }
        if (icons == 0 || layers == 0 || masks == 0) throw new IOException("Missing artwork in " + args[0]);
        System.out.printf("Checked %d distinct static sprites, %d item layers, %d machine layers, %d glow masks, " +
                        "%d animations, %d fluid frames and %d inventory-size samples%n",
                drawings.size(), icons, layers, masks, animations, fluidFrames.size(), small.size());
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
        for (String side : new String[]{"front", "back", "side", "top", "bottom"}) {
            for (String state : new String[]{"", "_active", "_paused"}) {
                for (String glow : new String[]{"", "_emissive"}) {
                    String path = ROOT + family + "overlay_" + side + state + glow + ".png";
                    if (zip.getEntry(path) == null && !Files.isRegularFile(Path.of(resources, path)))
                        throw new IOException("Missing machine layer " + path);
                }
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
