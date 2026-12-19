// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.machine.multiblock;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableMultiblockMachine;

/**
 * GTOLib's multiblock that runs recipes without energy. GTOLib is not available, so this stand-in is GregTech Modern
 * 8's workable multiblock, written from GTOCore's usage; its definition's recipe modifiers apply as usual.
 */
public class NoEnergyMultiblockMachine extends WorkableMultiblockMachine implements IDisplayWindow {

    public NoEnergyMultiblockMachine(BlockEntityCreationInfo info) {
        super(info);
    }
}
