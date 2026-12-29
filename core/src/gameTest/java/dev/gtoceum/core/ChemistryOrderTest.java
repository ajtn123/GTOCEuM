// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.SimpleTieredMachine;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;

/** Check the boundary between paid work, a deliberate stop and admission of the next order. */
final class ChemistryOrderTest {
    private ChemistryOrderTest() {}

    private static SimpleTieredMachine startLocked(GameTestHelper h, BlockPos pos) {
        h.setBlock(pos, GTMachines.ELECTROLYZER[GTValues.LV].get().getBlock());
        var cell = (SimpleTieredMachine) MetaMachine.getMachine(h.getLevel(), h.absolutePos(pos));
        cell.energyContainer.changeEnergy(cell.energyContainer.getEnergyCapacity());
        cell.importItems.setStackInSlot(0, ChemicalHelper.get(TagPrefix.dust, GTMaterials.Salt, 4));
        var logic = cell.getRecipeLogic();
        logic.setRecipeLocked(true);
        logic.findAndHandleRecipe();
        h.assertTrue(logic.isWorking() && logic.getLockedRecipe() != null
                        && cell.importItems.getStackInSlot(0).getCount() == 2, "Pay only for the first salt charge");
        logic.serverTick();
        return cell;
    }

    private static void finishPaid(GameTestHelper h, SimpleTieredMachine cell) {
        var logic = cell.getRecipeLogic();
        int remaining = logic.getMaxProgress() - logic.getProgress();
        h.assertTrue(remaining > 0, "A paid charge is still in progress");
        for (int i = 0; i < remaining; i++) {
            cell.energyContainer.changeEnergy(cell.energyContainer.getEnergyCapacity());
            logic.serverTick();
        }
        h.assertTrue(cell.exportItems.getStackInSlot(0).getCount() == 1 &&
                        cell.exportFluids.getFluidInTank(0).getAmount() == 1000,
                "Preserve the first charge through a recipe change");
    }

    /** Keep the real recipe and both copies of the input across a datapack reload. */
    static Runnable beforeReload(GameTestHelper h) {
        var cell = startLocked(h, new BlockPos(1, 2, 1));
        var logic = cell.getRecipeLogic();
        var held = logic.getLockedRecipe();
        var job = logic.getLastRecipe();
        logic.setStatus(RecipeLogic.Status.SUSPEND);
        return () -> {
            var current = ChemistryCatalogTest.recipe(h, GTRecipeTypes.ELECTROLYZER_RECIPES, held.id);
            h.assertTrue(current != held && logic.getLastRecipe() == job && logic.getProgress() == 1,
                    "Reload must change only the offered template, never a paid batch");
            logic.setWorkingEnabled(true);
            finishPaid(h, cell);
            if (logic.isIdle()) logic.findAndHandleRecipe();
            h.assertTrue(logic.isWorking() && logic.getLockedRecipe() == current && logic.getLastOriginRecipe() == current
                            && cell.importItems.getStackInSlot(0).isEmpty(),
                    "The next charge must bind the active lookup entry for the locked ID");
        };
    }

    /** Simulate a saved order whose ID is gone. Never mutate the live registry recipe. */
    static void missing(GameTestHelper h) {
        var cell = startLocked(h, new BlockPos(4, 2, 3));
        var logic = cell.getRecipeLogic();
        var held = logic.getLockedRecipe();
        var registry = h.getLevel().registryAccess();
        var saved = logic.getSyncDataHolder().serializeNBT(registry);
        logic.resetRecipeLogic();
        logic.getSyncDataHolder().deserializeNBT(registry, saved);
        h.assertTrue(logic.getLockedRecipe() != null && held != logic.getLockedRecipe(), "Restore a detached lock");
        var retired = GtoceumCore.id("electrolyzer/retired_test_recipe");
        logic.getLockedRecipe().id = retired;
        finishPaid(h, cell);
        for (int attempt = 0; attempt < 3; attempt++) logic.findAndHandleRecipe();
        h.assertTrue(logic.isIdle() && retired.equals(logic.getLockedRecipe().id)
                        && cell.importItems.getStackInSlot(0).getCount() == 2,
                "A removed target must wait without taking a new charge or substituting another route");
        logic.setRecipeLocked(false);
        logic.findAndHandleRecipe();
        h.assertTrue(logic.isWorking() && cell.importItems.getStackInSlot(0).isEmpty(),
                "Deliberately unlocking must release the remaining salt for ordinary lookup");
    }

    /** Models a controller which cancels during its tick, before any work has completed. */
    private static final class StopDuringWork extends RecipeLogic {
        int deliveries;

        @Override public void updateTickSubscription() {} // This probe is driven synchronously.
        @Override public void handleRecipeWorking() { interruptRecipe(); }
        @Override public void onRecipeFinish() {
            deliveries++;
            super.onRecipeFinish();
        }
    }

    static void cancel(GameTestHelper h) {
        var pos = new BlockPos(1, 2, 3);
        h.setBlock(pos, GTMachines.ELECTROLYZER[GTValues.LV].get().getBlock());
        var cell = (SimpleTieredMachine) MetaMachine.getMachine(h.getLevel(), h.absolutePos(pos));
        var probe = new StopDuringWork();
        probe.setMachine(cell);
        probe.onTraitAttached();
        cell.energyContainer.changeEnergy(cell.energyContainer.getEnergyCapacity());
        cell.importItems.setStackInSlot(0, ChemicalHelper.get(TagPrefix.dust, GTMaterials.Salt, 2));
        probe.findAndHandleRecipe();
        h.assertTrue(probe.isWorking() && cell.importItems.getStackInSlot(0).isEmpty(), "Pay for the salt charge");
        probe.serverTick();
        h.assertTrue(probe.isIdle() && probe.getLastRecipe() == null && probe.getLastUnrolledRecipe() == null
                        && probe.getProgress() == 0 && probe.getMaxProgress() == 0,
                "An interrupt within a tick must cancel the batch");
        probe.setWorkingEnabled(false);
        h.assertTrue(!probe.isActive(), "Disabling a cancelled machine must not resurrect the batch");
        probe.setWorkingEnabled(true);
        probe.serverTick();
        h.assertTrue(probe.deliveries == 0 && cell.exportItems.getStackInSlot(0).isEmpty()
                        && cell.exportFluids.getFluidInTank(0).isEmpty() && cell.importItems.getStackInSlot(0).isEmpty(),
                "An aborted charge must neither finish nor refund its inputs");
    }
}
