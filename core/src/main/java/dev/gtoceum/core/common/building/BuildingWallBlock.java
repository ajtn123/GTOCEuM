// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.building;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/** Let vanilla calculate the same 162 outlines and 162 collision shapes once for all Core walls. */
class BuildingWallBlock extends WallBlock {
    private static final Map<Double, VoxelShape[]> SHAPES = new ConcurrentHashMap<>();

    BuildingWallBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected Function<BlockState, VoxelShape> getShapeForEachState(Function<BlockState, VoxelShape> calculator,
                                                                    Property<?>... ignored) {
        // WallBlock calls this from its constructor, once with a 16px post and once with a 24px post.
        if (ignored.length != 1 || ignored[0] != WATERLOGGED || getStateDefinition().getPossibleStates().size() != 324) {
            return super.getShapeForEachState(calculator, ignored);
        }
        double height = calculator.apply(defaultBlockState()).max(Direction.Axis.Y);
        VoxelShape[] table = SHAPES.computeIfAbsent(height, key -> {
            var shapes = new VoxelShape[2 * 3 * 3 * 3 * 3];
            for (var state : getStateDefinition().getPossibleStates()) {
                if (!state.getValue(WATERLOGGED)) shapes[index(state)] = calculator.apply(state);
            }
            return shapes;
        });
        return state -> table[index(state)];
    }

    private static int index(BlockState state) {
        int key = state.getValue(UP) ? 1 : 0;
        key = key * 3 + state.getValue(NORTH).ordinal();
        key = key * 3 + state.getValue(EAST).ordinal();
        key = key * 3 + state.getValue(SOUTH).ordinal();
        return key * 3 + state.getValue(WEST).ordinal();
    }
}
