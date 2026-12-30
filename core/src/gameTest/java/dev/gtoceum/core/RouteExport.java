// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.google.gson.JsonObject;
import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeCondition;
import com.gregtechceu.gtceu.api.recipe.ingredient.IntCircuitIngredient;
import com.gregtechceu.gtceu.api.recipe.ingredient.SizedIngredientExtensions;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import com.gregtechceu.gtceu.common.item.behavior.IntCircuitBehaviour;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.fml.ModList;

import java.util.*;
import java.util.function.Function;

/** Common test-only snapshot format. The GT8-only server compiles this file without Core or Chemistry. */
final class RouteExport<D> {
    private record Amount(Set<String> choices, int quantity, int chance, int maxChance) {}
    record Requirements(String machine, long voltage, long amperage, int duration, long startupEU,
                        List<String> conditions, List<Amount> inputs, List<Amount> outputs) {}
    record Gates(Integer selector, Integer temperature, List<Set<String>> stations) {}
    private record Generator(List<Amount> inputs, long euPerTick, int duration) {}
    private record Route<D>(Requirements recipe, Gates gates, List<JsonObject> conditions,
                            String reaction, String direction, String special, boolean steel, boolean towerOnly,
                            boolean waitForOutputs, boolean indexed, Long convertedEnergy, Long outputEUPerTick,
                            D design) {}

    private final HolderLookup.Provider registries;
    private final Map<String, Route<D>> routes = new TreeMap<>();
    private final Map<String, Generator> generators = new TreeMap<>();

    RouteExport(HolderLookup.Provider registries) {
        this.registries = registries;
    }

    static String item(ItemStack stack) {
        return stack.isEmpty() || stack.is(Items.BARRIER) ? "" : BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    static Set<String> items(ItemStack[] stacks, Function<ItemStack, String> name) {
        var result = new TreeSet<String>();
        for (var stack : stacks) if (!stack.isEmpty() && !stack.is(Items.BARRIER)) result.add(name.apply(stack));
        return result;
    }

    static Set<String> fluids(Object content) {
        var result = new TreeSet<String>();
        for (var stack : SizedIngredientExtensions.getFluids(FluidRecipeCapability.CAP.of(content))) {
            if (stack.isEmpty()) continue;
            var fluid = stack.getFluid();
            // A flowing variant in a tag cannot bootstrap its still fluid from an external source.
            if (fluid instanceof net.minecraft.world.level.material.FlowingFluid flowing) fluid = flowing.getSource();
            result.add("fluid/" + BuiltInRegistries.FLUID.getKey(fluid));
        }
        return result;
    }

    static Integer selector(GTRecipe gt) {
        Integer selector = null;
        for (var input : gt.getInputContents(ItemRecipeCapability.CAP)) {
            var ingredient = ItemRecipeCapability.CAP.of(input.content());
            if (SizedIngredientExtensions.getContainedCustom(ingredient) instanceof IntCircuitIngredient)
                selector = IntCircuitBehaviour.getCircuitConfiguration(SizedIngredientExtensions.getItems(ingredient)[0]);
        }
        return selector;
    }

    static Requirements requirements(GTRecipe gt, Function<ItemStack, String> item,
                                     Function<RecipeCondition<?>, String> condition) {
        var input = amounts(gt, item, true);
        var output = amounts(gt, item, false);
        var energy = gt.getInputEUt();
        return new Requirements(gt.getType().id.toString(), energy.voltage(), energy.amperage(), gt.duration,
                gt.data.getLongOr("eu_to_start", 0), gt.conditions.stream().map(condition).toList(), input, output);
    }

    private static List<Amount> amounts(GTRecipe gt, Function<ItemStack, String> item, boolean input) {
        var amounts = new ArrayList<Amount>();
        var itemCap = ItemRecipeCapability.CAP;
        var fluidCap = FluidRecipeCapability.CAP;
        for (var entry : input ? gt.getInputContents(itemCap) : gt.getOutputContents(itemCap)) {
            var ingredient = itemCap.of(entry.content());
            var choices = items(SizedIngredientExtensions.getItems(ingredient), item);
            amounts.add(new Amount(choices, ingredient.count(), entry.chance(), entry.maxChance()));
        }
        for (var entry : input ? gt.getInputContents(fluidCap) : gt.getOutputContents(fluidCap))
            amounts.add(new Amount(fluids(entry.content()), fluidCap.of(entry.content()).amount(),
                    entry.chance(), entry.maxChance()));
        return amounts;
    }

    static Map<String, Map<String, Integer>> hosts() {
        var hosts = new TreeMap<String, Map<String, Integer>>();
        GTRegistries.MACHINES.stream().forEach(machine -> {
            for (var type : machine.getRecipeTypes())
                hosts.computeIfAbsent(type.id.toString(), ignored -> new TreeMap<>())
                        .put(machine.getId().toString(), machine.getTier());
        });
        return hosts;
    }

    void add(String path, GTRecipe gt, Requirements recipe, Gates gates, D design) {
        long generated = gt.getOutputEUt().getTotalEU();
        // Core also derives fuel oxidation from its rocket engines. This file is compiled without Core too.
        if (gt.getType() == GTRecipeTypes.COMBUSTION_GENERATOR_FUELS.get() ||
                gt.getType() == GTRecipeTypes.GAS_TURBINE_FUELS.get() ||
                recipe.machine().equals("gtoceum_core:rocket_engine"))
            generators.put(path, new Generator(recipe.inputs(), generated, gt.duration));
        if (recipe.outputs().isEmpty()) return;
        var conditions = gt.conditions.stream().map(c -> c.serialize(registries)).toList();
        // Standalone Chemistry and Core pass different energy keys to the shared fuel and flow-cell builders.
        long converted = gt.data.getLongOr("converted_energy", gt.data.getLongOr("convertedEnergy", 0L));
        if (gt.getType().id.getPath().equals("fuel_cell_energy_absorption") && converted <= 0)
            throw new IllegalStateException("Missing positive fuel-cell energy for " + path);
        if (gt.getType().id.getPath().equals("fuel_cell_energy_release") && generated <= 0)
            throw new IllegalStateException("Missing positive flow-cell output for " + path);
        // The recipe manager also holds recipes rejected by GT's ingredient tree. RecipeDB.add
        // publishes the category entry only after successful insertion.
        boolean indexed = gt.getType().getRecipesInCategory(gt.recipeCategory).contains(gt);
        routes.put(path, new Route<>(recipe, gates, conditions, gt.data.getStringOr("chemistry_reaction", ""),
                gt.data.getStringOr("chemistry_direction", ""), gt.data.getString("chemistry_special").orElse(null),
                gt.data.getBooleanOr("chemistry_steel", false),
                gt.data.getBooleanOr("disable_distillery", false), gt.data.getBooleanOr(GTRecipe.WAIT_FOR_OUTPUTS, false),
                indexed, converted == 0 ? null : converted, generated == 0 ? null : generated, design));
    }

    void write(String phase) {
        var mods = new TreeMap<String, String>();
        for (var mod : ModList.get().getMods()) mods.put(mod.getModId(), mod.getVersion().toString());
        var materials = GTRegistries.MATERIALS.stream().map(m -> m.getResourceLocation().toString()).sorted().toList();
        var context = Map.of("revision", System.getProperty("gtoceum.smoke.revision", "unknown"), "phase", phase,
                "mods", mods, "materials", materials, "hosts", hosts(), "generators", generators);
        writeReport("routes-" + phase + ".json", Map.of("context", context, "routes", routes));
    }

    static void writeReport(String file, Object report) {
        try (var writer = java.nio.file.Files.newBufferedWriter(java.nio.file.Path.of(file))) {
            new com.google.gson.Gson().toJson(report, writer);
        } catch (java.io.IOException failure) {
            throw new java.io.UncheckedIOException(failure);
        }
    }
}
