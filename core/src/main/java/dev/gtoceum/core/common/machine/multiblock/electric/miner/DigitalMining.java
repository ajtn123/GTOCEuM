// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.machine.multiblock.electric.miner;

import com.gregtechceu.gtceu.api.cover.filter.Filters;
import com.gregtechceu.gtceu.api.capability.IMiner;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableFluidTank;
import com.gregtechceu.gtceu.utils.ExtendedUseOnContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

/** Both sizes take an actual configured GregTech item filter. Empty hand plus sneak retrieves it. */
public interface DigitalMining extends IMiner {
    ItemStack miningFilter();
    void miningFilter(ItemStack stack);
    int IGNORE = 0, HARVEST = 1, VOID = 2;
    int fluidMode();
    ItemStack fluidFilter();
    void configureFluid(int mode, ItemStack filter);
    NotifiableFluidTank harvested();

    @Override default boolean isMiningTarget(BlockState state) {
        if (IMiner.super.isMiningTarget(state))
            return miningFilter().isEmpty() || acceptsOre(state.getBlock().asItem().getDefaultInstance());
        return acceptsFluid(state);
    }

    @Override default boolean mineSpecialTarget(ServerLevel level, BlockPos pos, BlockState state) {
        if (!acceptsFluid(state)) return false;
        var bucket = new FluidStack(state.getFluidState().getType(), 1000);
        boolean harvest = fluidMode() == HARVEST;
        if (harvest && harvested().fillInternal(bucket, FluidAction.SIMULATE) != 1000) return false;
        if (!level.setBlockAndUpdate(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState())) return false;
        if (harvest) harvested().fillInternal(bucket, FluidAction.EXECUTE);
        return true;
    }

    default boolean acceptsFluid(BlockState state) {
        if (fluidMode() == IGNORE || !(state.getBlock() instanceof LiquidBlock) ||
                !state.getFluidState().isSource()) return false;
        var filter = fluidFilter();
        return filter.isEmpty() || Filters.loadFluidFilter(filter).test(new FluidStack(state.getFluidState().getType(), 1000));
    }

    default boolean acceptsOre(ItemStack ore) {
        var slot = miningFilter();
        if (slot.isEmpty()) return true;
        return Filters.isValidFilter(ItemStack.class, slot.getItem()) && Filters.loadItemFilter(slot).test(ore);
    }

    default InteractionResult exchangeFilter(ExtendedUseOnContext context) {
        var player = context.getPlayer();
        var held = context.getItemInHand();
        if (player != null && held.is(Items.BUCKET)) {
            if (!player.level().isClientSide()) {
                int mode = (fluidMode() + 1) % 3;
                configureFluid(mode, fluidFilter());
                player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable(
                        "gtoceum_core.miner.fluid." + mode));
            }
            return InteractionResult.SUCCESS;
        }
        if (player != null && (held.getCount() == 1 && Filters.isValidFilter(FluidStack.class, held.getItem()) ||
                held.isEmpty() && player.isShiftKeyDown() && miningFilter().isEmpty() && !fluidFilter().isEmpty())) {
            if (!player.level().isClientSide()) {
                var previous = fluidFilter();
                configureFluid(fluidMode(), held.copy());
                player.setItemInHand(context.getHand(), previous);
            }
            return InteractionResult.SUCCESS;
        }
        if (player == null || (held.isEmpty() ? !player.isShiftKeyDown() || miningFilter().isEmpty() :
                held.getCount() != 1 || !Filters.isValidFilter(ItemStack.class, held.getItem()))) return InteractionResult.PASS;
        if (!player.level().isClientSide()) {
            var old = miningFilter();
            miningFilter(held.copy());
            player.setItemInHand(context.getHand(), old);
        }
        return InteractionResult.SUCCESS;
    }
}
