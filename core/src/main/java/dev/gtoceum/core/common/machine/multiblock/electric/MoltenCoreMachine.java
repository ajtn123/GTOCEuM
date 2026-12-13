// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore) at 4a309243:
// src/main/java/com/gtocore/common/machine/multiblock/electric/MoltenCoreMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core and built on the core's coil cross-recipe stand-in for GregTech
//   Modern 8.
// - GregTech Modern 8 lets the player pick any of the machine's recipe types, so distillery recipes fail with the
//   module they need. Structure modules are not ported yet, so only fluid heater recipes run.
package dev.gtoceum.core.common.machine.multiblock.electric;

import dev.gtoceum.core.api.machine.multiblock.CoilCrossRecipeMultiblockMachine;
import dev.gtoceum.core.api.pattern.ParamKey;
import dev.gtoceum.core.api.pattern.StructureModules;
import dev.gtoceum.core.common.data.GTORecipeTypes;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;

import org.jetbrains.annotations.Nullable;

/**
 * The Molten Core. Its parallel limit doubles for every 900 K of coil temperature, and its distillery chamber unlocks
 * its distillery recipes.
 */
public final class MoltenCoreMachine extends CoilCrossRecipeMultiblockMachine {

    public static final String DISTILLERY_NAME = "gtoceum_core.multiblock.molten_core.distillery";
    public static final String DISTILLERY_DESC = "gtoceum_core.multiblock.molten_core.distillery.desc";
    public static final ParamKey DISTILLERY = ParamKey.of(DISTILLERY_NAME, DISTILLERY_DESC);

    public MoltenCoreMachine(BlockEntityCreationInfo info) {
        super(info, m -> m.isFormed() ? 1L << Math.min(60, (int) (m.getCoilType().getCoilTemperature() / 900.0D)) : 0);
    }

    public boolean recipeTypeAvailable(GTRecipeType type) {
        return type == GTORecipeTypes.FLUID_HEATER_RECIPES.get() || StructureModules.has(this, DISTILLERY_NAME);
    }

    @Override
    public @Nullable GTRecipe doModifyRecipe(GTRecipe recipe) {
        if (!recipeTypeAvailable(recipe.recipeType)) {
            StructureModules.recordMissing(this, recipe, DISTILLERY_NAME);
            return null;
        }
        return super.doModifyRecipe(recipe);
    }
}
