// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.pattern;

import com.gregtechceu.gtceu.api.multiblock.MultiPredicate;
import com.gregtechceu.gtceu.api.multiblock.error.PatternError;
import com.gregtechceu.gtceu.api.multiblock.pattern.BlockPattern;
import com.gregtechceu.gtceu.api.multiblock.pattern.PatternState;
import com.gregtechceu.gtceu.api.multiblock.util.BlockInfo;
import com.gregtechceu.gtceu.api.multiblock.util.RelativeDirection;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.HashSet;
import java.util.WeakHashMap;

/** Check the whole joined structure in one pass so GT handles hatches and invalidation normally. */
public final class OptionalPattern extends BlockPattern {
    private record Variant(BlockPattern pattern, Set<String> keys) {}
    private record Layout(Piece piece, Set<String> keys) {}
    private static final Map<PatternState, Set<String>> ACTIVE = Collections.synchronizedMap(new WeakHashMap<>());
    /** The letters a joined piece takes for the keys the root does not already use. */
    private static final String LETTERS = "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ!#$%&*+-=?^`|~";
    private final List<Variant> variants;

    private OptionalPattern(BlockPattern base, List<Variant> variants) {
        super(base.getSlices(), base.getSliceStrategy(), base.getDimensions(), base.getDirections(),
                base.getOffset(), null, base.getPredicates(), (char) 0);
        this.variants = List.copyOf(variants);
    }

    public BlockPattern expanded() { return variants.getFirst().pattern; }
    public int variantCount() { return variants.size(); }
    static Set<String> active(PatternState state) { return ACTIVE.getOrDefault(state, Set.of()); }

    static BlockPattern compile(BlockPattern base, Piece root, Map<PortKey, Slot> extensions, Symbols symbols) {
        var layouts = List.of(new Layout(root, Set.of()));
        for (var entry : extensions.entrySet()) {
            var next = new ArrayList<Layout>();
            for (var layout : layouts) append(next, layout, entry.getKey(), entry.getValue(), symbols);
            next.addAll(layouts);
            layouts = next;
        }
        var variants = new ArrayList<Variant>();
        for (var layout : layouts) if (!layout.keys.isEmpty()) {
            var expanded = (BlockPattern) Structure.root(layout.piece).symbols(symbols).build();
            variants.add(new Variant(expanded, layout.keys));
        }
        return variants.isEmpty() ? base : new OptionalPattern(base, variants);
    }

    private static void append(List<Layout> result, Layout root, PortKey output, Slot slot, Symbols symbols) {
        var keys = new HashSet<>(root.keys);
        if (slot.key != null) keys.add(StructureModules.moduleKey(slot.key.nameKey()));
        if (slot.alternatives != null) {
            for (var option : slot.alternatives) append(result, new Layout(root.piece, keys), output, option, symbols);
            return;
        }
        if (slot.child != null) {
            var children = new ArrayList<Layout>();
            append(children, new Layout(slot.extension, keys), slot.childPort, slot.child, symbols);
            for (var child : children) {
                var joined = join(root.piece, output, Slot.optional(child.piece, slot.input), symbols);
                if (joined != null) result.add(new Layout(joined, child.keys));
            }
        }
        var joined = join(root.piece, output, slot, symbols);
        if (joined != null) result.add(new Layout(joined, Set.copyOf(keys)));
    }

    /**
     * A match leaves the cache with the cells of the layout that matched, which is where the machine finds its parts.
     * Otherwise it keeps every cell looked at, so that a change to any of them has the structure checked again.
     */
    @Override
    public boolean checkPatternAt(Level level, PatternState state, BlockPos center, Direction front,
                                  Direction upwards, boolean flipped) {
        ACTIVE.remove(state);
        // GregTech checks a structure mirrored after it failed as it stands, and reports the first failure
        var errors = flipped ? state.getErrors() : List.<PatternError>of();
        var seen = new Long2ObjectOpenHashMap<BlockInfo>();
        if (flipped) seen.putAll(state.getCache());
        state.getCache().clear();
        for (var variant : variants) {
            if (variant.pattern.checkPatternAt(level, state, center, front, upwards, flipped)) {
                ACTIVE.put(state, variant.keys);
                return true;
            }
            seen.putAll(state.getCache());
            state.getCache().clear();
            state.clearErrors();
        }
        if (super.checkPatternAt(level, state, center, front, upwards, flipped)) return true;
        state.getCache().putAll(seen);
        if (!errors.isEmpty()) state.setErrors(errors);
        return false;
    }

    private static Direction axis(RelativeDirection direction) {
        return direction.getRelativeFacing(Direction.NORTH, Direction.UP);
    }

    private static Map<BlockPos, Character> cells(Piece piece) {
        var cells = new HashMap<BlockPos, Character>();
        for (int z = 0; z < piece.aisles.size(); z++) {
            var rows = piece.aisles.get(z);
            for (int y = 0; y < rows.length; y++) for (int x = 0; x < rows[y].length(); x++) {
                char symbol = rows[y].charAt(x);
                if (symbol != ' ') cells.put(BlockPos.ZERO.relative(axis(piece.aisleDir), z)
                        .relative(axis(piece.stringDir), y).relative(axis(piece.charDir), x), symbol);
            }
        }
        return cells;
    }

    /**
     * The piece with the extension's cells laid over the root's, or null when they do not fit. The extension's port
     * cell sits next to the root's, on the side the root's port faces. A cell of the extension takes the place of a
     * root cell that accepts any block; anywhere else the two pieces have to agree.
     */
    static Piece join(Piece root, PortKey output, Slot slot, Symbols symbols) {
        var out = root.ports.get(output);
        var in = slot.extension.ports.get(slot.input);
        if (out == null || in == null || axis(out.facing()) != axis(in.facing()).getOpposite()) return null;
        char outSymbol = root.charOf(out.symbol());
        char inSymbol = slot.extension.charOf(in.symbol());
        if (outSymbol == 0 || inSymbol == 0) return null;
        var base = cells(root);
        var module = cells(slot.extension);
        var origins = base.entrySet().stream().filter(e -> e.getValue() == outSymbol).toList();
        var anchors = module.entrySet().stream().filter(e -> e.getValue() == inSymbol).toList();
        if (origins.size() != 1 || anchors.size() != 1) return null;
        var offset = origins.getFirst().getKey().relative(axis(out.facing())).subtract(anchors.getFirst().getKey());
        // Each key keeps the letter it has in the root; a key the root does not use keeps its own letter when that
        // letter is still free, and takes a new one when it already stands for another key here.
        Map<String, Character> letters = new LinkedHashMap<>();
        for (char symbol : base.values()) letters.putIfAbsent(root.keyOf(symbol), symbol);
        for (var cell : module.entrySet()) {
            if (cell.getValue() == inSymbol) continue;
            String key = slot.extension.keyOf(cell.getValue());
            Character letter = letters.get(key);
            if (letter == null) {
                letter = letters.containsValue(cell.getValue()) ? freshLetter(letters.values()) : cell.getValue();
                letters.put(key, letter);
            }
            var target = cell.getKey().offset(offset);
            Character previous = base.get(target);
            if (previous != null) {
                if (root.keyOf(previous).equals(key)) continue;
                MultiPredicate predicate = symbols.get(root.keyOf(previous));
                if (isPort(root, previous) || (predicate != null && !predicate.isAny())) return null;
            }
            base.put(target, letter);
        }
        var xs = base.keySet().stream().mapToInt(BlockPos::getX).summaryStatistics();
        var ys = base.keySet().stream().mapToInt(BlockPos::getY).summaryStatistics();
        var zs = base.keySet().stream().mapToInt(BlockPos::getZ).summaryStatistics();
        var joined = Piece.start(RelativeDirection.RIGHT, RelativeDirection.UP, RelativeDirection.BACK);
        for (int z = zs.getMin(); z <= zs.getMax(); z++) {
            var rows = new String[ys.getMax() - ys.getMin() + 1];
            for (int y = ys.getMin(); y <= ys.getMax(); y++) {
                var row = new StringBuilder();
                for (int x = xs.getMin(); x <= xs.getMax(); x++)
                    row.append(base.getOrDefault(new BlockPos(x, y, z), ' ').charValue());
                rows[y - ys.getMin()] = row.toString();
            }
            joined.aisle(rows);
        }
        for (var letter : letters.entrySet()) {
            if (!letter.getKey().equals(String.valueOf(letter.getValue()))) {
                joined.alias(letter.getValue(), letter.getKey());
            }
        }
        root.ports.forEach((key, port) -> joined.port(port.symbol(), key, port.facing()));
        return joined.build();
    }

    private static boolean isPort(Piece piece, char symbol) {
        for (var port : piece.ports.values()) {
            if (piece.charOf(port.symbol()) == symbol) return true;
        }
        return false;
    }

    private static char freshLetter(Collection<Character> taken) {
        for (int i = 0; i < LETTERS.length(); i++) {
            char letter = LETTERS.charAt(i);
            if (!taken.contains(letter)) return letter;
        }
        for (char letter = '\u0100'; letter < '\uffff'; letter++) {
            if (!taken.contains(letter)) return letter;
        }
        throw new IllegalStateException("A joined structure has no letter left");
    }
}
