// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.recipe;

import brachy.modularui.drawable.ColorType;
import brachy.modularui.drawable.GuiTextures;
import brachy.modularui.drawable.UITexture;
import brachy.modularui.integration.recipeviewer.RecipeSlotRole;
import brachy.modularui.integration.recipeviewer.RecipeViewerSlotWidget;
import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.api.recipe.content.Content;
import com.gregtechceu.gtceu.api.recipe.gui.GTRecipeTypeUILayout;
import com.gregtechceu.gtceu.api.recipe.ingredient.IntCircuitIngredient;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.api.electrochemistry.HalfReaction;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import dev.gtoceum.core.common.machine.multiblock.part.CatalystHatchPartMachine;
import net.minecraft.resources.Identifier;

import java.util.Locale;

/** Slot underlays and the corresponding full-colour keys in the recipe viewer. */
public enum RecipeMark {
    CATALYST, HATCH_CATALYST, ELECTRODE, SELECTOR, SAMPLE, CARRIER, RADIATION, CULTURE, SATELLITE, DRIVE, CRYSTAL,
    COIL, SPOOL, RESONANCE, WATER, COSMOS, ION_IN, ION_OUT, BATH, FUEL, CHARGE, HEAT_EXCHANGER;

    public final Identifier location = GtoceumCore.id("textures/gui/recipe/" + name().toLowerCase(Locale.ROOT) + ".png");
    public final UITexture icon = UITexture.fullImage(location, ColorType.DEFAULT);
    public final UITexture overlay = icon.withColorOverride(0x65ffffff);

    static void install(GTRecipeType type) {
        boolean core = type.id.getNamespace().equals(GtoceumCore.ID);
        boolean shared = type == GTORecipeTypes.CHEMICAL_RECIPES.get() || type == GTORecipeTypes.LARGE_CHEMICAL_RECIPES.get()
                || type == GTORecipeTypes.ASSEMBLER_RECIPES.get() || type == GTORecipeTypes.AUTOCLAVE_RECIPES.get();
        if (core || shared) decorate(type.getUiLayout().capabilityInfo(ItemRecipeCapability.CAP), true, shared);
        if (core) decorate(type.getUiLayout().capabilityInfo(FluidRecipeCapability.CAP), false, false);
    }

    private static void decorate(GTRecipeTypeUILayout.CapabilityUIInfo info, boolean item, boolean shared) {
        var bind = info.capabilityWidgetBuilder;
        if (bind == null) return;
        info.capabilityWidgetBuilder = (widget, content, io, tick, type, recipe, chanceTier, recipeTier) -> {
            // ModularUI resets the background when a value is bound, including after an overclock change.
            var background = widget instanceof RecipeViewerSlotWidget<?, ?> slot ? slot.getBackground() : null;
            bind.buildWidgetContent(widget, content, io, tick, type, recipe, chanceTier, recipeTier);
            if (!(widget instanceof RecipeViewerSlotWidget<?, ?> slot)) return;
            if (shared && (recipe.id == null || !recipe.id.getNamespace().equals(GtoceumCore.ID))) return;
            if (io == IO.IN && item && slot.recipeSlotRole() == RecipeSlotRole.INPUT && hatchCatalyst(content)) {
                // A bus consumes this item. Leave the transfer role as INPUT even if a hatch can use its durability.
                slot.background(GuiTextures.SLOT_ITEM, HATCH_CATALYST.overlay);
                return;
            }
            if (shared) return;
            if (io == IO.IN && slot.recipeSlotRole() == RecipeSlotRole.CATALYST) {
                var role = retained(recipe, content, item);
                slot.background(item ? GuiTextures.SLOT_ITEM : GuiTextures.SLOT_FLUID, role.overlay);
            } else if (background != null) slot.background(background);
        };
    }

    private static boolean hatchCatalyst(Content content) {
        var ingredient = ItemRecipeCapability.CAP.of(content.content()).ingredient();
        var custom = ingredient.getCustomIngredient();
        var items = custom == null ? ingredient.getValues().stream() : custom.items();
        return items.anyMatch(holder -> CatalystHatchPartMachine.isCatalystItem(holder.value()));
    }

    private static RecipeMark retained(GTRecipe recipe, Content content, boolean item) {
        if (!item) return CATALYST;
        if (ItemRecipeCapability.CAP.of(content.content()).ingredient().getCustomIngredient() instanceof IntCircuitIngredient)
            return SELECTOR;
        if (recipe.data.contains(HalfReaction.KEY)) return ELECTRODE;
        if (recipe.recipeType == GTORecipeTypes.COSMOS_SIMULATION_RECIPES.get()) return CARRIER;
        if (recipe.recipeType == GTORecipeTypes.SATELLITE_LAUNCH_RECIPES.get()) return DRIVE;
        return CATALYST;
    }
}
