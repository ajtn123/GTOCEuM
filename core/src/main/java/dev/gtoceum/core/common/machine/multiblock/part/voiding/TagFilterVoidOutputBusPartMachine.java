// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/part/voiding/TagFilterVoidOutputBusPartMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Ported to GregTech Modern 8 on core's VoidOutputPartMachine.
// - Filters with a GregTech item tag filter in place of the white and black tag fields.
package dev.gtoceum.core.common.machine.multiblock.part.voiding;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;

/** Deletes the item outputs that its item tag filter matches, or all of them without a filter. */
public final class TagFilterVoidOutputBusPartMachine extends VoidOutputBusPartMachine {

    public TagFilterVoidOutputBusPartMachine(BlockEntityCreationInfo info) {
        super(info, GTValues.HV, Filtering.TAG);
    }
}
