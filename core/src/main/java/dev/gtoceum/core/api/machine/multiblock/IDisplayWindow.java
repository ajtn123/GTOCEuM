// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.machine.multiblock;

import com.gregtechceu.gtceu.api.machine.feature.IMuiMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;

import brachy.modularui.factory.PosGuiData;
import brachy.modularui.screen.UISettings;
import brachy.modularui.value.sync.PanelSyncManager;
import brachy.modularui.widget.ParentWidget;

/**
 * A multiblock controller whose window shows its display lines. GregTech gives one to electric and steam multiblocks
 * only; without it, a controller that runs without energy has no window at all.
 */
public interface IDisplayWindow extends IMuiMachine {

    @Override
    default void buildMainUI(ParentWidget<?> mainWidget, PosGuiData guiData, PanelSyncManager syncManager,
                             UISettings settings) {
        mainWidget.child(((MultiblockControllerMachine) self()).getMainTextPanel(syncManager).margin(4, 2));
    }
}
