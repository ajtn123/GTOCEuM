// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.pattern;

import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.api.multiblock.MultiPredicate;
import com.gregtechceu.gtceu.api.multiblock.Predicates;
import com.gregtechceu.gtceu.api.multiblock.pattern.BlockPattern;
import com.gregtechceu.gtceu.api.multiblock.pattern.IBlockPattern;
import com.gregtechceu.gtceu.api.multiblock.pattern.MultiblockPatternBuilder;

import dev.gtoceum.core.GtoceumCore;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.WeakHashMap;

/**
 * A multiblock structure, named as in GTOCore's GregTech fork, which GTOCore's machines describe theirs with. It
 * builds a GregTech Modern 8 pattern from the root piece: a piece's aisles become the pattern's slices.
 * <p>
 * A tower ({@link Slot#tower}) at the root's {@link PortKey#OUT} port becomes a repeatable slice and the slices of its
 * top. Named optional extensions are checked before falling back to the base structure.
 */
public final class Structure {

    /** The index of each tower pattern's repeatable slice. */
    private static final Map<IBlockPattern, Integer> TOWERS = Collections.synchronizedMap(new WeakHashMap<>());

    private Structure() {}

    /**
     * The layers of a formed machine's tower, as its structure was last checked, or 0 without a tower. Read it when
     * the structure forms: the pattern is shared by all machines of the definition.
     */
    public static int towerLayers(MultiblockControllerMachine machine) {
        IBlockPattern pattern = machine.getDefaultStructurePattern();
        Integer slice = TOWERS.get(pattern);
        if (slice == null || !(pattern instanceof BlockPattern blockPattern)) return 0;
        return blockPattern.getRepetitionCount(slice);
    }

    public static Builder root(Piece root) {
        return new Builder(root);
    }

    public static final class Builder {

        private final Piece root;
        private Symbols symbols = Symbols.create();
        @Nullable
        private Slot tower;
        private final Map<PortKey, Slot> extensions = new java.util.LinkedHashMap<>();

        private Builder(Piece root) {
            this.root = root;
        }

        public Builder symbols(Symbols symbols) {
            this.symbols = symbols;
            return this;
        }

        /** A controller can have a repeatable tower or a named optional extension. */
        public Builder atPort(PortKey port, Slot slot) {
            if (slot.isTower() && port.equals(PortKey.OUT)) {
                for (Piece piece : List.of(slot.layer, slot.top)) {
                    if (piece.charDir != root.charDir || piece.stringDir != root.stringDir ||
                            piece.aisleDir != root.aisleDir) {
                        throw new IllegalArgumentException("A tower's pieces run the way its base does");
                    }
                }
                tower = slot;
            } else if ((slot.extension != null || slot.alternatives != null) && slot.key != null) {
                extensions.put(port, slot);
            }
            return this;
        }

        public IBlockPattern build() {
            var builder = MultiblockPatternBuilder.start(root.aisleDir, root.stringDir, root.charDir);
            for (String[] aisle : root.aisles) builder.slice(aisle);
            if (tower != null) {
                builder.sliceRepeatable(tower.min, tower.max, tower.layer.aisles.getFirst());
                for (String[] aisle : tower.top.aisles) builder.slice(aisle);
            }
            List<Piece> pieces = new ArrayList<>();
            pieces.add(root);
            if (tower != null) {
                pieces.add(tower.layer);
                pieces.add(tower.top);
            }
            Map<Character, MultiPredicate> resolved = new TreeMap<>();
            Map<Character, String> keys = new TreeMap<>();
            Set<Character> missing = new TreeSet<>();
            for (Piece piece : pieces) {
                for (String[] aisle : piece.aisles) {
                    for (String row : aisle) {
                        for (char c : row.toCharArray()) {
                            String key = piece.keyOf(c);
                            String previous = keys.putIfAbsent(c, key);
                            if (previous != null && !previous.equals(key)) {
                                throw new IllegalStateException("Two pieces of one structure use " + c +
                                        " for different keys");
                            }
                            MultiPredicate predicate = symbols.get(key);
                            if (predicate == null) {
                                // GTOCore's structures leave spaces and some unused cells undefined: they accept any block
                                predicate = Predicates.any();
                                if (c != ' ') missing.add(c);
                            }
                            resolved.putIfAbsent(c, predicate);
                        }
                    }
                }
            }
            resolved.forEach(builder::where);
            if (!missing.isEmpty()) {
                GtoceumCore.LOGGER.warn("A ported GTOCore structure has no predicate for {}; they accept any block",
                        missing);
            }
            IBlockPattern pattern = builder.build();
            if (tower != null) TOWERS.put(pattern, root.aisles.size());
            if (!extensions.isEmpty() && tower == null && pattern instanceof BlockPattern base) {
                return OptionalPattern.compile(base, root, extensions, symbols);
            }
            return pattern;
        }
    }
}
