// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/machine/multiblock/noenergy/PrimitiveDistillationTowerMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use sealed temperature baths with Modern layer output routing instead of the GTOLib heat network.
package dev.gtoceum.core.common.machine.multiblock.noenergy;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.EURecipeCapability;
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
        if (cold < 0 || hot < 400) return 0;
        return hot == 400 ? 1 : Math.sqrt(Math.max(1, cold - 350)) * 800 / (hot * Math.clamp(ticks / 1000, 1, 2));
    }

    @Override public ModifierFunction getOwnModifier(GTRecipe recipe) {
        if (top == null || bottom == null || top == bottom) return ModifierFunction.NULL;
        double speed = durationFactor(top.temperature(), bottom.temperature(), getRecipeLogic().getTotalContinuousRunningTime());
        if (speed == 0) return ModifierFunction.NULL;
        return source -> {
            var job = source.copy();
            job.tickInputs.remove(EURecipeCapability.CAP);
            job.duration = Math.max(1, (int) (speed * job.duration));
            return job.copy(); // Recompute Modern’s cached EU/t after removing the electrical input.
        };
    }

    @Override public boolean onWorking() {
        return top != null && bottom != null && top.temperature() >= 0 && bottom.temperature() >= 400 && super.onWorking();
    }
}
