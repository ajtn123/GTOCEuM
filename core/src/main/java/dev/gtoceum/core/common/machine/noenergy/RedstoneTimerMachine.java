// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/machine/noenergy/RedstoneTimerMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Keep the original front-input and back-output convention. Use GregTech tick subscriptions and ModularUI.
package dev.gtoceum.core.common.machine.noenergy;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.IControllable;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.feature.IMuiMachine;
import com.gregtechceu.gtceu.api.machine.mui.MachineUIPanel;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import brachy.modularui.api.drawable.Text;
import brachy.modularui.factory.PosGuiData;
import brachy.modularui.screen.UISettings;
import brachy.modularui.value.sync.IntSyncValue;
import brachy.modularui.value.sync.PanelSyncManager;
import brachy.modularui.widget.ParentWidget;
import brachy.modularui.widgets.layout.Flow;
import brachy.modularui.widgets.textfield.TextFieldWidget;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RedStoneWireBlock;

import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

public final class RedstoneTimerMachine extends MetaMachine implements IMuiMachine, IControllable {
    private static final int MAX_TICKS = 20 * 60 * 60 * 24;
    @SaveField private int interval = 20;
    @SaveField private int duration = 2;
    @SaveField private int strength = 15;
    @SaveField private int control;
    @SaveField private boolean keepProgress;
    @SaveField private boolean enabled = true;
    @SaveField private int phase;
    private int output;

    public RedstoneTimerMachine(BlockEntityCreationInfo info) { super(info); }

    @Override public void onLoad() {
        super.onLoad();
        if (!isRemote()) subscribeServerTick(this::tick);
    }

    public void configure(int interval, int duration, int strength, int control, boolean keep) {
        this.interval = Math.clamp(interval, 1, MAX_TICKS);
        this.duration = Math.clamp(duration, 1, MAX_TICKS);
        this.strength = Math.clamp(strength, 1, 15);
        this.control = Math.clamp(control, 0, 2);
        keepProgress = keep;
        phase = 0;
        setOutput(0);
        setChanged();
    }

    private boolean running() {
        if (!enabled || control == 0) return enabled;
        var front = getFrontFacing();
        var pos = getBlockPos().relative(front);
        var level = getLevel();
        if (level == null || !level.hasChunkAt(pos)) return false;
        var state = level.getBlockState(pos);
        boolean powered = level.getSignal(pos, front) > 0
                || state.is(Blocks.REDSTONE_WIRE) && state.getValue(RedStoneWireBlock.POWER) > 0;
        return powered == (control == 1);
    }

    private void tick() {
        if (running()) {
            phase = (phase + 1) % (interval + duration);
            setOutput(phase >= interval ? strength : 0);
        } else {
            if (!keepProgress || !enabled) phase = 0;
            setOutput(0);
        }
    }

    private void setOutput(int signal) {
        if (signal == output) return;
        output = signal;
        setChanged();
        notifyOutput(getFrontFacing());
    }

    private void notifyOutput(Direction facing) {
        if (getLevel() != null && !isRemote()) {
            getLevel().neighborChanged(getBlockPos().relative(facing.getOpposite()), getBlockState().getBlock(),
                    null);
        }
    }

    @Override public void onRotated(Direction oldFace, Direction newFace) {
        super.onRotated(oldFace, newFace);
        if (output > 0) {
            notifyOutput(oldFace);
            notifyOutput(newFace);
        }
    }

    @Override public int getOutputSignal(Direction side) {
        return side == getFrontFacing() ? output : 0;
    }

    @Override public boolean canConnectRedstone(Direction side) {
        return side != null && side.getAxis() == getFrontFacing().getAxis();
    }

    @Override public boolean isWorkingEnabled() { return enabled; }
    @Override public void setWorkingEnabled(boolean value) {
        enabled = value;
        if (!enabled) {
            phase = 0;
            setOutput(0);
        }
        setChanged();
    }

    @Override public void buildMainUI(ParentWidget<?> main, PosGuiData data, PanelSyncManager sync, UISettings settings) {
        var form = Flow.column().width(MachineUIPanel.DEFAULT_CONTENT_WIDTH).coverChildrenHeight();
        field(form, "interval", 1, MAX_TICKS, () -> interval, v -> configure(v, duration, strength, control, keepProgress));
        field(form, "duration", 1, MAX_TICKS, () -> duration, v -> configure(interval, v, strength, control, keepProgress));
        field(form, "strength", 1, 15, () -> strength, v -> configure(interval, duration, v, control, keepProgress));
        field(form, "control", 0, 2, () -> control, v -> configure(interval, duration, strength, v, keepProgress));
        field(form, "resume", 0, 1, () -> keepProgress ? 1 : 0, v -> configure(interval, duration, strength, control, v == 1));
        main.child(form);
    }

    private static void field(ParentWidget<?> panel, String name, int min, int max, IntSupplier get, IntConsumer set) {
        panel.child(Flow.row().height(18)
                .child(Text.lang("gtoceum_core.timer." + name).asWidget().width(105).verticalCenter())
                .child(new TextFieldWidget().setNumbers(min, max).value(new IntSyncValue(get, set).allowC2S()).size(58, 16)));
    }
}
