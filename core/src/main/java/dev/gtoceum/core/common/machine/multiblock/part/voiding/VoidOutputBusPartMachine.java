// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/part/voiding/VoidOutputBusPartMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Ported to GregTech Modern 8 on core's VoidOutputPartMachine.
package dev.gtoceum.core.common.machine.multiblock.part.voiding;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.RecipeCapability;
import com.gregtechceu.gtceu.api.cover.filter.FilterHandler;
import com.gregtechceu.gtceu.api.recipe.ingredient.SizedIngredientExtensions;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.api.sync_system.annotations.SyncToClient;
import com.gregtechceu.gtceu.common.data.GTItems;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.crafting.SizedIngredient;

import org.jetbrains.annotations.Nullable;

/** Deletes item outputs. */
public class VoidOutputBusPartMachine extends VoidOutputPartMachine<ItemStack, SizedIngredient> {

    @SaveField
    @SyncToClient
    private final FilterHandler<ItemStack> filterHandler;

    public VoidOutputBusPartMachine(BlockEntityCreationInfo info) {
        this(info, GTValues.LV, Filtering.NONE);
    }

    protected VoidOutputBusPartMachine(BlockEntityCreationInfo info, int tier, Filtering filtering) {
        super(info, tier, filtering);
        this.filterHandler = createFilterHandler(ItemStack.class, stack -> stack.is(GTItems.TAG_FILTER.get()));
    }

    @Override
    public FilterHandler<ItemStack> getFilterHandler() {
        return filterHandler;
    }

    @Override
    protected RecipeCapability<SizedIngredient> capability() {
        return ItemRecipeCapability.CAP;
    }

    @Override
    protected @Nullable ItemStack stackOf(SizedIngredient content) {
        var items = SizedIngredientExtensions.getItems(content);
        return items.length == 0 ? null : items[0];
    }
}
