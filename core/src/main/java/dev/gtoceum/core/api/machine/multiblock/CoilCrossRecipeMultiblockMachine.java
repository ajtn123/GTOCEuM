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
public class CoilCrossRecipeMultiblockMachine extends CoilMultiblockMachine {

    public CoilCrossRecipeMultiblockMachine(BlockEntityCreationInfo info,
                                            ToLongFunction<? super CoilMultiblockMachine> parallelLimit) {
        super(info, new ThreadedRecipeLogic(), parallelLimit);
    }

    protected CoilCrossRecipeMultiblockMachine(BlockEntityCreationInfo info, ThreadedRecipeLogic logic,
                                              ToLongFunction<? super CoilMultiblockMachine> limit) {
        super(info, logic, limit);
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


    /** A machine whose parallel limit doubles for every 900 K of coil temperature. */
    public static CoilCrossRecipeMultiblockMachine createCoilParallel(BlockEntityCreationInfo info) {
        return new CoilCrossRecipeMultiblockMachine(info, CoilMultiblockMachine::getCoilParallel);
    }

    /**
     * Recipe threads are bounded by the installed hatch.
     */
    public static CoilCrossRecipeMultiblockMachine createInfiniteCoilParallel(BlockEntityCreationInfo info) {
        return createCoilParallel(info);
    }

    /**
     * A machine whose parallel limit doubles for every 900 K of its temperature, refusing recipes hotter than it. With
     * the voltage bonus, each voltage tier above MV adds 100 K.
     */
    public static MachineInstanceFactory<CoilCrossRecipeMultiblockMachine> createCheckedTemperatureParallel(
            boolean voltageBonus) {
        return info -> {
            var machine = new CoilCrossRecipeMultiblockMachine(info, CoilMultiblockMachine::getCoilParallel);
            machine.checkTemperature(voltageBonus);
            return machine;
        };
    }

    /** A machine whose parallel limit is its Parallel Hatch's. GTOLib's flag is not known and is ignored. */
    public static MachineInstanceFactory<CoilCrossRecipeMultiblockMachine> createHatchParallel(boolean flag) {
        return info -> new CoilCrossRecipeMultiblockMachine(info, CoilMultiblockMachine::getHatchParallel);
    }

    /**
     * A machine whose parallel limit the function gives. GTOLib's two flags are not known from GTOCore's usage and
     * are ignored.
     */
    public static MachineInstanceFactory<CoilCrossRecipeMultiblockMachine> createParallel(
            boolean first, boolean second, ToLongFunction<? super CoilMultiblockMachine> parallelLimit) {
        return info -> new CoilCrossRecipeMultiblockMachine(info, parallelLimit);
    }
}
