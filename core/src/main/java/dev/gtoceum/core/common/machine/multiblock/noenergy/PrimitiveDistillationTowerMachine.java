// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/machine/multiblock/noenergy/PrimitiveDistillationTowerMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use sealed temperature baths with Modern layer output routing instead of the GTOLib heat network.
package dev.gtoceum.core.common.machine.multiblock.noenergy;

import cc.aoii.chemistry.machine.ThermalTower;
import cc.aoii.chemistry.machine.Refinery;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.modifier.ModifierFunction;
import dev.gtoceum.core.api.machine.multiblock.IOwnRecipeModifier;

public final class PrimitiveDistillationTowerMachine extends ThermalTower implements IOwnRecipeModifier {
    public PrimitiveDistillationTowerMachine(BlockEntityCreationInfo info) { super(info); }

    public static double durationFactor(int cold, int hot, long ticks) {
        return Refinery.distillationDuration(cold, hot, ticks);
    }

    @Override public ModifierFunction getOwnModifier(GTRecipe recipe) {
        return thermalModifier();
    }
}
