// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/machine/multiblock/part/ae/MEPullCraftPatternPartMachineV2.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Validate real crafting grids and remainders, reserve EU, and retain undelivered products at the hatch.
package dev.gtoceum.core.ae;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

import appeng.api.config.Actionable;
import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.inventories.InternalInventory;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;
import appeng.blockentity.crafting.IMolecularAssemblerSupportedPattern;
import appeng.core.definitions.AEItems;
import brachy.modularui.api.drawable.Text;
import brachy.modularui.factory.PosGuiData;
import brachy.modularui.screen.UISettings;
import brachy.modularui.value.sync.IntSyncValue;
import brachy.modularui.value.sync.PanelSyncManager;
import brachy.modularui.value.sync.SyncHandlers;
import brachy.modularui.widget.ParentWidget;
import brachy.modularui.widgets.layout.Flow;
import brachy.modularui.widgets.layout.Grid;
import brachy.modularui.widgets.slot.ItemSlot;
import brachy.modularui.widgets.slot.SlotGroup;
import brachy.modularui.widgets.textfield.TextFieldWidget;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.common.mui.GTGuiTextures;
import dev.gtoceum.core.common.machine.multiblock.electric.MolecularAssemblyFactoryMachine;
import net.minecraft.world.item.ItemStack;

public final class FactoryPatternHatch extends CraftPatternHatch {
    private static final int SLOTS = 18;
    private final boolean pull;
    @SaveField private int[] threshold = new int[SLOTS];

    FactoryPatternHatch(BlockEntityCreationInfo info, boolean pull) {
        super(info, SLOTS);
        this.pull = pull;
    }

    @Override public InternalInventory getTerminalPatternInventory() {
        return super.getTerminalPatternInventory().getSubInventory(0, SLOTS);
    }

    @Override public List<IPatternDetails> getAvailablePatterns() {
        return pull ? List.of() : super.getAvailablePatterns();
    }

    @Override public boolean isBusy() { return flushing || space() == 0; }

    void setThreshold(int index, int amount) {
        threshold[index] = Math.max(0, amount);
        setChanged();
    }

    @Override public void buildMainUI(ParentWidget<?> mainWidget, PosGuiData data, PanelSyncManager sync, UISettings settings) {
        int columns = pull ? 3 : 9;
        var group = new SlotGroup("pattern_slots", columns, 0, true);
        var panel = Flow.col().coverChildren();
        if (pull) panel.child(Text.lang("gtoceum_core.factory.threshold").asWidget().marginBottom(4));
        panel.child(new Grid().height(18 * SLOTS / columns).minElementMargin(0, 0)
                .minColWidth(pull ? 54 : 18).minRowHeight(18)
                .gridOfSizeWidth(SLOTS, columns, (x, y, index) -> {
                    var slot = new ItemSlot().slot(SyncHandlers.itemSlot(getPatternInventory(), index)
                            .slotGroup(group).accessibility(true, true).filter(stack -> stack.is(AEItems.CRAFTING_PATTERN.asItem()))
                            .changeListener((i, o, c, init) -> onPatternChange(index)))
                            .background(GTGuiTextures.SLOT, GTGuiTextures.PATTERN_OVERLAY);
                    if (!pull) return slot;
                    return Flow.row().size(54, 18).child(slot)
                            .child(new TextFieldWidget().size(36, 18).setNumbers(0, Integer.MAX_VALUE)
                                    .value(new IntSyncValue(() -> threshold[index], value -> setThreshold(index, value)).allowC2S()));
                }));
        mainWidget.child(panel.center());
    }

    @Override protected void update() {
        super.update();
        if (!pull || getOffsetTimer() % 40 != 0 || !isWorkingEnabled() || !isFormed()
                || !getMainNode().isActive() || !(getControllers().first() instanceof MolecularAssemblyFactoryMachine factory)
                || !factory.isWorkingEnabled()) return;
        var storage = getMainNode().getGrid().getStorageService().getInventory();
        for (int slot = 0; slot < SLOTS && space() >= 9; slot++) {
            if (threshold[slot] == 0) continue;
            var details = PatternDetailsHelper.decodePattern(
                    PatternPreferences.resolve(getGrid(), getPatternInventory().getStackInSlot(slot)), getLevel());
            if (!(details instanceof IMolecularAssemblerSupportedPattern pattern)
                    || !(pattern.getPrimaryOutput().what() instanceof AEItemKey key)) continue;
            long stock = storage.extract(key, Long.MAX_VALUE, Actionable.SIMULATE, actionSource);
            if (stock >= threshold[slot]) continue;
            for (var part : factory.getParts()) {
                if (part instanceof FactoryPatternHatch hatch && hatch.getMainNode().getGrid() == getMainNode().getGrid()) {
                    for (int i = 0; i < hatch.pending.getSlots(); i++) {
                        var stack = hatch.pending.getStackInSlot(i);
                        if (key.equals(AEItemKey.of(stack))) stock += stack.getCount();
                    }
                }
            }
            if (stock < threshold[slot]) restock(factory, pattern, storage);
        }
    }

    /** Quote each crafting input against the stock left after earlier slots, including substitutions. */
    private void restock(MolecularAssemblyFactoryMachine machine, IPatternDetails pattern, MEStorage storage) {
        var inputs = pattern.getInputs();
        var requested = new LinkedHashMap<AEItemKey, Long>();
        var counters = new KeyCounter[inputs.length];
        for (int i = 0; i < inputs.length; i++) {
            var input = inputs[i];
            counters[i] = new KeyCounter();
            long remaining = input.getMultiplier();
            if (remaining < 1 || remaining > 9) return;
            for (var candidate : input.getPossibleInputs()) {
                if (!(candidate.what() instanceof AEItemKey key) || candidate.amount() != 1 || !input.isValid(key, getLevel())) continue;
                long reserved = requested.getOrDefault(key, 0L);
                long available = storage.extract(key, reserved + remaining, Actionable.SIMULATE, actionSource) - reserved;
                if (available <= 0) continue;
                counters[i].add(key, available);
                requested.put(key, reserved + available);
                remaining -= available;
                if (remaining == 0) break;
            }
            if (remaining != 0) return;
        }
        var products = plan(getLevel(), pattern, counters);
        if (products.isEmpty() || products.size() > space() || requested.isEmpty() || requested.size() > space()) return;
        int cost = products.getFirst().getCount();
        if (machine.getEnergyContainer().getEnergyStored() < cost) return;
        var taken = new ArrayList<ItemStack>();
        for (var entry : requested.entrySet()) {
            long amount = storage.extract(entry.getKey(), entry.getValue(), Actionable.MODULATE, actionSource);
            if (amount > 0) taken.add(entry.getKey().toStack((int) amount));
            if (amount != entry.getValue()) {
                store(taken);
                return;
            }
        }
        // A concurrent storage or power change returns every extracted ingredient through the same saved queue.
        store(machine.pay(cost) ? products : taken);
    }
}
