// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/common/machine/multiblock/part/ae/MEInputBufferPartMachineV2.java and
// src/main/java/com/gtocore/common/machine/multiblock/part/ae/widget/MEInputBufferPartMachineUI.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Build on GregTech Modern 8's ME bus, slot lists and ModularUI. Unconsumed inputs only meet ingredients
// that the recipe keeps. A circuit in the pattern sets the slot's circuit, and is never requested. The recipe cache
// is left out.
package dev.gtoceum.core.ae;

import dev.gtoceum.core.api.machine.multiblock.SyncedText;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import appeng.api.config.Actionable;
import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.crafting.pattern.AEProcessingPattern;
import brachy.modularui.api.drawable.Text;
import brachy.modularui.api.widget.IWidget;
import brachy.modularui.factory.PosGuiData;
import brachy.modularui.screen.UISettings;
import brachy.modularui.value.sync.BooleanSyncValue;
import brachy.modularui.value.sync.IntSyncValue;
import brachy.modularui.value.sync.LongSyncValue;
import brachy.modularui.value.sync.PanelSyncManager;
import brachy.modularui.value.sync.SyncHandlers;
import brachy.modularui.widget.ParentWidget;
import brachy.modularui.widgets.ButtonWidget;
import brachy.modularui.widgets.ListWidget;
import brachy.modularui.widgets.ToggleButton;
import brachy.modularui.widgets.layout.Flow;
import brachy.modularui.widgets.slot.ItemSlot;
import brachy.modularui.widgets.slot.SlotGroup;
import brachy.modularui.widgets.textfield.TextFieldWidget;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeHandlerList;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableFluidTank;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableItemStackHandler;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.sync_system.INBTSerializable;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.api.transfer.item.CustomItemStackHandler;
import com.gregtechceu.gtceu.common.item.behavior.IntCircuitBehaviour;
import com.gregtechceu.gtceu.common.mui.GTGuiTextures;
import com.gregtechceu.gtceu.common.mui.GTMuiMachineUtil;
import com.gregtechceu.gtceu.common.mui.widgets.PopupPanel;
import com.gregtechceu.gtceu.integration.ae2.machine.MEBusPartMachine;
import com.gregtechceu.gtceu.integration.ae2.slot.ExportOnlyAEFluidList;
import com.gregtechceu.gtceu.integration.ae2.slot.ExportOnlyAEItemList;
import com.gregtechceu.gtceu.integration.ae2.slot.ExportOnlyAESlot;
import com.gregtechceu.gtceu.utils.FormattingUtil;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

/** Keeps the ingredients of up to nine processing patterns in stock. It offers no crafting to the network itself. */
final class InputBuffer extends MEBusPartMachine implements ICraftingProvider {
    static final int PATTERNS = 9;
    static final int CONFIG_SLOTS = 18;
    private static final int INTERVAL = 40;
    static final int EMPTY = 0, RESTOCKING = 1, STOPPED = 2;

    @SaveField final CustomItemStackHandler patterns = new CustomItemStackHandler(PATTERNS) {
        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }
    };
    @SaveField final Slot[] slots = new Slot[PATTERNS];
    @SaveField final CraftingRequests requests;
    private final List<RecipeHandlerList> handlers;

    InputBuffer(BlockEntityCreationInfo info) {
        // The superclass inventory is unused.
        super(info, IO.IN, new NotifiableItemStackHandler(0, IO.IN, IO.NONE));
        circuitSlot.setEnabled(false);
        for (int i = 0; i < PATTERNS; i++) slots[i] = new Slot(i);
        handlers = Arrays.stream(slots).map(slot -> {
            var list = RecipeHandlerList.of(IO.IN, getPaintingColor(), List.of(slot.kept, slot.keptFluids, slot.circuit,
                    slot.items, slot.fluids));
            list.setDistinct(true);
            return list;
        }).toList();
        patterns.setFilter(stack -> PatternDetailsHelper.isEncodedPattern(stack));
        patterns.setOnContentsChanged(this::readPatterns);
        requests = new CraftingRequests(getMainNode(), actionSource, PATTERNS, 2 * CONFIG_SLOTS, this::setChanged);
        getMainNode().addService(ICraftingProvider.class, this);
    }

    /** A tank whose contents meet ingredients that the recipe checks but keeps. */
    private static final class KeptFluids extends NotifiableFluidTank {
        KeptFluids() {
            super(9, 64_000, IO.IN, IO.NONE);
        }

        @Override
        public List<SizedFluidIngredient> handleRecipeInner(IO io, GTRecipe recipe, List<SizedFluidIngredient> left,
                boolean simulate) {
            if (!simulate || io != IO.IN || recipe == null) return left;
            var kept = new ArrayList<SizedFluidIngredient>();
            var rest = new ArrayList<>(left);
            for (var input : recipe.getInputContents(FluidRecipeCapability.CAP)) {
                if (input.chance() == 0 && input.content() instanceof SizedFluidIngredient fluid && rest.remove(fluid)) {
                    kept.add(fluid);
                }
            }
            if (kept.isEmpty()) return left;
            var missing = super.handleRecipeInner(io, recipe, kept, true);
            if (missing != null) rest.addAll(missing);
            return rest;
        }
    }

    final class Slot implements INBTSerializable<CompoundTag> {
        private final int index;
        final NotifiableItemStackHandler kept = attachTrait(new PatternHatches.Catalysts());
        final NotifiableFluidTank keptFluids = attachTrait(new KeptFluids());
        final NotifiableItemStackHandler circuit = attachTrait(new NotifiableItemStackHandler(1, IO.IN, IO.NONE));
        final ExportOnlyAEItemList items = attachTrait(new ExportOnlyAEItemList(CONFIG_SLOTS));
        final ExportOnlyAEFluidList fluids = attachTrait(new ExportOnlyAEFluidList(InputBuffer.this, CONFIG_SLOTS));

        /** The network's stock of the product below which the slot restocks, or -1 to always restock. */
        long threshold = -1;
        long multiplier = 1;
        boolean emitter;
        boolean craft;
        private ItemStack read = ItemStack.EMPTY;
        private AEKey product;
        private boolean stopped;

        private Slot(int index) {
            this.index = index;
        }

        private Stream<ExportOnlyAESlot> stocks() {
            return Stream.concat(Arrays.stream(items.getInventory()), Arrays.stream(fluids.getInventory()));
        }

        int state() {
            return product == null ? EMPTY : stopped ? STOPPED : RESTOCKING;
        }

        void setCircuit(int value) {
            circuit.storage.setStackInSlot(0, value > 0
                    ? IntCircuitBehaviour.stack(Math.min(value, IntCircuitBehaviour.CIRCUIT_MAX)) : ItemStack.EMPTY);
            setChanged();
        }

        int circuit() {
            var stack = circuit.storage.getStackInSlot(0);
            return stack.isEmpty() ? 0 : IntCircuitBehaviour.getCircuitConfiguration(stack);
        }

        void setThreshold(long value) {
            threshold = Math.max(-1, value);
            setChanged();
        }

        void setMultiplier(long value) {
            multiplier = Math.max(1, value);
            configure();
            setChanged();
        }

        void setEmitter(boolean value) {
            emitter = value;
            setChanged();
            ICraftingProvider.requestUpdate(getMainNode());
        }

        void setCraft(boolean value) {
            craft = value;
            setChanged();
        }

        private AEProcessingPattern pattern() {
            return PatternDetailsHelper.decodePattern(patterns.getStackInSlot(index), getLevel())
                    instanceof AEProcessingPattern pattern ? pattern : null;
        }

        private void readPattern(boolean loading) {
            var stack = patterns.getStackInSlot(index);
            if (!loading && ItemStack.matches(read, stack)) return;
            read = stack.copy();
            var pattern = pattern();
            product = pattern == null ? null : pattern.getPrimaryOutput().what();
            stopped = false;
            if (!loading) {
                requests.cancel(index);
                if (pattern != null) for (var input : pattern.getSparseInputs()) {
                    if (input != null && isCircuit(input.what())) {
                        setCircuit(IntCircuitBehaviour.getCircuitConfiguration(((AEItemKey) input.what()).toStack()));
                    }
                }
            }
            configure();
        }

        private static boolean isCircuit(AEKey key) {
            return key instanceof AEItemKey item && IntCircuitBehaviour.isIntegratedCircuit(item.toStack());
        }

        /** Asks for the pattern's inputs, or for nothing while the slot is stopped. */
        private void configure() {
            stocks().forEach(slot -> slot.setConfig(null));
            var pattern = stopped || getLevel() == null ? null : pattern();
            if (pattern == null) return;
            int item = 0, fluid = 0;
            for (var input : pattern.getSparseInputs()) {
                if (input == null || isCircuit(input.what())) continue;
                long amount = input.amount() > Long.MAX_VALUE / multiplier ? Long.MAX_VALUE : input.amount() * multiplier;
                var wanted = new GenericStack(input.what(), amount);
                if (input.what() instanceof AEItemKey && item < CONFIG_SLOTS) items.getInventory()[item++].setConfig(wanted);
                else if (input.what() instanceof AEFluidKey && fluid < CONFIG_SLOTS)
                    fluids.getInventory()[fluid++].setConfig(wanted);
            }
        }

        private boolean wanted(IGrid grid) {
            if (product == null) return false;
            if (emitter) return grid.getCraftingService().isRequesting(product);
            return threshold < 0 || grid.getStorageService().getCachedInventory().get(product) < threshold;
        }

        private void sync(IGrid grid) {
            boolean stop = !wanted(grid);
            if (stop != stopped) {
                stopped = stop;
                configure();
            }
            var network = grid.getStorageService().getInventory();
            int next = 0;
            for (var slot : (Iterable<ExportOnlyAESlot>) stocks()::iterator) {
                int request = next++;
                var excess = slot.exceedStack();
                if (excess != null) {
                    add(slot, excess.what(), -network.insert(excess.what(), excess.amount(), Actionable.MODULATE, actionSource));
                }
                var missing = slot.requestStack();
                if (missing == null || missing.amount() <= 0) continue;
                long taken = network.extract(missing.what(), missing.amount(), Actionable.MODULATE, actionSource);
                add(slot, missing.what(), taken);
                if (craft && taken < missing.amount())
                    requests.request(index, request, missing.what(), missing.amount() - taken, getLevel());
            }
        }

        private void add(ExportOnlyAESlot slot, AEKey what, long amount) {
            if (amount == 0) return;
            long stored = (slot.getStock() == null ? 0 : slot.getStock().amount()) + amount;
            slot.setStock(stored > 0 ? new GenericStack(what, stored) : null);
            slot.getOnContentsChanged().run();
            setChanged();
        }

        private void refund(IGrid grid) {
            stocks().forEach(slot -> {
                var stock = slot.getStock();
                if (stock != null) add(slot, stock.what(), -grid.getStorageService().getInventory()
                        .insert(stock.what(), stock.amount(), Actionable.MODULATE, actionSource));
            });
        }

        private Component describe() {
            var lines = stocks().filter(slot -> slot.getConfig() != null || slot.getStock() != null).map(slot -> {
                var config = slot.getConfig();
                var stock = slot.getStock();
                var what = config != null ? config.what() : stock.what();
                return Component.translatable("gtceu.universal.label", what.getDisplayName(),
                        FormattingUtil.formatNumbers(stock == null ? 0 : stock.amount()) + " / "
                                + FormattingUtil.formatNumbers(config == null ? 0 : config.amount())
                                + (what instanceof AEFluidKey ? " mB" : ""));
            }).toList();
            return ComponentUtils.formatList(lines, Component.literal("\n"));
        }

        @Override
        public CompoundTag serializeNBT(HolderLookup.Provider provider) {
            var tag = new CompoundTag();
            tag.put("kept", kept.storage.serializeNBT(provider));
            var tanks = new ListTag();
            for (var tank : keptFluids.getStorages()) tanks.add(tank.serializeNBT(provider));
            tag.put("kept_fluids", tanks);
            tag.putInt("circuit", circuit());
            var stock = new ListTag();
            stocks().forEach(slot -> stock.add(slot.serializeNBT(provider)));
            tag.put("stock", stock);
            tag.putLong("threshold", threshold);
            tag.putLong("multiplier", multiplier);
            tag.putBoolean("emitter", emitter);
            tag.putBoolean("craft", craft);
            return tag;
        }

        @Override
        public void deserializeNBT(HolderLookup.Provider provider, CompoundTag tag) {
            kept.storage.deserializeNBT(provider, tag.getCompoundOrEmpty("kept"));
            var tanks = tag.getListOrEmpty("kept_fluids");
            for (int i = 0; i < Math.min(tanks.size(), keptFluids.getStorages().length); i++) {
                keptFluids.getStorages()[i].deserializeNBT(provider, tanks.getCompoundOrEmpty(i));
            }
            setCircuit(tag.getIntOr("circuit", 0));
            var stock = tag.getListOrEmpty("stock");
            var all = stocks().toList();
            for (int i = 0; i < Math.min(stock.size(), all.size()); i++) {
                all.get(i).deserializeNBT(provider, stock.getCompoundOrEmpty(i));
            }
            threshold = tag.getLongOr("threshold", -1);
            multiplier = Math.max(1, tag.getLongOr("multiplier", 1));
            emitter = tag.getBooleanOr("emitter", false);
            craft = tag.getBooleanOr("craft", false);
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (!isRemote()) for (var slot : slots) slot.readPattern(true);
    }

    private void readPatterns() {
        setChanged();
        if (isRemote() || getLevel() == null) return;
        for (var slot : slots) slot.readPattern(false);
        ICraftingProvider.requestUpdate(getMainNode());
    }

    @Override
    public List<RecipeHandlerList> getRecipeHandlers() {
        for (var list : handlers) list.setColor(getPaintingColor());
        return handlers;
    }

    @Override
    public void onPaintingColorChanged(int color) {
        super.onPaintingColorChanged(color);
        for (var list : handlers) list.setColor(color, true);
    }

    @Override
    protected void autoIO() {
        if (getOffsetTimer() % INTERVAL == 0) syncNow();
    }

    void syncNow() {
        if (!isWorkingEnabled() || !updateMEStatus()) return;
        var grid = getMainNode().getGrid();
        if (grid != null) for (var slot : slots) slot.sync(grid);
    }

    @Override
    public void onMachineDestroyed() {
        super.onMachineDestroyed();
        requests.cancel();
        var grid = getMainNode().getGrid();
        for (var slot : slots) {
            if (grid != null) slot.refund(grid);
            slot.kept.storage.dropInventoryInWorld(getLevel(), getBlockPos());
        }
        patterns.dropInventoryInWorld(getLevel(), getBlockPos());
    }

    @Override public List<IPatternDetails> getAvailablePatterns() { return List.of(); }
    @Override public boolean pushPattern(IPatternDetails pattern, KeyCounter[] inputs) { return false; }
    @Override public boolean isBusy() { return true; }

    /** Lets the network plan with products that this buffer's machine makes on request. */
    @Override
    public Set<AEKey> getEmitableItems() {
        var products = new HashSet<AEKey>();
        for (var slot : slots) if (slot.emitter && slot.product != null) products.add(slot.product);
        return products;
    }

    @Override
    public void buildMainUI(ParentWidget<?> main, PosGuiData data, PanelSyncManager sync, UISettings settings) {
        var online = new BooleanSyncValue(this::isOnline, value -> {});
        sync.syncValue("is_online", online);
        sync.registerSlotGroup(new SlotGroup("input_patterns", PATTERNS));
        var top = Flow.row().coverChildren();
        var bottom = Flow.row().coverChildren();
        for (int i = 0; i < PATTERNS; i++) {
            var slot = slots[i];
            top.child(new ItemSlot().slot(SyncHandlers.itemSlot(patterns, i).slotGroup("input_patterns"))
                    .background(GTGuiTextures.SLOT, GTGuiTextures.PATTERN_OVERLAY));
            var state = new IntSyncValue(slot::state, value -> {});
            sync.syncValue("slot_state", i, state);
            var popup = sync.syncedPanel("input_slot_" + i, true, (manager, handler) -> settings(manager, slot));
            bottom.child(new ButtonWidget<>().size(18, 14)
                    .overlay(Text.dynamic(() -> Component.literal(switch (state.getIntValue()) {
                        case RESTOCKING -> "+";
                        case STOPPED -> "-";
                        default -> "…";
                    })))
                    .tooltipDynamic(tooltip -> tooltip.addLine(Text.lang("gtoceum_core.ae.input_buffer.state."
                            + state.getIntValue())).addLine(Text.lang("gtoceum_core.ae.input_buffer.configure")))
                    .onMousePressed((context, button) -> {
                        popup.openPanel();
                        return true;
                    }));
        }
        main.child(Flow.column().coverChildren().childPadding(2).margin(4)
                .child(Text.dynamic(() -> Component.translatable(online.getBoolValue()
                        ? "gtceu.gui.me_network.online" : "gtceu.gui.me_network.offline")).asWidget())
                .child(top).child(bottom));
    }

    private static brachy.modularui.screen.ModularPanel<?> settings(PanelSyncManager sync, Slot slot) {
        sync.registerSlotGroup(new SlotGroup("kept_items", 9));

        var kept = Flow.row().coverChildren();
        for (int i = 0; i < 9; i++) {
            kept.child(new ItemSlot().slot(SyncHandlers.itemSlot(slot.kept.storage, i).slotGroup("kept_items")));
        }
        String key = "gtoceum_core.ae.input_buffer.";
        var list = new ListWidget<>().size(170, 190);
        list.child(Text.lang(key + "kept").asWidget());
        list.child(kept);
        list.child(GTMuiMachineUtil.createSlotGroupFromInventory(sync, slot.keptFluids, "kept_fluids", 9, 'F', "FFFFFFFFF"));
        list.child(field(key + "circuit", new TextFieldWidget().size(60, 14).setNumbers(0, IntCircuitBehaviour.CIRCUIT_MAX)
                .value(new IntSyncValue(slot::circuit, slot::setCircuit).allowC2S())));
        list.child(field(key + "multiplier", new TextFieldWidget().size(60, 14).setNumbersLong(() -> 1, () -> Long.MAX_VALUE)
                .value(new LongSyncValue(() -> slot.multiplier, slot::setMultiplier).allowC2S())));
        list.child(field(key + "threshold", new TextFieldWidget().size(60, 14).setNumbersLong(() -> -1, () -> Long.MAX_VALUE)
                .value(new LongSyncValue(() -> slot.threshold, slot::setThreshold).allowC2S())));
        list.child(toggle(key + "emitter", new BooleanSyncValue(() -> slot.emitter, slot::setEmitter)));
        list.child(toggle(key + "craft", new BooleanSyncValue(() -> slot.craft, slot::setCraft)));
        list.child(Text.lang(key + "stock").asWidget());
        list.child(SyncedText.line(sync, "stock", slot::describe));
        return PopupPanel.createPopupPanel("input_slot_panel_" + slot.index, 182, 204).child(list.margin(6));
    }

    private static IWidget field(String key, TextFieldWidget field) {
        return Flow.row().size(162, 16).childPadding(4)
                .child(field).child(Text.lang(key).asWidget().addTooltipLine(Text.lang(key + ".tooltip")));
    }

    private static IWidget toggle(String key, BooleanSyncValue value) {
        return new ToggleButton().size(162, 16).value(value.allowC2S())
                .overlay(true, Text.lang(key + ".on")).overlay(false, Text.lang(key + ".off"))
                .addTooltipLine(Text.lang(key + ".tooltip"));
    }
}
