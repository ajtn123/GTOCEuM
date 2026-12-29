// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import cc.aoii.chemistry.electrochemistry.HalfReaction;
import cc.aoii.chemistry.electrochemistry.IonMembrane;
import cc.aoii.chemistry.electrochemistry.PairedReaction;
import cc.aoii.chemistry.electrochemistry.PairedReaction.Electrode;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.api.registry.registrate.entry.GTRecipeTypeEntry;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import dev.gtoceum.core.common.data.GTORecipeDataKeys;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;

import java.util.*;

/** The controller publishes neither its executable pairs nor their membrane-specific costs in the recipe map. */
final class ElectrodeReport {
    private record Batch(String membrane, int left, int right, int combined) {}
    private record Pair(String left, String right, List<Batch> batches) {}
    private final Map<String, IonMembrane> membranes = new TreeMap<>();
    private final Map<RouteExport.Requirements, Integer> jobs = new LinkedHashMap<>();
    private final Map<String, Set<String>> rotors = new TreeMap<>();
    private final List<Pair> pairs = new ArrayList<>();

    static Map<String, Object> collect(GameTestHelper helper) {
        var report = new ElectrodeReport();
        var uses = new TreeMap<String, Integer>();
        for (var item : BuiltInRegistries.ITEM) {
            var stack = item.getDefaultInstance();
            var membrane = IonMembrane.of(stack);
            if (membrane == null) continue;
            String key = SupplyAudit.item(stack);
            report.membranes.put(key, membrane);
            uses.put(key, membrane.durability());
        }
        report.collect(helper, GTORecipeTypes.ELECTROPLATING_RECIPES, false);
        report.collect(helper, GTORecipeTypes.FUEL_CELL_ENERGY_ABSORPTION_RECIPES, true);
        var discharge = new TreeMap<String, Long>();
        for (var holder : helper.getLevel().recipeAccess().recipeMap().byType(GTORecipeTypes.FUEL_CELL_ENERGY_RELEASE_RECIPES.get())) {
            var recipe = holder.value();
            if (indexed(recipe)) discharge.put(path(recipe), recipe.getOutputEUt().getTotalEU());
        }
        return Map.of("uses", uses, "jobs", report.jobs.keySet(), "pairs", report.pairs,
                "rotors", report.rotors, "discharge", discharge);
    }

    private static boolean indexed(GTRecipe recipe) {
        return recipe.getType().getRecipesInCategory(recipe.recipeCategory).contains(recipe);
    }

    private static String path(GTRecipe recipe) {
        return recipe.id.getNamespace().equals("gtoceum_core") ? recipe.id.getPath() : recipe.id.toString();
    }

    private int job(GTRecipe recipe) {
        return jobs.computeIfAbsent(SupplyAudit.requirements(recipe), ignored -> jobs.size());
    }

    private void collect(GameTestHelper helper, GTRecipeTypeEntry type, boolean charging) {
        var map = helper.getLevel().recipeAccess().recipeMap();
        var makers = new TreeMap<String, ItemStack>();
        if (!charging) for (var holder : map.byType(GTRecipeTypes.ASSEMBLER_RECIPES.get())) {
            var recipe = holder.value();
            if (!indexed(recipe)) continue;
            for (var output : RecipeHelper.getOutputItems(recipe))
                if (output.is(GTItems.TURBINE_ROTOR.asItem())) makers.put(path(recipe), output);
        }
        // Generated coatings have the same sign. Partition before any pairing or membrane work.
        var positive = new TreeMap<String, Electrode>();
        var negative = new TreeMap<String, Electrode>();
        for (var holder : map.byType(type.get())) {
            var recipe = holder.value();
            if (!indexed(recipe)) continue;
            var half = HalfReaction.decode(recipe.data.getCompound(HalfReaction.KEY).orElseThrow());
            (half.charge() > 0 ? positive : negative).put(path(recipe), new Electrode(recipe, half));
            if (recipe.id.getPath().endsWith("_turbine_rotor")) {
                // Registry IDs alone cannot distinguish the required undamaged base material.
                var selector = ItemRecipeCapability.CAP.of(recipe.getInputContents(ItemRecipeCapability.CAP).getFirst().content());
                var accepted = new TreeSet<String>();
                makers.forEach((maker, stack) -> { if (selector.test(stack)) accepted.add(maker); });
                rotors.put(path(recipe), accepted);
            }
        }
        for (var a : positive.values()) for (var b : negative.values()) {
            var left = a.reaction();
            var right = b.reaction();
            if (left.electrolyte() != right.electrolyte() || charging && left.fuel() == right.fuel()) continue;
            var batches = new ArrayList<Batch>();
            for (var entry : membranes.entrySet()) {
                var grade = entry.getValue();
                if (!left.permits(right, grade.type())) continue;
                try {
                    var pair = PairedReaction.pair(a, b, grade, type, GTORecipeDataKeys.CONVERTED_ENERGY, charging, false);
                    if (pair != null)
                        batches.add(new Batch(entry.getKey(), job(pair.left()), job(pair.right()), job(pair.combined())));
                } catch (RuntimeException failure) {
                    throw new IllegalStateException("Electrode pair " + a.recipe().id + " / " + b.recipe().id +
                            " with " + entry.getKey() + ": " + failure, failure);
                }
            }
            if (!batches.isEmpty()) pairs.add(new Pair(path(a.recipe()), path(b.recipe()), batches));
        }
    }
}
