// SPDX-License-Identifier: MIT
package dev.gtoceum.artwork;

import java.awt.Color;
import java.awt.Graphics2D;
import java.util.Locale;

import static dev.gtoceum.artwork.Artwork.blend;

/** Cutout layers for GregTech's sided machine models. All coordinates are in 32-pixel sprites. */
final class MachineFaces {
    private enum Shell { COIL, ROTOR, MILL, TERMINAL, KILN, STEAM, HATCH, VESSEL }

    // Each 8x8 drawing uses two pixels per cell. Steel (= :), copper (o), enamel (# -) and lit glass (+).
    private enum Design {
        LIGHTNING_ROD(Shell.COIL, 0xffd047, "....+##. ...+##.. ..+##... .+####-. .---+#.. ...+#... ..+#.... ..#....."),
        NAQUADAH_REACTOR(Shell.ROTOR, 0x6fe36b, "..####.. .#....#. o..==..o o.++++.o o.++++.o o..::..o .#....#. ..----.."),
        ROCKET_ENGINE(Shell.COIL, 0xff7445, "..====.. ...oo... ..:==:.. .:====:. ::====:: .#+##+#. ..#++#.. ...##..."),
        SEMI_FLUID(Shell.ROTOR, 0x56d7cb, "...##... ...##... ..+###.. .+####-. .+####-. .####--. ..----.. .o====o."),
        THERMAL_GENERATOR(Shell.KILN, 0xff9641, ".#..#.#. ..+.#..+ .+.#..+. .#..#.#. ........ ======== :oooooo: .::::::."),

        ACCELERATE_HATCH(Shell.HATCH, 0x41d6f5, "+#..+#.. .+#..+#. ..+#..+# ...#-..# ..+#..+# .+#..+#. +#..+#.. ........"),
        OVERCLOCK_HATCH(Shell.HATCH, 0xff9664, "..####.. .#....#. #..+...# #..+...# #..++#.# #......# .-....-. ..----.."),
        THREAD_HATCH(Shell.HATCH, 0xb685ff, ".++..++. .##..##. .-#..#-. ..#..#.. ..#++#.. ...##... ...##... ...++..."),

        ARC_GENERATOR(Shell.COIL, 0x76bcff, "........ .....+.. ==..+.== :o=#++=o :o=.+.=o ==.+..== ..+..... ........"),
        CLUSTER(Shell.MILL, 0xe59c59, ".==..==. =::==::= .::..::. ...==... ==+::+== ::-::-:: .==..==. .::..::."),
        CRYSTAL_EXCITER(Shell.ROTOR, 0xe67cf4, "...++... ..+###.. .+###--. .+###--. ..##--.. o..#-..o :o.++.o: .:====:."),
        DATA_EXPORT_MACHINE(Shell.TERMINAL, 0x49cfac, ".======. =..++..= =..++..= =.++++.= =..##..= :......: :.oooo.: .::::::."),
        DEHYDRATOR(Shell.MILL, 0x60c8ff, "...#..#. ..+#..+. .+#--... .##--.#. ..--..+. ======== ..oooo.. .::::::."),
        HEATER(Shell.KILN, 0xf86834, "...oo... ..o::o.. .o..+.o. o..++..o :.+#+#.: :.#++#.: :..--..: oo:oo:oo"),
        LAMINATOR(Shell.MILL, 0x8cd2ee, "...===.. ..====.. .====... oooooooo :::::::: ...#++#. ..#++#-. .####--."),
        LASER_WELDER(Shell.COIL, 0xff596d, ".======. ..::::.. ...oo... ...++... .#.+..#. ..#++#.. ===++=== ::::::::"),
        LOOM(Shell.MILL, 0xf5bd7b, ".=.=.=.. o=o=o=oo .#.#.#.. =#=#=#== .#.#.#.. o#o#o#oo .+.+.+.. .-.-.-.."),
        MOLTEN_CORE(Shell.KILN, 0xff582b, "..=oo=.. ..::::.. ...+#... ...+#... =...#..= :+#++##: .:----:. ..::::.."),
        NEUTRON_COMPRESSOR(Shell.COIL, 0xc790ff, "=......= ==.##.== :=....=: o:=++=:o o:=++=:o :=....=: ==.##.== =......="),
        PRIMITIVE_BLAST_FURNACE_HATCH(Shell.KILN, 0xfc864b, "oo:oo:oo .======. o=....=o o=#++#=o o=----=o .======. ..:oo:.. oo:oo:oo"),
        RAYBEAM_GENERATOR(Shell.ROTOR, 0x6af8e8, "...##... .#....#. ..#..#.. #..++..# #..++..# ..#..#.. .#....#. ...##..."),
        ROLLING(Shell.MILL, 0xe6c67a, ".======. o======o .::::::. ##++++## .======. o======o .::::::. ........"),
        STEAM_VACUUM_PUMP(Shell.STEAM, 0x83e4f2, "..====.. .=..+#=. =..+#..= =..o...= .:....:. ..::::.. ...oo... ==oooo=="),
        UNPACKER(Shell.MILL, 0xf0b347, "..+..+.. .+....+. ==....== :o====o: .o#++#o. .o####o. .o----o. .::::::."),
        VACUUM_PUMP(Shell.ROTOR, 0x6db0ef, "..=oo=.. .=....=. =.#.++.= o..#+..o o..##..o =.+..#.= .:....:. ..:oo:.."),
        WORLD_DATA_SCANNER(Shell.TERMINAL, 0x57e99c, "==.##.== =.#..#.= .##..##. ++++++++ #.#..#.# .##..##. =.#..#.= ==.--.=="),

        ANNIHILATE_GENERATOR(Shell.ROTOR, 0xffac38, "...++... .o....o. ..####.. +.#++#.+ +.#++#.+ ..####.. .o....o. ...++..."),
        ATOMIC_ENERGY_EXCITATION_PLANT(Shell.ROTOR, 0x95f15b, ".##..##. #..##..# .#....#. .#.+-.#. .#.-+.#. .#....#. #..##..# .##..##."),
        BIOCHEMICAL_EXTRACTION(Shell.VESSEL, 0xaee759, ".##...#. .+##.##. ..-##-.. ...##... ======== .::::::. ...++... ...##..."),
        BIOCHEMICAL_REACTION(Shell.VESSEL, 0x48eb96, "..====.. ..=..=.. ..=+.=.. .=..#.=. =##++##= :+####-: :####--: .::::::."),
        CRYSTAL_BUILDER(Shell.VESSEL, 0x8b9fff, "...+#... ..++#-.. #.+##-.# +#.##.#+ #-.##.-# .#-##-#. o======o .::::::."),
        DRILLING_CONTROL_CENTER(Shell.MILL, 0xf5c04e, "..====.. ..:oo:.. .######. .-##++-. ..++##.. ..##--.. ::.##.:: oo....oo"),
        DRONE_CONTROL_CENTER(Shell.TERMINAL, 0x5dddf3, "........ ===..=== .o....o. .######. ..:++:.. .-....-. .#....#. ........"),
        EXTREME_COMPRESSOR(Shell.MILL, 0xfb7d75, ".=....=. :=....=: :=:##:=: o=:++:=o o=:++:=o :=:##:=: :=....=: .=....=."),
        EXTREME_ELECTRIC_FURNACE(Shell.KILN, 0xfb5a45, ".==..==. .oo..oo. ..+..+.. .+..+... .######. =#++++#= .:----:. ..::::.."),
        FIELD_EXTRUDER_FACTORY(Shell.COIL, 0x70dccb, "...==... ...=:... ##.=:... +##+++++ ###--### ##.=:... ...=:... ...::..."),
        LARGE_STEAM_MIXER(Shell.STEAM, 0x58bde6, ".==..==. .oo..oo. .oo..oo. =oo..oo= :##++##: :==##==: .:----:. ..::::.."),
        LARGE_STEAM_ORE_WASHER(Shell.STEAM, 0x7aa6ff, "ooo==ooo .+....+. .#.++.#. ..====.. .=o::o=. =#++++#= .:----:. ..oooo.."),
        LIGHTNING_ARC(Shell.COIL, 0xaedefc, "...++#.. ..+#.... .+####-. =..+#..= o..+...o o..#...o o.====.o ::::::::"),
        MAGNETIC_ENERGY_REACTION_FURNACE(Shell.COIL, 0xf474ae, "##....## =#..o.#= =..oo..= #.o++o.# #.o++o.# .#oooo#. ..====.. .::::::."),
        MEGA_BATH_TANK(Shell.VESSEL, 0x49bcf8, "..====.. ...::... .======. .:o::o:. =#++++#= :##==##: :------: .::::::."),
        MOLECULAR_ASSEMBLY_FACTORY(Shell.TERMINAL, 0xb984fa, "##....## ##.==.## ..:..:.. .=.++.=. .=.++.=. ..:..:.. ##.==.## ##....##"),
        MOLECULAR_TRANSFORMER(Shell.COIL, 0x65e4c7, "........ ...++... ...##... ..=..=.. .:....:. +#....#+ ##====## ........"),
        NETHER_REACTOR_CORE(Shell.KILN, 0xff406e, "..oooo.. .o####o. o##--##o o#-++-#o o#-++-#o o##--##o .o####o. ..oooo.."),
        NEUTRON_VORTEX(Shell.ROTOR, 0x9f81ff, "...####. .##...-# .#.##..# #..++-.# #.-++..# #..##.#. #-...##. .####..."),
        RARITY_FORGE(Shell.KILN, 0xffcf61, "..+###.. .+++###. ..###-.. ...#-... ======== .:::::=. ..:oo:.. .oooooo."),
        SUPERCONDUCTING_ELECTROMAGNETISM(Shell.COIL, 0x62c6ff, "..+..+.. .+....+. ==....== ##....oo ##....oo ##....oo .##==oo. ..::::.."),
        STEAM_CENTRIFUGE(Shell.STEAM, 0x6ec6df, "...==... ...oo... .:.::.:. .oo++oo. ..:--:.. ..:..:.. .=o..o=. .::..::."),
        STEAM_CIRCUIT_ASSEMBLER(Shell.STEAM, 0x8fd764, "..o..o.. .======. o=#--#=o .=#++#=. .=#++#=. o=#--#=o .::::::. ..o..o.."),
        STEAM_CRACKER(Shell.STEAM, 0xfca749, ".=====.. .o...o.. .o.==o=. .o.o.o.o .#.+.#.o .#.#.#.o .#+++#.o .:::::.:"),
        STEAM_MIXER(Shell.STEAM, 0x63ded4, "..====.. ...oo... ...oo... =.=oo=.= :.#==#.: :#++###: .:----:. ..::::.."),
        STEAM_ORE_WASHER(Shell.STEAM, 0x52a9f3, "...=..+. ..=oo... .:oo:.#. .:::..+. #++#..## :.##++.: .:----:. ..::::.."),
        STEAM_PRESSOR(Shell.STEAM, 0xffb657, ".======. ...oo... ...oo... .======. .::::::. ..#++#.. ======== ::::::::"),
        STEAM_SEPARATOR(Shell.STEAM, 0xd6e575, ".=oooo=. ..:oo:.. ...::... ..====.. .=....=. .o....+. oo....## ::....--"),
        STEAM_THERMAL_CENTRIFUGE(Shell.STEAM, 0xf58545, "...==... ...oo... .o.::.o. .o=++=o. ..::::.. .#..#.#. ..++.+.. .#..#.#."),
        // Legacy resource ID for the ME Energy Storage Array. Two parallel storage cells.
        WIRELESS_ENERGY_TOWER(Shell.COIL, 0x68edfa, ".o....o. ===..=== :.:..:.: :#:..:.: :+:..:#: :+:..:+: :#:..:#: ===..===");

        final Shell shell;
        final int color;
        final String[] rows;

        Design(Shell shell, int color, String drawing) {
            this.shell = shell;
            this.color = color;
            this.rows = drawing.split(" ");
            if (rows.length != 8) throw new IllegalArgumentException("Expected eight rows for " + name());
            for (String row : rows) {
                if (row.length() != 8) throw new IllegalArgumentException("Expected eight columns for " + name());
            }
        }
    }

    private static final int INK = 0x0c1420, RECESS = 0x192839, STEEL = 0x8097a7, SILVER = 0xd9f1f3;
    private static final int COPPER = 0xd58345, GOLD = 0xffcf7e;
    private final Graphics2D g;
    private final Design design;
    private final Shell shell;
    private final boolean active, paused, emissive;
    private final int mark, tint, alloy, edge, shade;

    static void draw(String key, Graphics2D g) {
        int split = key.lastIndexOf("/overlay_");
        String folder = key.substring("block/".length(), split);
        String[] suffix = key.substring(split + "/overlay_".length()).split("_");
        var face = new MachineFaces(g, folder, suffix.length > 1 ? suffix[1] : "", key.endsWith("_emissive"));
        boolean generator = key.startsWith("block/generators/");
        switch (suffix[0]) {
            case "front" -> {
                if (generator) face.generatorPort();
                else face.console();
            }
            case "back" -> {
                if (generator) face.console();
                else face.service();
            }
            case "side" -> face.side();
            case "top" -> face.top();
            case "bottom" -> face.bottom();
            default -> throw new IllegalArgumentException(key);
        }
    }

    private MachineFaces(Graphics2D g, String folder, String state, boolean emissive) {
        this.g = g;
        this.emissive = emissive;
        active = state.equals("active");
        paused = state.equals("paused");
        int mk = folder.lastIndexOf("_mk");
        mark = mk < 0 ? 0 : Integer.parseInt(folder.substring(mk + 3));
        // Only the voltage-tier lightning rods use the generator template with a front energy port.
        design = folder.equals("multiblock/lightning_rod") ? Design.LIGHTNING_ARC
                : Design.valueOf(folder.split("/")[1].toUpperCase(Locale.ROOT));
        shell = design.shell;
        // Accelerate marks start at LV. Thread and overclock marks start at UV.
        int voltage = mark + (design == Design.ACCELERATE_HATCH ? 0 : 7);
        tint = mark == 0 ? design.color : blend(design.color, Icon.voltage(voltage), .65);
        alloy = switch (shell) {
            case STEAM -> 0xc68749;
            case KILN -> 0x906756;
            default -> blend(STEEL, tint, .17);
        };
        edge = blend(alloy, shell == Shell.STEAM ? GOLD : SILVER, .77);
        shade = blend(alloy, INK, .58);
    }

    // Hardware never enters the emissive layer. A lit pixel is identical on both layers.
    private void box(int color, int x, int y, int w, int h) {
        if (!emissive) light(color, x, y, w, h);
    }

    private void light(int color, int x, int y, int w, int h) {
        g.setColor(new Color(color));
        g.fillRect(x, y, w, h);
    }

    private void bevel(int x, int y, int w, int h, int cut, int color) {
        for (int i = 0; i < cut; i++) {
            int inset = cut - i;
            box(color, x + inset, y + i, w - 2 * inset, 1);
            box(color, x + inset, y + h - 1 - i, w - 2 * inset, 1);
        }
        box(color, x, y + cut, w, h - 2 * cut);
    }

    private void rim(int x, int y, int w, int h, int cut) {
        bevel(x, y, w, h, cut, INK);
        bevel(x + 1, y + 1, w - 2, h - 2, cut - 1, shade);
        bevel(x + 1, y + 1, w - 3, h - 4, cut - 1, edge);
        bevel(x + 2, y + 2, w - 4, h - 5, cut - 1, alloy);
        bevel(x + 3, y + 3, w - 6, h - 6, Math.max(0, cut - 2), RECESS);
    }

    private void rivet(int x, int y) {
        box(INK, x, y, 3, 3);
        box(alloy, x, y, 2, 2);
        box(edge, x, y, 2, 1);
    }

    private void motif() {
        for (int row = 0; row < 8; row++) for (int col = 0; col < 8; col++) {
            char cell = design.rows[row].charAt(col);
            if (cell == '.') continue;
            int x = 8 + 2 * col, y = 5 + 2 * row;
            if (cell == '+') {
                light(blend(tint, SILVER, active ? .82 : .43), x, y, 2, 2);
                continue;
            }
            int color = switch (cell) {
                case '=' -> SILVER;
                case ':' -> STEEL;
                case 'o' -> COPPER;
                case '#' -> tint;
                case '-' -> blend(tint, RECESS, .52);
                default -> throw new IllegalArgumentException(design.name());
            };
            if (cell == '#' && active) light(color, x, y, 2, 2);
            else {
                box(color, x, y, 2, 2);
                if (row == 7 || design.rows[row + 1].charAt(col) != cell)
                    box(blend(color, INK, .33), x, y + 1, 2, 1);
            }
        }
    }

    // Dash, play and pause stay distinct even on a monochrome display.
    private void lamp(int x, int y) {
        box(INK, x - 1, y - 1, 7, 7);
        if (paused) {
            light(0xffb643, x, y, 2, 5);
            light(0xffb643, x + 3, y, 2, 5);
        } else if (active) {
            light(0x5bffc3, x, y, 2, 5);
            light(0x5bffc3, x + 2, y + 1, 2, 3);
            light(0xc1ffe5, x + 4, y + 2, 1, 1);
        } else {
            light(0x7896ad, x, y + 2, 5, 2);
        }
    }

    // Read left to right in banks of five. These are the mark numbers printed in the model folders.
    private void rank(int x, int y) {
        box(INK, x - 1, y - 1, 16, 7);
        for (int i = 0; i < 15; i++) {
            int px = x + 3 * (i % 5), py = y + 2 * (i / 5);
            if (i < mark) light(blend(tint, SILVER, .28), px, py, 2, 1);
            else box(shade, px, py, 2, 1);
        }
    }

    private void console() {
        switch (shell) {
            case ROTOR -> {
                rim(4, 2, 24, 23, 6);
                for (int x : new int[]{2, 25}) {
                    bevel(x, 9, 5, 9, 1, INK);
                    box(alloy, x + 1, 10, 3, 6);
                    box(edge, x + 1, 10, 1, 5);
                }
            }
            case MILL -> {
                rim(4, 3, 24, 21, 1);
                for (int x : new int[]{2, 25}) {
                    bevel(x, 5, 5, 16, 1, INK);
                    for (int y = 6; y < 20; y += 5) {
                        box(shade, x + 1, y, 3, 4);
                        box(alloy, x + 1, y, 3, 3);
                        box(edge, x + 1, y, 2, 1);
                    }
                }
            }
            case COIL, STEAM -> {
                rim(4, 2, 24, 23, shell == Shell.COIL ? 4 : 2);
                for (int x : new int[]{2, 25}) winding(x, 6);
            }
            case VESSEL -> {
                rim(4, 2, 24, 23, 3);
                sightGlass(2, 5, 5, 7);
                sightGlass(25, 5, 5, 4);
            }
            case KILN -> {
                rim(4, 2, 24, 24, 5);
                for (int y = 10; y <= 20; y += 5) {
                    for (int x : new int[]{2, 25}) {
                        box(INK, x, y, 5, 5);
                        box(alloy, x, y, 4, 4);
                        box(edge, x, y, 4, 1);
                    }
                }
            }
            case TERMINAL, HATCH -> {
                rim(3, 2, 26, 22, 3);
                for (int y = 5; y <= 20; y += 2) box(INK, 6, y, 20, 1);
                for (int x : new int[]{4, 26}) {
                    if (mark == 0) box(tint, x, 7, 2, 11);
                    else {
                        box(INK, x, 7, 2, 11);
                        for (int i = 0; i * 5 < mark; i++) light(tint, x, 15 - i * 4, 2, 3);
                    }
                }
            }
        }
        motif();
        bevel(3, 21, 26, 9, 2, INK);
        bevel(4, 22, 24, 7, 1, shade);
        if (mark > 0) rank(6, 23);
        else {
            for (int i = 0; i < 4; i++) {
                int x = 6 + 4 * i;
                box(INK, x, 23, 3, 5);
                if (active || i == 0) light(tint, x, 24, 2, 3);
                else box(alloy, x, 24, 2, 3);
            }
        }
        lamp(22, 23);
    }

    private void winding(int x, int y) {
        bevel(x, y, 5, 14, 1, INK);
        box(shade, x + 1, y + 1, 3, 12);
        for (int i = 1; i < 13; i += 3) {
            box(COPPER, x, y + i, 5, 2);
            box(GOLD, x + 1, y + i, 2, 1);
        }
    }

    private void sightGlass(int x, int y, int width, int level) {
        bevel(x, y, width, 16, 1, INK);
        for (int cap : new int[]{y + 1, y + 12}) {
            box(alloy, x, cap, width, 3);
            box(edge, x + 1, cap, width - 2, 1);
        }
        int fill = active ? 8 : level;
        box(blend(tint, RECESS, .45), x + 1, y + 12 - fill, width - 2, fill);
        box(edge, x + 1, y + 4, 1, 7);
        light(tint, x + 1, y + 12 - fill, width - 2, 2);
    }

    // The generator template puts a separate voltage-tinted energy port in [8,24) on the front.
    private void generatorPort() {
        bevel(3, 2, 26, 6, 2, INK);
        bevel(4, 3, 24, 4, 1, shade);
        box(edge, 6, 3, 20, 1);
        for (int x : new int[]{3, 24}) {
            bevel(x, 7, 5, 18, 1, INK);
            box(alloy, x + 1, 8, 3, 16);
        }
        switch (design) {
            case LIGHTNING_ROD -> {
                for (int x : new int[]{3, 24}) winding(x, 9);
                for (int x : new int[]{8, 19}) box(COPPER, x, 4, 5, 3);
                light(tint, 14, 3, 4, 2);
                light(tint, 12, 5, 4, 2);
                light(tint, 16, 5, 4, 2);
            }
            case NAQUADAH_REACTOR -> {
                for (int x : new int[]{4, 25}) {
                    box(INK, x, 10, 3, 12);
                    for (int y = 11; y <= 19; y += 4) light(tint, x, y, 3, 2);
                }
                for (int x : new int[]{10, 15, 20}) box(SILVER, x, 3, 2, 4);
            }
            case ROCKET_ENGINE -> {
                for (int x : new int[]{3, 24}) {
                    box(shade, x, 11, 5, 10);
                    for (int y = 11; y < 20; y += 4) box(edge, x, y, 5, 2);
                    light(tint, x, 21, 5, 2);
                }
                for (int x : new int[]{8, 18}) {
                    light(tint, x, 3, 6, 2);
                    light(tint, x + 2, 5, 2, 2);
                }
            }
            case SEMI_FLUID -> {
                for (int x : new int[]{4, 25}) {
                    box(RECESS, x, 9, 3, 14);
                    box(tint, x, 13, 3, 10);
                    box(edge, x, 13, 1, 7);
                    light(tint, x, 12, 3, 1);
                }
                light(tint, 15, 3, 2, 2);
                light(tint, 13, 5, 6, 2);
            }
            case THERMAL_GENERATOR -> {
                for (int x : new int[]{3, 24}) {
                    for (int y = 9; y < 23; y += 4) {
                        box(INK, x, y, 5, 2);
                        light(tint, x + 1, y, 3, 1);
                    }
                }
                for (int x = 7; x < 26; x += 3) box(COPPER, x, 3, 2, 4);
            }
            default -> throw new IllegalArgumentException(design.name());
        }
        bevel(4, 24, 24, 6, 1, INK);
        for (int x = 6; x < 19; x += 3) {
            box(shade, x, 25, 2, 4);
            box(alloy, x, 25, 2, 1);
        }
        lamp(21, 25);
    }

    private void grille(int x, int y, int width, int slats) {
        box(INK, x, y, width, slats * 3 + 1);
        for (int i = 0; i < slats; i++) {
            box(shade, x + 1, y + 1 + i * 3, width - 2, 2);
            box(alloy, x + 1, y + 1 + i * 3, width - 2, 1);
        }
    }

    private void fan(int cy) {
        rim(6, cy - 10, 20, 20, 6);
        for (int i = 0; i < 4; i++) {
            box(shade, 13, cy - 6, 5, 3);
            box(alloy, 13, cy - 6, 4, 2);
            box(alloy, 16, cy - 4, 3, 3);
            box(edge, 13, cy - 6, 4, 1);
            g.rotate(Math.PI / 2, 16, cy);
        }
        bevel(13, cy - 3, 6, 6, 2, INK);
        bevel(14, cy - 2, 4, 4, 1, tint);
        box(edge, 15, cy - 2, 2, 1);
    }

    private void side() {
        switch (shell) {
            case ROTOR -> fan(14);
            case VESSEL -> {
                for (int y : new int[]{9, 15}) {
                    box(INK, 9, y, 14, 4);
                    box(COPPER, 9, y + 1, 14, 2);
                }
                sightGlass(6, 5, 8, 4);
                sightGlass(18, 5, 8, 7);
            }
            case STEAM, COIL -> {
                for (int y : new int[]{7, 16}) {
                    bevel(4, y, 24, 6, 1, INK);
                    box(alloy, 5, y + 1, 22, 3);
                    box(edge, 5, y + 1, 22, 1);
                }
                for (int x : new int[]{7, 20}) winding(x, 7);
                if (shell == Shell.COIL) winding(14, 7);
            }
            case TERMINAL, HATCH -> {
                for (int y = 6; y < 21; y += 5) {
                    bevel(4, y, 24, 5, 1, INK);
                    box(shade, 5, y + 1, 22, 3);
                    box(alloy, 6, y + 1, 13, 1);
                    box(tint, 21, y + 1, 4, 2);
                }
            }
            case KILN, MILL -> {
                rim(4, 6, 24, 17, 2);
                grille(7, 8, 18, 4);
                if (shell == Shell.MILL) box(STEEL, 15, 8, 2, 13);
            }
        }
        if (mark > 0) rank(6, 23);
        else {
            bevel(6, 22, 15, 5, 1, INK);
            light(tint, 8, 23, active ? 9 : 5, 2);
            rivet(17, 23);
        }
        lamp(22, 22);
    }

    private void service() {
        rim(5, 7, 22, 21, 4);
        for (int x : new int[]{5, 24}) {
            rivet(x, 11);
            rivet(x, 21);
        }
        if (shell == Shell.COIL || shell == Shell.STEAM) {
            winding(10, 11);
            winding(17, 11);
        } else {
            grille(9, 12, 14, 4);
        }
        if (mark > 0) rank(6, 5);
        else {
            bevel(6, 5, 15, 6, 1, INK);
            for (int x = 8; x <= 17; x += 5) {
                box(alloy, x, 6, 2, 4);
                light(tint, x, 6, 2, 2);
            }
        }
        lamp(21, 5);
    }

    private void top() {
        if (shell == Shell.MILL || shell == Shell.TERMINAL || shell == Shell.HATCH) {
            for (int x : new int[]{4, 17}) {
                rim(x, 8, 11, 19, 2);
                grille(x + 2, 11, 7, 4);
            }
        } else fan(18);
        if (mark > 0) rank(12, 5);
        else {
            bevel(12, 5, 13, 5, 1, INK);
            box(shade, 13, 6, 11, 3);
            light(tint, 14, 6, 9, 2);
        }
        lamp(6, 5);
    }

    private void bottom() {
        switch (shell) {
            case COIL, STEAM, VESSEL -> {
                for (int y : new int[]{6, 22}) {
                    box(INK, 9, y, 14, 4);
                    box(COPPER, 9, y + 1, 14, 2);
                    box(GOLD, 11, y + 1, 10, 1);
                }
            }
            case MILL, KILN -> {
                grille(9, 5, 14, 2);
                grille(9, 21, 14, 2);
            }
            case TERMINAL, HATCH -> {
                for (int x = 11; x <= 20; x += 3) {
                    box(INK, x - 1, 6, 4, 4);
                    box(GOLD, x, 7, 2, 3);
                }
            }
            case ROTOR -> {
                rim(7, 5, 18, 22, 5);
                for (int y : new int[]{7, 23}) rivet(15, y);
            }
        }
        for (int x : new int[]{4, 22}) {
            bevel(x, 4, 6, 24, 2, INK);
            box(shade, x + 1, 6, 4, 20);
            box(alloy, x + 1, 7, 1, 18);
            rivet(x + 2, 7);
            rivet(x + 2, 22);
        }
        rim(8, 9, 16, 14, 3);
        for (int x : new int[]{10, 20}) light(tint, x, 13, 2, 6);
        lamp(14, 14);
        if (mark > 0) rank(9, 23);
    }
}
