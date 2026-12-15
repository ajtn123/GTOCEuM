// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70.
// Source: src/main/java/com/gtocore/common/machine/multiblock/electric/research/DataFormTestingPlantMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Keep both stages in one powered Modern recipe. Charge whole bytes for partial writes.
package dev.gtoceum.core.common.machine.multiblock.electric.research;

import appeng.api.config.Actionable;
import appeng.api.stacks.AEKey;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import dev.gtoceum.core.api.research.ResearchTag;
import dev.gtoceum.core.common.data.GTORecipeDataKeys;
import dev.gtoceum.core.common.machine.multiblock.part.research.SimpleResearchTagPartMachine;

import java.util.HashSet;
import java.util.Set;

public final class DataFormTestingPlantMachine extends ElectricMultiblockMachine {
    public DataFormTestingPlantMachine(BlockEntityCreationInfo info) {
        super(info, new TestingLogic(), machine -> 1);
    }

    public long insert(AEKey key, long amount, Actionable mode) {
        if (!isFormed() || !isWorkingEnabled() || isRemote()) return 0;
        return ((TestingLogic) getRecipeLogic()).insert(key, amount, mode);
    }

    private static final class TestingLogic extends RecipeLogic {
        @SaveField private int capacity;
        @SaveField private int remaining;
        @SaveField private int fragmentation;
        @SaveField private boolean analyzing;
        private final Set<AEKey> keys = new HashSet<>();
        private AEKey previous;

        @Override
        public void setupRecipe(GTRecipe recipe) {
            super.setupRecipe(recipe);
            if (!isWorking()) return;
            capacity = remaining = recipe.data.getIntOr(GTORecipeDataKeys.DATA_TESTING_CAPACITY, 0);
            fragmentation = 0;
            analyzing = false;
            keys.clear();
            previous = null;
            lastRecipe.data = lastRecipe.data.copy();
        }

        long insert(AEKey key, long amount, Actionable mode) {
            if (analyzing || !isWorking() || lastRecipe == null || remaining <= 0 || amount <= 0) return 0;
            int units = key.getAmountPerByte();
            long accepted = Math.min(amount, (long) remaining * units);
            if (accepted <= 0 || mode == Actionable.SIMULATE) return accepted;
            restoreKeys();
            int bytes = (int) Math.ceilDiv(accepted, units);
            int penalty = key.equals(previous) ? 0 : keys.contains(key) ? 15 : 2;
            penalty += Math.min(Math.ceilDiv(capacity, bytes) - 1, 60);
            fragmentation = (int) Math.min((Integer.MAX_VALUE - 400) / 20, (long) fragmentation + penalty);
            remaining -= bytes;
            if (keys.add(key)) lastRecipe.data.store("sample_" + keys.size(), AEKey.CODEC, key);
            if (!key.equals(previous)) lastRecipe.data.store("last_sample", AEKey.CODEC, key);
            previous = key;
            progress = Math.min(progress, 1);
            return accepted;
        }

        private void restoreKeys() {
            if (previous != null || !lastRecipe.data.contains("last_sample")) return;
            previous = lastRecipe.data.read("last_sample", AEKey.CODEC).orElse(null);
            for (int i = 1; lastRecipe.data.contains("sample_" + i); i++)
                lastRecipe.data.read("sample_" + i, AEKey.CODEC).ifPresent(keys::add);
        }

        @Override
        public void onRecipeFinish() {
            if (capacity > 0 && !analyzing) {
                analyzing = true;
                duration = 400 + 20 * fragmentation;
                progress = 0;
                return;
            }
            if (analyzing && capacity > 0) {
                restoreKeys();
                double fill = (capacity - remaining) / (double) capacity;
                double score = Math.log(capacity) / Math.log(2) * fill;
                SimpleResearchTagPartMachine.collect((DataFormTestingPlantMachine) getMachine(),
                        ResearchTag.DATA_STORAGE, (int) (score * score * keys.size() * 0.1));
            }
            capacity = remaining = 0;
            analyzing = false;
            keys.clear();
            previous = null;
            markLastRecipeDirty();
            super.onRecipeFinish();
        }
    }
}
