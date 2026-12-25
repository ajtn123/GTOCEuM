// SPDX-License-Identifier: MIT
package dev.gtoceum.artwork;

import java.awt.Graphics2D;
import java.util.List;

import static dev.gtoceum.artwork.Artwork.blend;

/** Component shape describes its function. Contacts, cores and edging identify its family. */
final class Electronics extends Icon {
    private static final List<String> FAMILIES = List.of("bioware", "optical", "exotic", "cosmic", "supracausal");
    private static final int[] COLORS = {GREEN, CYAN, PINK, PURPLE, 0xff9351};
    private static final List<String> CHIPS = List.of("fm", "fpga", "igbt", "nm", "pm");
    private static final List<String> WAFERS = List.of("germanium_doped_silicon", "photocoated_hassium",
            "photon_carrying", "prepared_cosmic_soc", "raw_photon_carrying", "rutherfordium_amprosium",
            "sic_wide_bandgap_semiconductor", "supracausal_ram", "taranium");
    private static final int[] SUBSTRATES = {0x9cadd8, 0x869786, CYAN, PURPLE, ICE, 0xfd9e77, STEEL, RED, 0x978696};
    private static final int[] MK = {0x8daecb, 0x73dcaf, 0x73d2fd, 0xd095ff, 0xffad38};

    Electronics(Graphics2D g) {
        super(g);
    }

    boolean draw(String id) {
        if (id.startsWith("universal_circuit_") || id.startsWith("magneto_resonatic_circuit_")
                || id.startsWith("suprachronal_circuit_")) {
            ranked(id, tier(id.substring(id.lastIndexOf('_') + 1)));
            return true;
        }
        String[] name = id.split("_", 2);
        if (name.length == 1) return false;
        int family = FAMILIES.indexOf(name[0]);
        if (family >= 0) {
            switch (name[1]) {
                case "circuit_board", "printed_circuit_board" -> board(family, name[1].startsWith("printed"));
                case "chip", "ram_chip" -> die(family, name[1].equals("ram_chip"));
                case "processor", "assembly", "computer", "mainframe" -> cpu(family, name[1]);
                case "processing_core" -> processingCore(family);
                case "ram_wafer" -> {
                    if (!name[0].equals("supracausal")) return false;
                    wafer(RED, 12);
                }
                default -> { return false; }
            }
            return true;
        }
        if (name[0].equals("smd")) {
            var a = name[1].split("_");
            component(COLORS[FAMILIES.indexOf(a[1])], a[0]);
            return true;
        }
        int index = CHIPS.indexOf(name[0]);
        if (index >= 0 && name[1].equals("chip")) {
            ceramic(index);
            return true;
        }
        if (id.endsWith("_wafer")) {
            if (index >= 0) wafer(MK[index], index);
            else {
                int material = WAFERS.indexOf(id.substring(0, id.length() - 6));
                if (material < 0) return false;
                wafer(SUBSTRATES[material], material + CHIPS.size());
            }
            return true;
        }
        if (id.endsWith("_crystal_circuit")) {
            gem(switch (name[0]) {
                case "diamond" -> CYAN;
                case "emerald" -> GREEN;
                case "ruby" -> RED;
                case "sapphire" -> BLUE;
                default -> throw new IllegalArgumentException(id);
            });
            return true;
        }
        if (id.endsWith("_integrated_control_core")) {
            int tier = tier(name[0]);
            frame(voltage(tier), true);
            core(voltage(tier), tier % 5, 16, 14);
            gauge(7, 27, tier + 1, voltage(tier));
            return true;
        }
        if (id.startsWith("hui_circuit_")) {
            int n = number(id);
            frame(MK[n - 1], false);
            for (int i = 0; i < n; i++) diamond(hi(MK[n - 1]), 18 - n * 2 + 4 * i, 16, 2, 6);
            return true;
        }
        if (id.startsWith("data_crystal_")) {
            crystal(number(id), id.contains("component"));
            return true;
        }
        if (id.startsWith("machining_control_module_") || id.startsWith("energy_control_module_")) {
            controller(number(id), id.startsWith("energy"));
            return true;
        }
        if (id.startsWith("precision_circuit_assembly_robot_mk")) {
            robot(number(id));
            return true;
        }
        switch (id) {
            case "imprinted_resonatic_circuit_board", "raw_imprinted_resonatic_circuit_board" -> {
                frame(id.startsWith("raw_") ? COPPER : CYAN, false);
                for (int r : new int[]{9, 5}) {
                    disc(id.startsWith("raw_") ? GOLD : ICE, 16, 16, r);
                    disc(DARK, 16, 16, r - 2);
                }
            }
            case "dyson_swarm_module" -> solar();
            case "insulation_wire_assembly" -> wire();
            case "max_conveyor_module" -> conveyor();
            case "rydberg_spinorial_assembly" -> spin();
            case "zero_point_module_fragments" -> {
                for (int i = 0; i < 3; i++) {
                    int x = 8 + i * 8, y = 13 + (i % 2) * 7;
                    diamond(INK, x, y, 6, 10);
                    diamond(i == 0 ? RED : COPPER, x, y, 5, 8);
                    diamond(GOLD, x, y - 3, 3, 5);
                }
            }
            default -> { return false; }
        }
        return true;
    }

    private static int number(String id) {
        return id.charAt(id.length() - 1) - '0';
    }

    private void frame(int c, boolean socket) {
        for (int j = 6; j < 28; j += 4) {
            plate(GOLD, j, 2, 4, 28);
            if (socket) plate(GOLD, 2, j, 28, 4);
        }
        plate(lo(c), 4, 4, 24, 24);
        plate(c, 5, 5, 22, 22);
        box(DARK, 7, 7, 18, 18);
    }

    private void core(int c, int family, int x, int y) {
        switch (family) {
            case 0 -> {
                for (int d : new int[]{-1, 1}) {
                    disc(c, x - d * 3, y - d * 3, 4);
                    box(hi(c), x - d * 3 - 1, y - d * 3 - 2, 2, 2);
                }
                box(c, x - 2, y - 2, 4, 4);
            }
            case 1 -> {
                diamond(c, x, y, 8, 8);
                diamond(lo(c), x, y, 5, 5);
                diamond(LIGHT, x, y, 3, 3);
            }
            case 2 -> {
                for (int d : new int[]{-1, 1}) {
                    disc(c, x + d * 4, y, 5);
                    disc(DARK, x + d * 4, y, 3);
                }
                diamond(LIGHT, x, y, 2, 3);
            }
            case 3 -> {
                disc(lo(c), x, y, 8);
                stroke(c, x, y - 7, x, y + 7, 3);
                stroke(c, x - 7, y, x + 7, y, 3);
                diamond(LIGHT, x, y, 4, 4);
            }
            case 4 -> {
                for (int i : new int[]{-1, 1}) poly(c, x - 7, y + i * 7, x + 7, y + i * 7, x, y - i * 2);
                box(LIGHT, x - 2, y - 2, 4, 4);
            }
            default -> throw new IllegalArgumentException();
        }
    }

    private void ranked(String id, int tier) {
        int c = voltage(tier);
        if (id.startsWith("universal")) {
            frame(c, true);
            for (int x : new int[]{9, 17}) for (int y : new int[]{8, 14}) plate(c, x, y, 6, 6);
        } else if (id.startsWith("magneto")) {
            plate(SLATE, 4, 5, 24, 23);
            for (int x : new int[]{4, 23}) plate(COPPER, x, 8, 5, 13);
            disc(INK, 16, 13, 11);
            disc(c, 16, 13, 9);
            disc(DARK, 16, 13, 6);
            disc(hi(c), 16, 13, 3);
        } else {
            for (int i = 2; i >= 0; i--) plate(i == 0 ? c : STEEL, 2 + i * 3, 8 - i * 3, 22, 21);
            plate(DARK, 5, 10, 16, 16);
            for (int y : new int[]{11, 16}) box(c, 7, y, 12, 3);
            box(GOLD, 12, 11, 2, 8);
        }
        gauge(7, 27, tier + 1, hi(c));
    }

    private void board(int family, boolean printed) {
        int c = COLORS[family];
        plate(lo(c), 2, 5, 28, 22);
        box(blend(DARK, c, .35), 4, 7, 24, 17);
        for (int i = 0; i < 5; i++) {
            int x = 5 + 5 * i;
            box(GOLD, x, 24, 3, 4);
            box(printed ? GOLD : lo(c), x, 7, 2, 14);
            if (printed) {
                box(hi(c), x, 9 + i % 2 * 4, 4, 2);
                box(GOLD, x + 2, 18, 2, 5);
            }
        }
        for (int i = 0; i <= family; i++) box(c, 5 + i * 4, 5, 3, 2);
        if (printed) {
            plate(DARK, 10, 9, 13, 13);
            diamond(c, 16, 15, 5, 5);
        } else {
            rivet(6, 9);
            rivet(25, 20);
        }
    }

    private void die(int family, boolean memory) {
        int c = COLORS[family];
        if (memory) {
            plate(c, 2, 8, 28, 15);
            for (int x = 4; x < 27; x += 6) {
                plate(DARK, x, 10, 6, 9);
                box(hi(c), x + 1, 11, 3, 2);
                box(GOLD, x, 21, 4, 3);
            }
        } else {
            plate(GOLD, 6, 6, 20, 20);
            plate(INK, 8, 8, 16, 16);
            core(c, family, 16, 16);
        }
    }

    private void cpu(int family, String type) {
        int c = COLORS[family];
        switch (type) {
            case "processor" -> {
                frame(c, true);
                core(c, family, 16, 16);
            }
            case "assembly" -> {
                for (int x = 4; x <= 26; x += 4) plate(GOLD, x, 5, 4, 22);
                plate(c, 1, 7, 30, 18);
                plate(DARK, 4, 9, 17, 14);
                core(c, family, 12, 16);
                for (int y : new int[]{10, 15, 20}) box(INK, 22, y, 6, 3);
            }
            case "computer" -> {
                plate(SLATE, 4, 3, 24, 26);
                for (int y : new int[]{6, 15}) plate(c, 2, y, 28, 10);
                for (int x : new int[]{5, 12, 19}) {
                    box(INK, x, 9, 5, 5);
                    box(DARK, x, 17, 5, 5);
                    box(hi(c), x, 18, 3, 2);
                }
                box(GOLD, 7, 25, 18, 2);
            }
            case "mainframe" -> {
                plate(lo(c), 3, 2, 26, 28);
                for (int i = 0; i < 4; i++) {
                    int y = 4 + i * 6;
                    plate(DARK, 5, y, 22, 6);
                    box(c, 7, y + 1, 12 + i % 2 * 3, 3);
                    box(LIGHT, 23, y + 2, 2, 2);
                }
            }
        }
    }

    private void processingCore(int family) {
        int c = COLORS[family];
        for (int x : new int[]{3, 24}) for (int y : new int[]{3, 24}) plate(GOLD, x, y, 6, 6);
        disc(INK, 16, 16, 14);
        disc(c, 16, 16, 12);
        disc(DARK, 16, 16, 10);
        core(c, family, 16, 16);
    }

    private void component(int c, String type) {
        if (type.equals("transistor")) {
            plate(STEEL, 9, 3, 14, 16);
            disc(INK, 16, 7, 3);
            for (int x = 8; x < 24; x += 6) plate(ICE, x, 17, 5, 13);
            plate(lo(c), 5, 10, 22, 12);
            box(c, 7, 12, 18, 7);
            box(hi(c), 8, 13, 9, 2);
            return;
        }
        if (type.equals("capacitor")) {
            for (int x : new int[]{10, 18}) plate(STEEL, x, 17, 4, 12);
            plate(c, 6, 6, 20, 18);
            oval(INK, 6, 2, 20, 10);
            oval(ICE, 7, 3, 18, 8);
            line(STEEL, 11, 4, 21, 9);
            line(STEEL, 21, 4, 11, 9);
            box(hi(c), 9, 11, 3, 10);
            box(INK, 20, 11, 3, 10);
            return;
        }
        plate(STEEL, 1, 13, 30, 7);
        switch (type) {
            case "inductor" -> {
                for (int i = 0; i < 4; i++) {
                    int x = 4 + 5 * i;
                    plate(i % 2 == 0 ? COPPER : c, x, 7, 8, 19);
                    box(hi(c), x + 2, 9, 4, 3);
                }
            }
            case "diode" -> {
                plate(lo(c), 6, 9, 20, 15);
                poly(c, 9, 11, 18, 16, 9, 22);
                box(ICE, 19, 10, 4, 13);
            }
            case "resistor" -> {
                plate(c, 4, 10, 24, 13);
                for (int x : new int[]{8, 13, 21}) box(DARK, x, 11, 3, 11);
                box(GOLD, 17, 11, 2, 11);
            }
            default -> throw new IllegalArgumentException(type);
        }
    }

    private void ceramic(int n) {
        int c = MK[n];
        for (int x = 6; x < 26; x += 5) plate(ICE, x, 4, 5, 24);
        plate(SLATE, 3, 6, 26, 20);
        plate(DARK, 5, 8, 22, 16);
        core(c, n, 16, 16);
        box(GOLD, 5, 8, 3, 3);
    }

    private void wafer(int c, int n) {
        disc(INK, 16, 16, 15);
        disc(hi(c), 16, 15, 14);
        int pitch = 4 + n % 3;
        for (int y = 3; y < 29; y++) for (int x = 3; x < 29; x++) {
            if ((x - 16) * (x - 16) + (y - 16) * (y - 16) > 166) continue;
            int hue = Math.floorMod(x - y + n * 3, 17);
            int base = blend(c, hue < 8 ? CYAN : PURPLE, .32);
            int pixel = x % pitch == 0 || y % pitch == 0 ? lo(c) : hue < 4 ? hi(base) : base;
            box(pixel, x, y, 1, 1);
        }
        box(INK, 14, 27, 4, 4);
        for (int i = 0; i < n / 3; i++) box(ICE, 9 + i * 4, 12, 2, 7);
    }

    private void gem(int c) {
        plate(STEEL, 3, 6, 26, 21);
        for (int x : new int[]{5, 23}) for (int y = 8; y <= 23; y += 4) box(GOLD, x, y, 4, 2);
        diamond(INK, 16, 16, 10, 15);
        diamond(c, 16, 16, 8, 13);
        poly(lo(c), 16, 6, 23, 16, 16, 28, 19, 16);
        diamond(hi(c), 14, 13, 3, 6);
    }

    private void crystal(int n, boolean part) {
        int c = MK[n - 1];
        if (part) {
            plate(SLATE, 4, 13, 24, 14);
            for (int x : new int[]{6, 20}) plate(GOLD, x, 8, 6, 12);
        } else {
            disc(DARK, 16, 16, 14);
            disc(c, 16, 16, 12);
            disc(INK, 16, 16, 10);
        }
        diamond(INK, 16, 13, 9, 13);
        diamond(c, 16, 13, 7, 11);
        diamond(LIGHT, 15, 11, 3, 6);
        gauge(7, 28, n, c);
    }

    private void controller(int n, boolean energy) {
        int c = energy ? GOLD : CYAN;
        plate(SLATE, 4, 3, 24, 26);
        plate(DARK, 6, 5, 20, 16);
        if (energy) poly(c, 14, 6, 10, 15, 15, 15, 14, 20, 23, 10, 18, 10, 20, 6);
        else {
            plate(STEEL, 8, 7, 16, 4);
            box(c, 14, 10, 4, 6);
            poly(c, 12, 15, 20, 15, 16, 20);
        }
        for (int i = 0; i < n; i++) box(c, 8 + 6 * i, 22, 4, 4);
    }

    private void robot(int n) {
        int c = MK[n - 1];
        plate(DARK, 3, 3, 26, 7);
        plate(SLATE, 6, 6, 20, 8);
        plate(c, 10, 9, 12, 11);
        for (int x : new int[]{7, 21}) {
            box(INK, x, 15, 4, 11);
            box(ICE, x + 1, 16, 2, 9);
        }
        box(GOLD, 15, 19, 2, 6);
        gauge(7, 30, n, c);
    }

    private void solar() {
        plate(STEEL, 1, 13, 30, 6);
        for (int x : new int[]{1, 20}) {
            plate(DARK, x, 6, 11, 20);
            for (int j = 0; j < 3; j++) box(j == 1 ? BLUE : PURPLE, x + 2, 8 + j * 6, 7, 4);
        }
        plate(GOLD, 12, 8, 8, 16);
        spark(LIGHT, 16, 7, 5);
    }

    private void wire() {
        for (int j = 0; j < 3; j++) {
            int y = 7 + j * 8;
            plate(COPPER, 2, y - 2, 28, 5);
            plate(new int[]{RED, GOLD, BLUE}[j], 7, y - 3, 17, 7);
        }
        plate(STEEL, 13, 3, 6, 25);
    }

    private void conveyor() {
        plate(DARK, 2, 6, 28, 20);
        for (int x : new int[]{10, 22}) {
            disc(PURPLE, x, 17, 7);
            disc(INK, x, 17, 5);
            disc(CYAN, x, 17, 3);
        }
        for (int x = 3; x < 29; x += 5) plate(voltage(14), x, 5, 5, 8);
    }

    private void spin() {
        disc(INK, 16, 16, 14);
        for (int d : new int[]{-1, 1}) stroke(PINK, 6, 16 + d * 9, 26, 16 - d * 9, 3);
        disc(BLUE, 16, 16, 9);
        disc(DARK, 16, 16, 7);
        spark(CYAN, 16, 16, 5);
    }
}
