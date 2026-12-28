// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/machine/multiblock/noenergy/PrimitiveDistillationTowerMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use sealed temperature baths with Modern layer output routing instead of the GTOLib heat network.
package dev.gtoceum.core.common.machine.multiblock.noenergy;

import cc.aoii.chemistry.machine.Refinery;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.modifier.ModifierFunction;
import com.gregtechceu.gtceu.common.machine.multiblock.electric.DistillationTowerMachine;
import dev.gtoceum.core.api.machine.multiblock.IOwnRecipeModifier;
import dev.gtoceum.core.common.machine.multiblock.part.HeatHatchPartMachine;

public final class PrimitiveDistillationTowerMachine extends DistillationTowerMachine implements IOwnRecipeModifier {
    private HeatHatchPartMachine top;
    private HeatHatchPartMachine bottom;

    public PrimitiveDistillationTowerMachine(BlockEntityCreationInfo info) { super(info); }

    @Override public void formStructure(String name) {
        super.formStructure(name);
        top = bottom = null;
        for (var part : getParts()) if (part instanceof HeatHatchPartMachine heat) {
            if (bottom == null || heat.getBlockPos().getY() < bottom.getBlockPos().getY()) bottom = heat;
            if (top == null || heat.getBlockPos().getY() > top.getBlockPos().getY()) top = heat;
        }
    }

    public static double durationFactor(int cold, int hot, long ticks) {
        return Refinery.distillationDuration(cold, hot, ticks);
    }

    @Override public ModifierFunction getOwnModifier(GTRecipe recipe) {
        if (top == null || bottom == null || top == bottom) return ModifierFunction.NULL;
        return Refinery.distill(top.temperature(), bottom.temperature(), getRecipeLogic().getTotalContinuousRunningTime());
    }

    @Override public boolean onWorking() {
        return top != null && bottom != null && Refinery.canDistill(top.temperature(), bottom.temperature()) && super.onWorking();
    }
}
