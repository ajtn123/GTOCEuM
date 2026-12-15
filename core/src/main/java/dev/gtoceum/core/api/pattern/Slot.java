// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.pattern;

import org.jetbrains.annotations.Nullable;

/** A tower or an optional extension attached at a named port. */
public final class Slot {
    Piece extension;
    PortKey input;
    ParamKey key;
    Slot[] alternatives;
    PortKey childPort;
    Slot child;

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
        var slot = new Slot(null, null, 0, 1);
        slot.extension = piece;
        slot.input = in;
        return slot;
    }

    public static Slot optional(Piece piece) {
        return optional(piece, PortKey.IN);
    }

    public static Slot choice(Slot... variants) {
        Slot slot = new Slot(null, null, 0, 1);
        slot.alternatives = variants.clone();
        return slot;
    }

    public Slot atPort(PortKey port, Slot next) {
        childPort = port;
        child = next;
        return this;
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
        key = count;
        return this;
    }

    public Slot count(int count) {
        return this;
    }
}
