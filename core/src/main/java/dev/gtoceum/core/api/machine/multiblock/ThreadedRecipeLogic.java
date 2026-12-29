// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.machine.multiblock;

import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.capability.recipe.EURecipeCapability;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.api.recipe.ingredient.EnergyStack;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableMultiblockMachine;
import com.google.common.math.LongMath;
import dev.gtoceum.core.common.machine.multiblock.part.ThreadPartMachine;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The first job owns Modern's status, subscription and progress display. Additional jobs run on the
 * same server tick. Each is a private, pre-rolled recipe whose duration counts down to completion.
 */
public class ThreadedRecipeLogic extends RecoverableRecipeLogic {
    public interface ThreadPolicy {
        int threadLimit();
        boolean allowRepeatedRecipes();
    }
    final GroupedInputs groups = new GroupedInputs();

    public boolean threaded() { return true; }

    public int threadLimit() {
        if (getMachine() instanceof ThreadPolicy policy) return policy.threadLimit();
        if (getMachine() instanceof WorkableMultiblockMachine machine) {
            for (var part : machine.getParts()) if (part instanceof ThreadPartMachine hatch) return hatch.threads();
        }
        return 1;
    }

    @SaveField
    private final List<GTRecipe> additional = new ArrayList<>();
    private boolean adding;
    private boolean searchPending = true;

    public int runningRecipes() {
        return additional.size() + (isActive() ? 1 : 0);
    }

    /** The jobs the machine pays for each tick. A lowered thread limit pauses the jobs past it. */
    public List<GTRecipe> runningJobs() {
        var jobs = new ArrayList<GTRecipe>();
        if (isActive() && getLastRecipe() != null) jobs.add(getLastRecipe());
        additional.stream().limit(Math.max(0, threadLimit() - 1)).forEach(jobs::add);
        return jobs;
    }

    @Override
    public EnergyStack.WithIO getDisplayEUt() {
        if (additional.isEmpty()) return super.getDisplayEUt();
        long used = 0;
        for (var job : runningJobs())
            used = LongMath.saturatedAdd(used, job.getInputEUt().getTotalEU() - job.getOutputEUt().getTotalEU());
        return EnergyStack.WithIO.fromVoltage(used);
    }

    @Override
    void beforeInvalidation() {
        groups.clear();
        super.beforeInvalidation();
    }

    @Override
    void afterFormation(WorkableMultiblockMachine machine) {
        groups.form(machine);
        super.afterFormation(machine);
    }

    @Override protected void saveOtherJobs(List<GTRecipe> jobs) { jobs.addAll(additional); }
    @Override protected void restoreOtherJobs(List<GTRecipe> jobs) { additional.addAll(jobs); }

    @Override
    public void findAndHandleRecipe() {
        if (!threaded()) {
            super.findAndHandleRecipe();
            return;
        }
        // Never retry an old candidate outside its input group.
        lastRecipe = lastUnrolledRecipe = lastOriginRecipe = null;
        lastFailedMatches = null;
        clearFailureReason();
        recipeDirty = false;
        if (groups.searchGroups(this::searchSelected) && recipeLocked && lockedRecipe == null)
            lockedRecipe = lastOriginRecipe;
    }

    protected boolean searchSelected() {
        if (recipeLocked && lockedRecipe != null) {
            var current = resolveLockedRecipe();
            return current != null && checkMatchedRecipeAvailable(current);
        }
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

    /** Recheck removable equipment for paid jobs after repairs, without repeating input lookup. */
    protected @Nullable Component missingEquipment(GTRecipe job) {
        return null;
    }

    /** The primary job already runs the controller's onWorking callback. */
    protected void onAdditionalTick(GTRecipe job) {}

    @Override
    public void serverTick() {
        if (!threaded()) {
            super.serverTick();
            return;
        }
        if (isSuspend()) return;
        // Tick these first so a job promoted when the main recipe finishes never gets a second tick.
        int limit = threadLimit();
        int active = 1;
        for (var jobs = additional.iterator(); jobs.hasNext() && active++ < limit;) {
            var job = jobs.next();
            if (missingEquipment(job) != null || !RecipeHelper.checkConditions(job, this).isSuccess()) continue;
            if (job.duration == 1 && !fits(job)) continue;
            if (!RecipeHelper.matchTickRecipe(getRLMachine(), job).isSuccess()) continue;
            // Most recipes have fixed EU costs. Avoid copying their full inputs every tick.
            boolean onlyEnergy = job.tickInputs.size() == 1 && job.tickInputs.containsKey(EURecipeCapability.CAP)
                    && job.tickOutputs.isEmpty();
            var tick = onlyEnergy ? job : RecipeHelper.doTickPrerolls(job, chanceCaches, job);
            if (!handleTickRecipeIO(tick, IO.IN).isSuccess() || !handleTickRecipeIO(tick, IO.OUT).isSuccess()) continue;
            onAdditionalTick(job);
            if (--job.duration == 0) {
                handleRecipeIO(job, IO.OUT);
                getRLMachine().afterWorking();
                jobs.remove();
                searchPending = true;
            }
        }
        if (isActive() && lastRecipe != null) {
            var missing = missingEquipment(lastRecipe);
            if (missing != null) {
                if (!isWaiting()) setWaiting(missing);
                return;
            }
        }
        super.serverTick();
        if (!isWorking() || !isWorkingEnabled() || !searchPending) return;
        adding = true;
        try {
            while (runningRecipes() < limit && groups.searchGroups(this::searchSelected)) {
                // Each successful start changes available inputs.
            }
        } finally {
            adding = false;
            searchPending = false;
        }
    }

    @Override
    public boolean checkMatchedRecipeAvailable(GTRecipe candidate) {
        if (!adding) return super.checkMatchedRecipeAvailable(candidate);
        if (!(getMachine() instanceof ThreadPolicy policy && policy.allowRepeatedRecipes()) &&
                (candidate.id.equals(lastRecipe.id) || additional.stream().anyMatch(job -> candidate.id.equals(job.id)))) {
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
        if (!threaded()) {
            super.onRecipeFinish();
            return;
        }
        if (lastRecipe != null && !fits(lastRecipe)) {
            setWaiting(Component.translatable("gtceu.recipe_logic.insufficient_out"));
            return;
        }
        if (additional.isEmpty()) {
            markLastRecipeDirty();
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
