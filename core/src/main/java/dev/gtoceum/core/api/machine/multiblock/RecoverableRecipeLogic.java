// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.machine.multiblock;

import com.gregtechceu.gtceu.api.machine.multiblock.WorkableMultiblockMachine;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;

import java.util.ArrayList;
import java.util.List;

/** Retain paid work across structural repairs. Explicit stops and controller removal still cancel the job. */
public class RecoverableRecipeLogic extends RecipeLogic {
    @SaveField private final List<GTRecipe> interrupted = new ArrayList<>();
    @SaveField private int interruptedProgress;

    protected boolean hasInterruptedJobs() { return !interrupted.isEmpty(); }

    void beforeInvalidation() {
        if (isRemote() || lastRecipe == null || !isActive() || !interrupted.isEmpty()) return;
        interruptedProgress = progress;
        interrupted.add(lastRecipe);
        saveOtherJobs(interrupted);
    }

    void afterFormation(WorkableMultiblockMachine machine) {
        if (!machine.isFormed() || machine.isRemote() || interrupted.isEmpty()) return;
        lastRecipe = interrupted.removeFirst();
        // The paid copy has resolved batch amounts but still carries the original per-tick
        // ranges. Give GT its display and tick template before the first tick after repair.
        lastUnrolledRecipe = lastRecipe.copy();
        // Never reuse the paid amounts to start another batch.
        lastOriginRecipe = null;
        recipeDirty = true;
        duration = lastRecipe.duration;
        progress = interruptedProgress;
        isActive = true;
        restoreOtherJobs(interrupted);
        interrupted.clear();
        if (!isSuspend()) setStatus(Status.WORKING);
        getSyncDataHolder().resyncAllFields();
        updateTickSubscription();
    }

    protected void saveOtherJobs(List<GTRecipe> jobs) {}
    protected void restoreOtherJobs(List<GTRecipe> jobs) {}
}
