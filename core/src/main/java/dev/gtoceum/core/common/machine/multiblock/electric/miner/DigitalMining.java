// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.machine.multiblock.electric.miner;

import com.gregtechceu.gtceu.api.cover.filter.Filters;
import com.gregtechceu.gtceu.utils.ExtendedUseOnContext;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;

/** Both sizes take an actual configured GregTech item filter. Empty hand plus sneak retrieves it. */
public interface DigitalMining {
    int batchSize();
    ItemStack miningFilter();
    void miningFilter(ItemStack stack);

    default boolean acceptsOre(ItemStack ore) {
        var slot = miningFilter();
        if (slot.isEmpty()) return true;
        return Filters.isValidFilter(ItemStack.class, slot.getItem()) && Filters.loadItemFilter(slot).test(ore);
    }

    default InteractionResult exchangeFilter(ExtendedUseOnContext context) {
        var player = context.getPlayer();
        var held = context.getItemInHand();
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
