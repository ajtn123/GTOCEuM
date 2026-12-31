// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/machine/multiblock/part/NeutronIrradiationPartMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Advance only from a formed chamber. Reset individual timers whenever their stack changes.
package dev.gtoceum.core.common.machine.multiblock.part;

import brachy.modularui.api.drawable.Text;
import brachy.modularui.factory.PosGuiData;
import brachy.modularui.screen.UISettings;
import brachy.modularui.value.sync.IntSyncValue;
import brachy.modularui.value.sync.PanelSyncManager;
import brachy.modularui.widget.ParentWidget;
import brachy.modularui.widgets.TextWidget;
import brachy.modularui.widgets.layout.Flow;
import brachy.modularui.widgets.slot.ItemSlot;
import brachy.modularui.widgets.slot.ModularSlot;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.machine.feature.IMuiMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.part.MultiblockPartMachine;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableItemStackHandler;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeHandlerList;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.api.transfer.item.CustomItemStackHandler;
import com.gregtechceu.gtceu.utils.FormattingUtil;
import dev.gtoceum.core.common.data.GTORecipeDataKeys;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;

import java.util.List;

public final class NeutronIrradiationPartMachine extends MultiblockPartMachine implements IMuiMachine {
    @SaveField public final NotifiableItemStackHandler inventory;
    @SaveField private int[] progress;
    @SaveField private int flux;

    public NeutronIrradiationPartMachine(BlockEntityCreationInfo info, int capacity) {
        super(info);
        progress = new int[capacity];
        inventory = attachTrait(new NotifiableItemStackHandler(capacity, IO.IN, IO.BOTH,
                size -> new CustomItemStackHandler(size) {
                    @Override public void onContentsChanged(int slot) {
                        progress[slot] = 0;
                        super.onContentsChanged(slot);
                    }
                }));
    }

    @Override public boolean canShared(MultiblockControllerMachine controller, String name) { return false; }
    @Override public List<RecipeHandlerList> getRecipeHandlers() { return List.of(); }

    public int flux() { return flux; }
    public int progress(int slot) { return progress[slot]; }

    public void advance(long change) {
        if (!isFormed() || !(getLevel() instanceof ServerLevel level)) return;
        int before = flux;
        flux = Math.clamp(flux + change, 0, 10_000_000);
        if (flux != before) setChanged();
        if (flux == 0) return;
        var recipes = level.recipeAccess().recipeMap().byType(GTORecipeTypes.NEUTRON_IRRADIATION_RECIPES.get());
        var slots = inventory.storage;
        for (int slot = 0; slot < slots.getSlots(); slot++) {
            var stack = slots.getStackInSlot(slot);
            if (stack.isEmpty()) continue;
            for (var holder : recipes) {
                var recipe = holder.value();
                var inputs = recipe.getInputContents(ItemRecipeCapability.CAP);
                if (inputs.size() != 1 || !ItemRecipeCapability.CAP.of(inputs.getFirst().content()).test(stack)) continue;
                if (flux < recipe.data.getFloatOr(GTORecipeDataKeys.NEUTRON_FLUX, 0) * 1000 ||
                        flux < stack.getCount()) break;
                flux -= stack.getCount();
                progress[slot] += 5;
                setChanged();
                if (progress[slot] >= recipe.duration) {
                    var output = RecipeHelper.getOutputItems(recipe).getFirst().copyWithCount(stack.getCount());
                    slots.setStackInSlot(slot, output);
                }
                break;
            }
        }
    }

    @Override
    public void buildMainUI(ParentWidget<?> mainWidget, PosGuiData guiData, PanelSyncManager syncManager,
                            UISettings settings) {
        var value = new IntSyncValue(this::flux);
        syncManager.syncValue("flux", value);
        var column = Flow.column().coverChildren().padding(4);
        column.child(new TextWidget<>(Text.dynamic(() ->
                Component.literal(FormattingUtil.formatNumbers(value.getIntValue()) + " eV"))));
        for (int i = 0; i < progress.length; i += 4) {
            var row = Flow.row().coverChildren();
            for (int j = i; j < Math.min(i + 4, progress.length); j++)
                row.child(new ItemSlot().slot(new ModularSlot(inventory.storage, j)));
            column.child(row);
        }
        mainWidget.child(column);
    }
}
