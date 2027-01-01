// SPDX-License-Identifier: MIT
package dev.gtoceum.artwork;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Original 16 px tiles. Only a palette swatch is needed, never a mod jar or a client asset dump. */
public final class BuildingArt {
    private static final String BLOCK = "block/building/";
    private final ZipOutputStream out;
    private final String name;
    private final String kind;
    private final int seed;
    private final int base;

    private BuildingArt(ZipOutputStream out, String[] row) {
        this.out = out;
        name = row[0];
        kind = row[1];
        seed = name.hashCode();
        base = Integer.parseInt(row[2], 16) | 0xff000000;
    }

    public static void main(String[] args) throws IOException {
        ImageIO.setUseCache(false);
        try (var out = new ZipOutputStream(Files.newOutputStream(Path.of(args[1])))) {
            for (String line : Files.readAllLines(Path.of(args[0]))) {
                if (!line.startsWith("#") && !line.isBlank()) new BuildingArt(out, line.split("\t")).draw();
            }
        }
    }

    private void write(String path, byte[] bytes) throws IOException {
        var entry = new ZipEntry("assets/gtoceum_core/textures/" + path);
        entry.setTime(0);
        out.putNextEntry(entry);
        out.write(bytes);
        out.closeEntry();
    }

    @FunctionalInterface
    private interface Pixel {
        int paint(int x, int y, int color);
    }

    private void tile(String path, Pixel pixel) throws IOException {
        sprite(path, 16, 16, pixel);
    }

    private void sprite(String path, int w, int h, Pixel pixel) throws IOException {
        // The editor blits a standalone 16x16 texture. Only atlas sprites can animate.
        boolean rainbow = !path.startsWith("gui/") && (name.contains("bifrost") || name.contains("shimmer"));
        boolean sea = name.endsWith("_prismarine");
        int frames = rainbow ? 12 : sea ? 4 : 1;
        var image = new BufferedImage(w, h * frames, BufferedImage.TYPE_INT_ARGB);
        for (int f = 0; f < frames; f++) {
            int color = base;
            if (sea) color = switch (f) {
                case 1 -> 0xff57a2a4;
                case 2 -> 0xff588c9a;
                case 3 -> 0xff639b8c;
                default -> base;
            };
            if (rainbow) {
                float[] hsv = Color.RGBtoHSB(base >> 16 & 255, base >> 8 & 255, base & 255, null);
                color = Color.HSBtoRGB(hsv[0] + f / 12f, hsv[1], hsv[2]);
            }
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) image.setRGB(x, f * h + y, pixel.paint(x, y, color));
            }
        }
        var bytes = new ByteArrayOutputStream();
        ImageIO.write(image, "png", bytes);
        write(path + ".png", bytes.toByteArray());
        if (frames > 1) {
            var metadata = "{\"animation\":{\"width\":" + w + ",\"height\":" + h +
                    ",\"interpolate\":true,\"frametime\":" + (sea ? 75 : 12) + "}}";
            write(path + ".png.mcmeta", metadata.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }
    }

    private void draw() throws IOException {
        switch (kind) {
            case "woodwork" -> woodwork();
            case "stripped_log" -> {
                tile(BLOCK + name, (x, y, c) -> grain(x, y, shade(c, 9)));
                tile(BLOCK + name + "_top", this::rings);
            }
            case "mosaic" -> tile(BLOCK + name, this::parquet);
            case "glazed" -> tile(BLOCK + name, this::glaze);
            case "chiseled" -> tile(BLOCK + name, this::relief);
            case "cut", "smooth", "polished" -> tile(BLOCK + name, this::stone);
            case "cobbled" -> tile(BLOCK + name, this::rubble);
            case "bricks", "smooth_bricks" -> tile(BLOCK + name, this::bricks);
            default -> throw new IllegalArgumentException("Unknown finish " + kind);
        }
    }

    private static int channel(int c, int amount) {
        return Math.clamp((c & 255) + amount, 2, 255);
    }

    private static int shade(int c, int amount) {
        // Keep shadows legible even on near-black stone.
        if (amount < 0) amount = amount * Math.min(90, 12 + Math.max(c >> 16 & 255, Math.max(c >> 8 & 255, c & 255))) / 90;
        return 0xff000000 | channel(c >> 16, amount) << 16 | channel(c >> 8, amount) << 8 | channel(c, amount);
    }

    private int noise(int x, int y, int strength) {
        int n = seed ^ x * 0x632be5ab ^ y * 0x85157af5;
        n = (n ^ (n >>> 16)) * 0x7feb352d;
        n = (n ^ (n >>> 15)) * 0x846ca68b;
        return Math.floorMod(n ^ n >>> 16, 2 * strength + 1) - strength;
    }

    private static int bevel(int x, int y, int w, int h) {
        return y == h - 1 || x == w - 1 ? -32 : x == 0 || y == 0 ? 20 : 0;
    }

    // Keep the inclusions recognisable through a change of finish. Use tile-periodic bands so
    // that the veins meet across blocks, even where a surface has no joint.
    private int mineral(int x, int y, int color, int tone) {
        int vein = (x + y + noise(x / 2, y / 2, 1)) & 15;
        int grain = noise(x, y + 43, 24);
        boolean smooth = kind.equals("smooth");
        int relief = 0;
        if (name.contains("granite") || name.contains("diorite")) {
            relief = grain > 19 ? 33 : grain < -18 ? -27 : grain / 3;
        } else if (name.contains("calcite") || name.contains("marble")) {
            relief = switch (vein) {
                case 0, 10 -> -26;
                case 1, 11 -> -10;
                case 5, 6, 7 -> 13;
                default -> 3;
            };
        } else if (name.contains("obsidian")) {
            // Irregular purple glassy facets on a very dark ground.
            int stripe = (x + 2 * y + noise(x / 3, y / 3, 2)) & 7;
            int shine = stripe < 2 ? 17 + grain / 3 : -4;
            if (smooth) shine /= 2;
            color = 0xff000000 | channel(color >> 16, shine / 2) << 16 |
                    channel(color >> 8, shine / 3) << 8 | channel(color, shine);
        } else if (name.contains("amethyst") || name.contains("fluix")) {
            relief = (vein & 7) < 3 ? 13 : -9;
            if (grain > 19) relief += 30;
            if (grain < -18) relief -= 15;
        } else if (name.contains("basalt") || name.contains("dripstone")) {
            relief = noise(x, y / 6, 13) + noise(x / 2, 62, 10);
        } else if (name.contains("deepslate") || name.contains("mars_stone")) {
            relief = noise(x / 5, y, 11);
        } else if (name.contains("prismarine")) {
            relief = ((x - y + noise(x, y, 1)) & 3) == 0 ? 17 : -5;
        } else if (name.equals("smooth_iron")) {
            relief = noise(y, 75, 12);
        } else if (name.endsWith("copper") || name.contains("diamond") || name.contains("gold")
                || name.equals("smooth_emerald")) {
            relief = vein < 4 ? 23 : vein > 10 ? -15 : 0;
            if (name.endsWith("copper")) {
                // Patina breaks up the reflection. Averaging the metal and oxide turns exposed copper beige.
                int patch = noise(x / 2, y / 2, 8) + noise(x / 4, y / 4 + 36, 4) + grain / 5;
                if (name.startsWith("exposed_")) {
                    relief = relief * 4 / 5;
                    color = patch > 4 ? 0xff84895c : patch < 0 ? 0xffb97969 : color;
                } else if (name.startsWith("weathered_")) {
                    relief = relief * 2 / 3;
                    color = patch > 3 ? 0xff57a17b : patch < -5 ? 0xff898553 : color;
                } else if (name.startsWith("oxidized_")) {
                    relief /= 3;
                    color = patch > 4 ? 0xff47aa96 : patch < -3 ? 0xff599a76 : color;
                }
            }
        }
        return shade(color, tone + (smooth ? relief / 2 : relief));
    }

    private int stone(int x, int y, int color) {
        int grain = noise(x, y, 6) + noise(x / 2, y / 2, 6) + noise(x / 4, y / 4, 4);
        int edge = switch (kind) {
            case "smooth" -> 0;
            case "cut" -> bevel(x % 8, y % 8, 8, 8);
            default -> bevel(x, y, 16, 16) - bevel(x - 1, y - 1, 14, 14) / 3;
        };
        return mineral(x, y, color, edge + (kind.equals("smooth") ? grain * 2 / 3 : grain));
    }

    // Only new brick faces need artwork. Polishing, cracks and moss use the actual parent sprite on reload.
    private int bricks(int x, int y, int color) {
        boolean quartz = name.endsWith("quartz_bricks");
        int width = quartz ? 8 : 16;
        int row = y / 8;
        int col = (x + row * width / 2) & 15;
        int u = col % width, v = y % 8;
        boolean seam = u == width - 1 || v == 7;
        int slope = noise(col / width + 20, row, 5);
        int grain = noise(x, y, 7) + noise(x / 2 + 8, y / 2, 6) + noise(x / 4, y / 2 + 17, 5);
        boolean lit = u == 0 || v == 0;
        boolean dark = u == width - 2 || v == 6;
        int tone = slope + grain;
        if (seam) tone = (quartz ? -17 : -31) + grain / 2;
        else if (quartz || kind.equals("smooth_bricks")) {
            tone = slope / 2 + grain / 3 + (lit ? 9 : dark ? -4 : 3);
        } else {
            if (lit && dark) tone -= 2;
            else if (lit) tone += grain < -5 ? 11 : 24;
            else if (dark) tone -= grain > 5 ? 7 : 16;
            else if (u == 1 || v == 1) tone += 6;
            if (name.endsWith("ice_bricks") && ((x + y) & 7) < 2) tone += 20;
        }
        int c = seam ? shade(color, tone) : mineral(x, y, color, 5 * Math.round(tone / 5f));
        if (name.equals("ice_bricks")) {
            c = c & 0xffffff | (seam ? 0xcf000000 : (x + y) % 9 < 2 ? 0xb5000000 : 0x88000000);
        }
        return c;
    }

    private int rubble(int x, int y, int color) {
        // Periodic nearest-cell boundaries give each fragment a different silhouette.
        int near = 999, next = near, tone = 0;
        for (int i = 0; i < 4; i++) {
            for (int j = 0; j < 4; j++) {
                int dx = ((x - 4 * i - noise(i, j, 1) + 8) & 15) - 8;
                int dy = ((y - 4 * j - noise(j + 4, i, 1) + 8) & 15) - 8;
                int dist = dx * dx + dy * dy;
                if (dist < near) {
                    next = near;
                    near = dist;
                    tone = noise(i + 9, j, 17) - 6 * dx - 9 * dy;
                } else next = Math.min(next, dist);
            }
        }
        boolean seam = next - near <= 3;
        return seam ? shade(color, -39 + noise(x, y, 8)) : mineral(x, y, color, tone + 6 + noise(x, y, 8));
    }

    // Each base-32 digit is one five-pixel half-row, mirrored around the vertical center.
    private String glyph() {
        return switch (name.substring("chiseled_".length())) {
            case "ae2_sky_stone_block" -> "0h974f7910"; // meteor
            case "amethyst" -> "013532libu"; // geode
            case "andesite" -> "01356adfvg"; // ridge
            case "calcite" -> "09ld3779i0"; // blossom
            case "chimestone" -> "013744ce31"; // bell
            case "corporea_block" -> "0r9f2179r0"; // network
            case "diorite" -> "024m371h60"; // feather
            case "dripstone" -> "vf55a818g1"; // cave
            case "echo_slade" -> "0vghl51fv0";
            case "echo_tuff" -> "03cgjnab60";
            case "echolith" -> "04a9199a40";
            case "end_stone" -> "07cghv6310"; // portal
            case "fluix_block" -> "08t57d5t80";
            case "gloomstone" -> "0ggsml3510";
            case "granite" -> "017dhnlhf0"; // spiral shell
            case "mars_stone" -> "01375jfgb0";
            case "obsidian" -> "0fvhhhlvv0";
            case "packed_ice" -> "19la5v5al9"; // snowflake
            case "prismarine" -> "0148jlp651"; // guardian eye
            case "purpur" -> "07gvrnv870";
            case "resonant_gneiss" -> "04aklhla40";
            case "sculkstone" -> "0ggihlv730"; // tendrils
            case "siltstone_of_soul" -> "0f85b3cfi0";
            case "soulchalk" -> "03cll9b5b0";
            case "sourcestone" -> "01357d7310";
            default -> throw new IllegalArgumentException(name);
        };
    }

    private boolean carved(int x, int y) {
        int u = Math.min(x, 15 - x);
        return u >= 3 && y >= 3 && y <= 12 && (Character.digit(glyph().charAt(y - 3), 32) & 1 << (7 - u)) != 0;
    }

    private int relief(int x, int y, int c) {
        int rim = Math.min(Math.min(x, 15 - x), Math.min(y, 15 - y));
        int n = noise(x, y, 7);
        if (rim == 0) return shade(c, bevel(x, y, 16, 16) + n);
        if (rim == 1) return shade(c, -bevel(x - 1, y - 1, 14, 14) + n);
        if (carved(x, y)) return shade(c, n + (carved(x, y - 1) ? -36 : -55));
        if (carved(x, y - 1) || carved(x - 1, y)) return shade(c, n + 31);
        return shade(c, n + 3);
    }

    private int glaze(int x, int y, int c) {
        // Quarter rosette. Rotate four tiles around their shared corner.
        int radius = (int) Math.round(Math.hypot(x, y));
        int band = Math.abs(x - y);
        int pigment = switch (radius) {
            case 0, 1, 5, 11, 16 -> 0xff713930;
            case 2, 3, 4 -> 0xffe7ad6e;
            case 6, 7, 8, 9, 10 -> band < 3 || x < 2 || y < 2 ? 0xfff4d4a1 : 0xffb9623b;
            case 12, 13, 14, 15 -> band < 3 ? 0xff78382c : c;
            default -> band == 0 ? 0xfffcdfaa : 0xffbf6d46;
        };
        return shade(pigment, noise(x, y, 5));
    }

    private int grain(int x, int y, int c) {
        return shade(c, noise(x, 37, 10) + noise(x, (y + x * 5) / 5, 12) + noise(x, y, 4));
    }

    private int rings(int x, int y, int c) {
        int dx = Math.abs(2 * x - 15), dy = Math.abs(2 * y - 15);
        int r = (int) Math.round(Math.max(dx, dy) * .4 + Math.hypot(dx, dy) * .1);
        return shade(c, noise(x, y, 7) + (r % 2 == 0 ? -12 : 11) + (r < 7 ? 14 : 0));
    }

    private int parquet(int x, int y, int c) {
        boolean across = x / 8 == y / 8;
        int u = across ? y : x, v = across ? x : y;
        int n = bevel(u % 4, v % 8, 4, 8) + (across ? 5 : -4);
        return shade(grain(u, v, c), n);
    }

    private void woodwork() throws IOException {
        if (!name.equals("archwood")) {
            tile(BLOCK + name + "_door_top", this::panel);
            tile(BLOCK + name + "_door_bottom", (x, y, c) -> panel(x, y + 16, c));
            tile(BLOCK + name + "_trapdoor", this::hatch);
            tile("item/" + name + "_door", (x, y, c) -> x < 3 || x > 12 ? 0 :
                    panel((x - 3) * 15 / 9, y * 31 / 15, c));
            tile("item/" + name + "_sign", this::sign);
            sprite("entity/signs/" + name, 64, 32, this::board);
        }
        tile("item/" + name + "_hanging_sign", this::hanging);
        tile("gui/hanging_signs/" + name, this::hanging);
        sprite("entity/signs/hanging/" + name, 64, 32, this::suspended);
    }

    private boolean window(int x, int y) {
        return switch (Math.floorMod(seed, 4)) {
            case 0 -> x != 7 && x != 8 && y != 7 && y != 8;
            case 1 -> Math.abs(x * 2 - 15) + Math.abs(y * 2 - 15) <= 10;
            case 2 -> x % 4 < 2;
            default -> y < 8 && x > 3 && x < 12;
        };
    }

    private int panel(int x, int y, int c) {
        if (y > 2 && y < 13 && x > 2 && x < 13 && window(x, y)) return 0;
        if (x <= 1 && (y == 4 || y == 5 || y == 26 || y == 27)) return 0xff51483f;
        if ((x == 12 || x == 13) && (y == 16 || y == 17)) return y == 16 ? 0xffffd37a : 0xff975724;
        int n = bevel(x, y, 16, 32);
        if (x >= 2 && x <= 13 && y % 16 >= 2 && y % 16 <= 13) {
            n = -bevel(x - 2, y % 16 - 2, 12, 12) - 9;
            if (x == 7 || x == 8) n -= 9;
        }
        return shade(grain(x, y, c), n);
    }

    private int hatch(int x, int y, int c) {
        if (x >= 3 && x <= 12 && y >= 3 && y <= 12 && window(x, y)) return 0;
        int n = bevel(x, y, 16, 16);
        if (x >= 2 && x <= 13 && y >= 2 && y <= 13) n = -bevel(x - 2, y - 2, 12, 12) - 7;
        if (y == 14 && (x == 3 || x == 12)) return 0xff51483f;
        return shade(grain(x, y, c), n);
    }

    private int board(int x, int y, int c) {
        if (y >= 14) return grain(x, y, shade(c, -15));
        return shade(grain(y, x, c), (y - 2) % 4 == 3 ? -13 : 5);
    }

    private int sign(int x, int y, int c) {
        if (y < 1 || x < 1 || x > 14) return 0;
        if (y > 10) return x == 7 || x == 8 ? shade(c, x == 8 ? -48 : -11) : 0;
        return shade(board(x, y, c), bevel(x - 1, y - 1, 14, 10));
    }

    private static int chain(int x, int y) {
        if (x < 0 || x > 2) return 0;
        if (y % 3 == 1 ? x == 1 : x != 1) return 0;
        return x == 2 || y % 3 == 0 ? 0xff4f4d5b : 0xff9a9ba3;
    }

    private int hanging(int x, int y, int c) {
        if (y < 5) return chain(Math.min(x, 15 - x) - 2, y);
        if (x < 1 || x > 14 || y == 15) return 0;
        return shade(board(x, y, c), bevel(x - 1, y - 5, 14, 10) + (x == 2 || x == 13 ? -30 : 0));
    }

    private int suspended(int x, int y, int c) {
        if (y < 6) return grain(y, x, shade(c, -15));
        if (y < 12) {
            if (x < 12) return chain(x % 3, y);
            if (x < 14 || x >= 38) return 0;
            int u = (x - 14) % 12;
            return chain(Math.min(u, 11 - u) - (5 - y % 6) * 4 / 5, y);
        }
        int u = x % 16;
        return shade(grain(y, x, c), u == 3 || u == 14 ? -30 : y == 14 ? 18 : y == 23 ? -25 : 0);
    }
}
