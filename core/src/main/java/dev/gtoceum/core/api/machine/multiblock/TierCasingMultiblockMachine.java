// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.machine.multiblock;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.MachineInstanceFactory;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;

import org.jetbrains.annotations.Nullable;

/** GTOLib's electric multiblock with tiered blocks. A stand-in written from GTOCore's usage. */
public class TierCasingMultiblockMachine extends ElectricMultiblockMachine implements ITierCasingMachine {

    private final TierCasings tierCasings;

    public TierCasingMultiblockMachine(BlockEntityCreationInfo info, String... tierKeys) {
        super(info);
        this.tierCasings = new TierCasings(tierKeys);
    }

    public TierCasingMultiblockMachine(BlockEntityCreationInfo info, RecipeLogic recipeLogic, String... tierKeys) {
        super(info, recipeLogic, machine -> 1);
        this.tierCasings = new TierCasings(tierKeys);
    }

    public static MachineInstanceFactory<TierCasingMultiblockMachine> createMachine(String... tierKeys) {
        return info -> new TierCasingMultiblockMachine(info, tierKeys);
    }

    @Override
    public TierCasings getTierCasings() {
        return tierCasings;
    }

    @Override
    public void formStructure(String substructureName) {
        super.formStructure(substructureName);
        tierCasings.read(getPatternState(substructureName));
    }

    @Override
    public @Nullable GTRecipe doModifyRecipe(GTRecipe recipe) {
        return tierCasings.allows(this, recipe) ? super.doModifyRecipe(recipe) : null;
    }
}
