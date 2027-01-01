// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.machine.water;

import brachy.modularui.api.drawable.Text;
import brachy.modularui.api.widget.IWidget;
import brachy.modularui.value.sync.PanelSyncManager;
import brachy.modularui.widgets.layout.Flow;
import brachy.modularui.widgets.slot.ItemSlot;
import brachy.modularui.widgets.slot.ModularSlot;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableItemStackHandler;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.modifier.ModifierFunction;
import com.gregtechceu.gtceu.api.transfer.item.CustomItemStackHandler;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.machine.multiblock.part.FluidHatchPartMachine;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import dev.gtoceum.core.api.machine.multiblock.IOwnRecipeModifier;
import dev.gtoceum.core.api.machine.trait.CustomRecipeLogic;
import dev.gtoceum.core.common.data.GTOItems;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidType;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public final class WaterIntakeStation extends ElectricMultiblockMachine
        implements CustomRecipeLogic.Holder, IOwnRecipeModifier {
    public final NotifiableItemStackHandler pump;

    public WaterIntakeStation(BlockEntityCreationInfo info) {
        super(info, new WaterCycle(), machine -> 1);
        getRecipeLogic().setKeepSubscribing(true);
        pump = attachTrait(new NotifiableItemStackHandler(1, IO.NONE, IO.NONE,
                slots -> new CustomItemStackHandler(slots) {
                    @Override public int getSlotLimit(int slot) { return 1; }
                }).setFilter(stack -> pumpTier(stack) >= GTValues.EV));
    }

    static int pumpTier(ItemStack stack) {
        if (stack.isEmpty()) return -1;
        if (stack.is(GTOItems.MAX_ELECTRIC_PUMP.asItem())) return GTValues.MAX;
        for (int tier = GTValues.EV; tier <= GTValues.OpV; tier++) {
            var item = GTItems.ELECTRIC_PUMPS[tier];
            if (item != null && stack.is(item.asItem())) return tier;
        }
        return -1;
    }

    @Override public @Nullable GTRecipe createCustomRecipe() {
        if (!isFormed()) return null;
        int tier = pumpTier(pump.storage.getStackInSlot(0));
        if (tier < GTValues.EV) {
            idle(Component.translatable("gtoceum_core.machine.water.missing"));
            return null;
        }
        int capacity = FluidHatchPartMachine.getTankCapacity(FluidHatchPartMachine.INITIAL_TANK_CAPACITY_1X, tier);
        // Four batches let the output hatch empty between deliveries even in rain.
        return WaterCycle.collect(this, capacity / FluidType.BUCKET_VOLUME, 5, 0);
    }

    @Override public ModifierFunction getOwnModifier(GTRecipe recipe) { return ModifierFunction.IDENTITY; }

    @Override public List<IWidget> getWidgetsForDisplay(PanelSyncManager sync) {
        var widgets = super.getWidgetsForDisplay(sync);
        widgets.addFirst(Flow.row().size(160, 18)
                .child(new ItemSlot().slot(new ModularSlot(pump.storage, 0)))
                .child(Text.dynamic(() -> Component.translatable("gtoceum_core.machine.water.slot")).asWidget()));
        return widgets;
    }
}
