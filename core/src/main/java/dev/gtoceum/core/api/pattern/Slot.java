// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.pattern;

/**
 * An optional module of a structure, attached at a port, as in GTOCore's GregTech fork. GTOCEuM does not port
 * optional modules yet: {@link Structure} builds the structure without them.
 */
public final class Slot {

    private Slot() {}

    public static Slot optional(Piece piece, PortKey in) {
        return new Slot();
    }

    public static Slot optional(Piece piece) {
        return new Slot();
    }

    /** How many of the module a player may add. */
    public Slot count(ParamKey count) {
        return this;
    }

    public Slot count(int count) {
        return this;
    }
}
