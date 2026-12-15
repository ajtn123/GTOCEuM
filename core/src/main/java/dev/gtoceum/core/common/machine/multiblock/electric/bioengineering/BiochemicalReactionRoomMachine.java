// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/electric/bioengineering/BiochemicalReactionRoomMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core and built on the core's electric multiblock for GregTech Modern 8.
package dev.gtoceum.core.common.machine.multiblock.electric.bioengineering;

import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import dev.gtoceum.core.common.machine.trait.RadioactivityTrait;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;

import brachy.modularui.api.widget.IWidget;
import brachy.modularui.value.sync.PanelSyncManager;

import java.util.List;

/** The Biochemical Reaction Room: its recipes may need a radiation dose from its radiation hatches. */
public final class BiochemicalReactionRoomMachine extends ElectricMultiblockMachine {

    private final RadioactivityTrait radioactivityTrait;

    public BiochemicalReactionRoomMachine(BlockEntityCreationInfo info) {
        super(info);
        radioactivityTrait = attachTrait(new RadioactivityTrait());
    }

    public RadioactivityTrait getRadioactivityTrait() {
        return radioactivityTrait;
    }

    @Override
    public List<IWidget> getWidgetsForDisplay(PanelSyncManager syncManager) {
        var widgets = super.getWidgetsForDisplay(syncManager);
        radioactivityTrait.addDisplay(widgets, syncManager);
        return widgets;
    }
}
