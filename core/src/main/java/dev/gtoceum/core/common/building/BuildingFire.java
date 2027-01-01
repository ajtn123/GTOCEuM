// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.building;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.ShelfBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.neoforged.neoforge.common.extensions.IBlockExtension;

/** Placed blocks follow their material. NeoForge asks separately about catching fire, spread and lava. */
interface BuildingFire extends IBlockExtension {
    BlockState fireSource();

    private static boolean dry(BlockState state) {
        return !state.getValueOrElse(BlockStateProperties.WATERLOGGED, false);
    }

    @Override
    default boolean isFlammable(BlockState state, BlockGetter level, BlockPos pos, Direction face) {
        return dry(state) && fireSource().isFlammable(level, pos, face);
    }

    @Override
    default int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction face) {
        return dry(state) ? fireSource().getFlammability(level, pos, face) : 0;
    }

    @Override
    default int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction face) {
        return dry(state) ? fireSource().getFireSpreadSpeed(level, pos, face) : 0;
    }

    @Override
    default boolean ignitedByLava(BlockState state, BlockGetter level, BlockPos pos, Direction face) {
        return dry(state) && fireSource().ignitedByLava(level, pos, face);
    }

    final class Full extends Block implements BuildingFire {
        private final BlockState source;

        Full(BlockState source, Properties properties) {
            super(properties);
            this.source = source;
        }

        @Override public BlockState fireSource() { return source; }
    }

    final class Stairs extends StairBlock implements BuildingFire {
        Stairs(BlockState source, Properties properties) { super(source, properties); }
        @Override public BlockState fireSource() { return baseState; }
    }

    final class Slab extends SlabBlock implements BuildingFire {
        private final BlockState source;

        Slab(BlockState source, Properties properties) {
            super(properties);
            this.source = source;
        }

        @Override public BlockState fireSource() { return source; }
    }

    final class Vertical extends VerticalSlabBlock implements BuildingFire {
        private final BlockState source;

        Vertical(BlockState source, Properties properties) {
            super(properties);
            this.source = source;
        }

        @Override public BlockState fireSource() { return source; }
    }

    final class Wall extends BuildingWallBlock implements BuildingFire {
        private final BlockState source;

        Wall(BlockState source, Properties properties) {
            super(properties);
            this.source = source;
        }

        @Override public BlockState fireSource() { return source; }
    }

    final class Pillar extends RotatedPillarBlock implements BuildingFire {
        private final BlockState source;

        Pillar(BlockState source, Properties properties) {
            super(properties);
            this.source = source;
        }

        @Override public BlockState fireSource() { return source; }
    }

    final class Fence extends FenceBlock implements BuildingFire {
        private final BlockState source;

        Fence(BlockState source, Properties properties) {
            super(properties);
            this.source = source;
        }

        @Override public BlockState fireSource() { return source; }
    }

    final class Gate extends FenceGateBlock implements BuildingFire {
        private final BlockState source;

        Gate(BlockState source, Properties properties) {
            super(WoodType.OAK, properties);
            this.source = source;
        }

        @Override public BlockState fireSource() { return source; }
    }

    final class Shelf extends ShelfBlock implements BuildingFire {
        private final BlockState source;

        Shelf(BlockState source, Properties properties) {
            super(properties);
            this.source = source;
        }

        @Override public BlockState fireSource() { return source; }
    }
}
