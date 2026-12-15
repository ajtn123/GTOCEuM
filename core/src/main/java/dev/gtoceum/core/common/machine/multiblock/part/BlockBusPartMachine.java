// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70.
// Source: src/main/java/com/gtocore/common/machine/multiblock/part/BlockBusPartMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use GT8 storage with 100 slots and budget partial stacks against available space.
package dev.gtoceum.core.common.machine.multiblock.part;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.feature.IMuiMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.part.MultiblockPartMachine;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableItemStackHandler;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

import brachy.modularui.factory.PosGuiData;
import brachy.modularui.screen.UISettings;
import brachy.modularui.value.sync.PanelSyncManager;
import brachy.modularui.widget.ParentWidget;
import brachy.modularui.widgets.layout.Grid;
import brachy.modularui.widgets.slot.ItemSlot;
import brachy.modularui.widgets.slot.ModularSlot;

import java.util.Map;

public final class BlockBusPartMachine extends MultiblockPartMachine implements IMuiMachine {
    @SaveField public final NotifiableItemStackHandler inventory;

    public BlockBusPartMachine(BlockEntityCreationInfo info) {
        super(info);
        inventory = attachTrait(new NotifiableItemStackHandler(100, IO.NONE, IO.BOTH));
    }

    @Override
    public boolean canShared(MultiblockControllerMachine controller, String name) { return false; }

    public int convert(Map<Block, Block> recipes, int remaining) {
        var storage = inventory.storage;
        // Snapshot eligible stacks so newly generated intermediates wait until the next pass.
        var initial = new ItemStack[storage.getSlots()];
        for (int i = 0; i < initial.length; i++) initial[i] = storage.getStackInSlot(i).copy();
        for (int i = 0; i < initial.length && remaining > 0; i++) {
            var stack = initial[i];
            if (!(stack.getItem() instanceof BlockItem block) || !stack.getComponentsPatch().isEmpty()) continue;
            var result = recipes.get(block.getBlock());
            if (result == null) continue;
            int amount = Math.min(remaining, stack.getCount());
            var product = new ItemStack(result, amount);
            if (amount == storage.getStackInSlot(i).getCount() && amount <= product.getMaxStackSize()) {
                storage.setStackInSlot(i, product);
                remaining -= amount;
            } else {
                for (int j = 0; j < initial.length && !product.isEmpty(); j++)
                    if (i != j) product = storage.insertItem(j, product, false);
                int moved = amount - product.getCount();
                if (moved > 0) storage.extractItem(i, moved, false);
                remaining -= moved;
            }
        }
        return remaining;
    }

    @Override
    public void buildMainUI(ParentWidget<?> main, PosGuiData data, PanelSyncManager sync, UISettings settings) {
        main.child(new Grid().coverChildren().gridOfSizeHeight(100, 10, (x, y, i) ->
                new ItemSlot().slot(new ModularSlot(inventory.storage, i))).center());
    }
}
