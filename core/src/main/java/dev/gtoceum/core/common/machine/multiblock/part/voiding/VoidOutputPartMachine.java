// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/part/voiding/VoidOutputBusPartMachine.java
// src/main/java/com/gtocore/common/machine/multiblock/part/voiding/VoidOutputHatchPartMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - One base for the void buses and hatches, on GregTech Modern 8's recipe handler traits in place of GTOLib's void
//   output handlers.
// - The filtered variants take a GregTech filter item in place of GTOCore's own 81-slot list and tag expressions.
// - The output priority is a number field in the machine's ModularUI panel in place of a side tab.
package dev.gtoceum.core.common.machine.multiblock.part.voiding;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.blockentity.IPaintable;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.capability.recipe.RecipeCapability;
import com.gregtechceu.gtceu.api.cover.filter.FilterHandler;
import com.gregtechceu.gtceu.api.cover.filter.Filters;
import com.gregtechceu.gtceu.api.machine.feature.IMuiMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.part.TieredIOPartMachine;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableRecipeHandlerTrait;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.api.sync_system.annotations.SyncToClient;
import com.gregtechceu.gtceu.common.mui.GTMuiWidgets;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

import brachy.modularui.api.drawable.Text;
import brachy.modularui.factory.PosGuiData;
import brachy.modularui.screen.UISettings;
import brachy.modularui.utils.Alignment;
import brachy.modularui.value.sync.PanelSyncManager;
import brachy.modularui.value.sync.SyncHandlers;
import brachy.modularui.widget.ParentWidget;
import brachy.modularui.widgets.TextWidget;
import brachy.modularui.widgets.layout.Flow;
import brachy.modularui.widgets.textfield.TextFieldWidget;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Predicate;

/**
 * A multiblock output part that deletes the outputs it takes. Outputs go to the parts with the highest output priority
 * first, so a void part with a priority below the other output parts only takes what they cannot hold. A filtered void
 * part only takes the outputs its filter matches.
 *
 * @param <T> the stack type its filter tests
 * @param <K> the recipe content type it takes
 */
public abstract class VoidOutputPartMachine<T, K> extends TieredIOPartMachine implements IMuiMachine, IPaintable {

    public static final String OUTPUT_PRIORITY = "gtoceum_core.gui.output_priority";
    public static final String OUTPUT_PRIORITY_DESC = "gtoceum_core.gui.output_priority.desc";

    /** Which filters the part takes, if any. */
    public enum Filtering {
        NONE,
        ANY,
        TAG
    }

    private final Filtering filtering;
    private final VoidHandler handler;

    @SaveField
    @SyncToClient
    private int priority;

    protected VoidOutputPartMachine(BlockEntityCreationInfo info, int tier, Filtering filtering) {
        super(info, tier, IO.OUT);
        this.filtering = filtering;
        this.handler = attachTrait(new VoidHandler());
    }

    /**
     * Makes the filter slot, which takes the filters {@link #filtering} allows. The subclasses keep it in a saved field
     * of their own stack type, because GregTech's sync system cannot save a field typed by a type variable.
     */
    protected FilterHandler<T> createFilterHandler(Class<T> type, Predicate<ItemStack> isTagFilter) {
        var filterHandler = new FilterHandler<>(this, type) {

            @Override
            public boolean canInsertFilterItem(ItemStack stack) {
                return switch (filtering) {
                    case NONE -> false;
                    case ANY -> Filters.isValidFilter(type, stack.getItem());
                    case TAG -> isTagFilter.test(stack);
                };
            }
        };
        filterHandler.onFilterLoaded(f -> handler.notifyListeners()).onFilterRemoved(handler::notifyListeners)
                .onFilterUpdated(f -> handler.notifyListeners());
        return filterHandler;
    }

    /** The recipe capability of the contents it takes. */
    protected abstract RecipeCapability<K> capability();

    /** The stack an output makes, or null if it makes none. */
    protected abstract @Nullable T stackOf(K content);

    public int getPriority() {
        return priority;
    }

    public void setPriority(int priority) {
        if (this.priority == priority) return;
        this.priority = priority;
        syncDataHolder.markClientSyncFieldDirty("priority");
        handler.notifyListeners();
    }

    public abstract FilterHandler<T> getFilterHandler();

    /** Whether it deletes this output. */
    public boolean voids(K content) {
        var filterHandler = getFilterHandler();
        if (!filterHandler.isFilterPresent()) return true;
        T stack = stackOf(content);
        return stack == null || filterHandler.test(stack);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        getHandlerList().setColor(getPaintingColor());
    }

    @Override
    public void onPaintingColorChanged(int color) {
        getHandlerList().setColor(color, true);
    }

    @Override
    public void onMachineDestroyed() {
        var filterHandler = getFilterHandler();
        if (filterHandler.isFilterPresent()) Block.popResource(getLevel(), getBlockPos(), filterHandler.getFilterItem());
        super.onMachineDestroyed();
    }

    @Override
    public void buildMainUI(ParentWidget<?> mainWidget, PosGuiData guiData, PanelSyncManager syncManager,
                            UISettings settings) {
        var column = Flow.col().coverChildren().center().childPadding(4)
                .crossAxisAlignment(Alignment.CrossAxis.CENTER)
                .child(new TextWidget<>(Text.lang(OUTPUT_PRIORITY)).addTooltipLine(Text.lang(OUTPUT_PRIORITY_DESC)))
                .child(new TextFieldWidget()
                        .setNumbers(Integer.MIN_VALUE + 1, Integer.MAX_VALUE)
                        .value(SyncHandlers.intNumber(this::getPriority, this::setPriority)));
        if (filtering != Filtering.NONE) {
            Flow filterRow = Flow.row().width(9 * 18).coverChildrenHeight().childPadding(2);
            column.child(GTMuiWidgets.createFilterRow(filterRow, getFilterHandler(), guiData, syncManager, settings, null));
        }
        mainWidget.child(column);
    }

    /** Takes the outputs the part deletes and leaves the rest to the other output parts. */
    private final class VoidHandler extends NotifiableRecipeHandlerTrait<K> {

        @Override
        public IO getHandlerIO() {
            return IO.OUT;
        }

        @Override
        public List<K> handleRecipeInner(IO io, @Nullable GTRecipe recipe, List<K> left, boolean simulate) {
            if (io == IO.OUT && recipeHandlingActive) left.removeIf(VoidOutputPartMachine.this::voids);
            return left;
        }

        @Override
        public boolean test(K content) {
            return voids(content);
        }

        @Override
        public int getPriority() {
            return priority;
        }

        @Override
        public List<Object> getContents() {
            return List.of();
        }

        @Override
        public double getTotalContentAmount() {
            return 0;
        }

        @Override
        public RecipeCapability<K> getCapability() {
            return capability();
        }
    }
}
