// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/common/machine/multiblock/part/ae/METagFilterInput.java and
// src/main/java/com/gtocore/api/machine/ITagFilterMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: One saved object holds both tag expressions and the kept amount. GregTech Modern's tag expressions replace
// ExtendedAE's, and the settings open in a ModularUI window. The tag lookup slots are left out.
package dev.gtoceum.core.ae;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.PriorityQueue;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.networking.storage.IStorageService;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import brachy.modularui.api.IPanelHandler;
import brachy.modularui.api.drawable.Text;
import brachy.modularui.drawable.ItemDrawable;
import brachy.modularui.screen.RichTooltip;
import brachy.modularui.value.sync.PanelSyncManager;
import brachy.modularui.value.sync.SyncHandlers;
import brachy.modularui.widgets.ButtonWidget;
import brachy.modularui.widgets.layout.Flow;
import brachy.modularui.widgets.textfield.TextFieldWidget;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.mui.MachineUIPanelBuilder;
import com.gregtechceu.gtceu.api.sync_system.INBTSerializable;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.mui.widgets.PopupPanel;
import com.gregtechceu.gtceu.integration.ae2.machine.feature.multiblock.IMEStockingPart;
import com.gregtechceu.gtceu.integration.ae2.slot.ExportOnlyAESlot;
import com.gregtechceu.gtceu.utils.TagExprFilter;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;

/** Selects network contents by tag. Without a whitelist it selects nothing. */
final class TagSelection implements INBTSerializable<CompoundTag> {
    /** Raised when the tags are reloaded, so that remembered matches are dropped. */
    static int tagGeneration;

    private final Runnable changed;
    private final long maxAmount;
    private String white = "";
    private String black = "";
    private long amount;
    private TagExprFilter.TagExprParser.MatchExpr whiteExpression;
    private TagExprFilter.TagExprParser.MatchExpr blackExpression;
    private final Map<Object, Boolean> matches = new HashMap<>();
    private int generation;

    TagSelection(Runnable changed, long amount, long maxAmount) {
        this.changed = changed;
        this.amount = amount;
        this.maxAmount = maxAmount;
    }

    String white() { return white; }
    String black() { return black; }
    long amount() { return amount; }

    void set(String white, String black) {
        this.white = white;
        this.black = black;
        parse();
        changed.run();
    }

    void setAmount(long value) {
        amount = Math.clamp(value, 1, maxAmount);
        changed.run();
    }

    private void parse() {
        whiteExpression = white.isBlank() ? null : TagExprFilter.parseExpression(white);
        blackExpression = black.isBlank() ? null : TagExprFilter.parseExpression(black);
        matches.clear();
    }

    boolean test(AEKey key) {
        if (whiteExpression == null) return false;
        if (generation != tagGeneration) {
            generation = tagGeneration;
            matches.clear();
        }
        return matches.computeIfAbsent(key.getPrimaryKey(), ignored -> matches(whiteExpression, key)
                && !matches(blackExpression, key));
    }

    private static boolean matches(TagExprFilter.TagExprParser.MatchExpr expression, AEKey key) {
        if (key instanceof AEItemKey item) return TagExprFilter.tagsMatch(expression, item.toStack());
        return key instanceof AEFluidKey fluid && TagExprFilter.tagsMatch(expression, fluid.toStack(1));
    }

    /**
     * Fills free slots with the most abundant matching resources. A selected resource keeps its slot until both the
     * slot and the network run out of it.
     */
    void configure(ExportOnlyAESlot[] slots, Class<? extends AEKey> type, IStorageService storage, IActionSource source) {
        var network = storage.getCachedInventory();
        int free = 0;
        for (var slot : slots) {
            var config = slot.getConfig();
            var stock = slot.getStock();
            if (config == null) {
                if (stock == null) free++;
            } else if (!test(config.what())) {
                if (stock == null || storage.getInventory().insert(stock.what(), stock.amount(), Actionable.SIMULATE,
                        source) > 0) {
                    slot.setConfig(null);
                    if (stock == null) free++;
                }
            } else if (stock == null && network.get(config.what()) <= 0) {
                slot.setConfig(null);
                free++;
            } else if (config.amount() != amount) {
                slot.setConfig(new GenericStack(config.what(), amount));
            }
        }
        if (free == 0 || whiteExpression == null) return;
        var best = new PriorityQueue<GenericStack>(free, Comparator.comparingLong(GenericStack::amount));
        for (var entry : network) {
            long stored = entry.getLongValue();
            var what = entry.getKey();
            if (stored <= 0 || !type.isInstance(what)) continue;
            boolean full = best.size() >= free;
            if (full && best.peek().amount() >= stored || !test(what) || configured(slots, what)) continue;
            if (full) best.poll();
            best.offer(new GenericStack(what, stored));
        }
        var picked = new AEKey[best.size()];
        for (int i = picked.length - 1; i >= 0; i--) picked[i] = best.poll().what();
        int next = 0;
        for (var slot : slots) {
            if (next == picked.length) break;
            if (slot.getConfig() == null && slot.getStock() == null) {
                slot.setConfig(new GenericStack(picked[next++], amount));
            }
        }
    }

    private static boolean configured(ExportOnlyAESlot[] slots, AEKey what) {
        for (var slot : slots) {
            if (slot.getConfig() != null && slot.getConfig().what().equals(what)) return true;
        }
        return false;
    }

    @Override
    public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        var tag = new CompoundTag();
        tag.putString("white", white);
        tag.putString("black", black);
        tag.putLong("amount", amount);
        return tag;
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider provider, CompoundTag tag) {
        white = tag.getStringOr("white", "");
        black = tag.getStringOr("black", "");
        amount = Math.clamp(tag.getLongOr("amount", amount), 1, maxAmount);
        parse();
    }

    /** Adds a button that opens the tag settings. Stocking parts select everything, so they have no amount to keep. */
    MachineUIPanelBuilder panel(MetaMachine machine, PanelSyncManager sync, IMEStockingPart stocking) {
        IPanelHandler popup = sync.syncedPanel("tag_filter", true, (manager, handler) -> {
            var column = Flow.col().coverChildren().childPadding(2)
                    .child(Text.lang("gtoceum_core.ae.tag_filter.white").asWidget())
                    .child(expression().value(SyncHandlers.string(() -> white, value -> set(value, black)).allowC2S()))
                    .child(Text.lang("gtoceum_core.ae.tag_filter.black").asWidget())
                    .child(expression().value(SyncHandlers.string(() -> black, value -> set(white, value)).allowC2S()));
            if (stocking == null) {
                column.child(Text.lang("gtoceum_core.ae.tag_filter.amount").asWidget())
                        .child(new TextFieldWidget().size(150, 16).setNumbersLong(() -> 1, () -> maxAmount)
                                .value(SyncHandlers.longNumber(() -> amount, this::setAmount).allowC2S()));
            } else {
                column.child(Text.lang("gtceu.gui.me_network.min_stack_size").asWidget())
                        .child(new TextFieldWidget().size(150, 16).setNumbers(1, Integer.MAX_VALUE)
                                .value(SyncHandlers.intNumber(stocking::getMinStackSize, stocking::setMinStackSize)
                                        .allowC2S()))
                        .child(Text.lang("gtceu.gui.me_network.ticks_per_cycle").asWidget())
                        .child(new TextFieldWidget().size(150, 16).setNumbers(1, 200)
                                .value(SyncHandlers.intNumber(stocking::getTicksPerCycle, stocking::setTicksPerCycle)
                                        .allowC2S()));
            }
            return PopupPanel.createPopupPanel("tag_filter_panel", 170, stocking == null ? 105 : 135)
                    .child(column.margin(6));
        });
        return MachineUIPanelBuilder.panelBuilder(machine).leftConfigurators(flow -> flow.child(new ButtonWidget<>()
                .size(18)
                .onMousePressed((context, button) -> {
                    popup.openPanel();
                    return true;
                })
                .overlay(new ItemDrawable(GTItems.TAG_FILTER.asItem()))
                .tooltip(new RichTooltip().addLine(Text.lang("gtoceum_core.ae.tag_filter"))
                        .addLine(Text.lang("gtoceum_core.ae.tag_filter.syntax")))));
    }

    private static TextFieldWidget expression() {
        return new TextFieldWidget().size(150, 16).setMaxLength(1024).setValidator(TagExprFilter::tagInputValidator);
    }
}
