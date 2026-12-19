// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/machine/multiblock/steam/LargeSteamCracker.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Apply SteamCrackingPerformance normal settings to fresh Modern fluid outputs before parallel checks.
package dev.gtoceum.core.common.machine.multiblock.steam;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.content.Content;
import com.gregtechceu.gtceu.api.recipe.content.ContentModifier;
import com.gregtechceu.gtceu.api.recipe.modifier.ModifierFunction;
import dev.gtoceum.core.common.machine.multiblock.part.HeatHatchPartMachine;
import java.util.ArrayList;

public final class LargeSteamCracker extends BaseSteamMultiblockMachine {
    private int completed;
    public LargeSteamCracker(BlockEntityCreationInfo info) { super(info, 16, 32, 1); }

    @Override protected boolean canOverclock() { return true; }

    private int temperature() {
        for (var part : getParts()) if (part instanceof HeatHatchPartMachine heat) return heat.temperature();
        return 0;
    }

    public static int limit(int kelvin) {
        return (int) Math.pow(4, (Math.clamp(kelvin, 450, 1200) - 450) / 450.0);
    }

    @Override public int getMaxParallels() { return limit(temperature()); }

    public static GTRecipe split(GTRecipe source, int kelvin, int batches) {
        var cap = FluidRecipeCapability.CAP;
        var inputs = source.getOutputContents(cap);
        if (kelvin < 450 || inputs.size() != 2) return null;
        int total = inputs.stream().mapToInt(c -> cap.of(c.content()).amount()).sum()
                * (40 + 55 * Math.clamp(batches, 0, 40) / 40) / 40;
        int severe = total * (Math.min(1200, kelvin) - 450) / 750;
        var outputs = new ArrayList<Content>();
        for (int i = 0; i < 2; ++i) {
            int amount = i == 0 ? severe : total - severe;
            var original = inputs.get(i);
            if (amount > 0) outputs.add(original.copy(cap, ContentModifier.multiplier(
                    (double) amount / cap.of(original.content()).amount())));
        }
        var job = source.copy();
        job.outputs.put(cap, outputs);
        return job;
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
        completed = Math.min(40, completed + 1);
        getRecipeLogic().markLastRecipeDirty();
    }

    @Override public void invalidateStructure(String name) {
        completed = 0;
        super.invalidateStructure(name);
    }
}
