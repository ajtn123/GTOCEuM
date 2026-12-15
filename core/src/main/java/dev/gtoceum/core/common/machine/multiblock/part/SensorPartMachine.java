// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/part/SensorPartMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core and built on GregTech Modern 8's multiblock part, with a ModularUI
//   screen of the same controls in place of GTOCore's machine display page. GTOLib's part sharing is not ported.
package dev.gtoceum.core.common.machine.multiblock.part;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.feature.IMuiMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.part.MultiblockPartMachine;
import com.gregtechceu.gtceu.api.machine.mui.MachineUIPanel;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;

import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;

import brachy.modularui.api.drawable.Text;
import brachy.modularui.factory.PosGuiData;
import brachy.modularui.screen.UISettings;
import brachy.modularui.utils.Alignment;
import brachy.modularui.value.sync.BooleanSyncValue;
import brachy.modularui.value.sync.FloatSyncValue;
import brachy.modularui.value.sync.IntSyncValue;
import brachy.modularui.value.sync.PanelSyncManager;
import brachy.modularui.widget.ParentWidget;
import brachy.modularui.widgets.TextWidget;
import brachy.modularui.widgets.ToggleButton;
import brachy.modularui.widgets.layout.Flow;
import brachy.modularui.widgets.textfield.TextFieldWidget;
import org.jetbrains.annotations.Nullable;

/**
 * A sensor part: its controller feeds it a reading, and it puts out a redstone signal at its front, stronger the
 * further the reading is into its range.
 */
public final class SensorPartMachine extends MultiblockPartMachine implements IMuiMachine {

    private static final double RANGE = 1.0E9;
    private static final String INVERT = "gtoceum_core.machine.sensor.invert";
    private static final String INVERT_TIP = "gtoceum_core.machine.sensor.invert.tip";
    private static final String MIN = "gtoceum_core.machine.sensor.min";
    private static final String MAX = "gtoceum_core.machine.sensor.max";
    private static final String OUTPUT = "gtoceum_core.machine.sensor.output";

    @SaveField
    private float min;
    @SaveField
    private float max;
    @SaveField
    private boolean isInverted;
    @SaveField
    private int redstoneSignalOutput;

    public SensorPartMachine(BlockEntityCreationInfo info) {
        super(info);
    }

    public float getMin() {
        return min;
    }

    public void setMin(float min) {
        this.min = min;
    }

    public float getMax() {
        return max;
    }

    public void setMax(float max) {
        this.max = max;
    }

    public boolean isInverted() {
        return isInverted;
    }

    public void setInverted(boolean inverted) {
        isInverted = inverted;
    }

    public int getRedstoneSignalOutput() {
        return redstoneSignalOutput;
    }

    /** Sets the reading, and the signal from it. */
    public void update(float value) {
        int output = computeRedstoneBetweenValues(value, max, min, isInverted);
        if (redstoneSignalOutput != output) {
            redstoneSignalOutput = output;
            notifyBlockUpdate();
        }
    }

    static int computeRedstoneBetweenValues(float value, float maxValue, float minValue, boolean isInverted) {
        float lower = Math.min(minValue, maxValue);
        float upper = Math.max(minValue, maxValue);
        if (value < lower || value > upper) {
            return isInverted ? 15 : 0;
        }
        if (Float.compare(lower, upper) == 0) {
            return isInverted ? 0 : 15;
        }
        float normalized = isInverted ? (upper - value) / (upper - lower) : (value - lower) / (upper - lower);
        return Math.clamp((int) Math.ceil(15 * normalized), 0, 15);
    }

    @Override
    public int getOutputSignal(@Nullable Direction side) {
        // Minecraft asks for the signal from the side opposite the one it reaches
        if (side == getFrontFacing().getOpposite()) {
            return redstoneSignalOutput;
        }
        return 0;
    }

    @Override
    public boolean canConnectRedstone(@Nullable Direction side) {
        return side == getFrontFacing();
    }

    @Override
    public void buildMainUI(ParentWidget<?> mainWidget, PosGuiData guiData, PanelSyncManager syncManager,
                            UISettings settings) {
        var inverted = new BooleanSyncValue(this::isInverted, this::setInverted).allowC2S();
        var minValue = new FloatSyncValue(this::getMin, this::setMin).allowC2S();
        var maxValue = new FloatSyncValue(this::getMax, this::setMax).allowC2S();
        var output = new IntSyncValue(this::getRedstoneSignalOutput);
        syncManager.syncValue("redstoneOutput", output);
        mainWidget.child(Flow.column()
                .coverChildren(MachineUIPanel.DEFAULT_CONTENT_WIDTH, MachineUIPanel.DEFAULT_CONTENT_HEIGHT)
                .crossAxisAlignment(Alignment.CrossAxis.START)
                .padding(5)
                .childPadding(4)
                .child(new TextWidget<>(Text.dynamic(() -> Component.translatable(OUTPUT, output.getIntValue()))))
                .child(Flow.row()
                        .coverChildren()
                        .childPadding(5)
                        .child(new ToggleButton().size(16).value(inverted).addTooltipElement(Text.lang(INVERT_TIP)))
                        .child(new TextWidget<>(Text.lang(INVERT))))
                .child(field(MIN, minValue))
                .child(field(MAX, maxValue)));
    }

    private static Flow field(String label, FloatSyncValue value) {
        return Flow.row()
                .coverChildren()
                .childPadding(5)
                .child(new TextWidget<>(Text.lang(label)))
                .child(new TextFieldWidget()
                        .setNumbersDouble(() -> -RANGE, () -> RANGE)
                        .setDefaultNumber(0)
                        .value(value));
    }
}
