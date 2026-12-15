// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 66e57625.
// Source: src/main/java/com/gtocore/common/machine/multiblock/generator/WirelessEnergyGeneratorMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use a buffered wireless output, native energy accounting and the installed hatch voltage limit.
package dev.gtoceum.core.common.machine.multiblock.generator;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.modifier.ModifierFunction;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import dev.gtoceum.core.api.machine.multiblock.IOwnRecipeModifier;
import dev.gtoceum.core.api.machine.multiblock.IParallelMachine;

public final class WirelessEnergyGeneratorMachine extends ElectricMultiblockMachine implements IOwnRecipeModifier {
    public WirelessEnergyGeneratorMachine(BlockEntityCreationInfo info) { super(info); }

    @Override public ModifierFunction getOwnModifier(GTRecipe recipe) {
        long rate = recipe.getOutputEUt().getTotalEU();
        if (rate <= 0 || rate > getMaxVoltage()) return ModifierFunction.NULL;
        return IParallelMachine.accurateParallel(getMaxVoltage() / rate).getModifier(this, recipe);
    }
}
