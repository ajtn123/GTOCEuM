// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/part/maintenance/CMHatchPartMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core and built on GregTech Modern 8's cleaning maintenance hatch, which
//   gives its multiblock the cleanroom. GTOCore's dummy cleanrooms of tiers 1 to 3 are GregTech's cleanroom types.
package dev.gtoceum.core.common.machine.multiblock.part.maintenance;

import dev.gtoceum.core.common.data.GTOCleanroomTypes;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.multiblock.CleanroomType;
import com.gregtechceu.gtceu.common.machine.multiblock.part.CleaningMaintenanceHatchPartMachine;

/** An auto maintenance hatch that makes its multiblock a cleanroom of its level. */
public final class CMHatchPartMachine extends CleaningMaintenanceHatchPartMachine {

    public static final CleanroomType DUMMY_CLEANROOM = CleanroomType.CLEANROOM;
    public static final CleanroomType STERILE_DUMMY_CLEANROOM = CleanroomType.STERILE_CLEANROOM;
    public static final CleanroomType LAW_DUMMY_CLEANROOM = GTOCleanroomTypes.LAW_CLEANROOM;

    public CMHatchPartMachine(BlockEntityCreationInfo info, CleanroomType cleanroomType) {
        super(info, cleanroomType);
    }
}
