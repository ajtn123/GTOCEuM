// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/common/machine/noenergy/InfiniteResourceProviderMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use ExtendedAE's infinity cells for Minecraft 26.1 and ModularUI. Each slot has its own switch. The slots
// for samples from old GTO worlds are left out.
package dev.gtoceum.core.ae;

import java.util.LinkedHashSet;
import java.util.Set;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import brachy.modularui.api.drawable.Text;
import brachy.modularui.factory.PosGuiData;
import brachy.modularui.screen.UISettings;
import brachy.modularui.value.sync.BooleanSyncValue;
import brachy.modularui.value.sync.PanelSyncManager;
import brachy.modularui.value.sync.SyncHandlers;
import brachy.modularui.widget.ParentWidget;
import brachy.modularui.widgets.ToggleButton;
import brachy.modularui.widgets.layout.Flow;
import brachy.modularui.widgets.slot.ItemSlot;
import brachy.modularui.widgets.slot.SlotGroup;
import com.glodblock.github.extendedae.common.items.ItemInfinityCell;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.api.transfer.item.CustomItemStackHandler;

/** Supplies the resources of its infinity cells, and takes any amount of them back. */
final class InfiniteProvider extends NetworkStorageMachine {
    static final int SLOTS = 18;
    private static final long SUPPLY = Integer.MAX_VALUE * 1024L;

    @SaveField final CustomItemStackHandler cells = new CustomItemStackHandler(SLOTS) {
        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }
    };
    @SaveField private int disabled;
    private final Set<AEKey> supplied = new LinkedHashSet<>();

    InfiniteProvider(BlockEntityCreationInfo info) {
        super(info, Integer.MAX_VALUE - 1);
        cells.setFilter(stack -> stack.getItem() instanceof ItemInfinityCell);
        cells.setOnContentsChanged(this::refresh);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (!isRemote()) refresh();
    }

    void setEnabled(int slot, boolean enabled) {
        disabled = enabled ? disabled & ~(1 << slot) : disabled | 1 << slot;
        refresh();
    }

    private void refresh() {
        supplied.clear();
        for (int i = 0; i < SLOTS; i++) {
            var stack = cells.getStackInSlot(i);
            if ((disabled & 1 << i) == 0 && stack.getItem() instanceof ItemInfinityCell cell) {
                supplied.add(cell.getRecord());
            }
        }
        setChanged();
    }

    @Override
    public void onMachineDestroyed() {
        super.onMachineDestroyed();
        cells.dropInventoryInWorld(getLevel(), getBlockPos());
    }

    @Override
    public boolean isInfinite(AEKey what) {
        return supplied.contains(what);
    }

    @Override
    public long insert(AEKey what, long amount, Actionable mode, IActionSource source) {
        return amount > 0 && supplied.contains(what) ? amount : 0;
    }

    @Override
    public long extract(AEKey what, long amount, Actionable mode, IActionSource source) {
        return amount > 0 && supplied.contains(what) ? amount : 0;
    }

    @Override
    public void getAvailableStacks(KeyCounter out) {
        for (var key : supplied) out.add(key, SUPPLY);
    }

    @Override
    public void buildMainUI(ParentWidget<?> main, PosGuiData data, PanelSyncManager sync, UISettings settings) {
        sync.registerSlotGroup(new SlotGroup("infinity_cells", 9));
        var column = Flow.column().coverChildren().childPadding(2).margin(3);
        column.child(priorityRow());
        for (int start = 0; start < SLOTS; start += 9) {
            var slots = Flow.row().coverChildren();
            var switches = Flow.row().coverChildren();
            for (int i = start; i < start + 9; i++) {
                int slot = i;
                slots.child(new ItemSlot().slot(SyncHandlers.itemSlot(cells, slot).slotGroup("infinity_cells")));
                switches.child(new ToggleButton().size(18, 10)
                        .value(new BooleanSyncValue(() -> (disabled & 1 << slot) == 0, value -> setEnabled(slot, value))
                                .allowC2S())
                        .addTooltip(true, Text.lang("gtoceum_core.ae.infinite_provider.on"))
                        .addTooltip(false, Text.lang("gtoceum_core.ae.infinite_provider.off")));
            }
            column.child(slots).child(switches);
        }
        main.child(column);
    }
}
