// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import appeng.block.AEBaseEntityBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public final class NetworkBlock extends AEBaseEntityBlock<NetworkMachine> {
    NetworkBlock(Properties properties) {
        super(properties);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (placer instanceof ServerPlayer player && level.getBlockEntity(pos) instanceof NetworkMachine machine) {
            machine.owner = player.getUUID();
            machine.setChanged();
        }
    }

    @Override
    protected InteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (held.getItem() instanceof TargetMarker && this != CoreAE.ROUTER.get()) return InteractionResult.PASS;
        if (!held.isEmpty() && level.getBlockEntity(pos) instanceof NetworkMachine machine && machine.accepts(held)) {
            if (player instanceof ServerPlayer server) machine.interact(server, held);
            return InteractionResult.SUCCESS;
        }
        return super.useItemOn(held, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer server && level.getBlockEntity(pos) instanceof NetworkMachine machine) {
            machine.interact(server, ItemStack.EMPTY);
        }
        return InteractionResult.SUCCESS;
    }
}
