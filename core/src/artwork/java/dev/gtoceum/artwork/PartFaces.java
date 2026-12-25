// SPDX-License-Identifier: MIT
package dev.gtoceum.artwork;

import java.awt.Graphics2D;

/** North-facing instruments. The exposed area around each plate takes the casing of a formed multiblock. */
abstract class PartFaces extends Icon {
    PartFaces(Graphics2D g) {
        super(g);
    }

    static void draw(String id, Graphics2D g) {
        if (new PowerFaces(g).draw(id) || new Instruments(g).draw(id)
                || new NetworkPorts(g).draw(id) || new ServicePorts(g).draw(id)) return;
        throw new IllegalArgumentException("No machine part drawing for " + id);
    }

    /** The recessed models keep the central 24×24 area opaque, including their corner fasteners. */
    void bezel(int c) {
        plate(c, 4, 4, 24, 24);
        box(INK, 6, 6, 20, 20);
        box(DARK, 7, 7, 18, 18);
        for (int x : new int[]{6, 25}) for (int y : new int[]{6, 25}) rivet(x, y);
    }

    /** Voltage strips occupy the top eight pixels on tiered parts. */
    void mount(int c) {
        plate(c, 3, 5, 26, 24);
        box(INK, 5, 9, 22, 18);
        box(DARK, 6, 10, 20, 16);
        for (int x : new int[]{5, 26}) rivet(x, 26);
    }

    void dial(int color, int x, int y, int r) {
        disc(INK, x, y, r);
        disc(STEEL, x, y, r - 1);
        disc(DARK, x, y, r - 2);
        box(ICE, x - 1, y - r + 2, 2, 3);
        box(color, x + r - 5, y - 1, 3, 2);
        stroke(color, x, y + 1, x + r / 2, y - r / 2, 2);
        disc(LIGHT, x, y + 1, 2);
    }

    void droplet(int c, int x, int y, int r) {
        poly(c, x, y - 2 * r, x + r, y, x - r, y);
        disc(c, x, y, r);
        box(hi(c), x - r / 2, y - r / 2, 2, r);
        box(LIGHT, x - r / 2, y - r / 2, 2, 1);
    }

    void pinwheel(int c, int x, int y, int r) {
        disc(INK, x, y, r);
        for (int dx : new int[]{-1, 1}) {
            poly(c, x, y, x - dx * 2, y - dx * (r - 2), x + dx, y - dx * (r - 1),
                    x + dx * 4, y - dx * (r - 3), x + dx * 2, y);
            poly(hi(c), x, y, x + dx * (r - 2), y - dx * 2, x + dx * (r - 1), y + dx,
                    x + dx * (r - 3), y + dx * 4, x, y + dx * 2);
        }
        disc(DARK, x, y, 3);
        box(ICE, x - 1, y - 1, 2, 2);
    }

    void chevron(int c, int x, int y, int dx) {
        stroke(c, x - dx * 2, y - 3, x + dx, y, 2);
        stroke(c, x + dx, y, x - dx * 2, y + 3, 2);
    }

    void ports(int c, int count) {
        for (int i = 0; i < count; i++) {
            int x = 17 - 2 * count + i * 4;
            box(INK, x - 1, 23, 4, 4);
            box(c, x, 24, 2, 2);
        }
    }

    void bolt(int c, int x, int y) {
        poly(c, x, y - 6, x + 4, y - 6, x + 1, y - 1, x + 5, y - 1, x - 3, y + 7,
                x - 1, y + 2, x - 5, y + 2);
        box(LIGHT, x, y - 3, 2, 2);
    }
}
