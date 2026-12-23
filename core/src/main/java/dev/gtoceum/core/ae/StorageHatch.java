// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/common/machine/multiblock/part/ae/StorageAccessPartMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use core's drives and disk array for the contents and capacity, and ModularUI. Contents beyond 64 bits stay
// on the drive when another hatch takes it. Reserved amounts are hidden from the network, so that no crafting job
// counts on them.
package dev.gtoceum.core.ae;

import java.util.stream.Collectors;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;
import appeng.api.storage.StorageHelper;
import brachy.modularui.api.drawable.Text;
import brachy.modularui.factory.PosGuiData;
import brachy.modularui.screen.UISettings;
import brachy.modularui.value.sync.BooleanSyncValue;
import brachy.modularui.value.sync.LongSyncValue;
import brachy.modularui.value.sync.PanelSyncManager;
import brachy.modularui.value.sync.SyncHandlers;
import brachy.modularui.widget.ParentWidget;
import brachy.modularui.widgets.ButtonWidget;
import brachy.modularui.widgets.ToggleButton;
import brachy.modularui.widgets.layout.Flow;
import brachy.modularui.widgets.textfield.TextFieldWidget;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.common.machine.owner.MachineOwner;
import com.gregtechceu.gtceu.utils.ExtendedUseOnContext;
import com.gregtechceu.gtceu.utils.FormattingUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;

/** An access hatch for the disk array, with a priority and a way to move the network's other contents here. */
abstract class StorageHatch extends NetworkStorageMachine implements DiskBay.Host {
    @SaveField final DiskBay disk = new DiskBay(this);
    private boolean absorbing;

    StorageHatch(BlockEntityCreationInfo info) {
        super(info, 0);
    }

    @Override public Component storageName() { return getDescription(); }
    @Override public boolean usesArray() { return true; }

    @Override
    public void onLoad() {
        super.onLoad();
        if (!isRemote()) subscribeServerTick(this::update);
    }

    protected void update() {
        if (getOffsetTimer() % 20 == 0) disk.refreshArray();
    }

    /** What the hatch takes in, by its own rules. */
    protected long store(AEKey what, long amount, Actionable mode) {
        return disk.insert(what, amount, mode, source);
    }

    protected long take(AEKey what, long amount, Actionable mode) {
        return disk.extract(what, amount, mode, source);
    }

    @Override
    public long insert(AEKey what, long amount, Actionable mode, IActionSource source) {
        return absorbing ? 0 : store(what, amount, mode);
    }

    @Override
    public long extract(AEKey what, long amount, Actionable mode, IActionSource source) {
        return absorbing ? 0 : take(what, amount, mode);
    }

    @Override
    public void getAvailableStacks(KeyCounter out) {
        if (!absorbing) disk.getAvailableStacks(out);
    }

    /** Moves what the network's other storage holds into this one, as far as it fits. */
    void absorbNetwork() {
        var grid = getMainNode().getGrid();
        if (absorbing || grid == null || !getMainNode().isActive()) return;
        var network = grid.getStorageService().getInventory();
        absorbing = true;
        try {
            var others = new KeyCounter();
            network.getAvailableStacks(others);
            for (var entry : others) {
                var key = entry.getKey();
                if (network.isInfinite(key)) continue;
                long room = store(key, entry.getLongValue(), Actionable.SIMULATE);
                if (room <= 0) continue;
                long taken = network.extract(key, room, Actionable.MODULATE, source);
                if (taken > 0) store(key, taken, Actionable.MODULATE);
            }
        } finally {
            absorbing = false;
        }
    }

    @Override
    public InteractionResult onUseWithItem(ExtendedUseOnContext context) {
        var held = context.getItemInHand();
        if (!held.is(CoreAE.DRIVE.get())) return super.onUseWithItem(context);
        return useDisk(context, held);
    }

    @Override
    public InteractionResult onUse(ExtendedUseOnContext context) {
        if (context.getPlayer().isShiftKeyDown() && context.getPlayer().getMainHandItem().isEmpty())
            return useDisk(context, ItemStack.EMPTY);
        return super.onUse(context);
    }

    private InteractionResult useDisk(ExtendedUseOnContext context, ItemStack held) {
        if (!MachineOwner.canOpenOwnerMachine(context.getPlayer(), this)) return InteractionResult.PASS;
        if (context.getPlayer() instanceof ServerPlayer player) {
            disk.use(player, held);
            setChanged();
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void onMachineDestroyed() {
        super.onMachineDestroyed();
        var drops = new ArrayList<ItemStack>();
        disk.drop(drops);
        for (var stack : drops) net.minecraft.world.level.block.Block.popResource(getLevel(), getBlockPos(), stack);
    }

    protected void addControls(Flow column, PanelSyncManager sync) {
        column.child(priorityRow());
    }

    @Override
    public void buildMainUI(ParentWidget<?> main, PosGuiData data, PanelSyncManager sync, UISettings settings) {
        var used = new LongSyncValue(disk::usedBytes, value -> {});
        var capacity = new LongSyncValue(disk::capacity, value -> {});
        sync.syncValue("used_bytes", used);
        sync.syncValue("capacity_bytes", capacity);
        sync.registerServerSyncedAction("absorb_network", packet -> absorbNetwork());
        var column = Flow.column().coverChildren().childPadding(3).margin(4);
        column.child(Text.dynamic(() -> capacity.getLongValue() == DiskBay.UNLIMITED
                ? Component.translatable("gtoceum_core.ae.storage.unlimited",
                        FormattingUtil.formatNumbers(used.getLongValue()))
                : Component.translatable("gtoceum_core.ae.storage.bytes", FormattingUtil.formatNumbers(used.getLongValue()),
                        FormattingUtil.formatNumbers(capacity.getLongValue()))).asWidget());
        addControls(column, sync);
        column.child(new ButtonWidget<>().size(160, 18).overlay(Text.lang("gtoceum_core.ae.storage.absorb"))
                .addTooltipLine(Text.lang("gtoceum_core.ae.storage.absorb.tooltip"))
                .onMousePressed((context, button) -> {
                    sync.callSyncedAction("absorb_network");
                    return true;
                }));
        main.child(column);
    }

    /** Stores any amount of one resource while the array's capacity is unlimited. */
    static final class Big extends StorageHatch {
        Big(BlockEntityCreationInfo info) {
            super(info);
        }

        @Override
        public boolean unbounded() {
            return true;
        }

        @Override
        protected void addControls(Flow column, PanelSyncManager sync) {
            super.addControls(column, sync);
            var amounts = SyncHandlers.string(() -> disk.beyondLong().entrySet().stream().limit(8)
                    .map(entry -> entry.getKey().getDisplayName().getString() + ": " + entry.getValue())
                    .collect(Collectors.joining("\n")), value -> {});
            sync.syncValue("large_amounts", amounts);
            column.child(Text.dynamic(() -> Component.literal(amounts.getStringValue())).asWidget());
        }
    }

    /** Copies ME IO Port behaviour: one run moves all contents out to the network or in from it. */
    static final class Port extends StorageHatch {
        @SaveField long rate = 1L << 25;
        @SaveField boolean importing;
        @SaveField private boolean running;

        Port(BlockEntityCreationInfo info) {
            super(info);
        }

        void setRunning(boolean value) {
            running = value;
            setChanged();
        }

        boolean isRunning() {
            return running;
        }

        void setImporting(boolean value) {
            importing = value;
            setChanged();
        }

        void setRate(long value) {
            rate = Math.max(1, value);
            setChanged();
        }

        @Override
        public long insert(AEKey what, long amount, Actionable mode, IActionSource source) {
            return running && !importing ? 0 : super.insert(what, amount, mode, source);
        }

        @Override
        public long extract(AEKey what, long amount, Actionable mode, IActionSource source) {
            return running && importing ? 0 : super.extract(what, amount, mode, source);
        }

        @Override
        protected void update() {
            super.update();
            if (running && !transfer()) setRunning(false);
        }

        /** Moves up to the rate, in operations, and reports whether anything moved. */
        private boolean transfer() {
            var grid = getMainNode().getGrid();
            if (grid == null || !getMainNode().isActive() || disk.capacity() == 0) return false;
            var network = grid.getStorageService().getInventory();
            MEStorage from = importing ? network : disk;
            MEStorage to = importing ? disk : network;
            var stacks = new KeyCounter();
            from.getAvailableStacks(stacks);
            long budget = rate;
            boolean moved = false;
            for (var entry : stacks) {
                if (budget <= 0) break;
                var key = entry.getKey();
                long available = entry.getLongValue();
                if (importing) {
                    if (network.isInfinite(key)) continue;
                    available -= disk.stored(key);
                }
                long unit = Math.max(1, key.getAmountPerOperation());
                long most = budget > Long.MAX_VALUE / unit ? Long.MAX_VALUE : budget * unit;
                long amount = to.insert(key, Math.min(available, most), Actionable.SIMULATE, source);
                if (amount <= 0) continue;
                long taken = from.extract(key, amount, Actionable.MODULATE, source);
                if (taken <= 0) continue;
                long inserted = StorageHelper.poweredInsert(grid.getEnergyService(), to, key, taken, source);
                if (inserted < taken) giveBack(network, key, taken - inserted);
                if (inserted > 0) {
                    moved = true;
                    budget -= Math.max(1, inserted / unit);
                }
            }
            return moved;
        }

        private void giveBack(MEStorage network, AEKey key, long amount) {
            // The other side is the last resort, because the source can refuse what it just gave.
            long returned = importing ? network.insert(key, amount, Actionable.MODULATE, source) : 0;
            if (returned < amount) disk.restore(key, amount - returned);
        }

        @Override
        protected void addControls(Flow column, PanelSyncManager sync) {
            column.child(Flow.row().coverChildren().childPadding(4)
                    .child(Text.lang("gtoceum_core.ae.storage.rate").asWidget())
                    .child(new TextFieldWidget().size(100, 16).setNumbersLong(() -> 1, () -> Long.MAX_VALUE)
                            .value(SyncHandlers.longNumber(() -> rate, this::setRate).allowC2S())));
            column.child(Flow.row().coverChildren().childPadding(4)
                    .child(new ToggleButton().size(78, 18)
                            .value(new BooleanSyncValue(() -> importing, this::setImporting).allowC2S())
                            .overlay(true, Text.lang("gtoceum_core.ae.storage.import"))
                            .overlay(false, Text.lang("gtoceum_core.ae.storage.export")))
                    .child(new ToggleButton().size(78, 18)
                            .value(new BooleanSyncValue(this::isRunning, this::setRunning).allowC2S())
                            .overlay(true, Text.lang("gtoceum_core.ae.storage.running"))
                            .overlay(false, Text.lang("gtoceum_core.ae.storage.stopped"))));
        }
    }

    /** Limits how much of a resource it takes in, and holds a reserve back from the network. */
    static final class Configurable extends StorageHatch {
        @SaveField final KeyTable inputs = new KeyTable(81, this::setChanged);
        @SaveField final KeyTable outputs = new KeyTable(81, this::setChanged);
        @SaveField boolean limitInput;
        @SaveField boolean limitOutput;

        Configurable(BlockEntityCreationInfo info) {
            super(info);
        }

        void setLimitInput(boolean value) {
            limitInput = value;
            setChanged();
        }

        void setLimitOutput(boolean value) {
            limitOutput = value;
            setChanged();
        }

        @Override
        protected long store(AEKey what, long amount, Actionable mode) {
            if (limitInput && inputs.contains(what)) {
                amount = Math.min(amount, inputs.amount(what, 0) - disk.stored(what));
            }
            return super.store(what, amount, mode);
        }

        @Override
        protected long take(AEKey what, long amount, Actionable mode) {
            if (limitOutput) amount = Math.min(amount, disk.stored(what) - outputs.amount(what, 0));
            return super.take(what, amount, mode);
        }

        @Override
        public void getAvailableStacks(KeyCounter out) {
            if (!limitOutput || outputs.isEmpty()) {
                super.getAvailableStacks(out);
                return;
            }
            var stored = new KeyCounter();
            super.getAvailableStacks(stored);
            for (var entry : stored) {
                long free = entry.getLongValue() - outputs.amount(entry.getKey(), 0);
                if (free > 0) out.add(entry.getKey(), free);
            }
        }

        @Override
        protected void addControls(Flow column, PanelSyncManager sync) {
            super.addControls(column, sync);
            table(column, sync, "input", inputs, new BooleanSyncValue(() -> limitInput, this::setLimitInput));
            table(column, sync, "output", outputs, new BooleanSyncValue(() -> limitOutput, this::setLimitOutput));
        }

        private static void table(Flow column, PanelSyncManager sync, String name, KeyTable table, BooleanSyncValue on) {
            String key = "gtoceum_core.ae.storage.limit." + name;
            column.child(new ToggleButton().size(160, 18).value(on.allowC2S())
                    .overlay(true, Text.lang(key + ".on")).overlay(false, Text.lang(key + ".off"))
                    .addTooltipLine(Text.lang(key + ".tooltip")));
            column.child(Flow.row().coverChildren().childPadding(4)
                    .child(table.button(sync, name, key + ".table", false, true))
                    .child(table.button(sync, name, key + ".table", true, true)));
        }
    }
}
