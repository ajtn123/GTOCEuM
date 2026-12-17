// SPDX-License-Identifier: MIT
package dev.gtoceum.core.integration.jei;

import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.recipe.ingredient.SizedIngredientExtensions;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import dev.gtoceum.core.api.research.ResearchNode;
import dev.gtoceum.core.api.research.ResearchTemplate;
import dev.gtoceum.core.api.research.scanning.DataScanningManager;
import dev.gtoceum.core.common.recipe.condition.ResearchCondition;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

/** Rebuilt from the client's synchronized GT categories. Does not depend on any server's saved teams. */
public final class ResearchGuide {
    public final ResearchNode node;
    final List<ItemStack> samples = new ArrayList<>();
    final List<FluidStack> liquids = new ArrayList<>();
    final List<ItemStack> products = new ArrayList<>();
    final List<FluidStack> fluids = new ArrayList<>();
    boolean recordsTemplates;

    private ResearchGuide(ResearchNode node) {
        this.node = node;
    }

    public boolean hasSample() { return !samples.isEmpty() || !liquids.isEmpty(); }
    public boolean hasProducts() { return !products.isEmpty() || !fluids.isEmpty(); }

    static List<ResearchGuide> collect() {
        var pages = new LinkedHashMap<ResearchNode, ResearchGuide>();
        var targets = new LinkedHashMap<String, List<ResearchGuide>>();
        for (var node : ResearchNode.values()) {
            var page = new ResearchGuide(node);
            pages.put(node, page);
            targets.computeIfAbsent(node.discoveryKey(), key -> new ArrayList<>()).add(page);
        }
        // The scanner accepts any item form or 1,000 mB of any fluid form of a material.
        for (var item : BuiltInRegistries.ITEM) {
            var exact = targets.get(DataScanningManager.itemKey(item));
            if (exact != null) for (var page : exact) page.samples.add(item.getDefaultInstance());
            var entry = ChemicalHelper.getMaterialEntry(item);
            if (entry == null) continue;
            var group = targets.get(DataScanningManager.materialKey(entry.material()));
            if (group != null) for (var page : group) page.samples.add(item.getDefaultInstance());
        }
        for (var fluid : BuiltInRegistries.FLUID) {
            if (fluid == Fluids.EMPTY || !fluid.defaultFluidState().isSource()) continue;
            var exact = targets.get("fluid/" + BuiltInRegistries.FLUID.getKey(fluid));
            if (exact != null) for (var page : exact) page.liquids.add(new FluidStack(fluid, 1000));
            var material = ChemicalHelper.getMaterial(fluid);
            if (material == null) continue;
            var group = targets.get(DataScanningManager.materialKey(material));
            if (group != null) for (var page : group) page.liquids.add(new FluidStack(fluid, 1000));
        }
        for (var category : GTRegistries.RECIPE_CATEGORIES) {
            if (!category.shouldRegisterDisplays()) continue;
            for (var recipe : category.getRecipeType().getRecipesInCategory(category)) {
                for (var condition : recipe.conditions) {
                    if (!(condition instanceof ResearchCondition research) || research.isReverse()) continue;
                    var page = pages.get(research.node());
                    page.recordsTemplates |= ResearchTemplate.requiresTemplate(recipe);
                    for (var output : recipe.getOutputContents(ItemRecipeCapability.CAP)) {
                        var ingredient = ItemRecipeCapability.CAP.of(output.content());
                        for (var stack : SizedIngredientExtensions.getItems(ingredient)) {
                            if (!stack.isEmpty() && page.products.stream().noneMatch(s -> ItemStack.isSameItemSameComponents(s, stack)))
                                page.products.add(stack.copyWithCount(1));
                        }
                    }
                    for (var output : recipe.getOutputContents(FluidRecipeCapability.CAP)) {
                        var ingredient = FluidRecipeCapability.CAP.of(output.content());
                        for (var stack : SizedIngredientExtensions.getFluids(ingredient)) {
                            if (!stack.isEmpty() && page.fluids.stream().noneMatch(s -> FluidStack.isSameFluidSameComponents(s, stack)))
                                page.fluids.add(stack.copyWithAmount(1000));
                        }
                    }
                }
            }
        }
        return List.copyOf(pages.values());
    }
}
