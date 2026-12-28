// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/machine/multiblock/steam/LargeSteamCracker.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Apply SteamCrackingPerformance normal settings to fresh Modern fluid outputs before parallel checks.
package dev.gtoceum.core.common.machine.multiblock.steam;

import cc.aoii.chemistry.machine.CrackingCurve;
import cc.aoii.chemistry.machine.Refinery;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.modifier.ModifierFunction;
import dev.gtoceum.core.common.machine.multiblock.part.HeatHatchPartMachine;

public final class LargeSteamCracker extends BaseSteamMultiblockMachine {
    private static final CrackingCurve CURVE = new CrackingCurve(450, 1200, 450, 40, 95);
    private int completed;
    public LargeSteamCracker(BlockEntityCreationInfo info) { super(info, 16, 32, 1); }

    @Override protected boolean canOverclock() { return true; }

    private int temperature() {
        for (var part : getParts()) if (part instanceof HeatHatchPartMachine heat) return heat.temperature();
        return 0;
    }

    public static int limit(int kelvin) {
        return CURVE.parallelLimit(kelvin);
    }

    @Override public int getMaxParallels() { return limit(temperature()); }

    public static GTRecipe split(GTRecipe source, int kelvin, int batches) {
        return Refinery.crack(CURVE, source, kelvin, batches);
    }

    @Override public ModifierFunction getOwnModifier(GTRecipe recipe) {
        return source -> {
            if (getRecipeLogic().getTotalContinuousRunningTime() == 0) completed = 0;
            var job = split(source, temperature(), completed);
            return job == null ? null : super.getOwnModifier(job).apply(job);
        };
    }

    @Override public void afterWorking() {
        super.afterWorking();
        completed = Math.min(CURVE.warmupBatches(), completed + 1);
        getRecipeLogic().markLastRecipeDirty();
    }

    @Override public void invalidateStructure(String name) {
        completed = 0;
        super.invalidateStructure(name);
    }
}
