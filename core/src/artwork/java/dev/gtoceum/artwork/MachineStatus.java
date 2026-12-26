// SPDX-License-Identifier: MIT
package dev.gtoceum.artwork;

import java.awt.Color;
import java.awt.Graphics2D;

/** Shared status lights retain a distinctive silhouette when a 32px face is reduced to 16px. */
enum MachineStatus {
    IDLE(0x87acc6, "...... ...... ###### ###### ...... ......"),
    ACTIVE(0x5ff9b9, "##.... ####.. ###### ###### ####.. ##...."),
    WAITING(0xffce56, "###### .#..#. ..##.. ..##.. .####. ######"),
    PAUSED(0xff8669, "##..## ##..## ##..## ##..## ##..## ##..##");

    final int color;
    private final String mark;

    MachineStatus(int color, String mark) {
        this.color = color;
        this.mark = mark.replace(" ", "");
    }

    static MachineStatus from(String state) {
        return switch (state) {
            case "" -> IDLE;
            case "active" -> ACTIVE;
            case "waiting" -> WAITING;
            case "paused" -> PAUSED;
            default -> throw new IllegalArgumentException(state);
        };
    }

    void draw(Graphics2D g, int x, int y) {
        g.setColor(new Color(color));
        for (int i = 0; i < mark.length(); i++) if (mark.charAt(i) == '#')
            g.fillRect(x + i % 6, y + i / 6, 1, 1);
    }
}
