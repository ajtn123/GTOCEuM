// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.pattern;

import com.gregtechceu.gtceu.api.multiblock.MultiPredicate;

import it.unimi.dsi.fastutil.chars.Char2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.chars.Char2ObjectMap;

/** The predicates of a structure's characters, named as in GTOCore's GregTech fork. */
public final class Symbols {

    final Char2ObjectMap<MultiPredicate> predicates = new Char2ObjectLinkedOpenHashMap<>();

    private Symbols() {}

    public static Symbols create() {
        return new Symbols();
    }

    public Symbols where(char symbol, MultiPredicate predicate) {
        predicates.put(symbol, predicate);
        return this;
    }

    /** A cell that parts may replace. GregTech Modern 8's predicates carry that themselves, so it is a plain cell. */
    public Symbols wherePart(char symbol, MultiPredicate predicate) {
        return where(symbol, predicate);
    }
}
