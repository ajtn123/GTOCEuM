// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/part/maintenance/CVCHatchPartMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core and built on the ported load regulating hatch; the tooltips are left
//   out.
package dev.gtoceum.core.common.machine.multiblock.part.maintenance;

import dev.gtoceum.core.api.machine.part.IVacuumPartMachine;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;

import net.minecraft.network.chat.Component;

import brachy.modularui.value.sync.PanelSyncManager;
import brachy.modularui.widgets.layout.Flow;

/** A load regulating auto maintenance hatch that gives its multiblock vacuum tier 4. */
public final class CVCHatchPartMachine extends ACMHatchPartMachine implements IVacuumPartMachine {

    private static final int VACUUM_TIER = 4;

    public CVCHatchPartMachine(BlockEntityCreationInfo info) {
        super(info);
    }

    @Override
    public int getVacuumTier() {
        return VACUUM_TIER;
    }

    @Override
    protected void addReadouts(Flow column, PanelSyncManager syncManager) {
        column.child(readout(READ_VACUUM, () -> Component.literal(Integer.toString(VACUUM_TIER))));
    }
}
