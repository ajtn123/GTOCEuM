// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.machine.multiblock;

import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.MachineInstanceFactory;

import java.util.function.ToLongFunction;

/** GTOLib's multiblock with a parallel limit of its own. A stand-in written from GTOCore's usage. */
public class CustomParallelMultiblockMachine extends ElectricMultiblockMachine {

    public CustomParallelMultiblockMachine(BlockEntityCreationInfo info,
                                           ToLongFunction<? super ElectricMultiblockMachine> parallelLimit) {
        super(info, parallelLimit);
    }

    public CustomParallelMultiblockMachine(BlockEntityCreationInfo info, RecipeLogic recipeLogic,
                                           ToLongFunction<? super ElectricMultiblockMachine> parallelLimit) {
        super(info, recipeLogic, parallelLimit);
    }

    public static MachineInstanceFactory<CustomParallelMultiblockMachine> createParallel(
            ToLongFunction<? super ElectricMultiblockMachine> parallelLimit) {
        return info -> new CustomParallelMultiblockMachine(info, parallelLimit);
    }
}
