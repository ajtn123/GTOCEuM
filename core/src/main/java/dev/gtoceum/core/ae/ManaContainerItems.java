// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import appeng.api.behaviors.ContainerItemStrategy;
import appeng.api.config.Actionable;
import appeng.api.stacks.GenericStack;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import velrondevs.botania.api.BotaniaCapabilities;
import velrondevs.botania.api.mana.ManaItem;

/** Identifies Botania container contents in AE2 phantom slots and moves mana from one item at a time. */
final class ManaContainerItems implements ContainerItemStrategy<ManaKey, ManaContainerItems.Context> {
    private static @Nullable ManaItem capability(ItemStack stack) {
        return stack.isEmpty() ? null : stack.getCapability(BotaniaCapabilities.MANA_ITEM);
    }

    @Override
    public @Nullable GenericStack getContainedStack(ItemStack stack) {
        var item = capability(stack);
        return item == null ? null : new GenericStack(ManaKey.INSTANCE, Math.max(0, item.getMana()));
    }

    @Override
    public @Nullable Context findCarriedContext(Player player, AbstractContainerMenu menu) {
        return capability(menu.getCarried()) == null ? null : new Context(player, menu, -1);
    }

    @Override
    public @Nullable Context findPlayerSlotContext(Player player, int slot) {
        return capability(player.getInventory().getItem(slot)) == null ? null : new Context(player, null, slot);
    }

    @Override public long extract(Context context, ManaKey key, long amount, Actionable mode) {
        return move(context, amount, mode, false);
    }

    @Override public long insert(Context context, ManaKey key, long amount, Actionable mode) {
        return move(context, amount, mode, true);
    }

    private static long move(Context context, long amount, Actionable mode, boolean fill) {
        if (amount <= 0 || context.stack().isEmpty()) return 0;
        // A copy isolates simulation and avoids Botania rounding when changing a stacked container.
        // It also lets us reject read-only capabilities, including creative tablets that ignore addMana.
        var copy = context.stack().copyWithCount(1);
        var item = capability(copy);
        if (item == null || (fill ? !item.canReceiveManaFromPool(null)
                : item.isNoExport() || !item.canExportManaToPool(null))) return 0;
        int before = item.getMana();
        long limit = fill ? (long) item.getMaxMana() - before : before;
        int requested = (int) Math.clamp(Math.min(limit, amount), 0, Integer.MAX_VALUE);
        if (requested == 0) return 0;
        item.addMana(fill ? requested : -requested);
        long moved = fill ? (long) item.getMana() - before : (long) before - item.getMana();
        if (moved <= 0 || moved > requested) return 0;
        if (!mode.isSimulate()) context.replaceOne(copy);
        return moved;
    }

    @Override public void playFillSound(Player player, ManaKey key) {}
    @Override public void playEmptySound(Player player, ManaKey key) {}

    @Override public @Nullable GenericStack getExtractableContent(Context context) {
        var contents = getContainedStack(context.stack());
        if (contents == null) return null;
        long amount = move(context, contents.amount(), Actionable.SIMULATE, false);
        return amount == 0 ? null : new GenericStack(ManaKey.INSTANCE, amount);
    }

    record Context(Player player, @Nullable AbstractContainerMenu menu, int slot) {
        ItemStack stack() { return menu == null ? player.getInventory().getItem(slot) : menu.getCarried(); }

        void replaceOne(ItemStack replacement) {
            var original = stack();
            if (original.getCount() > 1) {
                original.shrink(1);
                player.getInventory().placeItemBackInInventory(replacement);
            } else if (menu != null) {
                menu.setCarried(replacement);
            } else {
                player.getInventory().setItem(slot, replacement);
            }
        }
    }
}
