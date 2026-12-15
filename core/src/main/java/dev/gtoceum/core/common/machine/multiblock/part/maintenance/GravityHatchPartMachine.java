// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/part/maintenance/GravityHatchPartMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core and built on GregTech Modern 8's auto maintenance hatch.
// - A toggle among the hatch's buttons switches between zero (0) and strong (100) gravity, the two values recipes
//   ask for, in place of GTOCore's 0 to 100 field and readout.
package dev.gtoceum.core.common.machine.multiblock.part.maintenance;

import dev.gtoceum.core.api.machine.feature.IGravityPartMachine;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.mui.MachineUIPanelBuilder;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.api.sync_system.annotations.SyncToClient;
import com.gregtechceu.gtceu.common.machine.multiblock.part.AutoMaintenanceHatchPartMachine;
import com.gregtechceu.gtceu.common.mui.GTGuiTextures;
import com.gregtechceu.gtceu.common.mui.GTMuiWidgets;

import brachy.modularui.factory.PosGuiData;
import brachy.modularui.screen.UISettings;
import brachy.modularui.value.sync.PanelSyncManager;

/** An auto maintenance hatch that sets its multiblock's gravity: zero (0) or strong (100). */
public final class GravityHatchPartMachine extends AutoMaintenanceHatchPartMachine implements IGravityPartMachine {

    public static final int MIN_GRAVITY = 0;
    public static final int MAX_GRAVITY = 100;
    public static final String STRONG_GRAVITY = "gtoceum_core.gui.gravity_hatch.strong_gravity";

    @SaveField
    @SyncToClient
    private int currentGravity = MIN_GRAVITY;

    public GravityHatchPartMachine(BlockEntityCreationInfo info) {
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

    public boolean isStrongGravity() {
        return currentGravity == MAX_GRAVITY;
    }

    public void setStrongGravity(boolean strong) {
        setCurrentGravity(strong ? MAX_GRAVITY : MIN_GRAVITY);
    }

    @Override
    public MachineUIPanelBuilder getPanelBuilder(PosGuiData data, PanelSyncManager syncManager, UISettings settings) {
        return super.getPanelBuilder(data, syncManager, settings)
                .rightConfigurators(flow -> flow.child(GTMuiWidgets.createToggleButton(this::isStrongGravity,
                        this::setStrongGravity, GTGuiTextures.BUTTON_THROTTLE_PLUS, STRONG_GRAVITY)));
    }
}
