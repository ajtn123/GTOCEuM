// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.machine.multiblock;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;

/**
 * GTOLib's GCYM-style multiblock: a machine whose parallel limit is its Parallel Hatch's, as GregTech's GCYM machines
 * are. A stand-in written from GTOCore's usage.
 */
public class GCYMMultiblockMachine extends ElectricMultiblockMachine {

    public GCYMMultiblockMachine(BlockEntityCreationInfo info) {
        super(info, ElectricMultiblockMachine::getHatchParallel);
    }
}
