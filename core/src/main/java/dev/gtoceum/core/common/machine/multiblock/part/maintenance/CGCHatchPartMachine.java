// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/part/maintenance/CGCHatchPartMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core and built on the ported load regulating hatch; the gravity field is a
//   ModularUI number field, and the tooltips are left out.
package dev.gtoceum.core.common.machine.multiblock.part.maintenance;

import dev.gtoceum.core.api.machine.feature.IGravityPartMachine;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.api.sync_system.annotations.SyncToClient;

import brachy.modularui.api.drawable.Text;
import brachy.modularui.value.sync.IntSyncValue;
import brachy.modularui.value.sync.PanelSyncManager;
import brachy.modularui.widgets.TextWidget;
import brachy.modularui.widgets.layout.Flow;
import brachy.modularui.widgets.textfield.TextFieldWidget;

/** A load regulating auto maintenance hatch whose gravity is set from 0 to 100. */
public final class CGCHatchPartMachine extends ACMHatchPartMachine implements IGravityPartMachine {

    private static final int MIN_GRAVITY = 0;
    private static final int MAX_GRAVITY = 100;

    @SaveField
    @SyncToClient
    private int currentGravity = MIN_GRAVITY;

    public CGCHatchPartMachine(BlockEntityCreationInfo info) {
        super(info);
    }

    @Override
    public int getCurrentGravity() {
        return currentGravity;
    }

    public void setCurrentGravity(int gravity) {
        currentGravity = Math.clamp(gravity, MIN_GRAVITY, MAX_GRAVITY);
        syncDataHolder.markClientSyncFieldDirty("currentGravity");
    }

    @Override
    protected void addReadouts(Flow column, PanelSyncManager syncManager) {
        var gravity = new IntSyncValue(this::getCurrentGravity, this::setCurrentGravity).allowC2S();
        column.child(Flow.row()
                .coverChildren()
                .childPadding(5)
                .child(new TextWidget<>(Text.lang(READ_GRAVITY)))
                .child(new TextFieldWidget().setNumbers(MIN_GRAVITY, MAX_GRAVITY).value(gravity)));
    }
}
