// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.pattern;

import com.gregtechceu.gtceu.api.multiblock.pattern.BlockPattern;
import com.gregtechceu.gtceu.api.multiblock.pattern.PatternState;
import com.gregtechceu.gtceu.api.multiblock.util.RelativeDirection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;

import java.util.Collections;
import java.util.HashMap;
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
            for (var layout : layouts) append(next, layout, entry.getKey(), entry.getValue());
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

    private static void append(List<Layout> result, Layout root, PortKey output, Slot slot) {
        var keys = new HashSet<>(root.keys);
        keys.add(slot.key.nameKey().replace("gtocore.", "gtoceum_core."));
        if (slot.alternatives != null) {
            for (var option : slot.alternatives) append(result, new Layout(root.piece, keys), output, option);
            return;
        }
        if (slot.child != null) {
            var children = new ArrayList<Layout>();
            append(children, new Layout(slot.extension, keys), slot.childPort, slot.child);
            for (var child : children) {
                var joined = join(root.piece, output, Slot.optional(child.piece, slot.input));
                if (joined != null) result.add(new Layout(joined, child.keys));
            }
        }
        var joined = join(root.piece, output, slot);
        if (joined != null) result.add(new Layout(joined, Set.copyOf(keys)));
    }

    @Override
    public boolean checkPatternAt(Level level, PatternState state, BlockPos center, Direction front,
                                  Direction upwards, boolean flipped) {
        ACTIVE.remove(state);
        for (var variant : variants) {
            if (variant.pattern.checkPatternAt(level, state, center, front, upwards, flipped)) {
                ACTIVE.put(state, variant.keys);
                return true;
            }
            state.getCache().clear();
            state.clearErrors();
        }
        return super.checkPatternAt(level, state, center, front, upwards, flipped);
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

    static Piece join(Piece root, PortKey output, Slot slot) {
        var out = root.ports.get(output);
        var in = slot.extension.ports.get(slot.input);
        if (out == null || in == null || axis(out.facing()) != axis(in.facing()).getOpposite()) return null;
        var base = cells(root);
        var module = cells(slot.extension);
        var origins = base.entrySet().stream().filter(e -> e.getValue() == out.symbol()).toList();
        var anchors = module.entrySet().stream().filter(e -> e.getValue() == in.symbol()).toList();
        if (origins.size() != 1 || anchors.size() != 1) return null;
        var offset = origins.getFirst().getKey().relative(axis(out.facing())).subtract(anchors.getFirst().getKey());
        for (var cell : module.entrySet()) {
            if (cell.getValue() == in.symbol()) continue;
            var previous = base.putIfAbsent(cell.getKey().offset(offset), cell.getValue());
            if (previous != null && !previous.equals(cell.getValue())) return null;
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
        root.ports.forEach((key, port) -> joined.port(port.symbol(), key, port.facing()));
        return joined.build();
    }
}
