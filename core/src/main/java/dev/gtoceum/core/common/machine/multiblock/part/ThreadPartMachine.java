// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.machine.multiblock.part;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.multiblock.part.TieredPartMachine;

/** Thread capacity module; capacity doubles for each tier above LuV. */
public final class ThreadPartMachine extends TieredPartMachine {
    public ThreadPartMachine(BlockEntityCreationInfo info, int tier) {
        super(info, tier);
    }

    public int threads() {
        return 1 << (getTier() - GTValues.LuV);
    }
}
