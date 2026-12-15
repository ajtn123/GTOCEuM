// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.machine.multiblock.electric;

import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.capability.recipe.EURecipeCapability;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The first job owns Modern's status, subscription and progress display. Additional jobs run on the
 * same server tick. Each is a private, pre-rolled recipe whose duration counts down to completion.
 */
final class WorkstationLogic extends ElectrochemicalMachine.ReactionLogic {
    @SaveField
    private final List<GTRecipe> additional = new ArrayList<>();
    private boolean adding;
    private boolean searchPending = true;

    int runningRecipes() {
        return additional.size() + (isActive() ? 1 : 0);
    }

    @Override
    public void findAndHandleRecipe() {
        // Never retry an old candidate outside its input group.
        lastRecipe = lastUnrolledRecipe = lastOriginRecipe = null;
        lastFailedMatches = null;
        clearFailureReason();
        recipeDirty = false;
        ((ElectrochemicalWorkstation) getMachine()).searchGroups(this::searchSelected);
    }

    private boolean searchSelected() {
        if (getRLMachine().getRecipeType() == GTORecipeTypes.ELECTROPLATING_RECIPES.get()) return searchPairs();
        var candidates = searchRecipe();
        while (candidates.hasNext()) {
            if (checkMatchedRecipeAvailable(candidates.next())) return true;
        }
        return false;
    }

    @Override
    public void updateTickSubscription() {
        searchPending = true;
        super.updateTickSubscription();
    }

    @Override
    public void resetRecipeLogic() {
        additional.clear();
        super.resetRecipeLogic();
    }

    @Override
    public void interruptRecipe() {
        additional.clear();
        super.interruptRecipe();
    }

    @Override
    public void serverTick() {
        if (isSuspend()) return;
        // Tick these first so a job promoted when the main recipe finishes never gets a second tick.
        for (var jobs = additional.iterator(); jobs.hasNext();) {
            var job = jobs.next();
            if (!RecipeHelper.checkConditions(job, this).isSuccess()) continue;
            if (job.duration == 1 && !fits(job)) continue;
            if (!RecipeHelper.matchTickRecipe(getRLMachine(), job).isSuccess()) continue;
            // Ordinary plating and electrolysis have fixed EU costs. Avoid copying their full inputs every tick.
            boolean onlyEnergy = job.tickInputs.size() == 1 && job.tickInputs.containsKey(EURecipeCapability.CAP)
                    && job.tickOutputs.isEmpty();
            var tick = onlyEnergy ? job : RecipeHelper.doTickPrerolls(job, chanceCaches, job);
            if (!handleTickRecipeIO(tick, IO.IN).isSuccess() || !handleTickRecipeIO(tick, IO.OUT).isSuccess()) continue;
            if (--job.duration == 0) {
                handleRecipeIO(job, IO.OUT);
                getRLMachine().afterWorking();
                jobs.remove();
                searchPending = true;
            }
        }
        super.serverTick();
        if (!isWorking() || !isWorkingEnabled() || !searchPending) return;
        var station = (ElectrochemicalWorkstation) getMachine();
        int limit = station.threadLimit();
        adding = true;
        try {
            while (runningRecipes() < limit && station.searchGroups(this::searchSelected)) {
                // Each successful start changes available inputs and membrane durability.
            }
        } finally {
            adding = false;
            searchPending = false;
        }
    }

    @Override
    public boolean checkMatchedRecipeAvailable(GTRecipe candidate) {
        if (!adding) return super.checkMatchedRecipeAvailable(candidate);
        if (candidate.id.equals(lastRecipe.id) || additional.stream().anyMatch(job -> candidate.id.equals(job.id))) {
            return false;
        }
        var modified = getRLMachine().fullModifyRecipe(candidate);
        if (modified == null || !checkRecipe(modified).isSuccess() || !getRLMachine().beforeWorking(modified)) return false;
        var job = RecipeHelper.doPrerolls(modified, chanceCaches);
        if (!handleRecipeIO(job, IO.IN).isSuccess()) return false;
        additional.add(job);
        return true;
    }

    // Two jobs can initially see the same empty output hatch. Recheck before committing either output.
    private boolean fits(GTRecipe recipe) {
        return RecipeHelper.handleRecipe(getRLMachine(), recipe, IO.OUT, recipe.outputs, Map.of(), false, true).isSuccess();
    }

    @Override
    public void onRecipeFinish() {
        if (lastRecipe != null && !fits(lastRecipe)) {
            setWaiting(Component.translatable("gtceu.recipe_logic.insufficient_out"));
            return;
        }
        if (additional.isEmpty()) {
            super.onRecipeFinish();
            return;
        }
        handleRecipeIO(lastRecipe, IO.OUT);
        getRLMachine().afterWorking();
        lastRecipe = additional.removeFirst();
        lastUnrolledRecipe = lastRecipe.copy();
        lastOriginRecipe = null;
        progress = 0;
        duration = lastRecipe.duration;
        setStatus(Status.WORKING);
        searchPending = true;
        getSyncDataHolder().resyncAllFields();
    }
}
