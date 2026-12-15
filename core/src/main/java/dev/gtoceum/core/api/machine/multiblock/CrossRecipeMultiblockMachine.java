// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.machine.multiblock;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.MachineInstanceFactory;

import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.capability.recipe.IRecipeHandler;
import com.gregtechceu.gtceu.api.capability.recipe.RecipeCapability;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeHandlerList;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import java.util.Map;
import java.util.List;
import java.util.function.ToLongFunction;

/** Runs independent recipe jobs over programmable inputs and shared outputs. */
public class CrossRecipeMultiblockMachine extends ElectricMultiblockMachine {

    public CrossRecipeMultiblockMachine(BlockEntityCreationInfo info,
                                        ToLongFunction<? super ElectricMultiblockMachine> parallelLimit) {
        super(info, new ThreadedRecipeLogic(), parallelLimit);
    }

    public int threadLimit() {
        return ((ThreadedRecipeLogic) getRecipeLogic()).threadLimit();
    }

    public int runningRecipes() {
        return ((ThreadedRecipeLogic) getRecipeLogic()).runningRecipes();
    }

    private GroupedInputs groups() { return ((ThreadedRecipeLogic) getRecipeLogic()).groups; }

    @Override
    public void formStructure(String name) {
        super.formStructure(name);
        ((ThreadedRecipeLogic) getRecipeLogic()).afterFormation(this);
    }

    @Override
    public void invalidateStructure(String name) {
        ((ThreadedRecipeLogic) getRecipeLogic()).beforeInvalidation();
        super.invalidateStructure(name);
    }

    @Override
    public void onPartUnload() {
        groups().clear();
        super.onPartUnload();
    }

    @Override
    public GTRecipeType getRecipeType() {
        var hatch = getRecipeLogic() == null ? null : groups().program();
        return hatch == null ? super.getRecipeType() : hatch.effectiveType(this);
    }

    @Override
    public Map<IO, List<RecipeHandlerList>> getCapabilitiesProxy() {
        var view = getRecipeLogic() == null ? null : groups().view();
        return view == null ? super.getCapabilitiesProxy() : view.getCapabilitiesProxy();
    }

    @Override
    public Map<IO, Map<RecipeCapability<?>, List<IRecipeHandler<?>>>> getCapabilitiesFlat() {
        var view = getRecipeLogic() == null ? null : groups().view();
        return view == null ? super.getCapabilitiesFlat() : view.getCapabilitiesFlat();
    }


    /** A machine whose parallel limit is its Parallel Hatch's. */
    public static CrossRecipeMultiblockMachine createHatchParallel(BlockEntityCreationInfo info) {
        return new CrossRecipeMultiblockMachine(info, ElectricMultiblockMachine::getHatchParallel);
    }

    /**
     * A machine whose parallel limit the function gives. GTOLib's two flags are not known from GTOCore's usage and
     * are ignored.
     */
    public static MachineInstanceFactory<CrossRecipeMultiblockMachine> createParallel(
            boolean first, boolean second, ToLongFunction<? super ElectricMultiblockMachine> parallelLimit) {
        return info -> new CrossRecipeMultiblockMachine(info, parallelLimit);
    }
}
