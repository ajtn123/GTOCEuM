// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/part/voiding/FilterVoidOutputHatchPartMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Ported to GregTech Modern 8 on core's VoidOutputPartMachine.
// - Filters with any GregTech fluid filter, whose own whitelist or blacklist mode replaces the reverse toggle.
package dev.gtoceum.core.common.machine.multiblock.part.voiding;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;

/** Deletes the fluid outputs that its fluid filter matches, or all of them without a filter. */
public final class FilterVoidOutputHatchPartMachine extends VoidOutputHatchPartMachine {

    public FilterVoidOutputHatchPartMachine(BlockEntityCreationInfo info) {
        super(info, GTValues.MV, Filtering.ANY);
    }
}
