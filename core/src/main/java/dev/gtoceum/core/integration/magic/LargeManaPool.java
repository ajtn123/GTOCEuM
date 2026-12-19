// SPDX-License-Identifier: MIT
// The size, capacity and merging rules follow GTO's large mana pool. Implemented independently for Botania Revived.
package dev.gtoceum.core.integration.magic;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import velrondevs.botania.common.block.BotaniaBlock;
import velrondevs.botania.common.block.decor.BotaniaMushroomBlock;
import velrondevs.botania.common.entity.ManaBurstEntity;
import velrondevs.botania.common.item.material.MysticalPetalItem;

import java.util.Optional;
import java.util.function.Function;

/**
 * A 3×3 mana pool. Aligned neighbors merge into one pool. Each cell knows its place in its own 3×3 unit, and whether
 * the sides of the unit it touches are merged. The center cell holds the unit's mana.
 */
public final class LargeManaPool extends BotaniaBlock implements EntityBlock {
    public static final IntegerProperty PART_X = IntegerProperty.create("part_x", 0, 2);
    public static final IntegerProperty PART_Z = IntegerProperty.create("part_z", 0, 2);
    /** Whether the unit east or west of this cell, on the side the cell lies on, belongs to the same pool. */
    public static final BooleanProperty MERGED_X = BooleanProperty.create("merged_x");
    public static final BooleanProperty MERGED_Z = BooleanProperty.create("merged_z");
    /** Whether the diagonal unit belongs to the pool too. Otherwise a post closes the corner. */
    public static final BooleanProperty MERGED_CORNER = BooleanProperty.create("merged_corner");

    public static final int FLOOR = 3;
    public static final int RIM = 4;

    public final long unitCapacity;
    /** Items of one dropped stack infused per tick. */
    public final int infusionRate;
    private final Function<BlockState, VoxelShape> shapes;

    public LargeManaPool(Properties properties, long unitCapacity, int infusionRate) {
        super(properties);
        this.unitCapacity = unitCapacity;
        this.infusionRate = infusionRate;
        registerDefaultState(defaultBlockState().setValue(PART_X, 1).setValue(PART_Z, 1)
                .setValue(MERGED_X, false).setValue(MERGED_Z, false).setValue(MERGED_CORNER, false));
        shapes = getShapeForEachState(LargeManaPool::shape);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PART_X, PART_Z, MERGED_X, MERGED_Z, MERGED_CORNER);
    }

    private static VoxelShape shape(BlockState state) {
        int x = state.getValue(PART_X) - 1, z = state.getValue(PART_Z) - 1;
        var shape = box(0, 0, 0, 16, FLOOR, 16);
        double west = x < 0 ? 0 : 16 - RIM, north = z < 0 ? 0 : 16 - RIM;
        if (x != 0 && !state.getValue(MERGED_X)) shape = Shapes.or(shape, box(west, FLOOR, 0, west + RIM, 16, 16));
        if (z != 0 && !state.getValue(MERGED_Z)) shape = Shapes.or(shape, box(0, FLOOR, north, 16, 16, north + RIM));
        if (x != 0 && z != 0 && !state.getValue(MERGED_CORNER))
            shape = Shapes.or(shape, box(west, FLOOR, north, west + RIM, 16, north + RIM));
        return shape;
    }

    public static boolean isCore(BlockState state) {
        return state.getValue(PART_X) == 1 && state.getValue(PART_Z) == 1;
    }

    public static BlockPos corePos(BlockState state, BlockPos pos) {
        return pos.offset(1 - state.getValue(PART_X), 0, 1 - state.getValue(PART_Z));
    }

    public BlockState part(int dx, int dz) {
        return defaultBlockState().setValue(PART_X, dx + 1).setValue(PART_Z, dz + 1);
    }

    public static Iterable<BlockPos> cells(BlockPos core) {
        return BlockPos.betweenClosed(core.offset(-1, 0, -1), core.offset(1, 0, 1));
    }

    /** Opens the walls between this unit and the units around it, and closes those without a neighbor. */
    void refreshWalls(ServerLevel level, BlockPos core) {
        for (var cell : cells(core)) {
            if (!level.isLoaded(cell)) continue;
            var state = level.getBlockState(cell);
            if (!state.is(this) || !corePos(state, cell).equals(core)) continue;
            int dx = state.getValue(PART_X) - 1, dz = state.getValue(PART_Z) - 1;
            boolean x = dx != 0 && hasUnit(level, core.offset(3 * dx, 0, 0), state.getValue(MERGED_X));
            boolean z = dz != 0 && hasUnit(level, core.offset(0, 0, 3 * dz), state.getValue(MERGED_Z));
            boolean corner = x && z && hasUnit(level, core.offset(3 * dx, 0, 3 * dz), state.getValue(MERGED_CORNER));
            var updated = state.setValue(MERGED_X, x).setValue(MERGED_Z, z).setValue(MERGED_CORNER, corner);
            if (updated != state) level.setBlock(cell, updated, UPDATE_CLIENTS);
        }
    }

    private boolean hasUnit(ServerLevel level, BlockPos core, boolean whenUnloaded) {
        if (!level.isLoaded(core)) return whenUnloaded;
        var state = level.getBlockState(core);
        return state.is(this) && isCore(state);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapes.apply(state);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        // Every cell catches mana bursts that pass over its water.
        return context instanceof EntityCollisionContext entity && entity.getEntity() instanceof ManaBurstEntity
                ? Shapes.block() : shapes.apply(state);
    }

    @Override
    protected VoxelShape getInteractionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return Shapes.block();
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hit) {
        Optional<DyeColor> color;
        if (stack.getItem() instanceof MysticalPetalItem petal) color = Optional.of(petal.color);
        else if (Block.byItem(stack.getItem()) instanceof BotaniaMushroomBlock mushroom) color = Optional.of(mushroom.color);
        else if (stack.is(Items.CLAY_BALL)) color = Optional.empty();
        else return InteractionResult.TRY_WITH_EMPTY_HAND;
        if (!(level.getBlockEntity(pos) instanceof LargeManaPoolEntity pool) || color.equals(pool.getColor()))
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        if (!level.isClientSide()) {
            pool.setColor(color);
            stack.consume(1, player);
        }
        return InteractionResult.SUCCESS;
    }

    /** Breaking any cell drops one pool, from that cell's loot table, and takes the other eight away. */
    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean moved) {
        var core = corePos(state, pos);
        for (var cell : cells(core)) {
            if (cell.equals(pos) || !level.isLoaded(cell)) continue;
            var other = level.getBlockState(cell);
            if (other.is(this) && corePos(other, cell).equals(core))
                level.setBlock(cell.immutable(), Blocks.AIR.defaultBlockState(), UPDATE_ALL);
        }
        super.affectNeighborsAfterRemoval(state, level, pos, moved);
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity,
                                InsideBlockEffectApplier effects, boolean precise) {
        if (entity instanceof ItemEntity item && level.getBlockEntity(pos) instanceof LargeManaPoolEntity pool)
            pool.collideEntityItem(item);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction side) {
        return level.getBlockEntity(pos) instanceof LargeManaPoolEntity pool ? pool.comparatorLevel() : 0;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LargeManaPoolEntity(pos, state);
    }

    @Override
    public @Nullable <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (!isCore(state)) return null;
        return createTickerHelper(type, ManaPools.LARGE_ENTITY.get(), level.isClientSide()
                ? (l, p, s, pool) -> pool.clientTick() : (l, p, s, pool) -> pool.serverTick());
    }
}
