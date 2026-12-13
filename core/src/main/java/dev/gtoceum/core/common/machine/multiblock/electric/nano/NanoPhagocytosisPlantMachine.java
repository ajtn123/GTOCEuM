// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore) at 4a309243:
// src/main/java/com/gtocore/common/machine/multiblock/electric/nano/NanoPhagocytosisPlantMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core and built on the core's cross-recipe stand-in for GregTech Modern 8.
// - GregTech Modern 8 lets the player pick any of the machine's recipe types, so the recipes of a locked type fail
//   with the module they need. Structure modules are not ported yet, so only macerator recipes run.
package dev.gtoceum.core.common.machine.multiblock.electric.nano;

import dev.gtoceum.core.api.machine.multiblock.CrossRecipeMultiblockMachine;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import dev.gtoceum.core.api.pattern.StructureModules;
import dev.gtoceum.core.common.data.GTORecipeTypes;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;

import org.jetbrains.annotations.Nullable;

/** The Nano Phagocytosis Plant. Its grinding module unlocks its Isa mill and ultra-fine grinding recipes. */
public final class NanoPhagocytosisPlantMachine extends CrossRecipeMultiblockMachine {

    public static final String GRINDING_MODULE = "gtoceum_core.multiblock.nano_phagocytosis_plant.grinding";

    public NanoPhagocytosisPlantMachine(BlockEntityCreationInfo info) {
        super(info, ElectricMultiblockMachine::getHatchParallel);
    }

    public boolean recipeTypeAvailable(GTRecipeType type) {
        return type == GTORecipeTypes.MACERATOR_RECIPES.get() || StructureModules.has(this, GRINDING_MODULE);
    }

    @Override
    public @Nullable GTRecipe doModifyRecipe(GTRecipe recipe) {
        if (!recipeTypeAvailable(recipe.recipeType)) {
            StructureModules.recordMissing(this, recipe, GRINDING_MODULE);
            return null;
        }
        return super.doModifyRecipe(recipe);
    }
}
