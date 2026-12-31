// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/part/CreativeRadiationHatch.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core and built on GregTech Modern 8's multiblock part, with a ModularUI
//   field in place of GTOLib's form.
package dev.gtoceum.core.common.machine.multiblock.part;

import dev.gtoceum.core.api.machine.part.IRadiationHatch;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.feature.IMuiMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.part.MultiblockPartMachine;
import com.gregtechceu.gtceu.api.machine.mui.MachineUIPanel;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;

import net.minecraft.network.chat.Component;

import brachy.modularui.api.drawable.Text;
import brachy.modularui.factory.PosGuiData;
import brachy.modularui.screen.UISettings;
import brachy.modularui.utils.Alignment;
import brachy.modularui.value.sync.IntSyncValue;
import brachy.modularui.value.sync.PanelSyncManager;
import brachy.modularui.widget.ParentWidget;
import brachy.modularui.widgets.TextWidget;
import brachy.modularui.widgets.layout.Flow;
import brachy.modularui.widgets.textfield.TextFieldWidget;

/** A creative radiation hatch: it gives whatever dose is set. */
public class CreativeRadiationHatch extends MultiblockPartMachine implements IRadiationHatch, IMuiMachine {

    @SaveField
    private int radioactivity;

    public CreativeRadiationHatch(BlockEntityCreationInfo info) {
        super(info);
    }

    @Override
    public int getRadioactivity() {
        return radioactivity;
    }

    public void setRadioactivity(int radioactivity) {
        this.radioactivity = Math.max(radioactivity, 0);
    }

    @Override
    public void buildMainUI(ParentWidget<?> mainWidget, PosGuiData guiData, PanelSyncManager syncManager,
                            UISettings settings) {
        var dose = new IntSyncValue(this::getRadioactivity, this::setRadioactivity).allowC2S();
        mainWidget.child(Flow.column()
                .coverChildren(MachineUIPanel.DEFAULT_CONTENT_WIDTH, MachineUIPanel.DEFAULT_CONTENT_HEIGHT)
                .crossAxisAlignment(Alignment.CrossAxis.START)
                .padding(5)
                .childPadding(4)
                .child(new TextWidget<>(Text.dynamic(() -> Component.translatable(
                        "gtoceum_core.machine.radioactivity_trait.dose").append(
                                Component.translatable("gtceu.universal.padded_parentheses", "Sv")))))
                .child(new TextFieldWidget()
                        .setNumbers(0, Integer.MAX_VALUE)
                        .setDefaultNumber(0)
                        .value(dose)));
    }
}
