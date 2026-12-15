// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.machine.part;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.feature.IMuiMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.part.MultiblockPartMachine;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableItemStackHandler;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeHandlerList;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;

import net.minecraft.world.item.ItemStack;

import brachy.modularui.factory.PosGuiData;
import brachy.modularui.screen.UISettings;
import brachy.modularui.value.sync.PanelSyncManager;
import brachy.modularui.widget.ParentWidget;
import brachy.modularui.widgets.layout.Flow;
import brachy.modularui.widgets.slot.ItemSlot;
import brachy.modularui.widgets.slot.ModularSlot;

import java.util.List;
import java.util.function.Predicate;

/**
 * GTOLib's item part, which is closed: a part with a few filtered slots that its multiblock reads, such as the lens
 * housing's lens. Written from GTOCore's usage. The slots are not inputs of the multiblock's recipes.
 */
public class ItemPartMachine extends MultiblockPartMachine implements IMuiMachine {

    @SaveField
    private final NotifiableItemStackHandler inventory;

    public ItemPartMachine(BlockEntityCreationInfo info, int slots, Predicate<ItemStack> filter) {
        this(info, new NotifiableItemStackHandler(slots, IO.IN, IO.BOTH).setFilter(filter));
    }

    protected ItemPartMachine(BlockEntityCreationInfo info, NotifiableItemStackHandler handler) {
        super(info);
        inventory = attachTrait(handler);
    }

    public NotifiableItemStackHandler getInventory() {
        return inventory;
    }

    @Override
    public List<RecipeHandlerList> getRecipeHandlers() {
        return List.of();
    }

    @Override
    public boolean canShared(MultiblockControllerMachine controller, String substructureName) {
        return false;
    }

    @Override
    public void buildMainUI(ParentWidget<?> mainWidget, PosGuiData guiData, PanelSyncManager syncManager,
                            UISettings settings) {
        var grid = Flow.column().coverChildren().center();
        int width = inventory.getSlots() == 25 ? 5 : 9;
        for (int start = 0; start < inventory.getSlots(); start += width) {
            var row = Flow.row().coverChildren();
            for (int i = start; i < Math.min(start + width, inventory.getSlots()); i++)
                row.child(new ItemSlot().slot(new ModularSlot(inventory.storage, i)));
            grid.child(row);
        }
        mainWidget.child(grid);
    }
}
