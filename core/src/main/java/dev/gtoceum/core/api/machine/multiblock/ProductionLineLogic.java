// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.machine.multiblock;

import com.gregtechceu.gtceu.api.machine.multiblock.WorkableMultiblockMachine;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.api.sync_system.annotations.SyncToClient;
import dev.gtoceum.core.common.chemistry.ProcessFitting;
import net.minecraft.network.chat.Component;

/** A paid job stays with its original layout across removal, repairs and world reloads. */
public final class ProductionLineLogic extends ThreadedRecipeLogic {
    public enum Layout { STANDARD, BANK, HUB, WASHING }

    @SyncToClient private Layout installed = Layout.STANDARD;
    @SaveField private Layout paid = Layout.STANDARD;

    public Layout layout() { return installed; }

    @Override
    public boolean threaded() {
        return installed == Layout.HUB || installed == Layout.WASHING;
    }

    @Override
    void beforeInvalidation() {
        super.beforeInvalidation();
        if (!isRemote()) {
            installed = Layout.STANDARD;
            getSyncDataHolder().markClientSyncFieldDirty("installed");
        }
    }

    @Override
    void afterFormation(WorkableMultiblockMachine machine) {
        if (!machine.isRemote() && machine.isFormed()) {
            installed = Layout.STANDARD;
            for (var part : machine.getParts()) {
                if (!(part instanceof ProcessFitting fitting)) continue;
                installed = switch (fitting.type()) {
                    case CRACKING_BANK -> Layout.BANK;
                    case PYROLYSIS_SECTION -> Layout.HUB;
                    case WASHING_SECTION -> Layout.WASHING;
                    default -> throw new IllegalStateException("Unexpected production fitting " + fitting.type());
                };
                if (!hasInterruptedJobs() && runningRecipes() == 0 && fitting.transferJobs(this)) {
                    paid = installed;
                    machine.setChanged();
                    getSyncDataHolder().resyncAllFields();
                    updateTickSubscription();
                }
                break;
            }
            if (installed != Layout.HUB && machine instanceof CoilMultiblockMachine) machine.setActiveRecipeType(0);
            getSyncDataHolder().markClientSyncFieldDirty("installed");
        }
        super.afterFormation(machine);
    }

    @Override
    public void setupRecipe(GTRecipe recipe) {
        super.setupRecipe(recipe);
        if (isActive()) paid = installed;
    }

    @Override
    public void serverTick() {
        if (paid != installed && runningRecipes() > 0) {
            if (!isSuspend() && !isWaiting()) setWaiting(Component.translatable("gtoceum_core.lines.restore"));
            return;
        }
        super.serverTick();
    }
}
