// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.space;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;

public final class OrbitalMachine extends ElectricMultiblockMachine {
    public OrbitalMachine(BlockEntityCreationInfo info) { super(info); }

    @Override
    public void setActiveRecipeType(int type) {
        if (type != getActiveRecipeType()) getRecipeLogic().markLastRecipeDirty();
        super.setActiveRecipeType(type);
    }

    @Override
    public GTRecipe doModifyRecipe(GTRecipe recipe) {
        return SpaceWorkspaceCondition.require(super.doModifyRecipe(recipe), 0);
    }
}
