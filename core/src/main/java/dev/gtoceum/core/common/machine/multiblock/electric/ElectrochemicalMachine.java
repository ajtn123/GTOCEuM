// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/electric/ElectrochemicalMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Separate Modern hatch capabilities by position. Run one balanced pair per batch.
package dev.gtoceum.core.common.machine.multiblock.electric;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.capability.recipe.IRecipeCapabilityHolder;
import com.gregtechceu.gtceu.api.capability.recipe.IRecipeHandler;
import com.gregtechceu.gtceu.api.capability.recipe.RecipeCapability;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeHandlerList;
import com.gregtechceu.gtceu.api.multiblock.util.RelativeDirection;
import com.gregtechceu.gtceu.api.recipe.ActionResult;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.api.recipe.content.ContentModifier;
import dev.gtoceum.core.api.electrochemistry.*;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import dev.gtoceum.core.api.machine.trait.CustomRecipeLogic;
import dev.gtoceum.core.common.machine.multiblock.part.SemipermeableMembraneHatch;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.crafting.RecipeMap;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public final class ElectrochemicalMachine extends ElectricMultiblockMachine {
    private final Side left = new Side();
    private final Side right = new Side();
    private SemipermeableMembraneHatch hatch;

    public ElectrochemicalMachine(BlockEntityCreationInfo info) {
        super(info, new BathLogic(), machine -> 1);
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

    private static final class Side implements IRecipeCapabilityHolder {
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

        boolean matches(GTRecipe recipe) {
            return RecipeHelper.handleRecipe(this, recipe, IO.IN, recipe.inputs, Map.of(), false, true).isSuccess();
        }
    }

    private record Half(GTRecipe recipe, HalfReaction reaction) {}

    private static final class BathLogic extends CustomRecipeLogic {
        private WeakReference<RecipeMap> source = new WeakReference<>(null);
        private List<Half> halves = List.of();
        private GTRecipe first;
        private GTRecipe second;
        private IonMembrane membrane;

        @Override
        public boolean supportsRecipeLock() {
            return false;
        }

        @Override
        public void findAndHandleRecipe() {
            lastRecipe = lastUnrolledRecipe = lastOriginRecipe = null;
            clearFailureReason();
            recipeDirty = false;
            var bath = (ElectrochemicalMachine) getMachine();
            if (bath.hatch == null || !(bath.getLevel() instanceof ServerLevel level)) return;
            var recipes = level.recipeAccess().recipeMap();
            if (!source.refersTo(recipes)) {
                var updated = new ArrayList<Half>();
                for (var holder : recipes.byType(bath.getRecipeType())) {
                    var recipe = holder.value();
                    recipe.data.getCompound(HalfReaction.KEY).ifPresent(tag ->
                            updated.add(new Half(recipe, HalfReaction.decode(tag))));
                }
                halves = List.copyOf(updated);
                source = new WeakReference<>(recipes);
            }
            var seconds = halves.stream().filter(half -> bath.right.matches(half.recipe)).toList();
            if (seconds.isEmpty()) return;
            for (var a : halves) {
                if (!bath.left.matches(a.recipe)) continue;
                for (var b : seconds) {
                    if (tryPair(bath, a, b)) return;
                }
            }
        }

        private boolean tryPair(ElectrochemicalMachine bath, Half a, Half b) {
            var balance = ReactionBalance.cross(a.reaction.charge(), b.reaction.charge());
            if (balance == null) return false;
            long x = balance.firstMultiplier();
            long y = balance.secondMultiplier();
            if (!a.reaction.canSupply(x, b.reaction, y) || !b.reaction.canSupply(y, a.reaction, x)) return false;
            for (var type : MembraneType.values()) {
                if (!a.reaction.permits(b.reaction, type)) continue;
                membrane = bath.hatch.membrane(type);
                if (membrane == null) continue;
                first = a.recipe.copy(ContentModifier.multiplier(x), false);
                second = b.recipe.copy(ContentModifier.multiplier(y), false);
                if (!bath.left.matches(first) || !bath.right.matches(second)) return false;
                var batch = PairedReaction.combine(first, second, a.reaction, b.reaction, balance, membrane);
                try {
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
            var bath = (ElectrochemicalMachine) getMachine();
            // Validate both sides before either is drained. The combined recipe owns only outputs and tick EU.
            if (bath.hatch == null || membrane == null || bath.hatch.membrane(membrane.type()) != membrane ||
                    !bath.left.matches(first) || !bath.right.matches(second)) return ActionResult.FAIL_NO_REASON;
            var left = RecipeHelper.handleRecipeIO(bath.left, first, IO.IN, getChanceCaches());
            if (!left.isSuccess()) return left;
            var right = RecipeHelper.handleRecipeIO(bath.right, second, IO.IN, getChanceCaches());
            if (right.isSuccess()) bath.hatch.consumeUse(membrane);
            return right;
        }
    }
}
