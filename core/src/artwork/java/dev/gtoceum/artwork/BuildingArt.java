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
        // The intact, cracked and overgrown versions line up when mixed in a wall.
        seed = name.replaceFirst("^(mossy_|cracked_)", "").hashCode();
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
            case "chiseled", "chiseled_bricks" -> tile(BLOCK + name, this::relief);
            case "cut", "smooth", "polished" -> tile(BLOCK + name, this::stone);
            case "cobbled", "mossy_cobbled" -> tile(BLOCK + name, this::rubble);
            case "bricks", "smooth_bricks", "mossy_bricks", "polished_bricks", "cracked_bricks", "mossy_tiles" ->
                    tile(BLOCK + name, this::bricks);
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

    private int stone(int x, int y, int color) {
        int u = x, v = y;
        if (kind.equals("cut")) {
            u %= 8;
            v %= 8;
        }
        int mottling = noise(x, y, 6) + noise(x / 2, y / 2, 6) + noise(x / 4, y / 4, 4);
        if (name.contains("basalt") || name.contains("dripstone")) mottling += noise(x, y / 6, 10);
        if (name.contains("deepslate")) mottling += noise(x / 5, y, 9);
        if (name.contains("calcite") || name.contains("marble")) mottling -= ((x + y + noise(x, y, 1)) % 13 == 0 ? 14 : 0);
        if (name.endsWith("ite") || name.contains("granite")) mottling += noise(x + 6, y, 10);
        if (name.contains("amethyst") || name.contains("diamond") || name.contains("fluix") || name.contains("gold")) {
            mottling += (x + y) % 11 < 3 ? 21 : -4;
        }
        int edge = switch (kind) {
            case "smooth" -> 0;
            case "cut" -> bevel(u, v, 8, 8);
            default -> bevel(u, v, 16, 16) - bevel(u - 1, v - 1, 14, 14) / 3;
        };
        return shade(color, edge + (kind.equals("smooth") ? mottling * 2 / 3 : mottling));
    }

    private int overgrowth(int x, int y, int c, boolean seam) {
        int patch = noise(x / 3, y / 3, 8) + noise((x + 1) / 2, (y + 1) / 2, 6) + noise(y, x, 5);
        if (patch < (seam ? -2 : 6)) return c;
        return shade(seam ? 0xff445931 : 0xff708641, noise(x, y, 22) + patch);
    }

    private int bricks(int x, int y, int color) {
        boolean small = name.contains("small_") || kind.equals("mossy_tiles");
        boolean polished = name.contains("polished_");
        int w = small ? 4 : 8;
        int h = name.contains("square_") ? 8 : 4;
        int row = y / h;
        int col = (x + (row % 2) * (w == 8 && h == 8 ? 0 : w / 2)) % 16, u = col % w, v = y % h;
        boolean joint = v == h - 1 || u == w - 1;
        int tone = noise(col / w, row, 12) + noise(x, y, polished ? 5 : 10);
        if (joint) tone = -34 + noise(x, y, 6);
        else if (polished) tone += u == 0 || v == 0 ? 29 : u == w - 2 || v == h - 2 ? -12 : 4;
        else tone += v == 0 ? 15 : 6;
        if (name.contains("gilded") && joint && (v == h - 1 || u == w - 1 && v == 0)) {
            color = 0xffefb34f;
            tone = noise(x, y, 14) - (u == w - 1 ? 36 : 0);
        }
        int c = shade(color, tone);
        if (kind.equals("mossy_bricks") || kind.equals("mossy_tiles")) c = overgrowth(x, y, c, joint);
        if (kind.equals("cracked_bricks")) {
            int offset = Math.floorMod(seed, 16);
            int crack = (x + offset + y / 2 + noise(31, y / 2, 1)) & 15;
            if (crack == 0 || y >= 5 && y <= 11 && crack == (y - 5) * 2 / 3 ||
                    y <= 6 && crack == 10 - y / 2) c = shade(c, -47);
            else if (crack == 1) c = shade(c, 15);
        }
        if (name.matches("(cracked_|mossy_)?(polished_)?ice_bricks")) {
            c = c & 0xffffff | (joint ? 0xcf000000 : (x + y) % 9 < 2 ? 0xb5000000 : 0x88000000);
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
        int c = shade(color, (seam ? -39 : tone + 6) + noise(x, y, 8));
        return kind.equals("mossy_cobbled") ? overgrowth(x, y, c, seam) : c;
    }

    // Each base-32 digit is one five-pixel half-row, mirrored around the vertical center.
    private String glyph() {
        return switch (name.substring("chiseled_".length())) {
            case "ae2_sky_stone_block" -> "0h974f7910"; // meteor
            case "amethyst" -> "013532libu"; // geode
            case "andesite" -> "01356adfvg"; // ridge
            case "bricks" -> "0f8nhnnv10"; // kiln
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
            case "mud_bricks" -> "019d371910"; // reeds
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
        if (kind.equals("chiseled_bricks") && y % 4 == 3) n -= 16;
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
