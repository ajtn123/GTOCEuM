// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.registry;

import com.gregtechceu.gtceu.api.machine.MachineInstanceFactory;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;

import dev.gtoceum.core.CoreRegistration;

/**
 * The registration helpers GTOCore's machine definitions call, named as GTOCore's MachineRegisterUtils. They register
 * with the core's registrate.
 */
public final class MachineRegisterUtils {

    private MachineRegisterUtils() {}

    /**
     * A multiblock named {@code name}. GTOCore also passed the Chinese name for its language generator; the core's
     * localization keeps translations apart, so it is not used.
     */
    public static <M extends MultiblockControllerMachine> MultiblockBuilder multiblock(String name, String cn,
                                                                                       MachineInstanceFactory<M> factory) {
        return new MultiblockBuilder(CoreRegistration.REGISTRATE.multiblock(name, factory));
    }
}
