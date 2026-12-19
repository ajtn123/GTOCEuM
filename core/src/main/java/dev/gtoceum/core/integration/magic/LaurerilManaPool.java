// SPDX-License-Identifier: MIT
// The capacity and infusion speed follow GTOCore's Laureril Mana Pool.
package dev.gtoceum.core.integration.magic;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import velrondevs.botania.common.block.block_entity.mana.ManaPoolBlockEntity;
import velrondevs.botania.common.block.mana.ManaPoolBlock;

/** A mana pool with eight times the capacity and infusion speed. */
public final class LaurerilManaPool extends ManaPoolBlock {
    public static final int FACTOR = 8;

    public LaurerilManaPool(Properties properties) {
        super(Variant.DEFAULT, properties);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new Entity(pos, state);
    }

    @Override
    public @Nullable <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, ManaPools.LAURERIL_ENTITY.get(),
                level.isClientSide() ? ManaPoolBlockEntity::clientTick : ManaPoolBlockEntity::serverTick);
    }

    public static final class Entity extends ManaPoolBlockEntity {
        public Entity(BlockPos pos, BlockState state) {
            super(ManaPools.LAURERIL_ENTITY.get(), pos, state);
        }

        @Override
        public int getMaxMana() {
            return FACTOR * MAX_MANA;
        }

        @Override
        public boolean collideEntityItem(ItemEntity item) {
            return PoolInfusion.infuse(this, item, FACTOR);
        }
    }
}
