// SPDX-License-Identifier: MIT
package dev.gtoceum.artwork;

import javax.imageio.ImageIO;
import java.io.IOException;
import java.nio.IntBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.TreeSet;
import java.util.zip.ZipFile;

/** Checks the packaged PNGs without Minecraft, native libraries or a graphics device. */
public final class CheckArtwork {
    private static final String ROOT = "assets/gtoceum_core/textures/";

    public static void main(String[] args) throws IOException {
        ImageIO.setUseCache(false);
        var drawings = new HashMap<IntBuffer, String>();
        var families = new TreeSet<String>();
        int icons = 0, layers = 0, masks = 0;
        try (var zip = new ZipFile(args[0])) {
            var entries = zip.entries();
            while (entries.hasMoreElements()) {
                String path = entries.nextElement().getName();
                if (!path.startsWith(ROOT) || !path.endsWith(".png")) continue;
                String key = path.substring(ROOT.length(), path.length() - 4);
                // Arcade panels share a background. Isotopes and animated items use composited layers.
                if (key.contains("/arcade/") || key.startsWith("item/isotopes/") || key.startsWith("item/effects/"))
                    continue;
                int[] pixels = read(zip, key, args[1]);
                String previous = drawings.putIfAbsent(IntBuffer.wrap(pixels), key);
                if (previous != null) throw new IOException(key + " duplicates " + previous);
                if (key.startsWith("item/")) icons++;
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
                    base = read(zip, key.substring(0, key.length() - suffix.length()), args[1]);
                }
                // A 16 px preview may sample any one of the four positions in each 2x2 cell.
                int samples = 0;
                for (int i = 0; i < pixels.length; i++) {
                    int color = pixels[i];
                    if ((color >>> 24) == 0) continue;
                    int x = i % 32, y = i / 32;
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
        System.out.printf("Checked %d distinct sprites including %d item icons, %d machine layers and %d glow masks%n",
                drawings.size(), icons, layers, masks);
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

    private static int[] read(ZipFile zip, String key, String resources) throws IOException {
        String path = ROOT + key + ".png";
        var entry = zip.getEntry(path);
        // The artwork task omits a sprite if a checked-in PNG takes its place.
        try (var input = entry == null ? Files.newInputStream(Path.of(resources, path)) : zip.getInputStream(entry)) {
            var image = ImageIO.read(input);
            if (image == null || image.getWidth() != 32 || image.getHeight() != 32)
                throw new IOException("Expected 32 by 32 PNG for " + key);
            return image.getRGB(0, 0, 32, 32, null, 0, 32);
        }
    }
}
