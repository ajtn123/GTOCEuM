// SPDX-License-Identifier: MIT
package dev.gtoceum.core.integration.magic;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import velrondevs.botania.common.block.block_entity.mana.ManaPoolBlockEntity;
import velrondevs.botania.common.block.mana.ManaPoolBlock;

/** The Fabulous Pool that GTO's ME mana machines are built from. It keeps the capacity of the pool it is made of. */
public final class FluixManaPool extends ManaPoolBlock {
    public FluixManaPool(Properties properties) {
        super(Variant.FABULOUS, properties);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new Entity(pos, state);
    }

    @Override
    public @Nullable <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, ManaPools.FLUIX_ENTITY.get(),
                level.isClientSide() ? ManaPoolBlockEntity::clientTick : ManaPoolBlockEntity::serverTick);
    }

    public static final class Entity extends ManaPoolBlockEntity {
        public Entity(BlockPos pos, BlockState state) {
            super(ManaPools.FLUIX_ENTITY.get(), pos, state);
        }
    }
}
