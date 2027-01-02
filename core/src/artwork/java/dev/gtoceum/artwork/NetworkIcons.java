// SPDX-License-Identifier: MIT
package dev.gtoceum.artwork;

import java.awt.Graphics2D;
import java.util.List;

import static dev.gtoceum.artwork.Artwork.blend;

/** ME hardware. The three display parts inherit the screen, lock and channel masks from AE2. */
final class NetworkIcons extends Icon {
    private static final List<String> SIZES = List.of("1", "4", "16", "64", "256");
    private static final List<String> ROMAN = List.of("ii", "iii", "iv", "v");
    private static final int[] FLUIX = {0x92d4f2, 0x65e0bb, 0xa889ff, 0xfa88b7, 0xffc866};
    private static final int SHELL = 0xbfc4db, SCREEN = 0x191731;

    NetworkIcons(Graphics2D g) {
        super(g);
    }

    boolean draw(String id) {
        switch (id) {
            case "gregtech_terminal" -> terminal(true);
            case "gregtech_spatial_cell" -> spatial();
            case "wireless_facility_terminal" -> terminal(false);
            case "me_wireless_machine_configurator" -> remote();
            case "cell_magnet_card" -> card(PINK, 0);
            case "cell_deposit_card" -> card(CYAN, 1);
            case "cell_restock_card" -> card(GREEN, 2);
            case "cell_pickup_card" -> card(GOLD, 3);
            case "ex_pattern_buffer_upgrader" -> upgrade(PURPLE, false);
            case "ex_pattern_buffer_ultra_upgrader" -> upgrade(GOLD, true);
            case "me_storage_access_hatch_replacer" -> hatch(0, CYAN);
            case "me_io_port_storage_access_hatch_replacer" -> hatch(1, GREEN);
            case "me_bigint_storage_access_hatch_replacer" -> hatch(2, PURPLE);
            case "energy_upgrade_module" -> module(false);
            case "speed_upgrade_module" -> module(true);
            case "slot_enhancer" -> enhancer();
            case "infinite_cell_component" -> component(5);
            case "mana_cell_led" -> box(0xffffff, 20, 22, 6, 3);
            default -> {
                if (id.startsWith("cell_component_") && id.endsWith("m"))
                    component(SIZES.indexOf(id.substring(15, id.length() - 1)));
                else if (id.startsWith("mana_storage_cell_") && id.endsWith("k"))
                    mana(SIZES.indexOf(id.substring(18, id.length() - 1)));
                else return false;
            }
        }
        return true;
    }

    /** The cable model samples the middle 12x12 model units of the block's face. */
    void face(String id) {
        if (id.startsWith("me_interface_")) {
            int n = ROMAN.indexOf(id.substring("me_interface_".length())) + 2;
            if (n < 2) throw new IllegalArgumentException(id);
            int c = FLUIX[n - 1];
            plate(SLATE, 0, 0, 32, 32);
            plate(SHELL, 1, 1, 30, 30);
            for (int x : new int[]{3, 28}) for (int y : new int[]{3, 28}) rivet(x, y);
            for (int x : new int[]{1, 29}) box(c, x, 11, 2, 10);
            for (int y : new int[]{1, 29}) box(c, 11, y, 10, 2);
            plate(STEEL, 4, 4, 24, 24);
            plate(SHELL, 5, 5, 22, 22);
            plate(SCREEN, 7, 8, 18, 12);
            for (int y : new int[]{10, 15}) {
                int dir = y == 10 ? 1 : -1;
                box(c, 10, y + 1, 12, 2);
                poly(hi(c), 16 + dir * 7, y + 2, 16 + dir * 2, y - 1, 16 + dir * 2, y + 5);
            }
            box(DARK, 7, 20, 18, 5);
            for (int i = 0; i < n; i++) box(c, 17 - 2 * n + i * 4, 21, 2, 3);
        } else {
            int c = switch (id) {
                case "me_2in1_terminal" -> CYAN;
                case "me_pattern_content_sort_machine" -> GREEN;
                case "exchange_storage_monitor" -> GOLD;
                default -> throw new IllegalArgumentException(id);
            };
            plate(STEEL, 4, 4, 24, 24);
            plate(blend(c, SHELL, .4), 5, 5, 22, 22);
            plate(SCREEN, 7, 7, 18, 18);
            for (int x : new int[]{4, 26}) box(c, x, 10, 2, 12);
            for (int i = 0; i < (c == CYAN ? 2 : c == GREEN ? 3 : 1); i++)
                box(INK, 10 + i * 5, 25, 3, 2);
        }
    }

    private void terminal(boolean issued) {
        int c = issued ? GOLD : PURPLE;
        if (!issued) {
            plate(STEEL, 22, 1, 5, 12);
            box(PURPLE, 23, 2, 3, 4);
        }
        plate(issued ? COPPER : SLATE, 3, 4, 26, 26);
        plate(SHELL, 4, 3, 24, 24);
        plate(SCREEN, 6, 5, 20, 16);
        if (issued) {
            // Crafting grid, rugged corner guards and five portable-cell sockets.
            for (int x : new int[]{3, 24}) for (int y : new int[]{3, 23}) plate(DARK, x, y, 5, 6);
            for (int y = 8; y < 19; y += 4) for (int x = 9; x < 20; x += 4)
                box(x == 13 && y == 12 ? CYAN : c, x, y, 3, 3);
            box(CYAN, 22, 10, 2, 6);
            box(INK, 8, 21, 16, 5);
            for (int i = 0; i < 5; i++) box(i == 0 ? CYAN : ICE, 9 + i * 3, 22, 2, 3);
        } else {
            for (int x : new int[]{10, 16, 22}) {
                box(CYAN, x - 1, 10, 2, 7);
                box(c, x - 2, 15, 4, 4);
            }
            box(CYAN, 9, 10, 14, 2);
            diamond(hi(c), 16, 10, 4, 4);
            plate(c, 8, 22, 10, 4);
            box(TEAL, 21, 23, 3, 2);
        }
    }

    /** Cased like the issued terminal. Its screen shows half of Pelara and the Mirror's copy of it. */
    private void spatial() {
        plate(COPPER, 5, 4, 22, 26);
        plate(SHELL, 6, 3, 20, 24);
        for (int x : new int[]{5, 22}) for (int y : new int[]{3, 23}) plate(DARK, x, y, 5, 6);
        plate(SCREEN, 8, 5, 16, 16);
        // The copy has the Mirror's own colors of water and grass.
        int[] half = {2, 4, 5, 5, 6, 6, 6, 6, 5, 5, 4, 2}, sea = {BLUE, 0x66ffcc}, land = {GREEN, 0xffff5e};
        int[][] continents = {{2, 8, 2, 1}, {1, 9, 3, 3}, {2, 12, 2, 2}, {3, 15, 1, 1}};
        for (int copy = 0; copy < 2; copy++) {
            for (int i = 0; i < half.length; i++) {
                mirrored(sea[copy], copy, 0, 7 + i, half[i], 1);
                mirrored(lo(sea[copy]), copy, half[i] - 1, 7 + i, 1, 1);
            }
            for (int[] c : continents) mirrored(land[copy], copy, c[0], c[1], c[2], c[3]);
        }
        box(LIGHT, 15, 6, 2, 14);
        box(INK, 11, 22, 10, 4);
        box(CYAN, 12, 23, 8, 2);
    }

    /** A box at a distance from the middle, on the left or as its copy on the right. */
    private void mirrored(int c, int copy, int distance, int y, int w, int h) {
        box(c, copy == 1 ? 16 + distance : 16 - distance - w, y, w, h);
    }

    private void remote() {
        for (int x : new int[]{7, 21}) plate(STEEL, x, 3, 4, 14);
        plate(DARK, 5, 10, 22, 19);
        plate(SHELL, 6, 9, 20, 18);
        plate(SCREEN, 8, 10, 16, 10);
        for (int i = 0; i < 3; i++) box(CYAN, 10 + i * 4, 15 - i * 2, 3, 3 + i * 2);
        box(INK, 10, 21, 8, 3);
        box(TEAL, 12, 20, 3, 5);
        disc(PURPLE, 21, 22, 2);
    }

    private void card(int c, int type) {
        plate(SLATE, 6, 3, 20, 26);
        plate(SHELL, 7, 2, 18, 23);
        plate(SCREEN, 8, 5, 16, 17);
        for (int x = 8; x <= 23; x += 4) box(GOLD, x, 25, 3, 4);
        box(c, 10, 3, 10, 2);
        switch (type) {
            case 0 -> {
                disc(PINK, 16, 14, 6);
                disc(SCREEN, 16, 14, 3);
                box(SCREEN, 10, 8, 12, 6);
                for (int x : new int[]{10, 19}) {
                    box(x == 10 ? BLUE : RED, x, 9, 3, 6);
                    box(ICE, x, 8, 3, 3);
                }
            }
            case 1 -> {
                box(c, 14, 7, 4, 6);
                poly(c, 10, 12, 22, 12, 16, 18);
                box(LIGHT, 10, 18, 12, 2);
            }
            case 2 -> {
                for (int y : new int[]{9, 16}) box(c, 11, y, 10, 2);
                poly(CYAN, 17, 7, 22, 10, 17, 14);
                poly(CYAN, 15, 13, 10, 17, 15, 20);
            }
            case 3 -> {
                poly(c, 10, 12, 16, 7, 22, 12);
                box(c, 14, 11, 4, 5);
                box(ICE, 14, 17, 4, 3);
            }
        }
    }

    private void upgrade(int c, boolean ultra) {
        for (int i = ultra ? 2 : 1; i >= 0; i--) plate(SLATE, 4 + i * 3, 9 - i * 3, 20, 20);
        plate(c, 5, 9, 18, 18);
        box(SCREEN, 7, 11, 14, 14);
        for (int y = 12; y <= (ultra ? 18 : 12); y += 6) {
            stroke(c, 9, y + 5, 14, y + 1, 3);
            stroke(c, 14, y + 1, 19, y + 5, 3);
        }
        if (!ultra) box(ICE, 12, 18, 4, 5);
    }

    private void hatch(int type, int c) {
        plate(STEEL, 3, 5, 25, 22);
        plate(SHELL, 4, 4, 18, 20);
        box(SCREEN, 6, 6, 14, 16);
        for (int y : new int[]{7, 13, 19}) box(c, 8, y, 10, 2);
        if (type == 1) for (int x : new int[]{10, 14}) box(c, x, 7, 2, 14);
        if (type == 2) {
            box(SCREEN, 6, 6, 14, 16);
            for (int x : new int[]{10, 16}) {
                disc(c, x, 14, 4);
                disc(SCREEN, x, 14, 2);
            }
        }
        plate(c, 21, 8, 9, 17);
        for (int y : new int[]{11, 16, 21}) box(INK, 23, y, 5, 2);
        for (int x = 6; x <= 24; x += 5) box(GOLD, x, 25, 3, 3);
    }

    private void module(boolean speed) {
        int c = speed ? CYAN : GOLD;
        plate(SLATE, 3, 6, 26, 22);
        plate(c, 4, 4, 24, 21);
        plate(SCREEN, 6, 6, 20, 17);
        for (int x = 6; x <= 24; x += 6) box(COPPER, x, 25, 3, 4);
        if (speed) {
            for (int x : new int[]{9, 16}) {
                stroke(c, x, 9, x + 5, 14, 3);
                stroke(c, x, 19, x + 5, 14, 3);
            }
        } else poly(c, 16, 7, 10, 16, 15, 16, 13, 22, 23, 12, 18, 12, 21, 7);
    }

    private void enhancer() {
        for (int y : new int[]{4, 13}) for (int x : new int[]{4, 13}) plate(STEEL, x, y, 10, 10);
        for (int y : new int[]{7, 16}) for (int x : new int[]{7, 16}) box(DARK, x, y, 4, 4);
        disc(INK, 22, 22, 9);
        disc(TEAL, 22, 22, 7);
        box(LIGHT, 17, 20, 10, 4);
        box(LIGHT, 20, 17, 4, 10);
    }

    private void component(int n) {
        int c = n == 5 ? GOLD : FLUIX[n];
        for (int x = 4; x <= 24; x += 6) plate(GOLD, x, 6, 5, 20);
        diamond(INK, 16, 16, 16, 15);
        diamond(SHELL, 16, 15, 14, 13);
        diamond(SCREEN, 16, 15, 12, 11);
        diamond(c, 16, 15, 9, 8);
        diamond(lo(c), 16, 16, 6, 5);
        diamond(LIGHT, 15, 14, 3, 3);
        if (n == 5) {
            for (int x : new int[]{12, 20}) {
                disc(PURPLE, x, 15, 5);
                disc(SCREEN, x, 15, 2);
            }
        } else {
            for (int i = 0; i <= n; i++) {
                int x = 15 - 2 * n + i * 4;
                box(INK, x - 1, 23, 4, 6);
                box(hi(c), x, 24, 2, 4);
            }
        }
    }

    private void mana(int n) {
        int c = FLUIX[n];
        plate(DARK, 3, 5, 26, 25);
        plate(SHELL, 4, 3, 24, 24);
        box(SCREEN, 6, 5, 20, 15);
        for (int x : new int[]{7, 22}) box(c, x, 6, 3, 12);
        poly(CYAN, 16, 5, 21, 13, 19, 17, 13, 17, 11, 13);
        diamond(LIGHT, 15, 13, 2, 3);
        box(INK, 6, 21, 21, 5);
        for (int i = 0; i <= n; i++) box(c, 7 + (i % 3) * 4, 22 + i / 3 * 2, 3, 2);
        // The cell's actual AE2 state tints the LED in a separate layer at (20,22).
    }
}
