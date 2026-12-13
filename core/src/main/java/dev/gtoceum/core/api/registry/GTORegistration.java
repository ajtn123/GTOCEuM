// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.registry;

import com.gregtechceu.gtceu.api.machine.MachineInstanceFactory;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;

/**
 * Stands in for GTOLib's registrate, which GTOCore's registration helpers take to register into GTOCore's namespace
 * or, for GTOCore's changes to GregTech's machines, GregTech's. The core registers only its own machines, so the
 * stand-in has only {@link #GTO}, which registers through the core's registrate.
 */
public final class GTORegistration {

    public static final GTORegistration GTO = new GTORegistration();

    private GTORegistration() {}

    /** A multiblock named {@code name}. */
    public <M extends MultiblockControllerMachine> MultiblockBuilder multiblock(String name,
                                                                                MachineInstanceFactory<M> factory) {
        return MachineRegisterUtils.multiblock(name, null, factory);
    }
}
