// SPDX-License-Identifier: MIT
package dev.gtoceum.artwork;

import java.awt.image.BufferedImage;

/** LabPBR 1.3 maps for generated industrial textures. No shader or Iris dependency in Core. */
final class BlockMaterials {
    static final int FLAT = 0xff8080ff;

    static boolean supports(String key) {
        return key.startsWith("block/") && !key.startsWith("block/fluid/") && !key.startsWith("block/fluids/")
                && !terrain(key);
    }

    static boolean terrain(String key) {
        // Pastoral Compat authors its own relief for its replacement terrain at 16px.
        return key.startsWith("block/stone/") || key.startsWith("block/sand/") || key.endsWith("_obsidian")
                || key.equals("block/star_stone") || key.equals("block/polished_andesite");
    }

    static boolean light(String key) {
        return key.endsWith("_bloom") || key.endsWith("_emissive") || key.startsWith("block/parts/signal/");
    }

    private enum Surface {
        // Perceptual smoothness, normal incidence reflectance (or LabPBR metal ID), porosity.
        COATED(98, 11, 4), BRUSHED(119, 255, 0), FASTENER(147, 230, 0),
        CERAMIC(86, 10, 16), POLYMER(73, 9, 2), GASKET(41, 7, 8),
        DISPLAY(161, 10, 0), OPTICAL(192, 11, 0), WIRE(138, 234, 0);

        final int smoothness, reflection, porosity;

        Surface(int smoothness, int reflection, int porosity) {
            this.smoothness = smoothness;
            this.reflection = reflection;
            this.porosity = porosity;
        }
    }

    private final boolean controller, console, optical, ceramic, polymer, coil;
    private final double[] relief = new double[32 * 32];
    final BufferedImage normals;
    final BufferedImage specular = new BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB);

    BlockMaterials(String key, BufferedImage image) {
        // Only the mask the model actually draws can glow. A flat emissive decal
        // needs no normal sprite, and an unpowered casing stays dark.
        boolean lit = light(key);
        normals = lit ? null : new BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB);
        controller = key.startsWith(ControllerFaces.PREFIX);
        console = key.startsWith("block/generators/") ? key.contains("/overlay_back") : key.contains("/overlay_front");
        String name = key.substring(key.lastIndexOf('/') + 1);
        optical = IndustrialBlocks.isWindow(name) || name.contains("photovoltaic");
        ceramic = name.contains("ceramic");
        polymer = name.startsWith("abs_") || name.contains("plastic") || name.contains("nylon");
        coil = key.startsWith("block/coil/") || name.contains("_coil");
        for (int y = 0; y < 32; y++) for (int x = 0; x < 32; x++) {
            int pixel = image.getRGB(x, y);
            if ((pixel >>> 24) == 0) continue;
            if (lit) {
                int emission = key.endsWith("_bloom") ? 80 : 113;
                specular.setRGB(x, y, emission << 24 | 0x860a00);
                continue;
            }
            int r = pixel >> 16 & 255, g = pixel >> 8 & 255, b = pixel & 255;
            int value = (3 * r + 6 * g + b) / 10;
            Surface finish = finish(x, y, value, r, g, b);
            int gloss = finish.smoothness;
            // Keep the image beneath glass in one plane. The panel rim forms
            // the raised bezel. A painted symbol must not emboss the display.
            if (finish == Surface.DISPLAY || finish == Surface.OPTICAL) {
                relief[32 * y + x] = .115;
            } else {
                relief[32 * y + x] = .035 + .45 * value / 255;
                gloss += (value - 128) / 9;
            }
            specular.setRGB(x, y, gloss << 16 | finish.reflection << 8 | finish.porosity);
        }
        if (!lit) drawNormals(image);
    }

    private Surface finish(int x, int y, int value, int r, int g, int b) {
        // Match the glass rectangles in ControllerFaces.console and MachineFaces.motif.
        if (console && (controller ? x >= 6 && x < 26 && y >= 4 && y < 22 : x >= 8 && x < 24 && y >= 5 && y < 21))
            return Surface.DISPLAY;
        if (optical) return Surface.OPTICAL;
        if (value < 50) return Surface.GASKET;
        if (ceramic) return Surface.CERAMIC;
        if (polymer) return Surface.POLYMER;
        if (coil && r > g && g > b && r - b > 48) return Surface.WIRE;
        int chroma = Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b));
        if (value > 198 && chroma < 32) return Surface.FASTENER;
        if (value >= 85 && chroma < 30) return Surface.BRUSHED;
        return Surface.COATED;
    }

    private void drawNormals(BufferedImage image) {
        for (int y = 0; y < 32; y++) for (int x = 0; x < 32; x++) {
            int i = 32 * y + x;
            if ((image.getRGB(x, y) >>> 24) == 0) {
                normals.setRGB(x, y, FLAT);
                continue;
            }
            double left = relief[32 * y + ((x - 1) & 31)], right = relief[32 * y + ((x + 1) & 31)];
            double up = relief[(i - 32) & 1023], down = relief[(i + 32) & 1023];
            // DirectX tangent space, positive Y down. Alpha 255 leaves parallax off.
            double dx = (left - right) * .6, dy = (up - down) * .6;
            double k = 127.5 / Math.sqrt(1 + dx * dx + dy * dy);
            int red = (int) Math.round(127.5 + k * dx), green = (int) Math.round(127.5 + k * dy);
            double valley = (left + right + up + down) / 4 - relief[i];
            int ao = 255 - (int) Math.round(Math.max(0, valley) * 97);
            normals.setRGB(x, y, 0xff000000 | red << 16 | green << 8 | ao);
        }
    }
}
