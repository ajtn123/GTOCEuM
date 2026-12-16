// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.data.recipe.CustomTags;
import dev.gtoceum.core.api.recipe.DataDiscs;
import dev.gtoceum.core.common.data.GTOItems;
import dev.gtoceum.core.common.recipe.Disassembly;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeMap;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static dev.gtoceum.core.common.data.GTORecipeTypes.*;

final class GeneratedRecipeTest {
    private GeneratedRecipeTest() {}

    static Set<String> salvageIds(RecipeMap recipes) {
        var ids = new HashSet<String>();
        for (var holder : recipes.byType(DISASSEMBLY_RECIPES.get())) ids.add(holder.id().identifier().toString());
        return ids;
    }

    static void check(GameTestHelper h) {
        var recipes = h.getLevel().recipeAccess().recipeMap();
        var blank = GTOItems.DATA_DISC.asStack();
        int solid = 0, gas = 0;
        var programs = new HashSet<String>();
        for (var holder : recipes.byType(ELEMENT_COPYING_RECIPES.get())) {
            var copy = holder.value();
            var name = copy.id.getPath().substring("element_copying/".length());
            var scan = (GTRecipe) recipes.byKey(ResourceKey.create(Registries.RECIPE,
                    GtoceumCore.id("scanner/element_" + name))).value();
            var disc = RecipeHelper.getOutputItems(scan).getFirst();
            var sampleItems = RecipeHelper.getOutputItems(copy);
            ItemStack expected;
            if (sampleItems.isEmpty()) {
                var sample = RecipeHelper.getOutputFluids(copy).getFirst();
                // Another mod can supply the first display stack of a shared fluid tag.
                var accepted = FluidRecipeCapability.CAP.of(scan.getInputContents(FluidRecipeCapability.CAP).getFirst().content());
                h.assertTrue(sample.getAmount() == 1000 && accepted.amount() == 1000 && accepted.test(sample),
                        "Scanner must accept a bucket of its own copied fluid " + name);
                expected = DataDiscs.element(sample);
                gas++;
            } else {
                var sample = sampleItems.getFirst();
                h.assertTrue(sample.getCount() == 1 && RecipeHelper.getInputItems(scan).stream()
                        .anyMatch(s -> ItemStack.matches(s, sample)), "Scan the exact dust for " + name);
                expected = DataDiscs.element(sample);
                solid++;
            }
            var feed = RecipeHelper.getInputFluids(copy).getFirst();
            var catalyst = copy.getInputContents(ItemRecipeCapability.CAP).getFirst();
            var selector = ItemRecipeCapability.CAP.of(catalyst.content());
            var first = ItemRecipeCapability.CAP.of(scan.getInputContents(ItemRecipeCapability.CAP).getFirst().content());
            h.assertTrue(ItemStack.matches(disc, expected) && programs.add(SupplyAudit.item(disc)) &&
                    first.test(blank) && !first.test(disc) && catalyst.chance() == 0 && selector.test(disc) &&
                    !selector.test(blank) && !selector.test(DataDiscs.component(new ItemStack(Items.IRON_INGOT))) &&
                    feed.is(GTMaterials.UUMatter.getFluid()) && feed.getAmount() == copy.duration &&
                    scan.duration == copy.duration * 256 && scan.getInputEUt().getTotalEU() == 480 &&
                    copy.getInputEUt().getTotalEU() == GTValues.V[GTValues.UXV], "Program and mass for " + name);
        }
        h.assertTrue(solid == 108 && gas == 16, "Element discs " + solid + " solids and " + gas + " fluids");
        var tools = new HashSet<net.minecraft.world.item.Item>();
        for (var holder : recipes.byType(THREE_DIMENSIONAL_PRINTER_RECIPES.get())) {
            var job = holder.value();
            if (!job.id.getPath().contains("_to_disposable_")) continue;
            var output = RecipeHelper.getOutputItems(job).getFirst();
            tools.add(output.getItem());
            h.assertTrue(output.getCount() > 0 && job.getInputEUt().getTotalEU() == GTValues.VA[GTValues.ULV] &&
                    job.getInputContents(ItemRecipeCapability.CAP).getFirst().chance() == 0 &&
                    RecipeHelper.getInputFluids(job).getFirst().getAmount() == GTValues.L / 2, "Tool mold " + job.id);
        }
        h.assertTrue(tools.size() == 8, "Missing printable tool types " + tools);
        var ids = salvageIds(recipes);
        h.assertTrue(ids.stream().anyMatch(s -> s.contains("disassembly/gtoceum_core/")) &&
                        ids.stream().anyMatch(s -> s.contains("disassembly/gtceu/")) &&
                        ids.stream().noneMatch(s -> s.endsWith("_electric_motor")), "Active disassembly families");
        reverse(h);
    }

    private static void reverse(GameTestHelper h) {
        var job = ASSEMBLER_RECIPES.recipeBuilder(GtoceumCore.id("salvage_fixture"))
                .inputItems(Items.IRON_INGOT, 3).inputItems(CustomTags.LV_CIRCUITS, 2)
                .notConsumable(Items.STICK).chancedInput(Ingredient.of(Items.DIAMOND), 100)
                .inputFluids(GTMaterials.Water, 144).outputItems(Items.BRICKS, 2).duration(37).EUt(16).build();
        var first = new RecipeHolder<>(ResourceKey.create(Registries.RECIPE, job.id), job);
        var duplicate = new RecipeHolder<>(ResourceKey.create(Registries.RECIPE, GtoceumCore.id("other")), job);
        var results = new ArrayList<RecipeHolder<?>>();
        Disassembly.register(List.of(first, duplicate), results::add);
        h.assertTrue(results.isEmpty(), "Ambiguous outputs must not be reversible");
        Disassembly.register(List.of(first), results::add);
        h.assertTrue(results.size() == 1, "A single recipe must have a disassembly job");
        var reverse = (GTRecipe) results.getFirst().value();
        var input = ItemRecipeCapability.CAP.of(reverse.getInputContents(ItemRecipeCapability.CAP).getFirst().content());
        var decorated = new ItemStack(Items.BRICKS, 2);
        decorated.set(DataComponents.CUSTOM_NAME, Component.literal("Keep me"));
        h.assertTrue(input.count() == 2 && input.test(new ItemStack(Items.BRICKS, 2)) && !input.test(decorated),
                "Salvage must require a full batch of plain items");
        var returned = RecipeHelper.getOutputItems(reverse);
        var liquids = RecipeHelper.getOutputFluids(reverse);
        h.assertTrue(liquids.size() == 1, "Expected the guaranteed fluid back, got " + liquids + " from " +
                RecipeHelper.getInputFluids(job));
        h.assertTrue(returned.size() == 2 && returned.getFirst().is(Items.IRON_INGOT) &&
                returned.getFirst().getCount() == 3 && returned.getLast().is(GTOItems.UNIVERSAL_CIRCUIT[GTValues.LV].asItem()) &&
                returned.getLast().getCount() == 2 && liquids.getFirst().getAmount() == 144 &&
                reverse.duration == 37 && reverse.getInputEUt().getTotalEU() == 16, "Unexpected salvage " + returned);
    }
}
