// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.pattern;

import org.jetbrains.annotations.Nullable;

/**
 * A module of a structure, attached at a port, as in GTOCore's GregTech fork. GTOCEuM ports towers: a layer repeated
 * a number of times on top of the structure, then a top. {@link Structure} builds the structure without the other
 * modules, which are optional.
 */
public final class Slot {

    @Nullable
    final Piece layer;
    @Nullable
    final Piece top;
    final int min;
    final int max;

    private Slot(@Nullable Piece layer, @Nullable Piece top, int min, int max) {
        this.layer = layer;
        this.top = top;
        this.min = min;
        this.max = max;
    }

    public static Slot optional(Piece piece, PortKey in) {
        return new Slot(null, null, 0, 0);
    }

    public static Slot optional(Piece piece) {
        return new Slot(null, null, 0, 0);
    }

    /** A tower: {@code layer}, of one aisle, from {@code min} to {@code max} times, then {@code top}. */
    public static Slot tower(Piece layer, Piece top, int min, int max) {
        if (layer.aisles.size() != 1) throw new IllegalArgumentException("A tower layer has one aisle");
        return new Slot(layer, top, min, max);
    }

    boolean isTower() {
        return layer != null;
    }

    /** How many of the module a player may add. */
    public Slot count(ParamKey count) {
        return this;
    }

    public Slot count(int count) {
        return this;
    }
}
