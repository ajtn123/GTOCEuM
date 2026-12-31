// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.building;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** A single stair tread. Vanilla handles placement, corner connections, transforms and waterlogging. */
public class QuarterSlabBlock extends StairBlock implements BuildingFire {
    private static final VoxelShape LOWER = column(16, 0, 8);
    private static final VoxelShape UPPER = column(16, 8, 16);
    private static final Map<VoxelShape, VoxelShape> TREADS = new ConcurrentHashMap<>();

    public QuarterSlabBlock(BlockState baseState, Properties properties) {
        super(baseState, properties);
    }

    @Override
    public BlockState fireSource() {
        return baseState;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        // A top stair has its narrow step in the lower half, and a bottom stair in the upper half.
        // Clip that step out of the shared vanilla shape once per orientation, across all materials.
        boolean lower = state.getValue(HALF) == Half.BOTTOM;
        var stair = super.getShape(state.setValue(HALF, lower ? Half.TOP : Half.BOTTOM), level, pos, context);
        return TREADS.computeIfAbsent(stair, shape -> Shapes.join(shape, lower ? LOWER : UPPER, BooleanOp.AND));
    }
}
