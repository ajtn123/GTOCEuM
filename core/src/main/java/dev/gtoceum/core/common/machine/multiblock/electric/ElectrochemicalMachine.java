// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/electric/ElectrochemicalMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Match the bath's separate inputs and the workstation's shared inputs with Modern recipe handlers.
package dev.gtoceum.core.common.machine.multiblock.electric;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.capability.recipe.EURecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.IRecipeCapabilityHolder;
import com.gregtechceu.gtceu.api.capability.recipe.IRecipeHandler;
import com.gregtechceu.gtceu.api.capability.recipe.RecipeCapability;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeHandlerList;
import com.gregtechceu.gtceu.api.multiblock.util.RelativeDirection;
import com.gregtechceu.gtceu.api.recipe.ActionResult;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.api.recipe.content.ContentModifier;
import com.gregtechceu.gtceu.api.recipe.modifier.ParallelLogic;
import cc.aoii.chemistry.electrochemistry.*;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import dev.gtoceum.core.common.data.GTORecipeDataKeys;
import dev.gtoceum.core.common.machine.multiblock.generator.FlowFuelCellGenerator;
import cc.aoii.chemistry.machine.SemipermeableMembraneHatch;
import net.minecraft.server.level.ServerLevel;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public class ElectrochemicalMachine extends ElectricMultiblockMachine {
    private final Side left = new Side();
    private final Side right = new Side();
    protected SemipermeableMembraneHatch hatch;

    public ElectrochemicalMachine(BlockEntityCreationInfo info) {
        super(info, new ReactionLogic(), machine -> 1);
    }

    @Override
    public long getParallelLimit() {
        var logic = (ReactionLogic) getRecipeLogic();
        int limit = (int) logic.parallelLimit(hatch, this instanceof FlowFuelCellGenerator ? Integer.MAX_VALUE : getHatchParallel());
        if (limit <= 1 || logic.first == null || logic.second == null) return limit;
        // The combined recipe accounts for EU and outputs. Each input bank has its own limiting reagent.
        int leftLimit = ParallelLogic.getMaxByInput(left, logic.first, limit, List.of(EURecipeCapability.CAP));
        return leftLimit < 2 ? leftLimit :
                ParallelLogic.getMaxByInput(right, logic.second, leftLimit, List.of(EURecipeCapability.CAP));
    }

    @Override
    public void formStructure(String name) {
        super.formStructure(name);
        resetParts();
        if (!isFormed() || isRemote()) return;
        var axis = RelativeDirection.LEFT.getRelativeFacing(getFrontFacing(), getUpwardsFacing(), isFlipped());
        for (var part : getParts()) {
            if (part instanceof SemipermeableMembraneHatch membrane) {
                hatch = membrane;
                continue;
            }
            var delta = part.getBlockPos().subtract(getBlockPos());
            int offset = delta.getX() * axis.getStepX() + delta.getY() * axis.getStepY() + delta.getZ() * axis.getStepZ();
            if (offset == 0) continue;
            for (var handlers : part.getRecipeHandlers()) {
                if (handlers.getHandlerIO() == IO.IN) (offset > 0 ? left : right).addHandlerList(handlers);
            }
        }
    }

    @Override
    public void invalidateStructure(String name) {
        resetParts();
        super.invalidateStructure(name);
    }

    private void resetParts() {
        hatch = null;
        left.clear();
        right.clear();
    }

    @Override
    public void onPartUnload() {
        resetParts();
        super.onPartUnload();
    }

    static final class Side implements IRecipeCapabilityHolder {
        private final Map<IO, List<RecipeHandlerList>> proxy = new EnumMap<>(IO.class);
        private final Map<IO, Map<RecipeCapability<?>, List<IRecipeHandler<?>>>> flat = new EnumMap<>(IO.class);

        @Override
        public Map<IO, List<RecipeHandlerList>> getCapabilitiesProxy() {
            return proxy;
        }

        @Override
        public Map<IO, Map<RecipeCapability<?>, List<IRecipeHandler<?>>>> getCapabilitiesFlat() {
            return flat;
        }

        void clear() {
            proxy.clear();
            flat.clear();
        }
    }

    static class ReactionLogic extends dev.gtoceum.core.api.machine.multiblock.ThreadedRecipeLogic {
        @Override public boolean threaded() { return false; }
        private GTRecipe first;
        private GTRecipe second;
        private IonMembrane membrane;

        long parallelLimit(SemipermeableMembraneHatch hatch, long coilLimit) {
            if (membrane == null || hatch == null) return coilLimit;
            return Math.min(coilLimit, hatch.parallelLimit(hatch.remaining(membrane)));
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
            return ReactionSearch.find(type, GTORecipeDataKeys.CONVERTED_ENERGY, charging,
                    bath == null ? getRLMachine() : bath.left, bath == null ? getRLMachine() : bath.right,
                    hatch, this::tryStart);
        }

        private boolean tryStart(PairedReaction reaction, IonMembrane grade) {
            first = reaction.left();
            second = reaction.right();
            membrane = grade;
            try {
                return checkMatchedRecipeAvailable(reaction.combined());
            } finally {
                // Only setup consumes the halves. The running recipe can finish independently after a save.
                first = second = null;
                membrane = null;
            }
        }

        @Override
        protected ActionResult handleRecipeIO(GTRecipe recipe, IO io) {
            if (io != IO.IN) return super.handleRecipeIO(recipe, io);
            if (getMachine() instanceof FlowFuelCellGenerator cell &&
                    recipe.recipeType == GTORecipeTypes.FUEL_CELL_ENERGY_RELEASE_RECIPES.get()) {
                var selected = cell.dischargeMembrane();
                int runs = recipe.getTotalRuns();
                if (selected == null || runs <= 0 || runs > cell.hatch.remaining(selected)) return ActionResult.FAIL_NO_REASON;
                var result = super.handleRecipeIO(recipe, io);
                if (result.isSuccess()) cell.hatch.spend(selected, runs);
                return result;
            }
            if (getMachine() instanceof ElectrochemicalWorkstation station) {
                if (recipe.recipeType != GTORecipeTypes.ELECTROPLATING_RECIPES.get()) return super.handleRecipeIO(recipe, io);
                var hatch = station.hatch();
                int runs = recipe.getTotalRuns();
                if (hatch == null || membrane == null || runs <= 0 || hatch.remaining(membrane) < hatch.wear(runs)) {
                    return ActionResult.FAIL_NO_REASON;
                }
                var result = super.handleRecipeIO(recipe, io);
                if (result.isSuccess()) hatch.consumeUses(membrane, runs);
                return result;
            }
            var bath = (ElectrochemicalMachine) getMachine();
            // Validate both sides before either is drained. The combined recipe owns only outputs and tick EU.
            int runs = recipe.getTotalRuns();
            if (bath.hatch == null || membrane == null || runs <= 0 ||
                    bath.hatch.remaining(membrane) < bath.hatch.wear(runs)) return ActionResult.FAIL_NO_REASON;
            var leftInput = runs == 1 ? first : first.copy(ContentModifier.multiplier(runs), false);
            var rightInput = runs == 1 ? second : second.copy(ContentModifier.multiplier(runs), false);
            if (!ReactionSearch.matches(bath.left, leftInput) || !ReactionSearch.matches(bath.right, rightInput)) return ActionResult.FAIL_NO_REASON;
            var left = RecipeHelper.handleRecipeIO(bath.left, leftInput, IO.IN, getChanceCaches());
            if (!left.isSuccess()) return left;
            var right = RecipeHelper.handleRecipeIO(bath.right, rightInput, IO.IN, getChanceCaches());
            if (right.isSuccess()) bath.hatch.consumeUses(membrane, runs);
            return right;
        }
    }
}
