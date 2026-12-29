// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/machine/multiblock/steam/LargeSteamCracker.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Quote fresh fluid outputs before parallel checks and warm up across uninterrupted paid batches.
package dev.gtoceum.core.common.machine.multiblock.steam;

import cc.aoii.chemistry.machine.CrackerController;
import cc.aoii.chemistry.machine.Refinery;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.modifier.ModifierFunction;
import dev.gtoceum.core.common.machine.multiblock.part.HeatHatchPartMachine;

public final class LargeSteamCracker extends BaseSteamMultiblockMachine {
    private final CrackerController controller = new CrackerController();

    public LargeSteamCracker(BlockEntityCreationInfo info) { super(info, 16, 32, 1); }

    @Override protected boolean canOverclock() { return true; }

    private int temperature() {
        for (var part : getParts()) if (part instanceof HeatHatchPartMachine heat) return heat.temperature();
        return 0;
    }

    public static int limit(int kelvin) {
        return CrackerController.CURVE.parallelLimit(kelvin);
    }

    @Override public int getMaxParallels() { return limit(temperature()); }

    public static GTRecipe split(GTRecipe source, int kelvin, int batches) {
        return Refinery.crack(CrackerController.CURVE, source, kelvin, batches);
    }

    @Override public ModifierFunction getOwnModifier(GTRecipe recipe) {
        return source -> {
            var job = controller.prepare(source, temperature(), getRecipeLogic().getTotalContinuousRunningTime());
            return job == null ? null : super.getOwnModifier(job).apply(job);
        };
    }

    @Override public void afterWorking() {
        super.afterWorking();
        controller.finish(getRecipeLogic());
    }

    @Override public void recipeLogicStatusChanged(RecipeLogic.Status oldStatus, RecipeLogic.Status newStatus) {
        super.recipeLogicStatusChanged(oldStatus, newStatus);
        // GT8 requotes uninterrupted jobs itself. Dirtying each completion would force an idle tick.
        if (oldStatus == RecipeLogic.Status.WORKING) controller.stop(getRecipeLogic());
    }

    @Override public void invalidateStructure(String name) {
        controller.reset();
        super.invalidateStructure(name);
    }
}
