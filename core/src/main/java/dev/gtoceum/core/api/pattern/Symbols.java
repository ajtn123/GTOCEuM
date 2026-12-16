// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.pattern;

import com.gregtechceu.gtceu.api.multiblock.MultiPredicate;

import it.unimi.dsi.fastutil.chars.Char2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.chars.Char2ObjectMap;

import java.util.LinkedHashMap;
import java.util.Map;

/** The predicates of a structure's characters, named as in GTOCore's GregTech fork. */
public final class Symbols {

    final Char2ObjectMap<MultiPredicate> predicates = new Char2ObjectLinkedOpenHashMap<>();
    /** The predicates of the keys that are not a single character, which {@link Piece.Builder#remap} makes. */
    final Map<String, MultiPredicate> named = new LinkedHashMap<>();

    private Symbols() {}

    public static Symbols create() {
        return new Symbols();
    }

    public Symbols where(char symbol, MultiPredicate predicate) {
        predicates.put(symbol, predicate);
        return this;
    }

    /** The predicate of a key that is not a single character, such as a remapped piece's symbol. */
    public Symbols where(String symbol, MultiPredicate predicate) {
        named.put(symbol, predicate);
        return this;
    }

    /** A cell that parts may replace. GregTech Modern 8's predicates carry that themselves, so it is a plain cell. */
    public Symbols wherePart(char symbol, MultiPredicate predicate) {
        return where(symbol, predicate);
    }

    /** The predicate of a key, or null when the structure does not define it. */
    MultiPredicate get(String key) {
        MultiPredicate named = this.named.get(key);
        if (named != null) return named;
        return key.length() == 1 ? predicates.get(key.charAt(0)) : null;
    }
}
