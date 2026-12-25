// SPDX-License-Identifier: MIT
package dev.gtoceum.artwork;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

/** Insulated workwear and the first belt-driven components. */
final class Equipment extends Icon {
    private static final int LEATHER = 0x794236, APRON = 0xaf5a28, BRASS = 0xf5af43, FOIL = 0xfbe7af;

    Equipment(Graphics2D g) {
        super(g);
    }

    boolean draw(String id) {
        switch (id) {
            case "heat_insulation_helmet" -> hood();
            case "heat_insulation_chestplate" -> coat();
            case "heat_insulation_leggings" -> trousers();
            case "heat_insulation_boots" -> boots();
            case "ulv_robot_arm" -> arm();
            case "ulv_conveyor_module" -> conveyor();
            case "ulv_electric_motor" -> motor();
            case "ulv_electric_piston" -> piston();
            case "ulv_electric_pump" -> pump(false);
            case "ulv_fluid_regulator" -> pump(true);
            default -> { return false; }
        }
        return true;
    }

    private void hood() {
        plate(LEATHER, 3, 8, 26, 20);
        plate(BRASS, 5, 4, 22, 22);
        box(INK, 9, 2, 14, 2);
        box(FOIL, 10, 3, 12, 3);
        plate(APRON, 8, 2, 5, 9);
        plate(APRON, 19, 2, 5, 9);
        plate(DARK, 5, 9, 22, 11);
        box(TEAL, 7, 11, 18, 7);
        poly(CYAN, 8, 11, 21, 11, 15, 17, 8, 17);
        stroke(LIGHT, 9, 14, 12, 11, 2);
        for (int x : new int[]{5, 21}) plate(STEEL, x, 19, 6, 8);
        plate(DARK, 10, 19, 12, 10);
        for (int x = 12; x <= 18; x += 3) box(ICE, x, 22, 2, 4);
    }

    private void coat() {
        for (int x : new int[]{1, 22}) {
            plate(APRON, x, 5, 9, 16);
            plate(BRASS, x, 6, 9, 7);
            box(FOIL, x + 1, 14, 7, 3);
        }
        plate(LEATHER, 7, 5, 18, 24);
        box(BRASS, 9, 7, 14, 18);
        for (int y : new int[]{12, 18}) box(APRON, 9, y, 14, 2);
        box(FOIL, 9, 20, 14, 3);
        box(INK, 14, 9, 3, 16);
        plate(DARK, 10, 3, 12, 7);
        plate(STEEL, 18, 12, 6, 7);
        box(CYAN, 20, 14, 2, 2);
        plate(DARK, 7, 24, 18, 5);
        plate(BRASS, 12, 23, 8, 6);
    }

    private void trousers() {
        plate(APRON, 5, 4, 22, 11);
        for (int x : new int[]{5, 17}) {
            plate(BRASS, x, 10, 10, 20);
            plate(LEATHER, x, 16, 10, 8);
            box(FOIL, x + 1, 24, 8, 3);
        }
        plate(DARK, 5, 3, 22, 6);
        plate(BRASS, 12, 3, 8, 7);
        box(INK, 15, 5, 3, 2);
    }

    private void boots() {
        for (int i = 0; i < 2; i++) {
            int x = i == 0 ? 5 : 17;
            plate(LEATHER, x, 5, 10, 20);
            plate(BRASS, x - 1, 4, 12, 9);
            box(FOIL, x + 1, 9, 8, 2);
            int toe = i == 0 ? 1 : x;
            plate(DARK, toe, 19, 14, 9);
            plate(STEEL, i == 0 ? toe : toe + 6, 19, 8, 6);
            box(BRASS, x + 1, 15, 8, 2);
        }
    }

    /** Vanilla humanoid equipment UVs. Torso, sleeves and boot cuffs share the outer layer. */
    static BufferedImage insulation(String key) {
        var image = new BufferedImage(64, 32, BufferedImage.TYPE_INT_ARGB);
        var g = image.createGraphics();
        var art = new Equipment(g);
        if (key.equals("entity/equipment/humanoid/heat_insulation")) art.outer();
        else if (key.equals("entity/equipment/humanoid_leggings/heat_insulation")) art.inner();
        else throw new IllegalArgumentException(key);
        g.dispose();
        return image;
    }

    private void outer() {
        // Hood, reflective crown, wraparound goggles and a ribbed respirator.
        box(BRASS, 8, 0, 8, 8);
        box(LEATHER, 16, 0, 8, 8);
        box(APRON, 0, 8, 32, 8);
        box(BRASS, 0, 8, 32, 2);
        box(LEATHER, 0, 10, 32, 2);
        box(FOIL, 0, 13, 32, 1);
        for (int x : new int[]{9, 14}) box(FOIL, x, 0, 1, 10);
        for (int x : new int[]{4, 17}) {
            box(INK, x, 10, 3, 4);
            box(STEEL, x + 1, 11, 1, 2);
        }
        box(INK, 8, 9, 8, 6);
        box(0x27677a, 8, 10, 8, 3);
        box(CYAN, 9, 10, 6, 1);
        line(ICE, 10, 10, 8, 12);
        box(SLATE, 10, 13, 4, 3);
        box(ICE, 11, 14, 2, 1);
        // Torso
        box(DARK, 20, 16, 16, 4);
        box(BRASS, 16, 20, 24, 10);
        for (int x : new int[]{16, 28}) box(APRON, x, 20, 4, 12);
        for (int y : new int[]{22, 25, 28}) box(LEATHER, 16, y, 24, 1);
        box(FOIL, 16, 26, 24, 2);
        box(LEATHER, 23, 20, 1, 10);
        box(INK, 25, 22, 3, 3);
        box(CYAN, 26, 23, 1, 1);
        box(DARK, 16, 29, 24, 3);
        box(BRASS, 22, 29, 4, 2);
        box(DARK, 33, 21, 6, 5);
        box(APRON, 34, 22, 4, 3);
        box(FOIL, 35, 22, 2, 2);
        // Sleeves and gloves
        box(BRASS, 44, 16, 4, 4);
        box(INK, 48, 16, 4, 4);
        box(APRON, 40, 20, 16, 12);
        box(BRASS, 40, 20, 16, 3);
        box(FOIL, 40, 24, 16, 2);
        box(LEATHER, 40, 27, 16, 2);
        box(DARK, 40, 29, 16, 3);
        box(STEEL, 41, 29, 2, 2);
        // Boots
        box(INK, 8, 16, 4, 4);
        box(LEATHER, 0, 26, 16, 6);
        box(BRASS, 0, 26, 16, 1);
        box(FOIL, 0, 27, 16, 1);
        box(STEEL, 4, 29, 4, 2);
        box(INK, 0, 31, 16, 1);
    }

    private void inner() {
        box(LEATHER, 16, 27, 24, 5);
        box(DARK, 16, 29, 24, 2);
        box(BRASS, 22, 29, 4, 2);
        box(LEATHER, 4, 16, 8, 4);
        box(APRON, 0, 20, 16, 12);
        box(BRASS, 4, 20, 4, 11);
        box(FOIL, 0, 24, 16, 1);
        box(DARK, 4, 25, 4, 3);
        box(LEATHER, 0, 29, 16, 3);
        box(SLATE, 5, 26, 2, 1);
    }

    private void arm() {
        plate(SLATE, 2, 23, 16, 7);
        stroke(INK, 10, 21, 5, 9, 8);
        stroke(STEEL, 10, 21, 5, 9, 5);
        stroke(INK, 5, 9, 21, 6, 8);
        stroke(ICE, 5, 9, 21, 6, 4);
        for (int x : new int[]{17, 25}) {
            stroke(INK, x, 11, x, 19, 4);
            stroke(STEEL, x, 11, x, 18, 2);
            stroke(INK, x, 19, (x + 21) / 2, 21, 3);
        }
        plate(SLATE, 15, 7, 14, 6);
        ball(COPPER, 6, 9, 5);
        ball(COPPER, 10, 22, 5);
    }

    private void conveyor() {
        plate(INK, 2, 8, 28, 17);
        for (int x : new int[]{9, 23}) {
            disc(INK, x, 19, 7);
            disc(STEEL, x, 19, 5);
            disc(COPPER, x, 19, 3);
        }
        for (int x = 3; x <= 26; x += 5) plate(SLATE, x, 6, 5, 9);
        box(ICE, 4, 8, 23, 2);
        box(DARK, 12, 18, 8, 3);
    }

    private void motor() {
        plate(STEEL, 1, 13, 30, 7);
        plate(SLATE, 5, 7, 19, 20);
        for (int x = 7; x <= 15; x += 4) plate(COPPER, x, 6, 5, 20);
        plate(ICE, 18, 8, 7, 18);
        box(DARK, 20, 11, 3, 12);
    }

    private void piston() {
        plate(ICE, 11, 6, 10, 16);
        plate(SLATE, 6, 2, 20, 7);
        plate(DARK, 6, 15, 20, 14);
        for (int x = 8; x <= 20; x += 6) plate(STEEL, x, 16, 4, 12);
        plate(COPPER, 5, 14, 22, 5);
    }

    private void pump(boolean regulator) {
        plate(STEEL, 2, 12, 28, 10);
        for (int x : new int[]{3, 24}) plate(SLATE, x, 10, 5, 14);
        disc(INK, 16, 17, 11);
        disc(COPPER, 16, 17, 10);
        disc(DARK, 16, 17, 8);
        if (regulator) {
            plate(STEEL, 13, 4, 6, 16);
            plate(RED, 7, 2, 18, 6);
            diamond(ICE, 16, 18, 6, 5);
        } else {
            for (int d : new int[]{-1, 1}) {
                box(ICE, 15 + d * 4, 15, 3, 4);
                box(ICE, 14, 16 + d * 4, 4, 3);
            }
            ball(TEAL, 16, 17, 4);
        }
    }
}
