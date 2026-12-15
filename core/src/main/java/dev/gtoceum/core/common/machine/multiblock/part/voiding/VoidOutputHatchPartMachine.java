// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/part/voiding/VoidOutputHatchPartMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Ported to GregTech Modern 8 on core's VoidOutputPartMachine.
package dev.gtoceum.core.common.machine.multiblock.part.voiding;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.RecipeCapability;
import com.gregtechceu.gtceu.api.cover.filter.FilterHandler;
import com.gregtechceu.gtceu.api.recipe.ingredient.SizedIngredientExtensions;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.api.sync_system.annotations.SyncToClient;
import com.gregtechceu.gtceu.common.data.GTItems;

import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

import org.jetbrains.annotations.Nullable;

/** Deletes fluid outputs. */
public class VoidOutputHatchPartMachine extends VoidOutputPartMachine<FluidStack, SizedFluidIngredient> {

    @SaveField
    @SyncToClient
    private final FilterHandler<FluidStack> filterHandler;

    public VoidOutputHatchPartMachine(BlockEntityCreationInfo info) {
        this(info, GTValues.LV, Filtering.NONE);
    }

    protected VoidOutputHatchPartMachine(BlockEntityCreationInfo info, int tier, Filtering filtering) {
        super(info, tier, filtering);
        this.filterHandler = createFilterHandler(FluidStack.class, stack -> stack.is(GTItems.TAG_FLUID_FILTER.get()));
    }

    @Override
    public FilterHandler<FluidStack> getFilterHandler() {
        return filterHandler;
    }

    @Override
    protected RecipeCapability<SizedFluidIngredient> capability() {
        return FluidRecipeCapability.CAP;
    }

    @Override
    protected @Nullable FluidStack stackOf(SizedFluidIngredient content) {
        var fluids = SizedIngredientExtensions.getFluids(content);
        return fluids.length == 0 ? null : fluids[0];
    }
}
