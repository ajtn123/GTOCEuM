// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.chemistry;

import cc.aoii.chemistry.machine.CatalystHatchPartMachine;
import cc.aoii.chemistry.machine.ChamberRecipeLogic;
import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.api.recipe.content.Content;
import com.gregtechceu.gtceu.api.recipe.ingredient.SizedIngredientExtensions;
import com.gregtechceu.gtceu.common.item.behavior.IntCircuitBehaviour;
import com.gregtechceu.gtceu.utils.FormattingUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import static com.gregtechceu.gtceu.utils.FormattingUtil.formatNumbers;

/** A single unmodified charge, separate from the paid job and its already resolved rolls. */
public final class ChamberCharge implements Supplier<List<Component>> {
    static final int LINES = 5;
    private static final String KEY = "gtoceum_core.chamber.";
    private final ChamberRecipeLogic logic;
    private final int slot;
    private GTRecipe template;
    private List<Component> lines = List.of();

    public ChamberCharge(ChamberRecipeLogic logic, int slot) {
        this.logic = logic;
        this.slot = slot;
    }

    @Override
    public List<Component> get() {
        // Recipe objects are replaced on reload, even if a lock still names the same ID.
        var next = logic.nextTemplate(slot);
        if (next != template) {
            lines = next == null ? List.of() : describe(next);
            template = next;
        }
        return lines;
    }

    private static List<Component> describe(GTRecipe recipe) {
        var inputs = Component.empty();
        var retained = Component.empty();
        var catalysts = Component.empty();
        var outputs = Component.empty();
        var rolls = Component.empty();
        for (var entry : recipe.getInputContents(ItemRecipeCapability.CAP)) {
            var item = ItemRecipeCapability.CAP.of(entry.content());
            var options = SizedIngredientExtensions.getItems(item);
            if (options.length == 0 || RecipeHelper.isRanged(entry).left()) return seeViewer();
            var stack = options[0];
            if (IntCircuitBehaviour.isIntegratedCircuit(stack)) {
                append(retained, Component.translatable(KEY + "circuit", IntCircuitBehaviour.getCircuitConfiguration(stack)));
            } else if (CatalystHatchPartMachine.isCatalyst(stack) && entry.chance() == entry.maxChance()) {
                append(catalysts, stack.getHoverName());
            } else {
                var part = Component.translatable(KEY + "items", formatNumbers(item.count()), stack.getHoverName());
                append(entry.chance() == 0 ? retained : inputs, describe(entry, part, options.length));
            }
        }
        for (var entry : recipe.getInputContents(FluidRecipeCapability.CAP)) {
            var fluid = FluidRecipeCapability.CAP.of(entry.content());
            var options = SizedIngredientExtensions.getFluids(fluid);
            if (options.length == 0 || RecipeHelper.isRanged(entry).left()) return seeViewer();
            var part = Component.translatable(KEY + "fluid", formatNumbers(fluid.amount()), options[0].getHoverName());
            append(entry.chance() == 0 ? retained : inputs, describe(entry, part, options.length));
        }
        for (var entry : recipe.getOutputContents(ItemRecipeCapability.CAP)) {
            var item = ItemRecipeCapability.CAP.of(entry.content());
            var options = SizedIngredientExtensions.getItems(item);
            if (options.length != 1 || RecipeHelper.isRanged(entry).left() || entry.chance() == 0) return seeViewer();
            var part = Component.translatable(KEY + "items", formatNumbers(item.count()), options[0].getHoverName());
            append(entry.isChanced() ? rolls : outputs, describe(entry, part, 1));
        }
        for (var entry : recipe.getOutputContents(FluidRecipeCapability.CAP)) {
            var fluid = FluidRecipeCapability.CAP.of(entry.content());
            var options = SizedIngredientExtensions.getFluids(fluid);
            if (options.length != 1 || RecipeHelper.isRanged(entry).left() || entry.chance() == 0) return seeViewer();
            var part = Component.translatable(KEY + "fluid", formatNumbers(fluid.amount()), options[0].getHoverName());
            append(entry.isChanced() ? rolls : outputs, describe(entry, part, 1));
        }
        var result = new ArrayList<Component>(LINES);
        line(result, "feed", inputs);
        line(result, "retain", retained);
        line(result, "catalysts", catalysts);
        line(result, "yield", outputs);
        line(result, "rolls", rolls);
        return List.copyOf(result);
    }

    private static List<Component> seeViewer() {
        return List.of(Component.translatable(KEY + "see_viewer"));
    }

    private static Component describe(Content entry, Component part, int options) {
        if (options > 1) part = Component.translatable(KEY + "example", part);
        return entry.isChanced() ? Component.translatable(KEY + "rate", part,
                FormattingUtil.formatChance(entry.chance(), entry.maxChance())) : part;
    }

    private static void append(MutableComponent list, Component part) {
        FormattingUtil.combineComponents(list, part);
    }

    private static void line(List<Component> result, String name, Component parts) {
        if (!parts.getSiblings().isEmpty()) result.add(Component.translatable(KEY + name, parts));
    }
}
