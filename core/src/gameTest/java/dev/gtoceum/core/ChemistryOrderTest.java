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
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;

/** Check the boundary between paid work, a deliberate stop and admission of the next order. */
final class ChemistryOrderTest {
    private ChemistryOrderTest() {}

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
