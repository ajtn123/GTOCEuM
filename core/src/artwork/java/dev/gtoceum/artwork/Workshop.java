// SPDX-License-Identifier: MIT
package dev.gtoceum.artwork;

import java.awt.Graphics2D;

/** Mechanical parts, utility covers and the different families of mobile equipment. */
final class Workshop extends Icon {
    private static final int MAX = 0x5160ff;
    private static final int[] COILS = {0xc078c7, 0x4489ff, 0xb85da8, 0x54b260, 0xde383c, MAX};

    Workshop(Graphics2D g) {
        super(g);
    }

    boolean draw(String id) {
        if (id.startsWith("disposable_")) {
            tool(id.substring("disposable_".length()).replace("_mold", ""), id.endsWith("_mold"));
        } else if (id.contains("_industrial_components_")) {
            String[] parts = id.split("_industrial_components_");
            components(parts[0], parts[1]);
        } else if ((id.startsWith("reactor_") || id.startsWith("depleted_reactor_")) && !id.equals("reactor_fuel_rod")) {
            String[] fuel = id.substring(id.indexOf("reactor_") + "reactor_".length()).split("_");
            rods(fuel[0], fuel[1], id.startsWith("depleted_"));
        } else if (id.startsWith("space_drone_mk") || id.startsWith("space_probe_mk")) {
            int tier = id.charAt(id.length() - 1) - '0';
            if (id.startsWith("space_probe")) satellite(tier);
            else drone(tier, true);
        } else switch (id) {
            case "hv_drone" -> drone(1, false);
            case "ev_drone" -> drone(2, false);
            case "iv_drone" -> drone(3, false);
            case "hyperdimensional_drone" -> drone(7, true);
            case "planet_scan_satellite" -> satellite(4);
            case "drone_ultimate_battery" -> battery();
            case "max_electric_motor", "max_electric_pump", "max_electric_piston" -> actuator(id);
            case "max_emitter", "max_field_generator", "max_sensor", "max_robot_arm" -> device(id);
            case "uhv_voltage_coil" -> coil(0);
            case "uev_voltage_coil" -> coil(1);
            case "uiv_voltage_coil" -> coil(2);
            case "uxv_voltage_coil" -> coil(3);
            case "opv_voltage_coil" -> coil(4);
            case "max_voltage_coil" -> coil(5);
            case "air_vent", "heat_interface", "heat_detector_cover", "gem_item_filter" -> cover(id);
            case "grass_harvester" -> sickle();
            case "cover_inspector" -> magnifier();
            case "bedrock_drill", "bedrock_destroyer" -> drill(id.endsWith("destroyer"));
            case "ingot_field_shape", "ball_field_shape" -> die(id.startsWith("ball"));
            case "grindball_aluminium" -> ball(ICE, 16, 16, 14);
            case "grindball_soapstone" -> ball(0x9fba95, 16, 16, 13);
            case "gold_medal" -> medal();
            case "precision_steam_mechanism" -> movement(true);
            case "timepiece" -> movement(false);
            case "nuclear_clock" -> clock();
            case "scrap", "scrap_box" -> scrap(id.endsWith("_box"));
            case "magnetic_trap", "separation_electromagnet" -> magnet(id.endsWith("trap"));
            case "nuclear_waste" -> barrel();
            case "reactor_fuel_rod" -> rod(ICE, 0);
            case "draconium_antimatter_fuel_rod" -> rod(PURPLE, 1);
            case "cosmic_neutronium_antimatter_fuel_rod" -> rod(CYAN, 2);
            case "cosmic_neutron_plasma_cell" -> {
                vial(PURPLE, GOLD, 6, 1, 20, 29, 17);
                spark(LIGHT, 17, 18, 5);
                spark(PINK, 20, 13, 2);
            }
            default -> { return false; }
        }
        return true;
    }

    // A wide handle can be read on the bare item and in negative relief in the mould.
    private void tool(String name, boolean mold) {
        int grip = mold ? DARK : COPPER, iron = mold ? SLATE : ICE, lit = mold ? STEEL : LIGHT;
        if (mold) {
            plate(STEEL, 1, 1, 30, 30);
            plate(0x627487, 3, 3, 26, 26);
            rivet(6, 6);
            rivet(25, 25);
        }
        int end = mold ? 7 : 4;
        stroke(INK, end, 32 - end, 20, 12, 6);
        stroke(grip, end, 32 - end, 20, 12, 4);
        line(mold ? SLATE : GOLD, end - 1, 31 - end, 17, 13);
        switch (name) {
            case "hammer", "mallet" -> {
                boolean wood = name.equals("mallet");
                int c = wood && !mold ? 0xc18b57 : iron;
                if (wood) {
                    poly(INK, 8, 11, 17, 2, 30, 15, 21, 24);
                    poly(c, 10, 11, 17, 4, 28, 15, 21, 22);
                    poly(lo(c), 21, 17, 28, 15, 21, 22, 17, 18);
                    line(hi(c), 11, 11, 17, 5);
                    stroke(lo(c), 16, 15, 22, 9, 2);
                } else {
                    poly(INK, 10, 9, 17, 2, 22, 7, 22, 10, 28, 13, 29, 21, 20, 16, 16, 15);
                    poly(c, 12, 9, 17, 4, 21, 8, 20, 11, 27, 14, 28, 19, 18, 14);
                    stroke(lit, 13, 9, 17, 5, 2);
                    line(lo(c), 15, 12, 20, 7);
                }
            }
            case "saw" -> {
                poly(INK, 7, 19, 24, 2, 30, 3, 23, 15, 14, 24);
                poly(iron, 9, 19, 24, 4, 28, 4, 22, 14, 14, 22);
                line(lit, 10, 19, 25, 4);
                for (int i = 0; i < 5; i++) box(INK, 14 + 2 * i, 20 - 2 * i, 3, 3);
                stroke(INK, 7, 18, 15, 26, 3);
            }
            case "screwdriver" -> {
                stroke(INK, 13, 19, 26, 6, 4);
                stroke(iron, 13, 19, 26, 6, 2);
                poly(INK, 22, 7, 27, 2, 30, 5, 25, 10);
                line(lit, 23, 8, 27, 4);
            }
            case "file" -> {
                stroke(INK, 14, 18, 25, 7, 9);
                stroke(iron, 14, 18, 25, 7, 7);
                for (int i = 0; i < 6; i++) line(lo(iron), 12 + 2 * i, 15 - 2 * i, 17 + 2 * i, 20 - 2 * i);
            }
            case "wrench" -> {
                stroke(iron, end, 32 - end, 20, 12, 4);
                poly(INK, 15, 13, 16, 6, 20, 2, 25, 2, 21, 8, 24, 11, 30, 7, 30, 12, 26, 16, 19, 17);
                poly(iron, 16, 13, 18, 6, 22, 4, 19, 8, 24, 13, 28, 10, 27, 13, 24, 15, 19, 16);
                line(lit, 17, 11, 19, 6);
                box(INK, end - 1, 31 - end, 2, 2);
            }
            case "wire_cutter" -> {
                stroke(INK, 14, 26, 17, 14, 5);
                stroke(grip, 14, 26, 17, 14, 3);
                poly(INK, 13, 13, 17, 3, 23, 2, 21, 10, 29, 8, 28, 14, 18, 18);
                poly(iron, 15, 13, 18, 5, 21, 4, 19, 12, 27, 10, 26, 13, 18, 16);
                rivet(17, 14);
            }
            case "crowbar" -> {
                stroke(INK, 15, 17, 25, 7, 6);
                stroke(INK, 24, 6, 28, 12, 5);
                stroke(mold ? DARK : RED, end, 32 - end, 25, 7, 4);
                stroke(iron, 24, 6, 28, 12, 3);
                box(iron, end - 2, 31 - end, 4, 3);
            }
            default -> throw new IllegalArgumentException(name);
        }
    }

    private void components(String kind, String size) {
        int count = switch (size) {
            case "small" -> 1;
            case "medium" -> 2;
            case "large" -> 3;
            default -> throw new IllegalArgumentException(size);
        };
        int c = switch (kind) {
            case "standard" -> GREEN;
            case "extended" -> BLUE;
            case "special" -> PINK;
            case "blasting" -> 0xff6535;
            default -> throw new IllegalArgumentException(kind);
        };
        for (int i = count - 1; i >= 0; i--) {
            int x = 7 - (count - 1) * 2 + i * 4, y = 9 + (count - 1) * 3 - i * 6;
            plate(SLATE, x, y, 18, 15);
            box(DARK, x + 2, y + 2, 14, 10);
            box(c, x + 1, y + 1, 16, 2);
            for (int k = 0; k < 4; k++) box(GOLD, x + 3 + 3 * k, y + 12, 2, 3);
            switch (kind) {
                case "standard" -> plate(c, x + 5, y + 4, 8, 7);
                case "extended" -> {
                    for (int k = 3; k < 15; k += 4) plate(c, x + k, y + 4, 4, 7);
                }
                case "special" -> {
                    diamond(c, x + 9, y + 8, 6, 4);
                    diamond(LIGHT, x + 9, y + 8, 2, 2);
                }
                case "blasting" -> {
                    for (int k = 3; k < 15; k += 5) stroke(c, x + k, y + 10, x + k + 2, y + 5, 2);
                }
            }
        }
    }

    private void rods(String fuel, String size, boolean spent) {
        int c = switch (fuel) {
            case "uranium" -> LIME;
            case "thorium" -> 0x58decf;
            case "naquadah" -> 0x549b54;
            case "mox" -> 0xff8952;
            default -> throw new IllegalArgumentException(fuel);
        };
        int n = switch (size) {
            case "simple" -> 1;
            case "dual" -> 2;
            case "quad" -> 4;
            default -> throw new IllegalArgumentException(size);
        };
        int w = n == 4 ? 6 : n == 2 ? 9 : 12;
        int left = (32 - n * w) / 2;
        for (int i = 0; i < n; i++) {
            int x = left + w * i;
            plate(STEEL, x, 2, w, 28);
            box(INK, x + 1, 6, w - 2, 20);
            box(spent ? SLATE : c, x + 2, 7, w - 4, 18);
            box(spent ? STEEL : hi(c), x + 2, 7, 1, 18);
            for (int y = 11; y <= 21; y += 5) box(spent ? INK : lo(c), x + 2, y, w - 4, 1);
        }
        for (int y : new int[]{4, 24}) {
            box(INK, left - 1, y, w * n + 2, 4);
            box(c, left, y + 1, w * n, 2);
        }
        if (spent) {
            stroke(INK, 8, 22, 23, 10, 4);
            stroke(RED, 8, 22, 23, 10, 2);
        }
    }

    private void rod(int c, int grade) {
        stroke(INK, 7, 25, 25, 7, 11);
        stroke(lo(c), 7, 25, 25, 7, 9);
        stroke(c, 7, 24, 24, 7, 6);
        stroke(hi(c), 6, 23, 23, 6, 2);
        for (int i : new int[]{8, 24}) {
            stroke(INK, i - 4, 28 - i, i + 4, 36 - i, 5);
            stroke(STEEL, i - 4, 28 - i, i + 4, 36 - i, 3);
            line(LIGHT, i - 4, 27 - i, i + 4, 35 - i);
        }
        for (int i = 0; i < grade; i++) {
            int x = 16 + i * 5 - (grade - 1) * 3;
            stroke(DARK, x - 3, 29 - x, x + 3, 35 - x, 3);
            line(GOLD, x - 3, 29 - x, x + 3, 35 - x);
        }
    }

    private void drone(int tier, boolean space) {
        int c = space ? new int[]{STEEL, GREEN, CYAN, GOLD, PINK, PURPLE, RED, 0x77ffee}[tier]
                : new int[]{STEEL, 0xffe345, STEEL, LIGHT}[tier];
        if (!space) {
            for (int x : new int[]{6, 26}) for (int y : new int[]{7, 23}) {
                stroke(INK, x, y, 16, 15, 5);
                stroke(STEEL, x, y, 16, 15, 3);
                disc(INK, x, y, 5);
                disc(c, x, y, 4);
                disc(DARK, x, y, 3);
                stroke(ICE, x - 2, y + 1, x + 2, y - 1, 2);
            }
            plate(c, 9, 9, 14, 13);
            plate(DARK, 11, 15, 10, 9);
            ball(CYAN, 16, 19, 4);
        } else {
            // Paired thrusters, swept fins, a flight computer and a navigation beacon.
            for (int s : new int[]{-1, 1}) {
                int x = 16 + 10 * s;
                poly(INK, 16, 8, x + s * 4, 16, x + s * 4, 25, 16, 19);
                poly(c, 16, 10, x + s * 3, 17, x + s * 3, 23, 16, 17);
                int pod = 16 + 8 * s, y = tier >= 4 ? 5 : 9;
                plate(STEEL, pod - 3, y, 6, 24 - y);
                box(c, pod - 2, y + 2, 4, 5);
                poly(CYAN, pod - 2, 24, pod + 2, 24, pod, 29);
                if (tier >= 6) spark(hi(c), 16 + 11 * s, 8, 3);
            }
            poly(INK, 16, 1, 22, 10, 22, 22, 16, 26, 10, 22, 10, 10);
            poly(ICE, 16, 3, 20, 11, 20, 21, 16, 24, 12, 21, 12, 11);
            poly(SLATE, 16, 3, 20, 11, 20, 21, 16, 24);
            ball(c, 16, 11, 5);
            box(DARK, 12, 16, 8, 6);
        }
        for (int i = 0; i < Math.min(tier, 6); i++)
            box(space ? c : DARK, 12 + (i % 3) * 3, (space ? 17 : 11) + (i / 3) * 3, 2, 2);
        if (space && tier == 7) diamond(PURPLE, 16, 23, 4, 5);
    }

    private void satellite(int tier) {
        int c = new int[]{0, CYAN, GOLD, RED, GREEN}[tier];
        stroke(INK, 16, 3, 16, 25, 3);
        for (int x : new int[]{1, 21}) {
            plate(BLUE, x, 11, 10, 13);
            for (int y = 14; y < 23; y += 3) box(DARK, x + 1, y, 8, 1);
            box(ICE, x + 4, 12, 1, 11);
        }
        plate(c, 10, 9, 12, 16);
        box(INK, 11, 13, 10, 7);
        for (int i = 0; i < tier; i++) box(c, 12 + 2 * i, 14, 1, 5);
        oval(INK, 7, 3, 18, 9);
        oval(STEEL, 8, 4, 16, 6);
        oval(ICE, 8, 3, 16, 4);
        box(DARK, 15, 1, 2, 5);
        box(c, 14, 1, 4, 2);
        if (tier == 4) ball(GREEN, 16, 25, 5);
        else plate(SLATE, 12, 24, 8, 5);
    }

    private void battery() {
        for (int x : new int[]{8, 19}) plate(GOLD, x, 1, 5, 5);
        plate(SLATE, 5, 5, 22, 24);
        for (int x : new int[]{7, 22}) for (int i = 0; i < 4; i++) box(GREEN, x, 8 + 5 * i, 3, 4);
        box(INK, 11, 7, 10, 20);
        poly(GOLD, 17, 8, 11, 18, 16, 18, 14, 25, 21, 15, 16, 15, 20, 8);
    }

    private void actuator(String id) {
        boolean piston = id.endsWith("piston"), pump = id.endsWith("pump");
        plate(STEEL, 2, 11, 28, 10);
        plate(ICE, 4, 8, 16, 16);
        for (int x = 5; x < 18; x += 4) plate(MAX, x, 7, 4, 18);
        box(GOLD, 5, 10, 13, 2);
        box(DARK, 5, 20, 13, 2);
        if (piston) {
            plate(COPPER, 24, 5, 6, 22);
            box(LIGHT, 20, 13, 4, 2);
        } else if (pump) {
            plate(ICE, 17, 3, 9, 25);
            ball(MAX, 21, 16, 9);
            for (int i = 0; i < 4; i++) {
                int x = i == 0 ? 4 : i == 1 ? -4 : 0, y = i == 2 ? 4 : i == 3 ? -4 : 0;
                line(LIGHT, 21 + x, 16 + y, 21 - y / 2, 16 + x / 2);
            }
        } else {
            plate(DARK, 20, 10, 5, 12);
            box(ICE, 25, 13, 4, 3);
            rivet(8, 16);
        }
    }

    private void device(String id) {
        switch (id) {
            case "max_robot_arm" -> {
                plate(MAX, 3, 23, 16, 6);
                stroke(INK, 11, 23, 6, 10, 8);
                stroke(ICE, 11, 23, 6, 10, 5);
                stroke(INK, 6, 10, 22, 6, 7);
                stroke(ICE, 6, 10, 22, 6, 4);
                ball(MAX, 6, 10, 5);
                ball(MAX, 22, 7, 5);
                stroke(DARK, 22, 10, 16, 16, 4);
                stroke(DARK, 22, 10, 28, 16, 4);
                box(GOLD, 15, 16, 3, 5);
                box(GOLD, 26, 16, 3, 5);
            }
            case "max_field_generator" -> {
                diamond(INK, 16, 16, 15, 15);
                diamond(MAX, 16, 16, 12, 12);
                diamond(DARK, 16, 16, 9, 9);
                ball(CYAN, 16, 16, 6);
                for (int x : new int[]{5, 23}) for (int y : new int[]{5, 23}) plate(GOLD, x, y, 5, 5);
            }
            case "max_sensor" -> {
                plate(MAX, 6, 21, 20, 8);
                plate(STEEL, 11, 17, 10, 7);
                oval(INK, 2, 4, 28, 17);
                oval(ICE, 4, 5, 24, 13);
                oval(SLATE, 6, 6, 20, 9);
                stroke(DARK, 16, 13, 20, 5, 3);
                ball(CYAN, 21, 5, 4);
            }
            case "max_emitter" -> {
                plate(MAX, 3, 19, 26, 9);
                for (int x : new int[]{7, 14, 21}) plate(STEEL, x, 12, 5, 12);
                ball(CYAN, 16, 11, 8);
                spark(LIGHT, 15, 10, 5);
            }
        }
    }

    private void coil(int rank) {
        int c = COILS[rank];
        plate(STEEL, 1, 12, 30, 8);
        plate(DARK, 6, 7, 20, 18);
        for (int x = 6; x < 26; x += 4) {
            stroke(INK, x, 23, x + 3, 8, 5);
            stroke(c, x, 23, x + 3, 8, 3);
            stroke(hi(c), x + 2, 12, x + 3, 9, 2);
        }
        for (int x : new int[]{3, 25}) plate(ICE, x, 5, 5, 22);
        for (int i = 0; i <= rank; i++) box(GOLD, 9 + 2 * i, 23, 1, 3);
    }

    private void cover(String id) {
        plate(STEEL, 2, 3, 28, 26);
        plate(DARK, 5, 6, 22, 20);
        for (int x : new int[]{4, 27}) for (int y : new int[]{5, 26}) rivet(x, y);
        switch (id) {
            case "air_vent" -> {
                for (int y = 8; y < 23; y += 4) {
                    box(INK, 7, y, 18, 4);
                    poly(STEEL, 7, y + 2, 22, y + 2, 25, y, 10, y);
                    box(ICE, 8, y + 1, 15, 1);
                }
            }
            case "heat_interface" -> {
                for (int x = 8; x <= 21; x += 5) {
                    box(COPPER, x, 8, 3, 16);
                    box(GOLD, x, 9, 1, 14);
                }
                box(RED, 8, 8, 8, 2);
                box(RED, 13, 22, 8, 2);
                box(RED, 18, 8, 8, 2);
            }
            case "heat_detector_cover" -> {
                plate(ICE, 10, 7, 7, 15);
                ball(RED, 13, 19, 5);
                box(RED, 12, 10, 3, 9);
                for (int y = 9; y < 23; y += 4) box(GOLD, 19, y, 4, 2);
            }
            case "gem_item_filter" -> {
                diamond(PURPLE, 16, 16, 9, 9);
                diamond(hi(PURPLE), 16, 14, 6, 5);
                diamond(LIGHT, 15, 12, 3, 2);
                for (int x = 10; x < 23; x += 4) box(GOLD, x, 26, 2, 3);
            }
        }
    }

    private void sickle() {
        stroke(INK, 5, 27, 22, 10, 7);
        stroke(0x995d39, 5, 27, 22, 10, 5);
        line(0xffbf77, 4, 26, 19, 11);
        poly(INK, 5, 12, 9, 5, 18, 2, 25, 4, 30, 10, 27, 18, 21, 22, 15, 17, 21, 13, 19, 9, 13, 8);
        poly(SLATE, 7, 10, 10, 6, 18, 4, 24, 6, 28, 11, 26, 17, 21, 20, 18, 17, 23, 13, 20, 8, 13, 7);
        poly(ICE, 7, 10, 13, 6, 21, 7, 25, 13, 19, 18, 18, 17, 23, 13, 20, 8, 13, 7);
        stroke(INK, 12, 14, 19, 21, 4);
        stroke(GREEN, 12, 14, 19, 21, 2);
        rivet(16, 18);
    }

    private void magnifier() {
        stroke(INK, 4, 27, 16, 15, 7);
        stroke(COPPER, 4, 27, 16, 15, 4);
        disc(INK, 20, 12, 11);
        disc(ICE, 20, 12, 9);
        disc(lo(CYAN), 20, 12, 7);
        disc(CYAN, 20, 12, 6);
        stroke(LIGHT, 15, 12, 20, 7, 2);
        box(hi(CYAN), 21, 14, 3, 2);
    }

    private void drill(boolean destroyer) {
        int c = destroyer ? RED : CYAN;
        poly(INK, 8, 14, 30, 2, 24, 23, 15, 24);
        poly(STEEL, 10, 15, 28, 4, 22, 21, 15, 22);
        for (int i = 0; i < 4; i++) {
            stroke(DARK, 11 + i * 4, 13 - 2 * i, 21 + i * 2, 21 - 4 * i, 3);
            line(ICE, 11 + i * 4, 12 - 2 * i, 21 + i * 2, 20 - 4 * i);
        }
        stroke(INK, 7, 25, 13, 19, 11);
        stroke(c, 7, 25, 13, 19, 7);
        stroke(INK, 6, 13, 20, 27, 5);
        stroke(destroyer ? GOLD : STEEL, 6, 13, 20, 27, 3);
        if (destroyer) {
            for (int i = 0; i < 3; i++) stroke(RED, 3 + 5 * i, 11 + 5 * i, 11 + 5 * i, 5 + 5 * i, 3);
        }
    }

    private void die(boolean sphere) {
        plate(STEEL, 2, 5, 28, 22);
        plate(DARK, 4, 7, 24, 17);
        if (sphere) ball(CYAN, 16, 15, 7);
        else {
            poly(INK, 6, 19, 11, 11, 23, 11, 26, 19);
            poly(CYAN, 8, 18, 12, 12, 22, 12, 24, 18);
            box(hi(CYAN), 12, 12, 10, 2);
        }
    }

    private void medal() {
        for (int s : new int[]{-1, 1}) {
            stroke(INK, 16 + s * 9, 5, 16, 18, 8);
            stroke(s < 0 ? RED : BLUE, 16 + s * 9, 5, 16, 18, 6);
        }
        ball(COPPER, 16, 20, 11);
        disc(GOLD, 16, 20, 8);
        diamond(COPPER, 16, 20, 6, 7);
        spark(hi(GOLD), 16, 20, 4);
    }

    private void movement(boolean steam) {
        if (steam) {
            for (int x : new int[]{3, 22}) plate(COPPER, x, 4, 7, 23);
            for (int y : new int[]{8, 19}) plate(ICE, 1, y, 30, 5);
        } else plate(STEEL, 11, 1, 10, 7);
        if (steam) for (int i = 0; i < 8; i++) {
            int x = (int) Math.round(11 * Math.cos(i * Math.PI / 4)), y = (int) Math.round(11 * Math.sin(i * Math.PI / 4));
            plate(GOLD, 13 + x, 13 + y, 6, 6);
        }
        ball(GOLD, 16, 16, 12);
        disc(DARK, 16, 16, 9);
        if (steam) ball(STEEL, 16, 16, 6);
        else {
            disc(0xffefc1, 16, 16, 8);
            stroke(INK, 16, 16, 16, 10, 2);
            stroke(INK, 16, 16, 21, 19, 2);
            box(RED, 15, 15, 2, 2);
        }
    }

    private void clock() {
        plate(SLATE, 2, 5, 28, 22);
        plate(DARK, 4, 8, 24, 14);
        for (int x : new int[]{7, 18}) {
            box(GREEN, x, 10, 6, 10);
            box(DARK, x + 2, 12, 2, 6);
        }
        for (int y : new int[]{12, 16}) box(GREEN, 15, y, 2, 2);
        box(GOLD, 8, 23, 16, 2);
    }

    private void scrap(boolean boxed) {
        if (boxed) plate(0xaf6a45, 3, 8, 26, 21);
        stroke(INK, 5, 22, 18, 5, 7);
        stroke(COPPER, 5, 22, 18, 5, 5);
        plate(STEEL, 4, 8, 10, 11);
        plate(SLATE, 16, 14, 13, 10);
        stroke(INK, 8, 25, 25, 8, 6);
        stroke(ICE, 8, 25, 25, 8, 4);
        ball(COPPER, 22, 19, 6);
        disc(DARK, 22, 19, 3);
        if (boxed) {
            plate(0xb77544, 2, 15, 28, 15);
            box(0x694334, 3, 20, 26, 2);
            plate(GOLD, 12, 17, 8, 8);
        }
    }

    private void magnet(boolean trap) {
        if (trap) {
            ball(PURPLE, 16, 12, 7);
            spark(LIGHT, 16, 12, 3);
        }
        for (int x : new int[]{3, 21}) {
            plate(x == 3 ? RED : BLUE, x, 7, 8, 19);
            plate(ICE, x, 4, 8, 7);
        }
        plate(STEEL, 5, 21, 22, 8);
        if (trap) for (int x = 6; x < 25; x += 4) box(GOLD, x, 23, 2, 3);
        else for (int y = 12; y < 21; y += 3) {
            box(COPPER, 2, y, 10, 2);
            box(COPPER, 20, y, 10, 2);
        }
    }

    private void barrel() {
        plate(GOLD, 5, 4, 22, 25);
        for (int y : new int[]{4, 23}) plate(SLATE, 3, y, 26, 5);
        disc(INK, 16, 16, 7);
        for (int i = 0; i < 3; i++) {
            double a = i * Math.PI * 2 / 3;
            stroke(GOLD, 16, 16, 16 + (int)(8 * Math.sin(a)), 16 + (int)(8 * Math.cos(a)), 3);
        }
        disc(INK, 16, 16, 2);
    }
}
