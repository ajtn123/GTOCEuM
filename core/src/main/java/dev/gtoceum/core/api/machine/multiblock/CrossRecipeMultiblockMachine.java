// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.machine.multiblock;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.MachineInstanceFactory;

import java.util.function.ToLongFunction;

/**
 * GTOLib's cross-recipe multiblock, which runs several different recipes at once. GTOLib is not available, and
 * GregTech Modern 8 runs one recipe per machine, so this stand-in runs one recipe with GTOLib's parallel limit:
 * the same throughput for a single recipe, without mixing recipes.
 */
public class CrossRecipeMultiblockMachine extends ElectricMultiblockMachine {

    public CrossRecipeMultiblockMachine(BlockEntityCreationInfo info,
                                        ToLongFunction<? super ElectricMultiblockMachine> parallelLimit) {
        super(info, parallelLimit);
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
