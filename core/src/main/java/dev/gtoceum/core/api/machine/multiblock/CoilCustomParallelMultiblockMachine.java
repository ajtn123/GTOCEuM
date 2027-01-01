// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.machine.multiblock;

import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.MachineInstanceFactory;

import java.util.function.ToLongFunction;

/** GTOLib's coil multiblock with a parallel limit of its own. A stand-in written from GTOCore's usage. */
public class CoilCustomParallelMultiblockMachine extends CoilMultiblockMachine {

    public CoilCustomParallelMultiblockMachine(BlockEntityCreationInfo info,
                                               ToLongFunction<? super CoilMultiblockMachine> parallelLimit) {
        super(info, parallelLimit);
    }

    public CoilCustomParallelMultiblockMachine(BlockEntityCreationInfo info, RecipeLogic recipeLogic,
                                               ToLongFunction<? super CoilMultiblockMachine> parallelLimit) {
        super(info, recipeLogic, parallelLimit);
    }

    public static MachineInstanceFactory<CoilCustomParallelMultiblockMachine> createParallelCoil(
            ToLongFunction<? super CoilMultiblockMachine> parallelLimit, boolean voltageBonus,
            boolean checkTemperature) {
        return info -> {
            var machine = new CoilCustomParallelMultiblockMachine(info, parallelLimit);
            machine.heat(voltageBonus, checkTemperature);
            return machine;
        };
    }
}
