// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/common/machine/multiblock/part/ae/MEMufflerHatchPartMachineV2.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Build on GregTech Modern 8's muffler. A chance above 100% returns whole extra copies and rolls the rest.
// Uses GTO's normal preset of 4 to 16 control cores.
package dev.gtoceum.core.ae;

import java.util.List;

import appeng.api.networking.IManagedGridNode;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.config.Actionable;
import brachy.modularui.api.drawable.Text;
import brachy.modularui.factory.PosGuiData;
import brachy.modularui.screen.UISettings;
import brachy.modularui.value.sync.IntSyncValue;
import brachy.modularui.value.sync.PanelSyncManager;
import brachy.modularui.value.sync.SyncHandlers;
import brachy.modularui.widget.ParentWidget;
import brachy.modularui.widgets.layout.Flow;
import brachy.modularui.widgets.slot.ItemSlot;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.api.transfer.item.CustomItemStackHandler;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.machine.multiblock.part.MufflerPartMachine;
import com.gregtechceu.gtceu.integration.ae2.machine.feature.IGridConnectedMachine;
import com.gregtechceu.gtceu.integration.ae2.machine.trait.GridNodeHolder;
import com.gregtechceu.gtceu.integration.ae2.utils.KeyStorage;
import dev.gtoceum.core.common.data.GTOItems;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.EnumSet;
import java.util.function.Supplier;

/** Sends recovered items to the network, and never needs a free front. */
final class MufflerHatch extends MufflerPartMachine implements IGridConnectedMachine {
    static final int MIN_CORES = 4;
    static final int MAX_CORES = 16;
    /** Integrated Control Cores from UV to OpV. */
    private static final List<Supplier<? extends Item>> CORES = List.of(GTOItems.INTEGRATED_CONTROL_CORE_UV,
            GTOItems.INTEGRATED_CONTROL_CORE_UHV, GTOItems.INTEGRATED_CONTROL_CORE_UEV,
            GTOItems.INTEGRATED_CONTROL_CORE_UIV, GTOItems.INTEGRATED_CONTROL_CORE_UXV,
            GTOItems.INTEGRATED_CONTROL_CORE_OpV);

    @SaveField private final GridNodeHolder holder;
    @SaveField final CustomItemStackHandler muffler = new CustomItemStackHandler(1);
    @SaveField final CustomItemStackHandler cores = new CustomItemStackHandler(1) {
        @Override
        public int getSlotLimit(int slot) {
            return MAX_CORES;
        }
    };
    @SaveField final KeyStorage buffer = new KeyStorage();
    private boolean online;

    MufflerHatch(BlockEntityCreationInfo info) {
        super(info, GTValues.LuV);
        holder = attachTrait(new GridNodeHolder(this));
        muffler.setFilter(stack -> mufflerTier(stack) >= GTValues.LuV);
        cores.setFilter(stack -> coreTier(stack) > 0);
        muffler.setOnContentsChanged(this::setChanged);
        cores.setOnContentsChanged(this::setChanged);
        buffer.setOnContentsChanged(this::setChanged);
    }

    private static int mufflerTier(ItemStack stack) {
        for (var entry : GTMachines.MUFFLER_HATCH) {
            if (entry != null && stack.is(entry.asItem())) return entry.get().getTier();
        }
        return 0;
    }

    private static int coreTier(ItemStack stack) {
        for (int i = 0; i < CORES.size(); i++) if (stack.is(CORES.get(i).get())) return GTValues.UV + i;
        return 0;
    }

    @Override public IManagedGridNode getMainNode() { return holder.getMainNode(); }
    @Override public boolean isOnline() { return online; }
    @Override public void setOnline(boolean value) { online = value; }

    @Override
    public void onLoad() {
        super.onLoad();
        if (!isRemote()) subscribeServerTick(this::deliver);
    }

    @Override
    public void onRotated(Direction oldFacing, Direction newFacing) {
        super.onRotated(oldFacing, newFacing);
        getMainNode().setExposedOnSides(EnumSet.of(newFacing));
    }

    private void deliver() {
        if (buffer.isEmpty() || !shouldSyncME() || !updateMEStatus()) return;
        buffer.insertInventory(getMainNode().getGrid().getStorageService().getInventory(),
                IActionSource.ofMachine(getMainNode()::getNode));
    }

    @Override
    public int getTier() {
        // The slots do not exist yet while the superclass is constructed.
        return muffler == null ? tier : Math.max(tier, mufflerTier(muffler.getStackInSlot(0)));
    }

    /** Ten percent per tier. Matching control cores raise it to ten percent per tier squared. */
    @Override
    public int getRecoveryChance() {
        int inserted = mufflerTier(muffler.getStackInSlot(0));
        int least = (inserted > 0 ? inserted : tier) * 10;
        var core = cores.getStackInSlot(0);
        if (inserted == 0 || coreTier(core) != inserted) return least;
        int most = least * inserted;
        return Math.max(least, least + (most - least) * (core.getCount() - MIN_CORES) / (MAX_CORES - MIN_CORES));
    }

    @Override
    public void recoverItemsTable(ItemStack... items) {
        int chance = getRecoveryChance();
        for (var stack : items) {
            if (stack.isEmpty()) continue;
            int copies = chance / 100 + (GTValues.random().nextInt(100) < chance % 100 ? 1 : 0);
            if (copies == 0) continue;
            buffer.storage.mergeLong(AEItemKey.of(stack), (long) copies * stack.getCount(), Long::sum);
            buffer.onChanged();
        }
    }

    @Override
    public boolean isFrontFaceFree() {
        return true;
    }

    @Override
    public void onMachineDestroyed() {
        super.onMachineDestroyed();
        muffler.dropInventoryInWorld(getLevel(), getBlockPos());
        cores.dropInventoryInWorld(getLevel(), getBlockPos());
        var grid = getMainNode().getGrid();
        if (grid == null) return;
        for (var entry : buffer) {
            grid.getStorageService().getInventory().insert(entry.getKey(), entry.getLongValue(), Actionable.MODULATE,
                    IActionSource.ofMachine(getMainNode()::getNode));
        }
    }

    @Override
    public void buildMainUI(ParentWidget<?> main, PosGuiData data, PanelSyncManager sync, UISettings settings) {
        var chance = new IntSyncValue(this::getRecoveryChance, value -> {});
        sync.syncValue("recovery_chance", chance);
        var column = Flow.column().coverChildren().childPadding(2);
        column.child(Text.dynamic(() -> Component.translatable("gtoceum_core.ae.muffler.chance", chance.getIntValue()))
                .asWidget());
        column.child(Flow.row().coverChildren().childPadding(4)
                .child(new ItemSlot().slot(SyncHandlers.itemSlot(muffler, 0).singletonSlotGroup())
                        .addTooltipLine(Text.lang("gtoceum_core.ae.muffler.slot")))
                .child(new ItemSlot().slot(SyncHandlers.itemSlot(cores, 0).singletonSlotGroup())
                        .addTooltipLine(Text.lang("gtoceum_core.ae.muffler.cores"))));
        ExportBuffer.waitingList(column, sync, this::isOnline, buffer);
        main.child(column);
    }
}
