// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/part/maintenance/VacuumHatchPartMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core and built on GregTech Modern 8's auto maintenance hatch.
package dev.gtoceum.core.common.machine.multiblock.part.maintenance;

import dev.gtoceum.core.api.machine.part.IVacuumPartMachine;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.common.machine.multiblock.part.AutoMaintenanceHatchPartMachine;

/** An auto maintenance hatch that gives its multiblock vacuum tier 4. */
public final class VacuumHatchPartMachine extends AutoMaintenanceHatchPartMachine implements IVacuumPartMachine {

    public VacuumHatchPartMachine(BlockEntityCreationInfo info) {
        super(info);
    }

    @Override
    public int getVacuumTier() {
        return 4;
    }
}
