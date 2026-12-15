// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 66e57625.
// Source: src/main/java/com/gtocore/common/machine/multiblock/electric/space/spacestaion/recipe/OrbitalSmeltingFacility.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use Modern's coil and workspace checks for a compact docked machine.
package dev.gtoceum.core.api.space;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.modifier.ModifierFunction;
import dev.gtoceum.core.api.machine.multiblock.CoilMultiblockMachine;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import dev.gtoceum.core.common.recipe.condition.GravityCondition;

public final class OrbitalSmelter extends CoilMultiblockMachine {
    public OrbitalSmelter(BlockEntityCreationInfo info) {
        super(info);
        checkTemperature(true);
    }

    @Override
    public void setActiveRecipeType(int type) {
        if (type != getActiveRecipeType()) getRecipeLogic().markLastRecipeDirty();
        super.setActiveRecipeType(type);
    }

    @Override
    public GTRecipe doModifyRecipe(GTRecipe recipe) {
        boolean blast = recipe.recipeType != GTORecipeTypes.SPACE_SMELTING_RECIPES.get();
        if (blast && recipe.conditions.stream().noneMatch(c ->
                c instanceof GravityCondition gravity && gravity.isZero() && !gravity.isReverse())) return null;
        var modifier = ModifierFunction.builder().eutMultiplier(0.8).durationMultiplier(blast ? 0.15 : 0.6).build();
        return SpaceWorkspaceCondition.orbital(this, super.doModifyRecipe(modifier.apply(recipe)));
    }
}
