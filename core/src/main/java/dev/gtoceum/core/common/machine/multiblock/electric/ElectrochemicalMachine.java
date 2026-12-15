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
import dev.gtoceum.core.api.electrochemistry.*;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import dev.gtoceum.core.common.data.GTORecipeDataKeys;
import dev.gtoceum.core.common.machine.multiblock.generator.FlowFuelCellGenerator;
import dev.gtoceum.core.common.machine.multiblock.part.SemipermeableMembraneHatch;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.crafting.RecipeMap;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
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

    private record Half(GTRecipe recipe, HalfReaction reaction) {}

    static class ReactionLogic extends dev.gtoceum.core.api.machine.multiblock.ThreadedRecipeLogic {
        @Override public boolean threaded() { return false; }
        private WeakReference<RecipeMap> source = new WeakReference<>(null);
        private List<Half> halves = List.of();
        private GTRecipe first;
        private GTRecipe second;
        private IonMembrane membrane;

        long parallelLimit(SemipermeableMembraneHatch hatch, long coilLimit) {
            if (membrane == null || hatch == null) return coilLimit;
            return Math.min(coilLimit, hatch.parallelLimit(hatch.remaining(membrane)));
        }

        private static boolean matches(IRecipeCapabilityHolder inputs, GTRecipe recipe) {
            return RecipeHelper.handleRecipe(inputs, recipe, IO.IN, recipe.inputs, Map.of(), false, true).isSuccess();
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
            var active = getRLMachine().getRecipeType();
            var bath = getMachine() instanceof ElectrochemicalMachine machine ? machine : null;
            var hatch = bath == null ? ((ElectrochemicalWorkstation) getMachine()).hatch() : bath.hatch;
            if (hatch == null || !(getMachine().getLevel() instanceof ServerLevel level)) return false;
            var recipes = level.recipeAccess().recipeMap();
            if (!source.refersTo(recipes)) {
                var updated = new ArrayList<Half>();
                for (var holder : recipes.byType(active)) {
                    var recipe = holder.value();
                    recipe.data.getCompound(HalfReaction.KEY).ifPresent(tag ->
                            updated.add(new Half(recipe, HalfReaction.decode(tag))));
                }
                // A shared bank can supply either orientation. Keep the pair ID stable across reloads.
                if (bath == null) updated.sort(java.util.Comparator.comparing(half -> half.recipe.id));
                halves = List.copyOf(updated);
                source = new WeakReference<>(recipes);
            }
            IRecipeCapabilityHolder right = bath == null ? getRLMachine() : bath.right;
            var seconds = halves.stream().filter(half -> matches(right, half.recipe)).toList();
            if (seconds.isEmpty()) return false;
            var firsts = bath == null ? seconds : halves;
            for (int i = 0; i < firsts.size(); i++) {
                var a = firsts.get(i);
                if (bath != null && !matches(bath.left, a.recipe)) continue;
                // Shared inputs make (a,b) and (b,a) the same candidate.
                for (int j = bath == null ? i + 1 : 0; j < seconds.size(); j++) {
                    if (tryPair(bath, hatch, a, seconds.get(j))) return true;
                }
            }
            return false;
        }

        private boolean tryPair(ElectrochemicalMachine bath, SemipermeableMembraneHatch hatch, Half a, Half b) {
            boolean charging = bath instanceof FlowFuelCellGenerator;
            if (charging && a.reaction.fuel() == b.reaction.fuel()) return false;
            for (var type : MembraneType.values()) {
                if (!a.reaction.permits(b.reaction, type)) continue;
                membrane = hatch.membrane(type);
                if (membrane == null) continue;
                try {
                    ReactionBalance balance;
                    int stored = 0;
                    if (charging) {
                        var fuel = a.reaction.fuel() ? a.recipe : b.recipe;
                        var electrolyte = a.reaction.fuel() ? b.recipe : a.recipe;
                        var charge = ReactionBalance.fuel(a.reaction.charge(), b.reaction.charge(), a.reaction.fuel(),
                                fuel.data.getLongOr(GTORecipeDataKeys.CONVERTED_ENERGY, 0),
                                electrolyte.data.getLongOr(GTORecipeDataKeys.CONVERTED_ENERGY, 0),
                                (int) Math.round(membrane.efficiency() * 100));
                        if (charge == null) return false;
                        balance = charge.balance();
                        stored = charge.millibuckets();
                    } else {
                        balance = ReactionBalance.cross(a.reaction.charge(), b.reaction.charge());
                        if (balance == null) return false;
                    }
                    long x = balance.firstMultiplier();
                    long y = balance.secondMultiplier();
                    if (!a.reaction.canSupply(x, b.reaction, y) || !b.reaction.canSupply(y, a.reaction, x)) return false;
                    // The electrolyte template converts one mB. Ion coefficients and fluid quantities differ.
                    first = a.recipe.copy(ContentModifier.multiplier(charging && !a.reaction.fuel() ? stored : x), false);
                    second = b.recipe.copy(ContentModifier.multiplier(charging && !b.reaction.fuel() ? stored : y), false);
                    if (bath != null && (!matches(bath.left, first) || !matches(bath.right, second))) return false;
                    var batch = PairedReaction.combine(first, second, a.reaction, b.reaction, balance, membrane);
                    if (bath == null) {
                        // Let Modern match, scale and drain the combined demand exactly once.
                        for (var half : List.of(first, second)) {
                            half.inputs.forEach((cap, contents) ->
                                    batch.inputs.computeIfAbsent(cap, key -> new ArrayList<>()).addAll(contents));
                        }
                    }
                    return checkMatchedRecipeAvailable(batch);
                } finally {
                    // Only setup consumes the halves. The running recipe can finish independently after a save.
                    first = second = null;
                    membrane = null;
                }
            }
            return false;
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
            if (!matches(bath.left, leftInput) || !matches(bath.right, rightInput)) return ActionResult.FAIL_NO_REASON;
            var left = RecipeHelper.handleRecipeIO(bath.left, leftInput, IO.IN, getChanceCaches());
            if (!left.isSuccess()) return left;
            var right = RecipeHelper.handleRecipeIO(bath.right, rightInput, IO.IN, getChanceCaches());
            if (right.isSuccess()) bath.hatch.consumeUses(membrane, runs);
            return right;
        }
    }
}
