// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore) at 4a309243:
// src/main/java/com/gtocore/common/machine/multiblock/electric/processing/IndustrialFlotationCellMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core and built on the core's cross-recipe multiblock for GregTech Modern 8,
//   with its overclock factor of 0.25 as GregTech's perfect overclock after the hatch parallel.
// - The flotation extension is a structure module, which is not ported yet, so the machine runs one recipe at a time
//   and leaves out the extension's 8 threads and its repeated recipes toggle.
package dev.gtoceum.core.common.machine.multiblock.electric.processing;

import dev.gtoceum.core.api.machine.multiblock.CrossRecipeMultiblockMachine;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import dev.gtoceum.core.api.machine.multiblock.IOwnRecipeModifier;
import dev.gtoceum.core.api.machine.multiblock.IParallelMachine;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.modifier.ModifierFunction;
import com.gregtechceu.gtceu.common.data.GTRecipeModifiers;

/** The Industrial Flotation Cell: its Parallel Hatch's parallels, with perfect overclocking. */
public final class IndustrialFlotationCellMachine extends CrossRecipeMultiblockMachine implements IOwnRecipeModifier {

    public IndustrialFlotationCellMachine(BlockEntityCreationInfo info) {
        super(info, ElectricMultiblockMachine::getHatchParallel);
    }

    @Override
    public ModifierFunction getOwnModifier(GTRecipe recipe) {
        return r -> {
            GTRecipe modified = IParallelMachine.PARALLEL_OR_HATCH.getModifier(this, r).apply(r);
            if (modified == null) return null;
            return GTRecipeModifiers.OC_PERFECT_SUBTICK.getModifier(this, modified).apply(modified);
        };
    }
}
