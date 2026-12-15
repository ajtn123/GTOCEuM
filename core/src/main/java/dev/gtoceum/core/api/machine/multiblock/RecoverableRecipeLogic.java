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

    void beforeInvalidation() {
        if (isRemote() || lastRecipe == null || !isActive() || !interrupted.isEmpty()) return;
        interruptedProgress = progress;
        interrupted.add(lastRecipe);
        saveOtherJobs(interrupted);
    }

    void afterFormation(WorkableMultiblockMachine machine) {
        if (!machine.isFormed() || machine.isRemote() || interrupted.isEmpty()) return;
        lastRecipe = interrupted.removeFirst();
        // The output was already rolled. The next cycle must look up a fresh, unmodified recipe.
        lastUnrolledRecipe = null;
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
