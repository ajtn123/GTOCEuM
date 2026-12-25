// SPDX-License-Identifier: MIT
package dev.gtoceum.artwork;

import java.awt.Graphics2D;

/** Biological samples, plant products and food. Keep the contents readable through the glass. */
final class Specimens extends Icon {
    Specimens(Graphics2D g) {
        super(g);
    }

    boolean draw(String id) {
        switch (id) {
            case "mogler_sample" -> sample(0xb5714c, 0);
            case "pygro_sample" -> sample(0xd35f68, 1);
            case "pygro_brute_sample" -> sample(0x884640, 2);
            case "sulfur_creeper_sample" -> sample(0xe8db40, 3);
            case "cerebrum", "super_cerebrum" -> brain(id.startsWith("super"));
            case "preparation_petri_dish" -> petri(0);
            case "sterilized_petri_dish" -> petri(1);
            case "contaminated_petri_dish" -> petri(2);
            case "electricaly_wired_petri_dish" -> petri(3);
            case "bifidobacteriumm_petri_dish" -> culture(0, PURPLE);
            case "brevibacterium_petri_dish" -> culture(1, GOLD);
            case "clostridium_pasteurianum_dish" -> culture(2, TEAL);
            case "cupriavidus_petri_dish" -> culture(3, COPPER);
            case "eschericia_petri_dish" -> culture(4, GREEN);
            case "hyperthermophilic_archaeon_dish" -> culture(5, RED);
            case "shewanella_petri_dish" -> culture(6, BLUE);
            case "streptococcus_petri_dish" -> culture(7, PINK);
            case "chitin", "pygroskin" -> hide(id.equals("chitin"));
            case "dragon_bone" -> bone(0xbfa0e7, false);
            case "spirit_bone" -> bone(CYAN, false);
            case "wither_bone" -> bone(SLATE, false);
            case "spirit_bone_fragment" -> bone(CYAN, true);
            case "dragon_heart" -> heart(RED, 1);
            case "modified_dragon_heart" -> heart(PURPLE, 2);
            case "awakened_dragon_heart" -> heart(0xfc752d, 3);
            case "tier_0_heart" -> heart(0xd95068, 0);
            case "martian_raptor_liver" -> organ(0xbc5653, false);
            case "mercury_magma_monster_excitation_gland" -> organ(0xe95e28, true);
            case "vein_blood_mucus" -> vial(0xcd414c, RED, 8, 2, 16, 28, 14);
            case "tcetieseaweedextract" -> vial(TEAL, LIME, 7, 3, 18, 26, 11);
            case "tcetiedandelions" -> algae();
            case "holy_root_mycelium" -> roots();
            case "colorful_mystical_flower" -> flower();
            case "wreath" -> wreath();
            case "magnetized_mana_cookie" -> cookie();
            case "heartofthesmogus" -> sandwich();
            default -> { return false; }
        }
        return true;
    }

    private void sample(int c, int kind) {
        int cap = new int[]{COPPER, RED, SLATE, LIME}[kind];
        vial(c, cap, 9, 2, 15, 28, 15);
        // Identification tag attached to the side of each collection tube.
        plate(ICE, 3, 12, 14, 13);
        box(lo(c), 5, 14, 10, 9);
        if (kind == 3) {
            for (int x : new int[]{6, 11}) box(GOLD, x, 15, 3, 3);
            box(GOLD, 8, 18, 4, 2);
            box(GOLD, 7, 20, 2, 2);
            box(GOLD, 11, 20, 2, 2);
        } else {
            box(c, 6, 16, 8, 5);
            for (int x : new int[]{7, 11}) box(INK, x, 17, 2, 2);
            if (kind != 1) for (int x : new int[]{5, 13}) box(kind == 2 ? GOLD : LIGHT, x, 15, 2, 5);
            if (kind == 2) box(GOLD, 7, 14, 6, 2);
        }
    }

    private void brain(boolean enhanced) {
        int c = enhanced ? 0xb28beb : 0xe08e9c;
        if (enhanced) {
            plate(STEEL, 4, 8, 24, 19);
            for (int x = 6; x < 26; x += 4) box(GOLD, x, 25, 2, 5);
            for (int y = 9; y < 24; y += 5) box(CYAN, 1, y, 30, 2);
        } else stroke(lo(c), 18, 20, 21, 28, 5);
        for (int s : new int[]{-1, 1}) {
            int x = 16 + 6 * s;
            ball(c, x, 10, 7);
            ball(c, x + 3 * s, 15, 6);
            ball(c, x, 20, 6);
            box(c, x - 2, 9, 5, 12);
            stroke(lo(c), x - s, 10, x + s, 13, 2);
            stroke(lo(c), x + s, 16, x - s, 18, 2);
        }
        if (enhanced) {
            box(INK, 14, 5, 4, 19);
            box(CYAN, 15, 6, 2, 17);
            spark(LIGHT, 16, 12, 3);
        }
    }

    private void petri(int type) {
        int c = new int[]{0xcdab90, 0x95cde1, 0x599965, 0x5496b3}[type];
        oval(INK, 2, 11, 28, 16);
        box(INK, 2, 12, 28, 7);
        oval(STEEL, 3, 10, 26, 15);
        oval(INK, 2, 5, 28, 16);
        oval(LIGHT, 3, 6, 26, 14);
        oval(c, 5, 7, 22, 12);
        box(hi(c), 9, 9, 8, 1);
        switch (type) {
            case 1 -> {
                spark(LIGHT, 21, 8, 5);
                spark(LIGHT, 10, 14, 3);
            }
            case 2 -> {
                for (int i = 0; i < 5; i++) {
                    int x = 9 + 3 * i, y = 10 + i * 3 % 5;
                    disc(lo(GREEN), x, y, 3);
                    disc(LIME, x, y, 2);
                }
            }
            case 3 -> {
                for (int x : new int[]{10, 20}) {
                    stroke(INK, x, 14, x + 4, 5, 4);
                    stroke(COPPER, x, 14, x + 4, 5, 2);
                }
                box(GOLD, 10, 13, 10, 2);
                spark(LIGHT, 16, 12, 3);
            }
        }
    }

    private void culture(int mark, int c) {
        oval(INK, 1, 8, 30, 20);
        box(INK, 1, 12, 30, 7);
        oval(STEEL, 2, 8, 28, 18);
        oval(DARK, 1, 4, 30, 19);
        oval(ICE, 2, 5, 28, 17);
        oval(lo(c), 4, 6, 24, 14);
        box(LIGHT, 7, 7, 6, 1);
        switch (mark) {
            case 0 -> {
                for (int x : new int[]{10, 20}) {
                    stroke(c, x, 16, x, 12, 3);
                    for (int d : new int[]{-3, 3}) stroke(hi(c), x, 12, x + d, 9, 2);
                }
            }
            case 1 -> {
                for (int x = 9; x <= 19; x += 5) stroke(c, x, 15, x + 3, 10, 3);
            }
            case 2 -> {
                for (int y : new int[]{10, 16}) {
                    int x = y == 10 ? 9 : 22;
                    stroke(c, x, y, 31 - x, y, 3);
                    disc(hi(c), x, y, 3);
                }
            }
            case 3 -> {
                for (int x : new int[]{9, 15, 21}) {
                    diamond(c, x, x == 15 ? 11 : 14, 4, 4);
                    box(GOLD, x - 1, x == 15 ? 10 : 13, 2, 2);
                }
            }
            case 4 -> {
                stroke(c, 10, 16, 20, 10, 5);
                stroke(hi(c), 10, 15, 18, 10, 2);
                disc(LIME, 21, 16, 2);
            }
            case 5 -> {
                disc(c, 16, 13, 6);
                spark(GOLD, 16, 13, 4);
                disc(COPPER, 8, 12, 2);
                disc(COPPER, 24, 14, 2);
            }
            case 6 -> {
                for (int i = 0; i < 3; i++)
                    stroke(i == 1 ? CYAN : c, 8 + i * 5, 10 + i % 2 * 6, 13 + i * 5, 16 - i % 2 * 6, 3);
            }
            case 7 -> {
                for (int i = 0; i < 5; i++) disc(i % 2 == 1 ? hi(c) : c, 8 + 4 * i, 10 + i % 3 * 3, 2);
            }
        }
        box(INK, 9, 21, 14, 5);
        for (int i = 0; i < 3; i++) box((mark & 1 << i) == 0 ? LIGHT : c, 11 + 4 * i, 22, 3, 3);
    }

    private void hide(boolean shell) {
        if (shell) {
            for (int y : new int[]{16, 10, 4}) {
                poly(INK, 6, y, 26, y, 23, y + 8, 16, y + 13, 9, y + 8);
                poly(0xb47147, 8, y + 1, 24, y + 1, 21, y + 7, 16, y + 10, 11, y + 7);
                line(GOLD, 10, y + 2, 15, y + 8);
            }
        } else {
            poly(INK, 3, 6, 8, 2, 16, 7, 24, 3, 30, 7, 24, 15, 29, 26, 23, 30, 16, 23, 8, 30, 2, 24, 9, 15);
            poly(0xbf7369, 5, 6, 8, 4, 16, 9, 24, 5, 28, 7, 22, 15, 27, 26, 23, 28, 16, 21, 8, 28, 4, 24, 11, 15);
            for (int y = 10; y <= 22; y += 4) box(0x76414a, 15, y, 2, 2);
        }
    }

    private void bone(int c, boolean fragment) {
        int x = fragment ? 17 : 24;
        stroke(INK, 8, 24, x, 32 - x, 7);
        stroke(c, 8, 24, x, 32 - x, 5);
        line(hi(c), 7, 23, x - 1, 31 - x);
        for (int i : new int[]{-2, 2}) {
            ball(c, 8 + i, 24 + i, 4);
            if (fragment) diamond(c, 22 + i, 9 - i, 3, 5);
            else ball(c, 24 + i, 8 + i, 4);
        }
    }

    private void heart(int c, int grade) {
        if (grade != 0) {
            for (int s : new int[]{-1, 1}) {
                int x = 16 + 11 * s;
                poly(INK, 16, 13, x + s * 3, 2, x + s, 17, 16, 21);
                poly(grade > 1 ? GOLD : ICE, 16, 15, x + s * 2, 5, x, 16, 16, 20);
            }
        } else {
            stroke(lo(c), 13, 12, 13, 4, 6);
            stroke(lo(c), 18, 12, 22, 5, 5);
        }
        poly(INK, 4, 11, 9, 6, 13, 6, 16, 9, 19, 6, 23, 6, 28, 11, 28, 17, 16, 30, 4, 17);
        poly(lo(c), 6, 12, 10, 8, 13, 8, 16, 11, 19, 8, 22, 8, 26, 12, 26, 17, 16, 27, 6, 17);
        poly(c, 6, 12, 10, 8, 13, 8, 16, 11, 19, 8, 22, 8, 24, 12, 18, 21, 13, 22, 6, 17);
        stroke(hi(c), 8, 13, 11, 10, 2);
        if (grade >= 2) {
            diamond(INK, 16, 17, 6, 8);
            diamond(grade == 2 ? CYAN : GOLD, 16, 17, 4, 6);
        }
        if (grade == 3) {
            spark(LIGHT, 16, 16, 5);
            spark(GOLD, 16, 5, 3);
        }
    }

    private void organ(int c, boolean hot) {
        if (hot) {
            stroke(lo(c), 17, 17, 22, 4, 6);
            stroke(GOLD, 17, 17, 22, 4, 2);
            ball(c, 12, 16, 10);
            ball(c, 20, 21, 8);
            for (int x = 9; x <= 23; x += 6) spark(GOLD, x, 13 + x % 7, 3);
        } else {
            poly(INK, 2, 16, 5, 9, 13, 5, 27, 6, 30, 13, 23, 18, 15, 19, 9, 27, 3, 25);
            poly(lo(c), 3, 17, 6, 10, 13, 7, 26, 8, 28, 12, 22, 16, 14, 18, 8, 25, 4, 24);
            poly(c, 4, 17, 6, 10, 13, 7, 26, 8, 14, 14, 7, 22);
            line(hi(c), 6, 14, 12, 9);
            line(lo(c), 17, 7, 12, 19);
        }
    }

    private void leaf(int x, int y, int u, int v, int c) {
        int dx = Integer.signum(v - y) * 3, dy = Integer.signum(x - u) * 3;
        int a = (x + u) / 2, b = (y + v) / 2;
        poly(lo(c), x, y, a + dx, b + dy, u, v, a - dx, b - dy);
        poly(c, x, y, a + dx, b + dy, u, v);
        line(hi(c), x, y, u, v);
    }

    private void algae() {
        for (int x = 7; x < 29; x += 8) {
            int top = x == 15 ? 4 : x == 7 ? 10 : 7;
            stroke(INK, x, 28, x + 2, top, 4);
            stroke(TEAL, x, 28, x + 2, top, 2);
            for (int y = 23; y > top + 1; y -= 6) leaf(x, y, x - 4, y - 4, GREEN);
            leaf(x + 1, top + 4, x + 6, top - 3, CYAN);
        }
    }

    private void roots() {
        for (int x = 4; x < 31; x += 6) {
            stroke(0x703d33, 16, 13, x, 24, 4);
            stroke(0xf1bd73, 16, 13, x, 24, 2);
            line(GOLD, x, 24, x - 3, 29);
            line(GOLD, x, 22, x + 2, 27);
        }
        leaf(16, 16, 4, 3, GREEN);
        leaf(16, 16, 26, 3, LIME);
        spark(LIGHT, 16, 10, 4);
    }

    private void flower() {
        stroke(TEAL, 16, 13, 16, 29, 4);
        leaf(16, 27, 4, 19, LIME);
        leaf(16, 29, 28, 18, GREEN);
        int[] colors = {RED, GOLD, LIME, CYAN, BLUE, PURPLE, PINK, 0xff9967};
        for (int i = 0; i < 8; i++) {
            double angle = i * Math.PI / 4;
            int x = 16 + (int) Math.round(7 * Math.cos(angle)), y = 12 + (int) Math.round(7 * Math.sin(angle));
            ball(colors[i], x, y, 4);
        }
        ball(GOLD, 16, 12, 6);
    }

    private void wreath() {
        for (int i = 0; i < 16; i++) {
            double a = i * Math.PI / 8;
            int x = 16 + (int) Math.round(10 * Math.cos(a)), y = 16 + (int) Math.round(10 * Math.sin(a));
            ball(i % 2 == 0 ? TEAL : GREEN, x, y, 4);
            if (i % 4 == 0) box(RED, x - 1, y - 1, 3, 3);
        }
        for (int x : new int[]{12, 20}) diamond(RED, x, 25, 5, 5);
        ball(GOLD, 16, 25, 4);
    }

    private void cookie() {
        ball(0xd89957, 16, 16, 13);
        for (int i = 0; i < 6; i++) {
            double a = i * Math.PI / 3;
            int x = 16 + (int) Math.round(8 * Math.cos(a)), y = 16 + (int) Math.round(8 * Math.sin(a));
            box(0x733b34, x - 2, y - 2, 4, 4);
            box(CYAN, x - 1, y - 1, 2, 2);
        }
        spark(hi(CYAN), 16, 16, 5);
    }

    private void sandwich() {
        for (int y : new int[]{7, 21}) plate(0xe2a669, 3, y, 26, 6);
        plate(0x724437, 4, 12, 24, 10);
        for (int x = 5; x < 27; x += 8) plate(0xfff2cf, x, 14, 7, 8);
        diamond(RED, 16, 14, 6, 6);
        box(PINK, 14, 12, 3, 2);
    }
}
