// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/electric/ElectrochemicalMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Match the bath's separate inputs and the workstation's shared inputs with Modern recipe handlers.
// Bound parallel, subtick and serial batches by the same electrode and membrane budget.
package dev.gtoceum.core.common.machine.multiblock.electric;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.recipe.ActionResult;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.modifier.ParallelLogic;
import cc.aoii.chemistry.electrochemistry.ReactionController;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import dev.gtoceum.core.common.data.GTORecipeDataKeys;
import dev.gtoceum.core.common.machine.multiblock.generator.FlowFuelCellGenerator;
import cc.aoii.chemistry.machine.SemipermeableMembraneHatch;
import net.minecraft.server.level.ServerLevel;

public class ElectrochemicalMachine extends ElectricMultiblockMachine {
    protected SemipermeableMembraneHatch hatch;

    public ElectrochemicalMachine(BlockEntityCreationInfo info) {
        super(info, new ReactionLogic(), machine -> 1);
    }

    @Override
    public long getParallelLimit() {
        return logic().parallelLimit(hatch, this instanceof FlowFuelCellGenerator ? Integer.MAX_VALUE : getHatchParallel());
    }

    private ReactionLogic logic() {
        return (ReactionLogic) getRecipeLogic();
    }

    @Override
    public void formStructure(String name) {
        super.formStructure(name);
        var reactions = logic().reactions;
        reactions.attach(this);
        hatch = reactions.hatch();
    }

    @Override
    public void invalidateStructure(String name) {
        resetParts();
        super.invalidateStructure(name);
    }

    private void resetParts() {
        hatch = null;
        logic().reactions.detach();
    }

    @Override
    public void onPartUnload() {
        resetParts();
        super.onPartUnload();
    }

    static class ReactionLogic extends dev.gtoceum.core.api.machine.multiblock.ThreadedRecipeLogic
            implements ParallelLogic.IsolatedInputs {
        @Override public boolean threaded() { return false; }
        private final ReactionController reactions = new ReactionController();

        long parallelLimit(SemipermeableMembraneHatch hatch, long coilLimit) {
            return reactions.parallelLimit(hatch, coilLimit);
        }

        @Override
        public int isolatedRuns(GTRecipe recipe) {
            return reactions.isolatedRuns(recipe);
        }

        @Override
        public void onRecipeFinish() {
            // Re-evaluate the selected mode, available membrane and parallel count on every start.
            markLastRecipeDirty();
            super.onRecipeFinish();
        }

        @Override
        public boolean supportsRecipeLock() {
            return false;
        }

        @Override
        public void findAndHandleRecipe() {
            if (threaded()) {
                super.findAndHandleRecipe();
                return;
            }
            lastRecipe = lastUnrolledRecipe = lastOriginRecipe = null;
            lastFailedMatches = null;
            var active = getRLMachine().getRecipeType();
            if (active != GTORecipeTypes.ELECTROPLATING_RECIPES.get() &&
                    active != GTORecipeTypes.FUEL_CELL_ENERGY_ABSORPTION_RECIPES.get()) {
                super.findAndHandleRecipe();
                return;
            }
            clearFailureReason();
            recipeDirty = false;
            searchPairs();
        }

        protected boolean searchPairs() {
            var bath = getMachine() instanceof ElectrochemicalMachine machine ? machine : null;
            var hatch = bath == null ? ((ElectrochemicalWorkstation) getMachine()).hatch() : bath.hatch;
            if (hatch == null || !(getMachine().getLevel() instanceof ServerLevel)) return false;
            boolean charging = bath instanceof FlowFuelCellGenerator;
            var type = charging ? GTORecipeTypes.FUEL_CELL_ENERGY_ABSORPTION_RECIPES : GTORecipeTypes.ELECTROPLATING_RECIPES;
            return reactions.search(type, GTORecipeDataKeys.CONVERTED_ENERGY, charging,
                    bath == null ? getRLMachine() : null, hatch, this::checkMatchedRecipeAvailable);
        }

        @Override
        protected ActionResult handleRecipeIO(GTRecipe recipe, IO io) {
            if (io != IO.IN) return super.handleRecipeIO(recipe, io);
            if (getMachine() instanceof FlowFuelCellGenerator cell &&
                    recipe.recipeType == GTORecipeTypes.FUEL_CELL_ENERGY_RELEASE_RECIPES.get()) {
                return ReactionController.discharge(recipe.getTotalRuns(), cell.hatch, () -> super.handleRecipeIO(recipe, io));
            }
            if (recipe.recipeType != GTORecipeTypes.ELECTROPLATING_RECIPES.get() &&
                    recipe.recipeType != GTORecipeTypes.FUEL_CELL_ENERGY_ABSORPTION_RECIPES.get()) {
                return super.handleRecipeIO(recipe, io);
            }
            var hatch = getMachine() instanceof ElectrochemicalWorkstation station ? station.hatch() :
                    ((ElectrochemicalMachine) getMachine()).hatch;
            return reactions.consume(recipe, hatch, getChanceCaches(), () -> super.handleRecipeIO(recipe, io));
        }
    }
}
