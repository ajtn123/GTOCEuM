// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.recipe;

import brachy.modularui.api.drawable.Text;
import brachy.modularui.api.widget.IWidget;
import brachy.modularui.integration.recipeviewer.RecipeSlotRole;
import brachy.modularui.integration.recipeviewer.RecipeViewerSlotWidget;
import brachy.modularui.integration.recipeviewer.entry.item.ItemStackList;
import brachy.modularui.screen.RichTooltip;
import brachy.modularui.utils.Alignment;
import brachy.modularui.widgets.TextWidget;
import brachy.modularui.widgets.layout.Flow;
import com.gregtechceu.gtceu.api.GTCEuAPI;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.gui.GTRecipeViewerWidget;
import com.gregtechceu.gtceu.utils.FormattingUtil;
import cc.aoii.chemistry.electrochemistry.HalfReaction;
import cc.aoii.chemistry.electrochemistry.Ions;
import cc.aoii.chemistry.electrochemistry.PairedReaction;
import dev.gtoceum.core.api.machine.multiblock.CoilMultiblockMachine;
import dev.gtoceum.core.common.data.GTOBlocks;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import dev.gtoceum.core.common.machine.mana.ResonanceFlowerMachine;
import dev.gtoceum.core.common.machine.multiblock.electric.smelter.DimensionallyTranscendentPlasmaForgeMachine;
import dev.gtoceum.core.common.machine.multiblock.part.SpoolHatchPartMachine;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Map;

import static dev.gtoceum.core.common.data.GTORecipeDataKeys.*;

/** Supplemental machine requirements are display-only. They never become recipe transfer ingredients. */
public final class RecipeDetails {
    private RecipeDetails() {}

    private static Component label(String key, Object... args) {
        return Component.translatable("gtoceum_core.jei." + key, args);
    }

    private static Flow line(RecipeMark mark, Component caption, int width) {
        return Flow.row().coverChildren().childPadding(3).child(mark.icon.asWidget().size(14))
                .child(new TextWidget<>(caption).scale(.9f).maxWidth(width - 17));
    }

    private static RichTooltip tip(Component description) {
        var tooltip = new RichTooltip();
        tooltip.addLine(Text.comp(description));
        return tooltip;
    }

    public static void simulation(GTRecipe recipe, GTRecipeViewerWidget widget) {
        if (recipe.data.contains(TIER)) widget.textComponents.child(line(RecipeMark.COSMOS,
                label("simulation_tier", recipe.data.getIntOr(TIER, 0)), 144));
    }

    public static void purification(GTRecipe recipe, GTRecipeViewerWidget widget) {
        if (recipe.data.contains(TIER)) widget.textComponents.child(line(RecipeMark.WATER,
                label("water_tier", recipe.data.getIntOr(TIER, 0)), 144));
    }

    public static void plasmaForge(GTRecipe recipe, GTRecipeViewerWidget widget) {
        coils(recipe, widget, true);
    }

    public static void coil(GTRecipe recipe, GTRecipeViewerWidget widget) {
        coils(recipe, widget, false);
    }

    private static void coils(GTRecipe recipe, GTRecipeViewerWidget widget, boolean forge) {
        int heat = recipe.data.getIntOr("ebf_temp", 0);
        if (heat <= 0) return;
        var choices = new ArrayList<ItemStack>();
        GTCEuAPI.HEATING_COILS.entrySet().stream()
                .filter(e -> e.getKey().getCoilTemperature() >= heat)
                .sorted(Comparator.comparingInt(e -> e.getKey().getCoilTemperature()))
                .forEach(e -> choices.add(new ItemStack(e.getValue().get())));
        boolean raw = recipe.data.getBooleanOr(CoilMultiblockMachine.REQUIRE_COIL_HEAT, false);
        if (forge && !raw && heat <= DimensionallyTranscendentPlasmaForgeMachine.URUIUM_TEMPERATURE)
            choices.add(GTOBlocks.URUIUM_COIL_BLOCK.asStack());
        var caption = Component.translatable("gtceu.recipe.temperature", FormattingUtil.formatTemperature(heat));
        var row = line(RecipeMark.COIL, caption, 122).tooltip(tip(label(raw ? "coil_heat" : "base_coils")));
        if (!choices.isEmpty()) row.child(RecipeViewerSlotWidget.create(ItemStack.class)
                .recipeSlotRole(RecipeSlotRole.RENDER_ONLY).value(ItemStackList.of(choices)));
        widget.textComponents.child(row);
    }

    public static void drawing(GTRecipe recipe, GTRecipeViewerWidget widget) {
        coil(recipe, widget);
        int tier = recipe.data.getIntOr(SPOOL, 0);
        if (tier <= 0) return;
        var spool = SpoolHatchPartMachine.spool(tier);
        var row = line(RecipeMark.SPOOL, label("spool", tier), 122).tooltip(tip(label("spool_hatch")));
        if (!spool.isEmpty()) row.child(RecipeViewerSlotWidget.create(ItemStack.class)
                .recipeSlotRole(RecipeSlotRole.RENDER_ONLY).value(spool));
        widget.textComponents.child(row);
    }

    public static void resonance(GTRecipe recipe, GTRecipeViewerWidget widget) {
        var pulse = ResonanceFlowerMachine.displayPulse(recipe);
        if (pulse == null) return;
        boolean fluid = !pulse.fluid().isEmpty();
        IWidget ingredient = fluid ? RecipeViewerSlotWidget.create(FluidStack.class)
                .recipeSlotRole(RecipeSlotRole.RENDER_ONLY).value(pulse.fluid()) :
                RecipeViewerSlotWidget.create(ItemStack.class)
                        .recipeSlotRole(RecipeSlotRole.RENDER_ONLY).value(pulse.item());
        var description = tip(pulse.description());
        description.addLine(Text.comp(label("pulse_cost")));
        var caption = label(fluid ? "pulse_fluid" : "pulse_item",
                FormattingUtil.formatNumbers(fluid ? pulse.fluid().getAmount() : pulse.item().getCount()),
                        FormattingUtil.formatNumbers(pulse.frequency()));
        widget.textComponents.child(line(RecipeMark.RESONANCE, caption, 122).child(ingredient).tooltip(description));
    }

    static boolean hasChargeData(GTRecipe recipe) {
        return recipe.recipeType == GTORecipeTypes.FUEL_CELL_ENERGY_ABSORPTION_RECIPES.get()
                && recipe.data.get(HalfReaction.KEY) instanceof CompoundTag && recipe.data.contains(CONVERTED_ENERGY);
    }

    static Flow halfReaction(GTRecipe recipe, Flow ingredients) {
        if (!(recipe.data.get(HalfReaction.KEY) instanceof CompoundTag tag)) return ingredients.horizontalCenter();
        var half = HalfReaction.decode(tag);
        var electrolyte = Component.translatable("gregtech_chemistry.ions.electrolyte",
                Component.translatable("gregtech_chemistry.ions." + half.electrolyte().name()));
        String charge = (half.charge() > 0 ? "+" : "") + half.charge();
        var pairing = tip(label("pairing"));
        if (recipe.data.contains(PairedReaction.SPENT_ROTOR_BATH)) {
            pairing.addLine(Text.comp(label("rotor_bath")));
        } else if (hasChargeData(recipe)) {
            pairing.addLine(Text.comp(label("stored_charge")));
        }
        var summary = Flow.row().coverChildren().childPadding(7)
                .child(line(RecipeMark.BATH, electrolyte, 119))
                .child(line(RecipeMark.CHARGE, label("charge", charge), 84))
                .tooltip(pairing);
        var panel = Flow.col().width(216).coverChildrenHeight().horizontalCenter().childPadding(3)
                .child(ingredients).child(summary)
                .child(Flow.row().coverChildren().childPadding(6)
                        .child(ions(false, half.required())).child(ions(true, half.produced())));
        if (hasChargeData(recipe)) {
            long energy = recipe.data.getLongOr(CONVERTED_ENERGY, 0);
            panel.child(line(half.fuel() ? RecipeMark.FUEL : RecipeMark.CHARGE,
                    label(half.fuel() ? "fuel_energy" : "charge_density", FormattingUtil.formatNumbers(energy)), 210));
        }
        return panel;
    }

    private static Flow ions(boolean output, Map<Ions, Long> amounts) {
        var column = Flow.col().width(104).coverChildrenHeight().crossAxisAlignment(Alignment.CrossAxis.START)
                .childPadding(1).child(line(output ? RecipeMark.ION_OUT : RecipeMark.ION_IN,
                        label(output ? "ion_out" : "ion_in"), 104));
        if (amounts.isEmpty()) column.child(Text.of(label("no_ions")).asWidget());
        // Enum order is stable even when a recipe's NBT keys arrive in a different order.
        for (var ion : Ions.values()) {
            if (!amounts.containsKey(ion)) continue;
            var name = Component.translatable("gregtech_chemistry.ions." + ion.name());
            var caption = label("ion_amount", FormattingUtil.formatNumbers(amounts.get(ion)), name);
            column.child(new TextWidget<>(caption).scale(.9f).maxWidth(104));
        }
        return column;
    }
}
