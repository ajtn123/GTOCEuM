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
import java.util.WeakHashMap;

/** Check the whole joined structure in one pass so GT handles hatches and invalidation normally. */
public final class OptionalPattern extends BlockPattern {
    private static final Map<PatternState, String> ACTIVE = Collections.synchronizedMap(new WeakHashMap<>());
    private final BlockPattern expanded;
    private final String key;

    OptionalPattern(BlockPattern base, BlockPattern expanded, String key) {
        super(base.getSlices(), base.getSliceStrategy(), base.getDimensions(), base.getDirections(),
                base.getOffset(), null, base.getPredicates(), (char) 0);
        this.expanded = expanded;
        this.key = key.replace("gtocore.", "gtoceum_core.");
    }

    public BlockPattern expanded() { return expanded; }
    static String active(PatternState state) { return ACTIVE.get(state); }

    @Override
    public boolean checkPatternAt(Level level, PatternState state, BlockPos center, Direction front,
                                  Direction upwards, boolean flipped) {
        ACTIVE.remove(state);
        if (expanded.checkPatternAt(level, state, center, front, upwards, flipped)) {
            ACTIVE.put(state, key);
            return true;
        }
        state.getCache().clear();
        state.clearErrors();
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
        return joined.build();
    }
}
