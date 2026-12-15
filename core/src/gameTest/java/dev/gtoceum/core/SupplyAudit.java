// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.ingredient.SizedIngredientExtensions;
import com.gregtechceu.gtceu.core.mixins.ShapedRecipeAccessor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.item.crafting.SingleItemRecipe;

import java.util.*;

/** Conservative recipe-only audit. World drops, dynamic recipes and other mods are separate supply checks. */
final class SupplyAudit {
    private record Edge(String path, List<Set<String>> inputs, Set<String> outputs) {}

    private static String item(ItemStack stack) {
        return stack.isEmpty() || stack.is(Items.BARRIER) ? "" : BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    private static Set<String> items(ItemStack[] stacks) {
        var result = new TreeSet<String>();
        for (var stack : stacks) if (!stack.isEmpty() && !stack.is(Items.BARRIER)) result.add(item(stack));
        return result;
    }

    private static Set<String> fluids(Object content) {
        var result = new TreeSet<String>();
        for (var stack : SizedIngredientExtensions.getFluids(FluidRecipeCapability.CAP.of(content))) {
            if (!stack.isEmpty()) result.add("fluid/" + BuiltInRegistries.FLUID.getKey(stack.getFluid()));
        }
        return result;
    }

    static void check(GameTestHelper helper) {
        var edges = new ArrayList<Edge>();
        var supplied = new HashSet<String>();
        var missing = new TreeSet<String>();
        for (var holder : helper.getLevel().getServer().getRecipeManager().getRecipes()) {
            var id = holder.id().identifier();
            boolean core = id.getNamespace().equals(GtoceumCore.ID);
            if (!core && !id.getNamespace().equals("gtceu")) continue;
            var inputs = new ArrayList<Set<String>>();
            var outputs = new TreeSet<String>();
            if (holder.value() instanceof GTRecipe recipe) {
                for (var entry : recipe.getInputContents(ItemRecipeCapability.CAP))
                    inputs.add(items(SizedIngredientExtensions.getItems(ItemRecipeCapability.CAP.of(entry.content()))));
                for (var entry : recipe.getInputContents(FluidRecipeCapability.CAP)) inputs.add(fluids(entry.content()));
                for (var entry : recipe.getOutputContents(ItemRecipeCapability.CAP))
                    outputs.addAll(items(SizedIngredientExtensions.getItems(ItemRecipeCapability.CAP.of(entry.content()))));
                for (var entry : recipe.getOutputContents(FluidRecipeCapability.CAP)) outputs.addAll(fluids(entry.content()));
            } else if (holder.value() instanceof ShapedRecipe shaped) {
                for (var cell : shaped.getIngredients()) cell.ifPresent(i -> inputs.add(items(SizedIngredientExtensions.getItems(i))));
                outputs.add(item(((ShapedRecipeAccessor) shaped).getResult().create()));
            } else if (holder.value() instanceof ShapelessRecipe shapeless) {
                var placement = shapeless.placementInfo();
                if (placement.isImpossibleToPlace() || shapeless.result() == null) continue;
                for (var ingredient : placement.ingredients()) inputs.add(items(SizedIngredientExtensions.getItems(ingredient)));
                outputs.add(item(shapeless.result().create()));
            } else if (holder.value() instanceof SingleItemRecipe single) {
                inputs.add(items(SizedIngredientExtensions.getItems(single.input())));
                for (var display : single.display())
                    for (var result : display.result().resolveForStacks(SizedIngredientExtensions.displayContext()))
                        outputs.add(item(result));
            } else continue;
            outputs.remove("");
            if (!core && outputs.stream().noneMatch(k -> k.contains("gtoceum_core:"))) continue;
            for (var choices : inputs) {
                if (core && choices.isEmpty()) missing.add(id.getPath());
                for (var choice : choices) if (!choice.startsWith("gtoceum_core:") &&
                        !choice.startsWith("fluid/gtoceum_core:")) supplied.add(choice);
            }
            edges.add(new Edge(core ? id.getPath() : id.toString(), inputs, outputs));
        }
        var pending = new ArrayList<>(edges);
        // A cycle cannot bootstrap itself. Every ingredient needs at least one available alternative.
        while (pending.removeIf(edge -> {
            for (var choices : edge.inputs) if (choices.stream().noneMatch(supplied::contains)) return false;
            supplied.addAll(edge.outputs);
            return true;
        })) {}
        var produced = new HashSet<String>();
        edges.forEach(e -> produced.addAll(e.outputs));
        var gaps = new TreeSet<String>();
        var roots = new TreeSet<String>();
        for (var edge : pending) {
            var blockers = new ArrayList<Set<String>>();
            for (var choices : edge.inputs) if (choices.stream().noneMatch(supplied::contains)) {
                blockers.add(choices);
                if (choices.stream().noneMatch(produced::contains)) roots.addAll(choices);
            }
            if (edge.path.startsWith("assembly_line/") || edge.path.startsWith("suprachronal_assembly_line/"))
                gaps.add(edge.path + " " + blockers);
        }
        GtoceumCore.LOGGER.info("Supply audit: {} recipes, {} unresolved, {} assembly, {} external sources, {} empty ingredients",
                edges.size(), pending.size(), gaps.size(), roots.size(), missing.size());
        gaps.stream().filter(g -> g.startsWith("suprachronal_assembly_line/max_"))
                .forEach(g -> GtoceumCore.LOGGER.info("Assembly supply: {}", g));
        if (Boolean.getBoolean("gtoceum.audit.verbose")) {
            gaps.forEach(g -> GtoceumCore.LOGGER.info("Unresolved assembly: {}", g));
            GtoceumCore.LOGGER.info("Supply sources: {}", roots);
        }
        GtoceumCore.LOGGER.info("Empty ingredients: {}", missing);
        helper.assertTrue(edges.stream().filter(e -> e.path.startsWith("suprachronal_assembly_line/max_")).count() == 9,
                "Audit all nine MAX recipes");
        helper.assertTrue(missing.stream().noneMatch(p -> p.startsWith("assembly_line/") ||
                p.startsWith("suprachronal_assembly_line/")), "Empty assembly ingredients: " + missing);
    }
}
