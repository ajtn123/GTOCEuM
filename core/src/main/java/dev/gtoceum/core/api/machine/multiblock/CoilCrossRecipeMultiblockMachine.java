// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.machine.multiblock;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.MachineInstanceFactory;

import java.util.function.ToLongFunction;

/**
 * GTOLib's cross-recipe multiblock with heating coils. Like {@link CrossRecipeMultiblockMachine}, this stand-in runs
 * one recipe at a time with GTOLib's parallel limit.
 */
public class CoilCrossRecipeMultiblockMachine extends CoilMultiblockMachine {

    public CoilCrossRecipeMultiblockMachine(BlockEntityCreationInfo info,
                                            ToLongFunction<? super CoilMultiblockMachine> parallelLimit) {
        super(info, parallelLimit);
    }

    /** A machine whose parallel limit doubles for every 900 K of coil temperature. */
    public static CoilCrossRecipeMultiblockMachine createCoilParallel(BlockEntityCreationInfo info) {
        return new CoilCrossRecipeMultiblockMachine(info, CoilMultiblockMachine::getCoilParallel);
    }

    /**
     * GTOLib's coil parallel machine with unlimited recipe threads. This stand-in runs one recipe at a time, so it
     * is the coil parallel machine.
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
