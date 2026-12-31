// SPDX-License-Identifier: MIT
package dev.gtoceum.core.integration.magic;

import net.minecraft.ChatFormatting;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.shapes.CollisionContext;

import java.util.function.Consumer;

import static com.gregtechceu.gtceu.utils.FormattingUtil.formatNumbers;

/** Places all nine cells, or nothing. Against a pool of the same kind, the new unit lines up with it. */
public final class LargeManaPoolItem extends BlockItem {
    public LargeManaPoolItem(LargeManaPool block, Properties properties) {
        super(block, properties);
    }

    private BlockPos core(BlockPlaceContext context) {
        var side = context.getClickedFace();
        var pos = context.getClickedPos();
        if (side.getAxis().isVertical() || context.replacingClickedOnBlock()) return pos;
        var clicked = pos.relative(side.getOpposite());
        var state = context.getLevel().getBlockState(clicked);
        return state.is(getBlock()) ? LargeManaPool.corePos(state, clicked).relative(side, 3) : pos.relative(side);
    }

    @Override
    public InteractionResult place(BlockPlaceContext context) {
        var level = context.getLevel();
        var player = context.getPlayer();
        var stack = context.getItemInHand();
        var block = (LargeManaPool) getBlock();
        if (!block.isEnabled(level.enabledFeatures()) || !context.canPlace()) return InteractionResult.FAIL;
        var core = core(context);
        var collision = player == null ? CollisionContext.empty() : CollisionContext.placementContext(player);
        for (var cell : LargeManaPool.cells(core)) {
            if (!level.isInWorldBounds(cell) || !level.isLoaded(cell) || !level.getWorldBorder().isWithinBounds(cell)
                    || player != null && (!level.mayInteract(player, cell)
                    || !player.mayUseItemAt(cell, context.getClickedFace(), stack))
                    || !level.getBlockState(cell).canBeReplaced(BlockPlaceContext.at(context, cell, context.getClickedFace()))
                    || !level.isUnobstructed(block.part(cell.getX() - core.getX(), cell.getZ() - core.getZ()), cell, collision))
                return InteractionResult.FAIL;
        }
        if (!(level instanceof ServerLevel server)) return InteractionResult.SUCCESS;
        for (var cell : LargeManaPool.cells(core)) {
            server.setBlock(cell.immutable(), block.part(cell.getX() - core.getX(), cell.getZ() - core.getZ()),
                    Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        for (var cell : LargeManaPool.cells(core)) server.updateNeighborsAt(cell, block);
        var state = server.getBlockState(core);
        if (!state.is(block)) return InteractionResult.FAIL;
        var sound = state.getSoundType(server, core, player);
        server.playSound(player, core, sound.getPlaceSound(), SoundSource.BLOCKS, (sound.getVolume() + 1) / 2, sound.getPitch() * 0.8f);
        server.gameEvent(GameEvent.BLOCK_PLACE, core, GameEvent.Context.of(player, state));
        if (player instanceof ServerPlayer serverPlayer) CriteriaTriggers.PLACED_BLOCK.trigger(serverPlayer, core, stack);
        stack.consume(1, player);
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> lines, TooltipFlag flag) {
        super.appendHoverText(stack, context, display, lines, flag);
        lines.accept(Component.translatable("gtoceum_core.mana_pool.capacity",
                formatNumbers(((LargeManaPool) getBlock()).unitCapacity)).withStyle(ChatFormatting.GRAY));
        lines.accept(Component.translatable("gtoceum_core.mana_pool.merging").withStyle(ChatFormatting.GRAY));
    }
}
