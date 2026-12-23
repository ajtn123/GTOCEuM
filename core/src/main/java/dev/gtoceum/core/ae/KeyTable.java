// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import brachy.modularui.api.IPanelHandler;
import brachy.modularui.api.drawable.Text;
import brachy.modularui.api.widget.IWidget;
import brachy.modularui.value.sync.FluidSlotSyncHandler;
import brachy.modularui.value.sync.PanelSyncManager;
import brachy.modularui.value.sync.PhantomItemSlotSyncHandler;
import brachy.modularui.value.sync.SyncHandlers;
import brachy.modularui.widgets.ButtonWidget;
import brachy.modularui.widgets.ListWidget;
import brachy.modularui.widgets.layout.Flow;
import brachy.modularui.widgets.slot.FluidSlot;
import brachy.modularui.widgets.slot.ModularSlot;
import brachy.modularui.widgets.slot.PhantomItemSlot;
import brachy.modularui.widgets.textfield.TextFieldWidget;
import com.gregtechceu.gtceu.api.sync_system.INBTSerializable;
import com.gregtechceu.gtceu.api.transfer.fluid.CustomFluidTank;
import com.gregtechceu.gtceu.api.transfer.item.CustomItemStackHandler;
import com.gregtechceu.gtceu.common.mui.widgets.PopupPanel;
import it.unimi.dsi.fastutil.objects.Object2LongMap;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;

/** Marked items and fluids, each with an optional amount. */
final class KeyTable implements INBTSerializable<CompoundTag> {
    private final Runnable changed;
    final CustomItemStackHandler items;
    final CustomFluidTank[] fluids;
    private final long[] amounts;
    private final Object2LongMap<AEKey> keys = new Object2LongOpenHashMap<>();
    private boolean loading;

    KeyTable(int slots, Runnable changed) {
        this.changed = changed;
        items = new CustomItemStackHandler(slots);
        items.setOnContentsChanged(this::update);
        fluids = new CustomFluidTank[slots];
        for (int i = 0; i < slots; i++) {
            fluids[i] = new CustomFluidTank(1000);
            fluids[i].setOnContentsChanged(this::update);
        }
        amounts = new long[2 * slots];
    }

    private void update() {
        if (loading) return;
        keys.clear();
        for (int i = 0; i < fluids.length; i++) {
            var item = AEItemKey.of(items.getStackInSlot(i));
            if (item != null) keys.put(item, amounts[i]);
            var fluid = AEFluidKey.of(fluids[i].getFluid());
            if (fluid != null) keys.put(fluid, amounts[fluids.length + i]);
        }
        changed.run();
    }

    boolean isEmpty() {
        return keys.isEmpty();
    }

    boolean contains(AEKey key) {
        return keys.containsKey(key);
    }

    long amount(AEKey key, long absent) {
        return keys.getOrDefault(key, absent);
    }

    /** @param slot an item slot, or a fluid slot after all item slots */
    void setAmount(int slot, long amount) {
        amounts[slot] = Math.max(0, amount);
        update();
    }

    @Override
    public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        var tag = new CompoundTag();
        tag.put("items", items.serializeNBT(provider));
        var list = new ListTag();
        for (var tank : fluids) list.add(tank.serializeNBT(provider));
        tag.put("fluids", list);
        tag.putLongArray("amounts", amounts);
        return tag;
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider provider, CompoundTag tag) {
        loading = true;
        try {
            items.deserializeNBT(provider, tag.getCompoundOrEmpty("items"));
            var list = tag.getListOrEmpty("fluids");
            for (int i = 0; i < Math.min(fluids.length, list.size()); i++) {
                fluids[i].deserializeNBT(provider, list.getCompoundOrEmpty(i));
            }
            var saved = tag.getLongArray("amounts").orElse(new long[0]);
            System.arraycopy(saved, 0, amounts, 0, Math.min(saved.length, amounts.length));
        } finally {
            loading = false;
        }
        update();
    }

    /** A button that opens the item or fluid marks in their own window. */
    ButtonWidget<?> button(PanelSyncManager sync, String name, String title, boolean fluid, boolean withAmounts) {
        String id = name + (fluid ? "_fluids" : "_items");
        IPanelHandler popup = sync.syncedPanel(id, true, (manager, handler) ->
                PopupPanel.createPopupPanel(id + "_panel", 184, 150)
                        .child(Flow.column().coverChildren().childPadding(4).margin(6)
                                .child(Text.lang(title).asWidget())
                                .child(list(fluid, withAmounts))));
        return new ButtonWidget<>().size(80, 18)
                .overlay(Text.lang(fluid ? "gtoceum_core.ae.marks.fluids" : "gtoceum_core.ae.marks.items"))
                .onMousePressed((context, button) -> {
                    popup.openPanel();
                    return true;
                });
    }

    private IWidget list(boolean fluid, boolean withAmounts) {
        int width = withAmounts ? 2 : 9;
        var list = new ListWidget<>().size(172, 120);
        for (int start = 0; start < fluids.length; start += width) {
            var row = Flow.row().coverChildren();
            for (int i = start; i < Math.min(fluids.length, start + width); i++) {
                row.child(fluid ? fluidSlot(i) : itemSlot(i));
                int slot = fluid ? fluids.length + i : i;
                if (withAmounts) row.child(new TextFieldWidget().size(62, 16).setNumbersLong(() -> 0, () -> Long.MAX_VALUE)
                        .value(SyncHandlers.longNumber(() -> amounts[slot], value -> setAmount(slot, value)).allowC2S()));
            }
            list.child(row);
        }
        return list;
    }

    private IWidget itemSlot(int slot) {
        return new PhantomItemSlot().size(18).syncHandler(new PhantomItemSlotSyncHandler(
                new ModularSlot(items, slot).accessibility(true, false)));
    }

    private IWidget fluidSlot(int slot) {
        return new FluidSlot().size(18).syncHandler(
                new FluidSlotSyncHandler(fluids[slot]).controlsAmount(false).phantom(true));
    }
}
