// SPDX-License-Identifier: MIT
package dev.gtoceum.artwork;

import java.awt.Graphics2D;

import static dev.gtoceum.artwork.Artwork.blend;

/** Vein cultures, algae, leyline refining and individual crystal components. */
final class Crystals extends Icon {
    private enum Mineral {
        ORIGIN(0xf2e8c6, 0x52cf90), STAR(0x7b68ee, 0xff6983),
        SOUL(0xb19cd9, 0x68f4ca), REMNANT(0x4f4f4f, 0xca8dff);

        final int color, accent;

        Mineral(int color, int accent) {
            this.color = color;
            this.accent = accent;
        }
    }

    Crystals(Graphics2D g) {
        super(g);
    }

    boolean draw(String id) {
        if (id.startsWith("essence/")) return vein(id.substring(8));
        switch (id) {
            case "algae/blue" -> algae(CYAN, 0);
            case "algae/brown" -> algae(0xbc7b48, 1);
            case "algae/gold" -> algae(GOLD, 2);
            case "algae/green" -> algae(0x59c564, 3);
            case "algae/red" -> algae(0xed4e69, 4);
            case "gold_algae_fiber" -> fiber(GOLD, 1);
            case "green_algae_fiber" -> fiber(GREEN, 2);
            case "red_algae_fiber" -> fiber(RED, 3);
            case "essence" -> essence();
            case "essence_seed" -> seed();
            case "space_essence" -> space();

            case "purify_refined_origin_core_crystal_ore" -> washed(Mineral.ORIGIN);
            case "purify_refined_star_blood_crystal_ore" -> washed(Mineral.STAR);
            case "purify_refined_soul_jade_crystal_ore" -> washed(Mineral.SOUL);
            case "purify_refined_remnant_spirit_stone_ore" -> washed(Mineral.REMNANT);
            case "crudely_purified_origin_core_crystal_ore" -> crude(Mineral.ORIGIN);
            case "crudely_fused_star_blood_crystal_ore" -> crude(Mineral.STAR);
            case "crudely_harmonized_soul_jade_crystal_ore" -> crude(Mineral.SOUL);
            case "crudely_shaped_remnant_spirit_stone_ore" -> crude(Mineral.REMNANT);
            case "decontaminated_origin_core_crystal_ore" -> clean(Mineral.ORIGIN);
            case "decontaminated_star_blood_crystal_ore" -> clean(Mineral.STAR);
            case "decontaminated_soul_jade_crystal_ore" -> clean(Mineral.SOUL);
            case "decontaminated_remnant_spirit_stone_ore" -> clean(Mineral.REMNANT);
            case "infiltrated_origin_core_crystal" -> infiltrated(Mineral.ORIGIN);
            case "infiltrated_star_blood_crystal" -> infiltrated(Mineral.STAR);
            case "infiltrated_soul_jade_crystal" -> infiltrated(Mineral.SOUL);
            case "infiltrated_remnant_spirit_stone" -> infiltrated(Mineral.REMNANT);
            case "origin_core_crystal_giant_polycrystal" -> cluster(Mineral.ORIGIN);
            case "star_blood_crystal_giant_polycrystal" -> cluster(Mineral.STAR);
            case "soul_jade_crystal_giant_polycrystal" -> cluster(Mineral.SOUL);
            case "remnant_spirit_stone_giant_polycrystal" -> cluster(Mineral.REMNANT);
            case "origin_core_crystal_etched_crystal_plate" -> etched(Mineral.ORIGIN);
            case "star_blood_crystal_etched_crystal_plate" -> etched(Mineral.STAR);
            case "soul_jade_crystal_etched_crystal_plate" -> etched(Mineral.SOUL);
            case "remnant_spirit_stone_etched_crystal_plate" -> etched(Mineral.REMNANT);

            case "vibrant_crystal" -> cut(0x93ed48, 0);
            case "ender_crystal" -> cut(0x1cc1ad, 1);
            case "prescient_crystal" -> cut(0x83caff, 2);
            case "ender_diamond" -> enderDiamond();
            case "charged_lepton_trap_crystal" -> charged();
            case "high_precision_crystal_soc" -> chip();
            case "scintillator_crystal" -> scintillator();
            case "sic_wide_bandgap_semiconductor_single_crystal" -> boule();
            case "source_energy_catalyst_crystal" -> catalyst(false);
            case "source_energy_catalyst_crystal_shard" -> catalyst(true);
            case "mana_crystal" -> mana();
            default -> { return false; }
        }
        return true;
    }

    // The sprout comes from the common Essence Seed. Its fruit shows the ores used by the incubator.
    // Mineral facets run from + through # to -. The associated ore is o with a pale edge *.
    private boolean vein(String ore) {
        switch (ore) {
            case "apatite_vein" -> fruit(0x4bbace, 0xf0ddbf, "....+#.. .+#.+#-. +##-+#-. +##-+#-. +##-+#o. .##-#*oo .-##ooo. ..----..");
            case "banded_iron_vein" -> fruit(0xbf5b44, GOLD, "........ ..++++.. .o####-. +#oooo#- ###---## -o###ooo .--ooo-. ..----..");
            case "bauxite_vein" -> fruit(0xbc693f, 0xc6d4ea, "...+#... ..+##-.. .###-.*o +#-.#ooo ##+###o- .##o#--. .--##--. ...---..");
            case "beryllium_vein" -> fruit(0x85c8a6, 0x2ce17d, "...++... .++###-. .+#--#-. .+#oo#-. .+#*o#-. .+#oo#-. .-###--. ...--...");
            case "cassiterite_vein" -> fruit(0x907767, 0xd4e7f5, "....*... ..+#oo.. .+##-o-. *+#-oo#- o##-o##- .#-o#--. .-o#-#-. ..----..");
            case "certus_quartz" -> fruit(0x81caff, 0xedf3ff, "..*..... .+*o..+. .+#o.+#- .+#o+#-- .+#o#--. .#*o--.. ..o##-.. ...--...");
            case "coal_vein" -> fruit(0x495164, 0x8997a9, "........ ...+##.. ..+o###. .+#---#- +###+#-- #--###-- .-o#---. ..----..");
            case "copper_tin_vein" -> fruit(0xf38743, 0xbcd6db, ".....**. .++.*ooo +##-ooo. +##oo--. ##oo++#- .oo###-- .o##---. .-----..");
            case "copper_vein" -> fruit(0xf48348, 0xffcf65, "........ ..++#... .+###-.. +##o##-. -#oo++#- .--###-- ..--#o-. ...---..");
            case "diamond_vein" -> fruit(0x45edeb, 0x556077, "........ ..++++.. .+#++##. +##++##- .#-##-#. ..-##-.. ..o--o.. .oo..oo.");
            case "galena_vein" -> fruit(0x9784ba, 0xe1e2fc, ".++++... .+##-... .+##-**. .---*ooo .+##ooo- +##-ooo- ###----. ---.....");
            case "garnet_tin_vein" -> fruit(0xd9595e, 0xc8d8e1, "..*o.... .ooo..+. .oo-.+#- ...+##-. .+###-oo +##-.*oo .-#-oo-. ..----..");
            case "garnet_vein" -> fruit(0xdf3656, 0xffb438, "..++##.. .+##-##. +#-#o#-- #--ooo## ##-ooo#- .##-o--. .-##-#-. ..----..");
            case "iron_vein" -> fruit(0xde9874, 0x8ab780, "........ ....++#. .+++###- +###---# -##oo##- .--o##-. ..----.. ........");
            case "lapis_vein" -> fruit(0x3562d5, 0xd0e0ff, "...++... .++###+. +#o#-##- +##-#oo- #-#o###- -###-##- .--#o--. ...--...");
            case "lubricant_vein" -> fruit(0x8dbd7a, 0xe7eee2, "...++... ...+#... ..+###.. .+####-. .+####-. .##--##. *o----*o oo....oo");
            case "magnetite_vein" -> fruit(0x72768c, GOLD, "o*....*o ##....## +#....+# +#....+# +#-..+#- .##++#-. .-####-. ..----..");
            case "manganese_vein" -> fruit(0xab8cba, 0xba586a, "...+..*. .+##-*o. .+##oo.. *o###++# oo+#-##- .oo-#--. ..-##-.. ..---...");
            case "mica_vein" -> fruit(0xe6cec0, 0x678fd4, "........ ...+++#. .++###-- +##---*o --oo*oo- .ooo-##- .-###--. ..---...");
            case "mineral_sand_vein" -> fruit(0xdfb179, 0x777986, "........ ..+..o.. ....+#.. .o.+##-. .++#-oo. +#oo###- o##-o##- --------");
            case "molybdenum_vein" -> fruit(0x91aeca, 0xffb05d, "...+#... .+.+#-.. .##-#-+# .o#o##-- +oo##--. -##--##. .--##--. ...--...");
            case "monazite_vein" -> fruit(0xc77a43, 0xb58ac4, "....+... ..++##.. .+###-.. .+##o-#. .+##oo#- .-##o#-- ..-###-. ...---..");
            case "naquadah_vein" -> fruit(0x374955, 0x64ff8b, "..++++.. .+#oo#-. +#o--o#- ##-oo-## ##-oo-## -#o--o#- .-#oo#-. ..----..");
            case "nether_quartz_vein" -> fruit(0xffefe1, 0xdb5341, "...++... ...+#-.. .+.+#-.. +#-+#-.+ +#-+#-+# .#-+#-#- .o#--oo. ..oooo..");
            case "nickel_vein" -> fruit(0xe4df96, 0x6dada6, "........ ..++.... .+##-**. +#oo-oo- #o-++##- -#+###-. .-###-.. ..---...");
            case "oilsands_vein" -> fruit(0x444252, 0xd8a578, "....#... ...+#... ..+###.. ..+##-.. .*#--#o. *oo##ooo .oo--oo. ..oooo..");
            case "olivine_vein" -> fruit(0x9ecc38, 0x758279, "..+##... .+#-##.. .+#-##.. .+#-##o. .+#-##oo .-#-#oo. ..--oo.. ...--...");
            case "pitchblende_vein" -> fruit(0x485643, 0xc4ee34, "...++... .oo##oo. +oo--oo- ##-oo-## -#-oo-#- .#-..-#. .-oooo-. ..----..");
            case "redstone_vein" -> fruit(0xee2737, 0xff8a65, "....+##. ...+##-. ..+#o-.. .+####-. .---o##. ...+#-.. ..+#-... ..#-....");
            case "saltpeter_vein" -> fruit(0xf3eecb, 0x6ac8fe, "..+..... .+#-..+o .+#-.+oo +##-+##. -##oo#-. ..+##--. .+####-. .------.");
            case "salts_vein" -> fruit(0xeaf3fc, 0xfa929d, "...***.. ...*oo.. +++*oo-. +##-..++ +##-.+#- ---+*##- ..*oo--. ..ooo...");
            case "sapphire_vein" -> fruit(0x4068ed, 0x36c994, "...++... ..+#-#.. .+#--##. +##--##- .###--#. ..o##o.. ..*oo*.. ...oo...");
            case "scheelite_vein" -> fruit(0xeebe52, 0x88bdeb, "..+..+.. .+##+#-. .+##-#-. .+#--#-. oo#oo##o .o##oo-. ..--#-.. ...--...");
            case "sheldonite_vein" -> fruit(0xf6efbc, 0xc67669, "...+++#. ..+####- .+##-o-- .-oo*o.. .*oo#++# +##-##-- -###--.. .---....");
            case "sulfur_vein" -> fruit(0xffe540, 0xf39a43, "....+... ...+#... .+.+##.. .#+###-. +###oo#- #++#o##- .#-#oo-. ..----..");
            case "tetrahedrite_vein" -> fruit(0xa94842, 0xf2995c, "...+.... ..+#-... ..+#-+.. .+##-#-. .+oo-##. +oo#-##- ####---- .------.");
            case "topaz_vein" -> fruit(0xf2a13b, 0x67dcf7, "...++... ..+##-.. .+o##o-. .+o##o-. .-o##o-. ..-##-.. ...--... ...-....");
            default -> { return false; }
        }
        return true;
    }

    private void fruit(int mineral, int companion, String drawing) {
        leaves();
        spark(hi(mineral), 5, 7, 2);
        spark(hi(companion), 26, 12, 2);
        String[] rows = drawing.split(" ");
        for (int pass = 0; pass < 2; pass++) {
            for (int row = 0; row < 8; row++) for (int col = 0; col < 8; col++) {
                char cell = rows[row].charAt(col);
                if (cell == '.') continue;
                int x = 8 + 2 * col, y = 4 + 2 * row;
                if (pass == 0) box(INK, x - 1, y - 1, 4, 4);
                else {
                    int color = switch (cell) {
                        case '+' -> hi(mineral);
                        case '#' -> mineral;
                        case '-' -> lo(mineral);
                        case 'o' -> companion;
                        case '*' -> hi(companion);
                        default -> throw new IllegalArgumentException(drawing);
                    };
                    box(color, x, y, 2, 2);
                }
            }
        }
    }

    private void leaves() {
        stroke(INK, 16, 17, 16, 28, 5);
        stroke(GREEN, 16, 18, 16, 28, 2);
        for (int sign : new int[]{-1, 1}) {
            int tip = 16 + 14 * sign;
            poly(INK, 16, 29, 16, 22, 16 + 6 * sign, 18, tip, 16, tip - 2 * sign, 24, 16 + 7 * sign, 29);
            poly(TEAL, 16, 27, 16, 23, 16 + 6 * sign, 20, tip - 2 * sign, 18, tip - 4 * sign, 23, 16 + 6 * sign, 27);
            poly(GREEN, 16, 25, 16 + 5 * sign, 20, tip - 2 * sign, 18, 16 + 5 * sign, 24);
            stroke(LIME, 16 + 4 * sign, 22, tip - 3 * sign, 19, 2);
        }
    }

    private void seed() {
        poly(INK, 6, 23, 10, 14, 20, 11, 25, 18, 22, 27, 13, 30);
        poly(0x844550, 8, 23, 11, 16, 19, 13, 23, 18, 21, 25, 13, 28);
        poly(0xf0aa66, 9, 22, 12, 16, 19, 13, 14, 23);
        stroke(LIME, 16, 19, 18, 9, 3);
        poly(INK, 17, 14, 9, 11, 5, 4, 13, 4, 18, 9, 24, 3, 30, 3, 25, 12);
        poly(GREEN, 17, 12, 10, 9, 8, 6, 13, 6, 17, 10, 24, 5, 27, 5, 24, 10);
        box(LIME, 19, 9, 3, 3);
    }

    private void essence() {
        ball(0x59b848, 16, 16, 11);
        diamond(INK, 16, 16, 7, 9);
        diamond(LIME, 16, 16, 5, 7);
        diamond(LIGHT, 16, 16, 2, 4);
        spark(GREEN, 6, 6, 3);
        spark(LIME, 26, 24, 3);
    }

    private void space() {
        leaves();
        ball(0x6c66e5, 16, 13, 11);
        poly(INK, 1, 21, 6, 15, 24, 8, 31, 7, 26, 13, 8, 20);
        poly(CYAN, 3, 19, 15, 13, 29, 8, 25, 12, 8, 19);
        spark(GOLD, 16, 13, 5);
        spark(LIGHT, 5, 6, 2);
    }

    private void algae(int c, int kind) {
        // Bulbous colonies, broad fronds, seed pods, ribbons and branching coral-like stems.
        for (int i = -1; i <= 1; i++) {
            int x = 16 + i * 9, y = 5 + Math.abs(i) * 6;
            stroke(INK, 16, 28, x, y, 5);
            stroke(c, 16, 27, x, y, 3);
            switch (kind) {
                case 0 -> {
                    ball(c, x, y + 1, 5);
                    ball(c, x - i * 3, y + 8, 4);
                    ball(hi(c), x - i * 2, y + 14, 3);
                }
                case 1 -> {
                    poly(INK, x, y - 3, x + 4, y + 2, x + 3, y + 10, 16, 26, x - 4, y + 7, x - 4, y + 2);
                    poly(c, x, y - 1, x + 2, y + 3, x + 1, y + 10, 16, 24, x - 2, y + 6, x - 2, y + 3);
                    stroke(hi(c), x, y + 2, x, y + 7, 2);
                }
                case 2 -> {
                    for (int j = 0; j < 3; j++) {
                        int bx = x - i * 2 * j + (j == 1 ? 2 : -1);
                        ball(j == 1 ? 0xea8d33 : c, bx, y + j * 6, 4);
                    }
                }
                case 3 -> {
                    for (int j = 0; j < 3; j++) {
                        int bx = x - i * j * 2, by = y + j * 5;
                        stroke(INK, bx - 2, by + 4, bx + 2, by, 5);
                        stroke(hi(c), bx - 2, by + 4, bx + 2, by, 3);
                    }
                }
                case 4 -> {
                    for (int dir : new int[]{-1, 1}) {
                        stroke(INK, x, y + 6, x + 3 * dir, y, 4);
                        stroke(hi(c), x, y + 6, x + 3 * dir, y, 2);
                        stroke(c, x - i * 2, y + 11, x - i * 2 + 4 * dir, y + 8, 3);
                    }
                }
            }
        }
        for (int side : new int[]{-1, 1}) {
            stroke(INK, 16, 25, 16 + 6 * side, 28, 4);
            stroke(c, 16, 25, 16 + 6 * side, 28, 2);
        }
    }

    private void fiber(int c, int knots) {
        for (int offset = 0; offset <= 8; offset += 2) {
            int twist = offset % 4 == 0 ? 2 : 0;
            stroke(INK, 5 + offset, 20 + offset, 18 + offset, 4 + offset, 5);
            stroke(c, 5 + offset, 20 + offset, 18 + offset, 4 + offset, 3);
            stroke(hi(c), 5 + offset, 19 + offset, 16 + offset, 6 + offset + twist, 2);
        }
        stroke(INK, 10, 10, 22, 22, 6);
        stroke(COPPER, 10, 10, 22, 22, 4);
        for (int i = 0; i < knots; i++) {
            int p = 16 - (knots - 1) * 2 + 4 * i;
            stroke(GOLD, p - 1, p + 2, p + 2, p - 1, 2);
        }
    }

    /** A faceted pillar with a darker right edge and a pointed cap. */
    private void prism(int c, int x, int top, int bottom, int r) {
        int shoulder = top + r, foot = bottom - r / 2;
        poly(INK, x, top, x + r, shoulder, x + r, foot, x, bottom, x - r, foot, x - r, shoulder);
        poly(lo(c), x, top + 2, x + r - 1, shoulder, x + r - 1, foot - 1,
                x, bottom - 2, x - r + 1, foot - 1, x - r + 1, shoulder);
        poly(c, x - r + 1, shoulder, x + r / 3, shoulder + 2, x + r / 3, bottom - 2, x - r + 1, foot - 1);
        poly(hi(c), x - r + 1, shoulder, x, top + 2, x + r / 3, shoulder + 2);
        poly(c, x, top + 2, x + r - 1, shoulder, x + r / 3, shoulder + 2);
        box(hi(c), x - r + 2, shoulder + 1, 2, Math.max(2, foot - shoulder - 3));
    }

    // Washing yields a rocky concentrate. Infusion and centrifuging take it down separate routes.
    private void washed(Mineral m) {
        poly(INK, 2, 20, 6, 11, 15, 5, 24, 8, 30, 20, 21, 28, 8, 27);
        poly(SLATE, 4, 19, 7, 12, 16, 7, 23, 9, 28, 20, 20, 26, 9, 25);
        poly(STEEL, 4, 19, 7, 12, 16, 7, 23, 9, 17, 14, 9, 16);
        poly(DARK, 6, 22, 17, 22, 27, 17, 28, 20, 20, 26, 9, 25);
        diamond(lo(m.color), 15, 16, 10, 8);
        diamond(m.color, 15, 15, 8, 6);
        diamond(hi(m.color), 12, 14, 4, 3);
        stroke(m.accent, 11, 22, 16, 17, 2);
        stroke(m.accent, 16, 17, 19, 18, 2);
        spark(CYAN, 24, 6, 3);
    }

    private void crude(Mineral m) {
        for (int i = 0; i < 3; i++) {
            int x = 16 + (i == 0 ? 0 : i == 1 ? -7 : 7), y = i == 0 ? 11 : 20;
            poly(INK, x - 7, y + 2, x - 3, y - 6, x + 4, y - 6, x + 7, y + 2, x + 2, y + 7, x - 5, y + 5);
            diamond(m.color, x, y, 6, 6);
            poly(hi(m.color), x - 5, y, x - 2, y - 4, x + 3, y - 4, x, y);
            poly(lo(m.color), x - 4, y + 4, x + 5, y - 1, x + 5, y + 2, x + 2, y + 5);
            box(m.accent, x - 3, y, 3, 3);
        }
        diamond(m.color, 6, 10, 3, 3);
        diamond(m.accent, 16, 26, 3, 4);
        diamond(hi(m.color), 25, 8, 2, 2);
    }

    private void clean(Mineral m) {
        prism(m.color, 16, 2, 30, 9);
        diamond(lo(m.color), 16, 17, 7, 8);
        mark(m, 17);
        spark(LIGHT, 22, 9, 4);
        spark(hi(m.color), 5, 21, 2);
    }

    private void infiltrated(Mineral m) {
        prism(m.color, 16, 2, 30, 8);
        for (int y : new int[]{18, 24}) {
            stroke(INK, 5, y, 27, y - 9, 4);
            stroke(m.accent, 5, y, 27, y - 9, 2);
            box(LIGHT, 7, y - 2, 3, 2);
        }
        diamond(INK, 16, 16, 5, 6);
        diamond(hi(m.accent), 16, 16, 3, 4);
    }

    private void cluster(Mineral m) {
        prism(m.color, 8, 9, 27, 6);
        prism(blend(m.color, m.accent, .3), 24, 6, 26, 6);
        prism(m.color, 16, 1, 31, 8);
        diamond(lo(m.color), 16, 17, 7, 8);
        mark(m, 17);
        for (int x : new int[]{7, 22}) {
            diamond(INK, x, 24, 5, 6);
            diamond(m.accent, x, 24, 4, 4);
            diamond(hi(m.accent), x - 1, 23, 2, 2);
        }
        spark(LIGHT, 12, 8, 3);
    }

    private void etched(Mineral m) {
        poly(INK, 2, 13, 16, 3, 30, 13, 30, 20, 16, 30, 2, 20);
        poly(lo(m.color), 4, 14, 28, 14, 28, 19, 16, 28, 4, 19);
        diamond(m.color, 16, 14, 14, 10);
        diamond(hi(m.color), 16, 14, 12, 8);
        diamond(INK, 16, 14, 10, 7);
        for (int x : new int[]{8, 22}) box(m.accent, x, 20, 2, 3);
        mark(m, 14);
    }

    private void mark(Mineral m, int y) {
        switch (m) {
            case ORIGIN -> {
                box(m.accent, 15, y, 2, 5);
                stroke(m.accent, 16, y + 1, 12, y - 3, 2);
                stroke(m.accent, 16, y + 1, 20, y - 3, 2);
            }
            case STAR -> {
                box(m.accent, 15, y - 5, 2, 10);
                box(m.accent, 11, y - 1, 10, 2);
                box(LIGHT, 15, y - 1, 2, 2);
            }
            case SOUL -> {
                diamond(m.accent, 16, y, 6, 5);
                diamond(INK, 16, y, 2, 3);
            }
            case REMNANT -> {
                stroke(m.accent, 13, y - 3, 19, y + 3, 2);
                stroke(m.accent, 13, y + 3, 19, y - 3, 2);
            }
        }
    }

    /** Vibrant Crystal is the autoclave precursor of both the Enderium and Mithril cuts. */
    private void cut(int c, int finish) {
        poly(INK, 5, 10, 12, 3, 22, 3, 27, 9, 27, 22, 21, 29, 10, 29, 5, 22);
        poly(c, 7, 10, 13, 5, 21, 5, 25, 10, 25, 21, 20, 27, 11, 27, 7, 21);
        poly(hi(c), 7, 10, 13, 5, 21, 5, 19, 10, 11, 11, 7, 21);
        poly(lo(c), 11, 27, 13, 22, 19, 21, 25, 10, 25, 21, 20, 27);
        if (finish == 0) {
            diamond(lo(c), 16, 16, 7, 9);
            diamond(hi(c), 16, 16, 5, 7);
            spark(LIGHT, 16, 16, 4);
        } else if (finish == 1) {
            diamond(INK, 16, 16, 14, 8);
            diamond(PURPLE, 16, 16, 10, 5);
            diamond(INK, 16, 16, 3, 6);
            box(LIGHT, 12, 13, 2, 2);
        } else {
            for (int d : new int[]{-1, 1}) {
                stroke(INK, 16, 23, 16 + d * 12, 11, 5);
                stroke(GOLD, 16, 23, 16 + d * 12, 11, 3);
            }
            spark(LIGHT, 16, 12, 5);
        }
    }

    private void enderDiamond() {
        poly(INK, 1, 12, 9, 4, 23, 4, 31, 12, 16, 29);
        poly(TEAL, 4, 12, 10, 6, 22, 6, 28, 12, 16, 26);
        poly(hi(CYAN), 4, 12, 10, 6, 16, 6, 10, 12);
        poly(CYAN, 10, 12, 16, 6, 22, 12);
        poly(lo(TEAL), 10, 12, 22, 12, 16, 26);
        diamond(PURPLE, 16, 15, 3, 5);
        spark(LIGHT, 21, 8, 3);
    }

    private void charged() {
        poly(INK, 4, 27, 8, 11, 24, 2, 28, 9, 21, 23, 9, 30);
        poly(lo(PINK), 6, 26, 10, 12, 23, 4, 26, 9, 20, 22, 9, 28);
        poly(PINK, 6, 26, 10, 12, 23, 4, 17, 17);
        stroke(hi(PINK), 10, 13, 18, 8, 3);
        stroke(INK, 5, 17, 27, 14, 5);
        stroke(CYAN, 5, 17, 27, 14, 3);
        ball(GOLD, 5, 17, 4);
        ball(GOLD, 27, 14, 4);
        poly(LIGHT, 16, 7, 21, 7, 16, 14, 21, 14, 11, 25, 14, 17, 10, 17);
    }

    private void chip() {
        for (int i = 7; i < 26; i += 4) {
            box(GOLD, 2, i, 28, 2);
            box(GOLD, i, 2, 2, 28);
        }
        plate(0x323654, 5, 5, 22, 22);
        plate(PURPLE, 8, 8, 16, 16);
        diamond(CYAN, 16, 16, 7, 7);
        diamond(INK, 16, 16, 4, 4);
        spark(LIGHT, 16, 16, 3);
        box(RED, 6, 6, 2, 2);
    }

    private void scintillator() {
        poly(INK, 4, 17, 18, 3, 27, 5, 29, 14, 15, 28, 5, 27);
        poly(GREEN, 6, 18, 19, 5, 25, 7, 27, 13, 14, 26, 7, 25);
        poly(LIME, 6, 18, 19, 5, 25, 7, 12, 20);
        poly(lo(GREEN), 12, 20, 25, 7, 27, 13, 14, 26);
        stroke(LIGHT, 9, 17, 20, 6, 2);
        spark(GOLD, 22, 15, 6);
        spark(LIGHT, 8, 7, 3);
    }

    private void boule() {
        // Cylindrical SiC boule with a ground flat and an iridescent cut face.
        for (int y = 8; y <= 23; y++) {
            oval(INK, 5, y, 22, 8);
            oval(y % 3 == 0 ? SLATE : DARK, 7, y, 18, 6);
        }
        box(TEAL, 8, 11, 2, 14);
        box(PURPLE, 11, 12, 1, 15);
        box(0x687ea1, 14, 13, 3, 15);
        box(0x5f4ca8, 20, 12, 2, 14);
        oval(INK, 5, 2, 22, 13);
        oval(ICE, 7, 3, 18, 10);
        oval(0x344c72, 7, 4, 18, 8);
        poly(CYAN, 8, 9, 14, 4, 18, 4, 10, 11);
        poly(PURPLE, 13, 11, 21, 5, 23, 6, 17, 11);
        box(STEEL, 11, 12, 10, 2);
    }

    private void catalyst(boolean shard) {
        if (shard) {
            poly(INK, 5, 28, 10, 11, 25, 4, 22, 20, 12, 29);
            poly(GOLD, 8, 26, 12, 12, 23, 7, 20, 19, 12, 26);
            poly(hi(GOLD), 8, 26, 12, 12, 23, 7, 15, 17);
            poly(lo(GOLD), 12, 26, 18, 16, 23, 7, 20, 19);
            diamond(TEAL, 24, 24, 4, 5);
            spark(LIME, 8, 7, 3);
        } else {
            prism(GOLD, 16, 2, 30, 9);
            for (int d : new int[]{-1, 1}) {
                stroke(INK, 16, 23, 16 + 11 * d, 18, 5);
                stroke(INK, 16 + 11 * d, 18, 16 + 12 * d, 10, 5);
                stroke(TEAL, 16, 23, 16 + 11 * d, 18, 3);
                stroke(LIME, 16 + 11 * d, 18, 16 + 12 * d, 10, 3);
            }
            diamond(INK, 16, 15, 6, 8);
            diamond(LIME, 16, 15, 4, 6);
            spark(LIGHT, 16, 15, 3);
        }
    }

    private void mana() {
        diamond(INK, 16, 16, 12, 15);
        diamond(BLUE, 16, 16, 10, 13);
        poly(CYAN, 6, 16, 16, 3, 21, 16, 16, 26);
        poly(hi(CYAN), 6, 16, 16, 3, 13, 16);
        spark(LIGHT, 16, 16, 6);
        spark(CYAN, 6, 6, 2);
        spark(PURPLE, 26, 25, 3);
    }
}
