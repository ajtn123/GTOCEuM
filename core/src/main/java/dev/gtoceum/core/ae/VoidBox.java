// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/common/machine/noenergy/MEVoidBoxMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use ModularUI. The condensation, which GTOCore keeps in a closed library, is written from AE2's matter
// condenser and its configured costs.
package dev.gtoceum.core.ae;

import appeng.api.config.Actionable;
import appeng.api.config.CondenserOutput;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import appeng.core.definitions.AEItems;
import brachy.modularui.api.drawable.Text;
import brachy.modularui.factory.PosGuiData;
import brachy.modularui.screen.UISettings;
import brachy.modularui.value.sync.IntSyncValue;
import brachy.modularui.value.sync.LongSyncValue;
import brachy.modularui.value.sync.PanelSyncManager;
import brachy.modularui.widget.ParentWidget;
import brachy.modularui.widgets.CycleButtonWidget;
import brachy.modularui.widgets.layout.Flow;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.utils.FormattingUtil;
import net.minecraft.network.chat.Component;

/** Destroys the marked resources, or everything while nothing is marked. It can condense them as it does so. */
final class VoidBox extends NetworkStorageMachine {
    static final int VOID = 0, MATTER_BALLS = 1, SINGULARITIES = 2;

    @SaveField final KeyTable marks = new KeyTable(72, this::setChanged);
    @SaveField private int mode;
    @SaveField private double power;
    @SaveField private long matterBalls;
    @SaveField private long singularities;

    VoidBox(BlockEntityCreationInfo info) {
        super(info, Integer.MIN_VALUE + 1);
    }

    void setMode(int value) {
        mode = Math.floorMod(value, 3);
        setChanged();
    }

    @Override
    public long insert(AEKey what, long amount, Actionable action, IActionSource source) {
        if (amount <= 0 || !(what instanceof AEItemKey || what instanceof AEFluidKey)
                || !marks.isEmpty() && !marks.contains(what)) return 0;
        if (action == Actionable.MODULATE && mode != VOID) condense((double) amount / what.getAmountPerOperation());
        return amount;
    }

    private void condense(double added) {
        power += added;
        int cost = (mode == SINGULARITIES ? CondenserOutput.SINGULARITY : CondenserOutput.MATTER_BALLS).requiredPower;
        long made = cost <= 0 ? 0 : (long) (power / cost);
        if (made > 0) {
            power -= (double) made * cost;
            if (mode == SINGULARITIES) singularities += Math.min(made, Long.MAX_VALUE - singularities);
            else matterBalls += Math.min(made, Long.MAX_VALUE - matterBalls);
        }
        setChanged();
    }

    @Override
    public long extract(AEKey what, long amount, Actionable action, IActionSource source) {
        boolean singularity = AEItems.SINGULARITY.is(what);
        if (amount <= 0 || !singularity && !AEItems.MATTER_BALL.is(what)) return 0;
        long taken = Math.min(amount, singularity ? singularities : matterBalls);
        if (action == Actionable.MODULATE && taken > 0) {
            if (singularity) singularities -= taken;
            else matterBalls -= taken;
            setChanged();
        }
        return taken;
    }

    @Override
    public void getAvailableStacks(KeyCounter out) {
        if (matterBalls > 0) out.add(AEItemKey.of(AEItems.MATTER_BALL), matterBalls);
        if (singularities > 0) out.add(AEItemKey.of(AEItems.SINGULARITY), singularities);
    }

    @Override
    public void buildMainUI(ParentWidget<?> main, PosGuiData data, PanelSyncManager sync, UISettings settings) {
        var balls = new LongSyncValue(() -> matterBalls, value -> {});
        var stars = new LongSyncValue(() -> singularities, value -> {});
        sync.syncValue("matter_balls", balls);
        sync.syncValue("singularities", stars);
        var output = new CycleButtonWidget().size(110, 18).stateCount(3)
                .value(new IntSyncValue(() -> mode, this::setMode).allowC2S());
        for (int i = 0; i < 3; i++) output.stateOverlay(i, Text.lang("gtoceum_core.ae.void_box.mode." + i));
        main.child(Flow.column().coverChildren().childPadding(3).margin(4)
                .child(output)
                .child(Text.dynamic(() -> Component.translatable("gtoceum_core.ae.void_box.stored",
                        FormattingUtil.formatNumbers(balls.getLongValue()),
                        FormattingUtil.formatNumbers(stars.getLongValue()))).asWidget())
                .child(priorityRow())
                .child(Flow.row().coverChildren().childPadding(4)
                        .child(marks.button(sync, "marks", "gtoceum_core.ae.void_box.marks", false, false))
                        .child(marks.button(sync, "marks", "gtoceum_core.ae.void_box.marks", true, false))));
    }
}
