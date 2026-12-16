// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/machine/multiblock/part/HugeBusPartMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Store one key in Modern large-item data and refill normal recipe slots from a long reserve.
package dev.gtoceum.core.common.machine.multiblock.part;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.item.datacomponents.LargeItemContent;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableItemStackHandler;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.common.data.item.GTDataComponents;
import com.gregtechceu.gtceu.common.machine.multiblock.part.ItemBusPartMachine;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.world.item.ItemStack;

/** A single-key bulk reserve behind the normal nine MV interface slots. */
public final class HugeBusPartMachine extends ItemBusPartMachine {
    @SaveField private ItemStack key = ItemStack.EMPTY;
    @SaveField private long reserve;

    public HugeBusPartMachine(BlockEntityCreationInfo info) {
        super(info, GTValues.MV, IO.IN, new NotifiableItemStackHandler(9, IO.IN, IO.BOTH));
        getInventory().storage.setFilter(this::accepts);
    }

    private boolean accepts(ItemStack candidate) {
        if (!key.isEmpty()) return ItemStack.isSameItemSameComponents(key, candidate);
        for (int i = 0; i < 9; ++i) {
            var present = getInventory().getStackInSlot(i);
            if (!present.isEmpty()) return ItemStack.isSameItemSameComponents(present, candidate);
        }
        return true;
    }

    @Override public void onLoad() {
        super.onLoad();
        if (!isRemote()) subscribeServerTick(this::balance);
    }

    public long reserve() { return reserve; }

    public void balance() {
        var storage = getInventory().storage;
        // Slot eight takes overflow from pipes. The other eight stay visible to recipe handling.
        var last = storage.getStackInSlot(8);
        if (!last.isEmpty() && accepts(last) && Long.MAX_VALUE - reserve >= last.getCount()) {
            key = last.copyWithCount(1);
            reserve += last.getCount();
            storage.setStackInSlot(8, ItemStack.EMPTY);
            setChanged();
        }
        for (int i = 0; i < 8 && reserve > 0; ++i) {
            var batch = key.copyWithCount((int) Math.min(key.getMaxStackSize(), reserve));
            int count = batch.getCount();
            int used = count - storage.insertItem(i, batch, false).getCount();
            if (used > 0) {
                reserve -= used;
                if (reserve == 0) key = ItemStack.EMPTY;
                setChanged();
            }
        }
    }

    @Override protected void applyImplicitComponents(DataComponentGetter input) {
        super.applyImplicitComponents(input);
        var saved = input.getOrDefault(GTDataComponents.LARGE_ITEM_CONTENT, LargeItemContent.EMPTY);
        key = saved.stored().copy();
        reserve = saved.amount();
    }

    @Override public void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (reserve > 0) components.set(GTDataComponents.LARGE_ITEM_CONTENT, new LargeItemContent(key.copy(), reserve));
    }
}
