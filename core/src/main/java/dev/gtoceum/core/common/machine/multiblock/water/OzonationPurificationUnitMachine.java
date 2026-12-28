// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/water/OzonationPurificationUnitMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core and built on the core's purification unit.
// - The boosting water is an input of the cycle's recipe. A cycle that cannot start leaves it in the hatches.
package dev.gtoceum.core.common.machine.multiblock.water;

import cc.aoii.chemistry.machine.water.Purification;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;

import java.util.List;

/**
 * Grade 2, Ozonation: it treats grade 1 water with 1 mB of ozone per 10,000 mB. The more ozone it holds, the likelier
 * the run succeeds, up to 80% at about 1,020,000 mB, plus 15% or 20% for spending grade 2 or 3 water; above
 * 1,024,000 mB of ozone it explodes.
 */
public final class OzonationPurificationUnitMachine extends WaterPurificationUnitMachine {

    public static final long OZONE_LIMIT = Purification.OZONE_LIMIT;

    public OzonationPurificationUnitMachine(BlockEntityCreationInfo info) {
        super(info, Purification.Stage.OZONATION);
    }

    /** The success chance the ozone held gives, before higher grades: 80% at about 1,020,000 mB. */
    public static int ozoneChance(long ozoneCount) {
        return Purification.ozoneChance(ozoneCount);
    }
}
