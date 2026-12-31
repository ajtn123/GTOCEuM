// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/common/machine/multiblock/part/ae/MEDualOutputPartMachineV2.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Build on GregTech Modern 8's ME bus. One buffer holds items and fluids until the network takes them.
package dev.gtoceum.core.ae;

import java.util.List;

import appeng.api.config.Actionable;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import brachy.modularui.api.drawable.Text;
import brachy.modularui.factory.PosGuiData;
import brachy.modularui.screen.UISettings;
import brachy.modularui.value.sync.BooleanSyncValue;
import brachy.modularui.value.sync.DynamicLinkedSyncHandler;
import brachy.modularui.value.sync.PanelSyncManager;
import brachy.modularui.widget.ParentWidget;
import brachy.modularui.widget.scroll.VerticalScrollData;
import brachy.modularui.widgets.dynamic.DynamicWidget;
import brachy.modularui.widgets.layout.Flow;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableFluidTank;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableItemStackHandler;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.ingredient.IntProviderFluidIngredient;
import com.gregtechceu.gtceu.api.recipe.ingredient.IntProviderIngredient;
import com.gregtechceu.gtceu.api.recipe.ingredient.SizedIngredientExtensions;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.integration.ae2.gui.AEKeyStorageSyncHandler;
import com.gregtechceu.gtceu.integration.ae2.gui.AEStackDisplayWidget;
import com.gregtechceu.gtceu.integration.ae2.gui.ScrollPreservingGrid;
import com.gregtechceu.gtceu.integration.ae2.machine.MEBusPartMachine;
import com.gregtechceu.gtceu.integration.ae2.utils.KeyStorage;
import com.gregtechceu.gtceu.utils.FormattingUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

/** Accepts any number of item and fluid products, and sends them to the network. */
final class ExportBuffer extends MEBusPartMachine {
    @SaveField final KeyStorage buffer;

    ExportBuffer(BlockEntityCreationInfo info) {
        this(info, new KeyStorage());
    }

    private ExportBuffer(BlockEntityCreationInfo info, KeyStorage buffer) {
        super(info, IO.OUT, new Items(buffer));
        this.buffer = buffer;
        attachTrait(new Fluids(buffer));
        buffer.setOnContentsChanged(() -> {
            setChanged();
            updateInventorySubscription();
        });
    }

    /** Returns the amount that did not fit. */
    private static long add(KeyStorage buffer, AEKey key, long amount, boolean simulate) {
        long stored = buffer.storage.getOrDefault(key, 0);
        long added = Math.min(Long.MAX_VALUE - stored, amount);
        if (added > 0 && !simulate) {
            buffer.storage.put(key, stored + added);
            buffer.onChanged();
        }
        return amount - added;
    }

    @Override
    protected boolean shouldSubscribe() {
        return super.shouldSubscribe() && !buffer.isEmpty();
    }

    @Override
    public void autoIO() {
        if (!shouldSyncME() || !updateMEStatus()) return;
        var grid = getMainNode().getGrid();
        if (grid != null) buffer.insertInventory(grid.getStorageService().getInventory(), actionSource);
        updateInventorySubscription();
    }

    @Override
    public void onMachineDestroyed() {
        var grid = getMainNode().getGrid();
        if (grid == null) return;
        for (var entry : buffer) {
            grid.getStorageService().getInventory().insert(entry.getKey(), entry.getLongValue(), Actionable.MODULATE,
                    actionSource);
        }
    }

    @Override
    public void buildMainUI(ParentWidget<?> main, PosGuiData data, PanelSyncManager sync, UISettings settings) {
        waitingList(main, sync, this::isOnline, buffer);
    }

    /** Such as "1,024 × Iron Ingot" or "4,000 mB Water" */
    static Component amount(AEKey key, Number amount) {
        return Component.translatable("gtoceum_core.chamber." + (key instanceof AEFluidKey ? "fluid" : "items"),
                FormattingUtil.formatNumbers(amount), key.getDisplayName());
    }

    /** The network state and the products that wait for the network. */
    static void waitingList(ParentWidget<?> main, PanelSyncManager sync, java.util.function.BooleanSupplier online,
            KeyStorage buffer) {
        var status = new BooleanSyncValue(online, value -> {});
        sync.syncValue("is_online", status);
        var waiting = new AEKeyStorageSyncHandler(buffer);
        sync.syncValue("ae_output_display", waiting);
        int[] scroll = { 0 };
        var contents = new DynamicLinkedSyncHandler<>(waiting).widgetProvider((manager, value) -> {
            var column = Flow.col().leftRel(0.5f).coverChildrenHeight();
            var list = value.getValue();
            if (list.isEmpty()) return column.child(Text.lang("gtceu.gui.waiting_list_empty").asWidget());
            return column.child(Text.lang("gtceu.gui.waiting_list").asWidget().margin(0, 2))
                    .child(new ScrollPreservingGrid(scroll).size(167, 67).scrollable(new VerticalScrollData())
                            .gridOfSizeWidth(list.size(), 1, (x, y, index) -> {
                                var entry = list.get(index);
                                return Flow.row().coverChildrenHeight()
                                        .child(new AEStackDisplayWidget(list, index))
                                        .child(Text.comp(amount(entry.what(), entry.amount()))
                                                .asWidget().width(140).marginLeft(3));
                            }));
        });
        main.child(Flow.col().coverChildren()
                .child(Text.dynamic(() -> Component.translatable(status.getBoolValue() ?
                        "gtceu.gui.me_network.online" : "gtceu.gui.me_network.offline"))
                        .asWidget().marginTop(2).marginBottom(4))
                .child(new DynamicWidget<>().syncHandler(contents).size(167, 80)));
    }

    private static final class Items extends NotifiableItemStackHandler {
        private final KeyStorage buffer;

        Items(KeyStorage buffer) {
            super(0, IO.OUT, IO.NONE);
            this.buffer = buffer;
        }

        @Override
        public List<Object> getContents() {
            return List.of();
        }

        @Override
        public boolean isEmpty() {
            return true;
        }

        @Override
        public List<SizedIngredient> handleRecipeInner(IO io, GTRecipe recipe, List<SizedIngredient> left,
                boolean simulate) {
            if (io != IO.OUT) return left;
            for (var it = left.listIterator(); it.hasNext();) {
                var output = it.next();
                ItemStack item;
                if (simulate && output.ingredient().getCustomIngredient() instanceof IntProviderIngredient provider) {
                    item = provider.getMaxSizeStack();
                } else {
                    var items = SizedIngredientExtensions.getItems(output);
                    item = items.length == 0 ? ItemStack.EMPTY : items[0];
                }
                long rest = item.isEmpty() ? 0 : add(buffer, AEItemKey.of(item), item.getCount(), simulate);
                if (rest == 0) it.remove();
                else it.set(new SizedIngredient(output.ingredient(), (int) rest));
            }
            return left;
        }
    }

    private static final class Fluids extends NotifiableFluidTank {
        private final KeyStorage buffer;

        Fluids(KeyStorage buffer) {
            super(1, Integer.MAX_VALUE, IO.OUT, IO.NONE);
            this.buffer = buffer;
        }

        @Override
        public List<Object> getContents() {
            return List.of();
        }

        @Override
        public boolean isEmpty() {
            return true;
        }

        private static FluidStack firstFluid(SizedFluidIngredient output) {
            var fluids = SizedIngredientExtensions.getFluids(output);
            return fluids.length == 0 ? FluidStack.EMPTY : fluids[0];
        }

        @Override
        public List<SizedFluidIngredient> handleRecipeInner(IO io, GTRecipe recipe, List<SizedFluidIngredient> left,
                boolean simulate) {
            if (io != IO.OUT) return left;
            for (var it = left.listIterator(); it.hasNext();) {
                var output = it.next();
                var fluid = simulate && output.ingredient() instanceof IntProviderFluidIngredient provider ?
                        provider.getMaxSizeStack() :
                        firstFluid(output);
                long rest = fluid.isEmpty() ? 0 : add(buffer, AEFluidKey.of(fluid), fluid.getAmount(), simulate);
                if (rest == 0) it.remove();
                else it.set(new SizedFluidIngredient(output.ingredient(), (int) rest));
            }
            return left;
        }
    }
}
