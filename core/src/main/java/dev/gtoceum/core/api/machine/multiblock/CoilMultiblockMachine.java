// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.machine.multiblock;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.MachineInstanceFactory;
import com.gregtechceu.gtceu.api.machine.multiblock.CoilWorkableElectricMultiblockMachine;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic;

import java.util.function.ToLongFunction;

/**
 * GTOLib's multiblock with heating coils. GTOLib is not available, so this stand-in is GregTech Modern 8's coil
 * multiblock with a parallel limit, written from GTOCore's usage.
 */
public class CoilMultiblockMachine extends CoilWorkableElectricMultiblockMachine implements IParallelMachine {

    private final ToLongFunction<? super CoilMultiblockMachine> parallelLimit;

    public CoilMultiblockMachine(BlockEntityCreationInfo info) {
        this(info, machine -> 1);
    }

    public CoilMultiblockMachine(BlockEntityCreationInfo info,
                                 ToLongFunction<? super CoilMultiblockMachine> parallelLimit) {
        super(info);
        this.parallelLimit = parallelLimit;
    }

    public CoilMultiblockMachine(BlockEntityCreationInfo info, RecipeLogic recipeLogic,
                                 ToLongFunction<? super CoilMultiblockMachine> parallelLimit) {
        super(info, recipeLogic);
        this.parallelLimit = parallelLimit;
    }

    @Override
    public long getParallelLimit() {
        return isFormed() ? Math.max(1, parallelLimit.applyAsLong(this)) : 1;
    }

    /** The current parallel of the machine's Parallel Hatch, or 1 without one. */
    public long getHatchParallel() {
        return getParallelHatch().map(hatch -> (long) hatch.getCurrentParallel()).orElse(1L);
    }

    /** GTOCore's coil parallel: it doubles for every 900 K of coil temperature. */
    public long getCoilParallel() {
        return 1L << Math.clamp(getCoilType().getCoilTemperature() / 900, 0, 62);
    }

    /**
     * A coil machine running one recipe at a time. GTOLib's two flags are not known from GTOCore's usage and are
     * ignored.
     */
    public static MachineInstanceFactory<CoilMultiblockMachine> createCoilMachine(boolean first, boolean second) {
        return CoilMultiblockMachine::new;
    }
}
