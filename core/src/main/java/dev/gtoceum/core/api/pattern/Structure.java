// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.pattern;

import com.gregtechceu.gtceu.api.multiblock.MultiPredicate;
import com.gregtechceu.gtceu.api.multiblock.Predicates;
import com.gregtechceu.gtceu.api.multiblock.pattern.IBlockPattern;
import com.gregtechceu.gtceu.api.multiblock.pattern.MultiblockPatternBuilder;

import dev.gtoceum.core.GtoceumCore;

import java.util.Set;
import java.util.TreeSet;

/**
 * A multiblock structure, named as in GTOCore's GregTech fork, which GTOCore's machines describe theirs with. It
 * builds a GregTech Modern 8 pattern from the root piece: a piece's aisles become the pattern's slices.
 * <p>
 * Optional modules attached at ports ({@link #atPort}) are not ported yet: the structure is built without them, and
 * a GTOCore machine whose structure needs a module to work keeps working without it.
 */
public final class Structure {

    private Structure() {}

    public static Builder root(Piece root) {
        return new Builder(root);
    }

    public static final class Builder {

        private final Piece root;
        private Symbols symbols = Symbols.create();

        private Builder(Piece root) {
            this.root = root;
        }

        public Builder symbols(Symbols symbols) {
            this.symbols = symbols;
            return this;
        }

        /** An optional module. Not ported yet: the structure is built without it. */
        public Builder atPort(PortKey port, Slot slot) {
            return this;
        }

        public IBlockPattern build() {
            var builder = MultiblockPatternBuilder.start(root.aisleDir, root.stringDir, root.charDir);
            Set<Character> used = new TreeSet<>();
            for (String[] aisle : root.aisles) {
                builder.slice(aisle);
                for (String row : aisle) {
                    for (char c : row.toCharArray()) used.add(c);
                }
            }
            Set<Character> missing = new TreeSet<>();
            for (char c : used) {
                MultiPredicate predicate = symbols.predicates.get(c);
                if (predicate == null) {
                    // GTOCore's structures leave spaces and some unused cells undefined: they accept any block
                    predicate = Predicates.any();
                    if (c != ' ') missing.add(c);
                }
                builder.where(c, predicate);
            }
            if (!missing.isEmpty()) {
                GtoceumCore.LOGGER.warn("A ported GTOCore structure has no predicate for {}; they accept any block",
                        missing);
            }
            return builder.build();
        }
    }
}
