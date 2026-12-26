// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.recipe;

import brachy.modularui.api.widget.IWidget;
import brachy.modularui.drawable.GuiTextures;
import brachy.modularui.integration.recipeviewer.RecipeViewerSlotWidget;
import brachy.modularui.integration.recipeviewer.entry.fluid.FluidStackList;
import brachy.modularui.integration.recipeviewer.entry.item.ItemStackList;
import brachy.modularui.utils.Alignment;
import brachy.modularui.value.DoubleValue;
import brachy.modularui.widget.ParentWidget;
import brachy.modularui.widgets.ListWidget;
import brachy.modularui.widgets.layout.Flow;
import com.gregtechceu.gtceu.api.capability.recipe.EURecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.ManaRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.RecipeCapability;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.gui.GTRecipeTypeUILayout;
import com.gregtechceu.gtceu.api.recipe.gui.GTRecipeViewerWidget;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.List;

import static com.gregtechceu.gtceu.api.recipe.gui.GTRecipeViewerWidget.capabilityWidgetName;

/** Viewer arrangements. GT still owns the ingredients, amounts, chances, overclock controls and transfer roles. */
public enum RecipeLayouts implements GTRecipeTypeUILayout.CustomRecipeUIBuilder {
    LAUNCH, HEAT_EXCHANGER, COMPONENTS, WIDE, ASSEMBLY, PRECISION, ENGRAVING, HALF_REACTION;

    private static final int SLOT = 18;
    private static final int COLUMNS = 12;
    private static final int VISIBLE_ROWS = 4;

    @Override
    public ParentWidget<?> buildMainRow(GTRecipeViewerWidget widget, GTRecipeTypeUILayout layout, GTRecipe recipe) {
        // The viewer adds mana independently. Retain the native EU, computation and addon capability widgets.
        for (IO io : List.of(IO.IN, IO.OUT)) {
            var limits = io == IO.IN ? recipe.recipeType.maxInputs : recipe.recipeType.maxOutputs;
            for (var entry : limits.object2IntEntrySet()) {
                var cap = entry.getKey();
                if (entry.getIntValue() == 0 || cap == ItemRecipeCapability.CAP || cap == FluidRecipeCapability.CAP ||
                        cap == ManaRecipeCapability.CAP) continue;
                // A charging half carries a placeholder 1 EU/t. The membrane determines the paired batch.
                if (cap == EURecipeCapability.CAP && RecipeDetails.hasChargeData(recipe)) continue;
                var builder = layout.capabilityInfo(cap).recipeViewerLayoutBuilder;
                if (builder != null) builder.createCapabilityUILayout(layout, widget, io);
            }
        }

        var progress = layout.getProgressWidgetSupplier().get(layout, DoubleValue.simulateProgress(2000), null);
        var in = new Slots(layout, recipe, IO.IN);
        var out = new Slots(layout, recipe, IO.OUT);
        var row = Flow.row().coverChildren().childPadding(6);
        switch (this) {
            case LAUNCH -> row.child(in.line()).child(progress).child(out.line());
            case HEAT_EXCHANGER -> row.child(in.column(1)).child(RecipeMark.HEAT_EXCHANGER.icon.asWidget().size(36))
                    .child(out.column(1));
            case COMPONENTS -> row.child(in.items(3)).child(in.fluids(3)).child(progress).child(out.column(1));
            case ASSEMBLY -> row.child(in.items(4)).child(in.fluids(1)).child(progress).child(out.column(1));
            case PRECISION -> row.child(in.column(4)).child(progress).child(out.column(1));
            case ENGRAVING -> row.child(in.column(1)).child(progress).child(out.column(1));
            case WIDE -> {
                row.child(in.line()).child(progress);
                return Flow.col().horizontalCenter().coverChildren().childPadding(3).child(row).child(out.wide());
            }
            case HALF_REACTION -> {
                row.child(in.column(4)).child(progress).child(out.column(3));
                return RecipeDetails.halfReaction(recipe, row);
            }
        }
        return row.horizontalCenter();
    }

    private record Slots(GTRecipeTypeUILayout layout, GTRecipe recipe, IO io) {
        private int count(RecipeCapability<?> cap) {
            return io == IO.IN ? recipe.getInputContents(cap).size() + recipe.getTickInputContents(cap).size() :
                    recipe.getOutputContents(cap).size() + recipe.getTickOutputContents(cap).size();
        }

        private IWidget slot(RecipeCapability<?> cap, int index) {
            var overlay = layout.capabilityInfo(cap).getOverlay(io, index);
            String name = capabilityWidgetName(cap, io, index);
            if (cap == ItemRecipeCapability.CAP)
                return RecipeViewerSlotWidget.create(ItemStack.class).value(ItemStackList.of(ItemStack.EMPTY))
                        .background(GuiTextures.SLOT_ITEM, overlay).name(name);
            return RecipeViewerSlotWidget.create(FluidStack.class).value(FluidStackList.of(FluidStack.EMPTY))
                    .background(GuiTextures.SLOT_FLUID, overlay).name(name);
        }

        private Flow line() {
            var row = Flow.row().coverChildren();
            for (var cap : List.of(ItemRecipeCapability.CAP, FluidRecipeCapability.CAP)) {
                int slots = count(cap);
                for (int i = 0; i < slots; i++) row.child(slot(cap, i));
            }
            return row;
        }

        private List<Flow> rows(RecipeCapability<?> cap, int columns) {
            var rows = new ArrayList<Flow>();
            int slots = count(cap);
            for (int start = 0; start < slots; start += columns) {
                int end = Math.min(start + columns, slots);
                var row = Flow.row().size((end - start) * SLOT, SLOT);
                for (int i = start; i < end; i++) row.child(slot(cap, i));
                rows.add(row);
            }
            return rows;
        }

        private Flow column(int columns) {
            var col = Flow.col().coverChildren().crossAxisAlignment(Alignment.CrossAxis.START);
            rows(ItemRecipeCapability.CAP, columns).forEach(col::child);
            rows(FluidRecipeCapability.CAP, columns).forEach(col::child);
            return col;
        }

        private Flow items(int columns) {
            var col = Flow.col().coverChildren();
            rows(ItemRecipeCapability.CAP, columns).forEach(col::child);
            return col;
        }

        private Flow fluids(int columns) {
            var col = Flow.col().coverChildren();
            rows(FluidRecipeCapability.CAP, columns).forEach(col::child);
            return col;
        }

        private IWidget wide() {
            var rows = rows(ItemRecipeCapability.CAP, COLUMNS);
            rows.addAll(rows(FluidRecipeCapability.CAP, COLUMNS));
            if (rows.size() <= VISIBLE_ROWS) {
                var column = Flow.col().coverChildren().crossAxisAlignment(Alignment.CrossAxis.START);
                rows.forEach(column::child);
                return column;
            }
            // All rows are present when JEI enumerates the widget tree, including those outside the viewport.
            ListWidget<IWidget, ?> list = new ListWidget<>();
            list.size(COLUMNS * SLOT + 8, VISIBLE_ROWS * SLOT).crossAxisAlignment(Alignment.CrossAxis.START);
            rows.forEach(list::child);
            return list;
        }
    }
}
