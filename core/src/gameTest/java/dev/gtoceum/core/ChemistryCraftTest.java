// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.chemical.material.ItemMaterialData;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.api.recipe.ingredient.SizedIngredientExtensions;
import com.gregtechceu.gtceu.api.registry.registrate.entry.GTRecipeTypeEntry;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import com.gregtechceu.gtceu.common.data.machines.GTMultiMachines;
import com.gregtechceu.gtceu.data.recipe.CustomTags;
import com.gregtechceu.gtceu.data.recipe.VanillaRecipeHelper;
import dev.gtoceum.core.common.data.GTOItems;
import dev.gtoceum.core.common.data.GTOMachines;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import dev.gtoceum.core.common.data.machines.MultiBlockA;
import dev.gtoceum.core.common.data.machines.MultiBlockB;
import dev.gtoceum.core.common.data.machines.MultiBlockC;
import dev.gtoceum.core.common.data.machines.MultiBlockG;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.ShapedRecipe;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static com.gregtechceu.gtceu.api.GTValues.ULV;
import static com.gregtechceu.gtceu.api.GTValues.VA;
import static com.gregtechceu.gtceu.data.recipe.GTCraftingComponents.*;

/** Check each enabled tier in the final map, including both ways to reclaim materials. */
final class ChemistryCraftTest {
    private ChemistryCraftTest() {}

    static void check(GameTestHelper h) {
        large(h);
        cleaningHatches(h);
        scanner(h, GTValues.UV, "upgrade_zpm_scanner");
        scanner(h, GTValues.UHV, "upgrade_uv_scanner");
        sturdyCasing(h);
        hand(h, "gas_compressor", MultiBlockG.GAS_COMPRESSOR.asStack());
        hand(h, "reaction_furnace", MultiBlockB.REACTION_FURNACE.asStack());
        hand(h, "liquefaction_furnace", MultiBlockB.LIQUEFACTION_FURNACE.asStack());
        hand(h, "crystallization_chamber", MultiBlockG.CRYSTALLIZATION_CHAMBER.asStack());
        var bank = hand(h, GtoceumCore.id("shaped/large_cracker"), MultiBlockA.LARGE_CRACKER.asStack());
        h.assertTrue(bank.getIngredients().get(4).isEmpty(), "The separate Cracking Unit must only be paid for once");
        hand(h, "large_crystallization_chamber", MultiBlockG.LARGE_CRYSTALLIZATION_CHAMBER.asStack());
        hand(h, "chemical_vapor_deposition", MultiBlockC.CHEMICAL_VAPOR_DEPOSITION.asStack());
        controllers(h, GTRecipeTypes.ASSEMBLER_RECIPES, "wood_distillation", "dissolving_tank",
                "digestion_tank", "vacuum_drying_furnace", "petrochemical_plant", "rare_earth_centrifugal");
        controllers(h, GTRecipeTypes.ASSEMBLY_LINE_RECIPES, "chemical_plant", "large_chemical_plant",
                "integrated_vapor_deposition_system", "flotation_cell_regulator",
                "comprehensive_tombarthite_processing_facility", "mega_bath_tank", "mega_vacuum_drying_furnace",
                "cracker_hub", "high_temperature_reaction_hub", "fuel_refining_complex",
                "compound_distillation_fractionator", "mega_brewer", "dissolution_core", "flotation_cell_regulator_mega",
                "molecular_oscillation_dehydrator", "magnetic_energy_reaction_furnace", "giant_electrochemical_workstation");
        check(h, ULV, GTOMachines.ULV_CHEMICAL_REACTOR[0].asStack(), GTOItems.ULV_ELECTRIC_MOTOR.asStack(), Items.GLASS);
        for (var entry : GTMachines.CHEMICAL_REACTOR) {
            if (entry == null) continue;
            int tier = entry.get().getTier();
            check(h, tier, entry.asStack(), (ItemStack) MOTOR.get(tier), PIPE_REACTOR.get(tier));
        }
    }

    private static void scanner(GameTestHelper h, int tier, String upgrade) {
        var scanner = GTMachines.SCANNER[tier].asStack();
        var id = BuiltInRegistries.ITEM.getKey(scanner.getItem());
        var slots = hand(h, id.withPrefix("shaped/"), scanner).getIngredients();
        var job = ChemistryCatalogTest.recipe(h, GTRecipeTypes.ASSEMBLER_RECIPES, GtoceumCore.id("assembler/" + upgrade));
        var inputs = RecipeHelper.getInputItems(job);
        h.assertTrue(ItemStack.matches(RecipeHelper.getOutputItems(job).getFirst(), scanner)
                        && inputs.size() == 6 && inputs.getFirst().is(GTMachines.SCANNER[tier - 1].asItem())
                        && inputs.getFirst().getCount() == 2 && inputs.get(5).getCount() == 2
                        && slots.get(3).orElseThrow().test(inputs.get(5)) && slots.get(5).orElseThrow().test(inputs.get(5))
                        && slots.get(4).orElseThrow().test(inputs.get(1))
                        && slots.get(7).orElseThrow().test(inputs.get(2)) == (tier == GTValues.UHV)
                        && slots.get(1).orElseThrow().test(inputs.get(3)) == (tier == GTValues.UHV),
                "Scanner hardware changed, recheck common refunds for " + id);
        var type = GTORecipeTypes.DISASSEMBLY_RECIPES;
        var reverse = ChemistryCatalogTest.recipe(h, type,
                GtoceumCore.id(type.get().id.getPath() + "/gtceu/" + id.getPath()));
        var parts = RecipeHelper.getOutputItems(reverse);
        var expected = tier == GTValues.UV ? List.of(inputs.get(1)) : inputs.subList(1, 4);
        h.assertTrue(RecipeHelper.getOutputFluids(reverse).isEmpty() && parts.size() == expected.size() &&
                        expected.stream().allMatch(part -> parts.stream().anyMatch(item -> ItemStack.matches(part, item))),
                "Dismantling " + id + " must only recover components used by both construction paths");
        if (tier != GTValues.UV) return;
        var bill = VanillaRecipeHelper.getRecyclingIngredients(1, "WHW", 'W', inputs.get(5), 'H', inputs.get(1));
        var credit = ItemMaterialData.getMaterialInfo(scanner.getItem());
        h.assertTrue(credit != null && !credit.getMaterials().isEmpty() && credit.getMaterials().stream().allMatch(stack ->
                        bill.getMaterials().stream().anyMatch(max -> stack.material() == max.material() && stack.amount() <= max.amount())),
                "A UV scanner must only recycle into its hull and two cables");
        var arc = ChemistryCatalogTest.recipe(h, GTRecipeTypes.ARC_FURNACE_RECIPES, GTCEu.id("arc_furnace/arc_uv_scanner"));
        var grind = ChemistryCatalogTest.recipe(h, GTRecipeTypes.MACERATOR_RECIPES, GTCEu.id("macerator/macerate_uv_scanner"));
        for (var scrap : List.of(arc, grind)) {
            h.assertTrue(RecipeHelper.getOutputItems(scrap).stream().noneMatch(output ->
                            ChemicalHelper.getMaterialStack(output).material() == GTMaterials.Americium.value()),
                    "ZPM instruments must not supply americium through " + scrap.id);
        }
    }

    private static void sturdyCasing(GameTestHelper h) {
        var casing = GTBlocks.CASING_HSSE_STURDY.asStack(2);
        var frame = ChemicalHelper.get(TagPrefix.frameGt, GTMaterials.Tungsten);
        var plates = ChemicalHelper.get(TagPrefix.plate, GTMaterials.HSSE, 6);
        var slots = hand(h, GTCEu.id("shaped/casing_hsse_sturdy"), casing).getIngredients();
        var weld = ChemistryCatalogTest.recipe(h, GTRecipeTypes.WELDER_RECIPES, GTCEu.id("welder/casing_hsse_sturdy"));
        var items = RecipeHelper.getInputItems(weld);
        h.assertTrue(slots.get(4).orElseThrow().test(frame)
                        && slots.stream().filter(slot -> slot.isPresent() && slot.get().test(plates)).count() == 6
                        && items.stream().anyMatch(item -> ItemStack.matches(item, frame))
                        && items.stream().anyMatch(item -> ItemStack.matches(item, plates))
                        && ItemStack.matches(RecipeHelper.getOutputItems(weld).getFirst(), casing),
                "Sturdy casings must take the same tungsten frame and HSS-E plates by hand and in the Welder");
        var arc = ChemistryCatalogTest.recipe(h, GTRecipeTypes.ARC_FURNACE_RECIPES,
                GTCEu.id("arc_furnace/arc_sturdy_machine_casing"));
        var grind = ChemistryCatalogTest.recipe(h, GTRecipeTypes.MACERATOR_RECIPES,
                GTCEu.id("macerator/macerate_sturdy_machine_casing"));
        for (var job : List.of(arc, grind)) {
            var prefix = job == arc ? TagPrefix.ingot : TagPrefix.dust;
            var scrap = RecipeHelper.getOutputItems(job);
            h.assertTrue(scrap.size() == 2
                            && scrap.stream().anyMatch(item -> ItemStack.matches(item, ChemicalHelper.get(prefix, GTMaterials.HSSE, 3)))
                            && scrap.stream().anyMatch(item -> ItemStack.matches(item, ChemicalHelper.get(prefix, GTMaterials.Tungsten))),
                    "Sturdy casings must only return HSS-E and tungsten in " + job.id + ", got " + scrap);
        }
    }

    private static void cleaningHatches(GameTestHelper h) {
        var base = GTMachines.CLEANING_MAINTENANCE_HATCH.asStack();
        var upgrade = GTOMachines.CLEANING_CONFIGURATION_MAINTENANCE_HATCH.asStack();
        hand(h, "cleaning_maintenance_hatch", base);
        hand(h, "cleaning_configuration_maintenance_hatch", upgrade);
        // GT8 registers a UV hatch first. The four corners of this craft use the pack's
        // replacement, so their recycling bill must exclude the original UV robot arms.
        var bill = VanillaRecipeHelper.getRecyclingIngredients(1, "A A", " C ", "A A",
                'A', base, 'C', GTOMachines.AUTO_CONFIGURATION_MAINTENANCE_HATCH.asItem());
        var credit = ItemMaterialData.getMaterialInfo(upgrade.getItem());
        h.assertTrue(credit != null && !credit.getMaterials().isEmpty() && credit.getMaterials().stream().allMatch(stack ->
                        bill.getMaterials().stream().anyMatch(max -> stack.material() == max.material() && stack.amount() <= max.amount())),
                "The cleaning hatch upgrade must inherit the four installed HV hatches");
        // The sterile and law upgrades inherit this bill through their intermediate hatches.
        for (var item : List.of(base, upgrade, GTOMachines.STERILE_CONFIGURATION_CLEANING_MAINTENANCE_HATCH.asStack(),
                GTOMachines.LAW_CONFIGURATION_CLEANING_MAINTENANCE_HATCH.asStack())) {
            var path = BuiltInRegistries.ITEM.getKey(item.getItem()).getPath();
            var arc = ChemistryCatalogTest.recipe(h, GTRecipeTypes.ARC_FURNACE_RECIPES,
                    GTCEu.id("arc_furnace/arc_" + path));
            var grind = ChemistryCatalogTest.recipe(h, GTRecipeTypes.MACERATOR_RECIPES,
                    GTCEu.id("macerator/macerate_" + path));
            for (var job : List.of(arc, grind)) {
                h.assertTrue(RecipeHelper.getInputItems(job).getFirst().is(item.getItem())
                                && RecipeHelper.getOutputItems(job).stream().noneMatch(output ->
                                        ChemicalHelper.getMaterialStack(output).material() == GTMaterials.Americium.value()),
                        "Unpaid UV materials in " + job.id);
            }
        }
    }

    private static void hand(GameTestHelper h, String name, ItemStack expected) {
        hand(h, GtoceumCore.id("shaped/" + name), expected);
    }

    private static ShapedRecipe hand(GameTestHelper h, Identifier name, ItemStack expected) {
        var holder = h.getLevel().recipeAccess().recipeMap().byKey(ResourceKey.create(Registries.RECIPE, name));
        h.assertTrue(holder != null && holder.value() instanceof ShapedRecipe, "Missing hand craft " + name);
        var recipe = (ShapedRecipe) holder.value();
        var grid = recipe.getIngredients().stream().map(slot -> slot.map(ingredient ->
                Arrays.stream(SizedIngredientExtensions.getItems(ingredient)).filter(ingredient::test)
                        .findFirst().orElseThrow(() -> new AssertionError("Empty ingredient for " + name)))
                .orElse(ItemStack.EMPTY)).toList();
        var input = CraftingInput.of(recipe.getWidth(), recipe.getHeight(), grid);
        h.assertTrue(recipe.matches(input, h.getLevel()) && ItemStack.matches(recipe.assemble(input), expected),
                "Wrong or uncraftable output for " + name);
        return recipe;
    }

    private static void controllers(GameTestHelper h, GTRecipeTypeEntry type, String... names) {
        for (String name : names) {
            var id = GtoceumCore.id(type.get().id.getPath() + "/" + name);
            var recipe = ChemistryCatalogTest.recipe(h, type, id);
            var items = RecipeHelper.getInputItems(recipe);
            var products = RecipeHelper.getOutputItems(recipe);
            h.assertTrue(items.stream().noneMatch(s -> s.isEmpty() || s.is(Items.BARRIER)) &&
                    products.size() == 1 && products.getFirst().getCount() == 1, "Invalid components for " + id);
            var tool = switch (name) {
                case "petrochemical_plant" -> MultiBlockA.CHEMICAL_PLANT.asStack();
                case "flotation_cell_regulator_mega" -> MultiBlockA.INDUSTRIAL_FLOTATION_CELL.asStack();
                default -> ItemStack.EMPTY;
            };
            var inputs = recipe.getInputContents(ItemRecipeCapability.CAP);
            long retained = inputs.stream().filter(entry -> entry.chance() == 0).count();
            h.assertTrue(retained == (tool.isEmpty() ? 0 : 1), "Unexpected retained input for " + id);
            if (tool.isEmpty()) continue;
            h.assertTrue(inputs.getLast().chance() == 0 && ItemStack.matches(items.getLast(), tool),
                    "The earlier controller must stay in the final input slot for " + id);
            var reverse = GTORecipeTypes.DISASSEMBLY_RECIPES;
            var result = BuiltInRegistries.ITEM.getKey(products.getFirst().getItem());
            var salvage = ChemistryCatalogTest.recipe(h, reverse, GtoceumCore.id(
                    reverse.get().id.getPath() + "/" + result.getNamespace() + "/" + result.getPath()));
            h.assertTrue(RecipeHelper.getOutputItems(salvage).stream().noneMatch(s -> s.is(tool.getItem())),
                    "Dismantling duplicated a reusable controller for " + id);
        }
    }

    private static void large(GameTestHelper h) {
        var machine = GTMultiMachines.LARGE_CHEMICAL_REACTOR.asStack();
        var id = BuiltInRegistries.ITEM.getKey(machine.getItem());
        var shaped = h.getLevel().recipeAccess().recipeMap()
                .byKey(ResourceKey.create(Registries.RECIPE, id.withPrefix("shaped/")));
        h.assertTrue(shaped != null && shaped.value() instanceof ShapedRecipe, "Missing large controller craft");
        var craft = (ShapedRecipe) shaped.value();
        var pipe = ChemicalHelper.get(TagPrefix.pipeNormalFluid, GTMaterials.Steel);
        var rotor = ChemicalHelper.get(TagPrefix.rotor, GTMaterials.Steel);
        var motor = GTItems.ELECTRIC_MOTOR_MV.asStack();
        var hull = GTMachines.HULL[GTValues.MV].asStack();
        var circuit = GTItems.ELECTRONIC_CIRCUIT_MV.asStack();
        var grid = new ArrayList<>(List.of(circuit, rotor, circuit.copy(), pipe, motor, pipe.copy(),
                ItemStack.EMPTY, hull, ItemStack.EMPTY));
        var input = CraftingInput.of(3, 3, grid);
        h.assertTrue(craft.matches(input, h.getLevel()) && ItemStack.matches(craft.assemble(input), machine),
                "The large controller must be craftable at MV before PTFE");
        grid.set(0, ItemStack.EMPTY);
        h.assertFalse(craft.matches(CraftingInput.of(3, 3, grid), h.getLevel()), "Expected two MV circuits");
        var bill = VanillaRecipeHelper.getRecyclingIngredients(1, " R ", "PMP", " H ",
                'R', rotor, 'P', pipe, 'M', motor, 'H', hull);
        var credit = ItemMaterialData.getMaterialInfo(machine.getItem());
        h.assertTrue(credit != null && !credit.getMaterials().isEmpty() && credit.getMaterials().stream().allMatch(stack ->
                        bill.getMaterials().stream().anyMatch(max -> stack.material() == max.material() && stack.amount() <= max.amount())),
                "Large reactor recycling must only credit the MV hardware");
    }

    private static void check(GameTestHelper h, int tier, ItemStack machine, ItemStack motor, Object pipe) {
        var id = BuiltInRegistries.ITEM.getKey(machine.getItem());
        var assembler = GTRecipeTypes.ASSEMBLER_RECIPES;
        var batch = ChemistryCatalogTest.recipe(h, assembler,
                id.withPrefix(assembler.get().id.getPath() + "/").withSuffix("_batch"));
        var parts = RecipeHelper.getInputItems(batch);
        var products = RecipeHelper.getOutputItems(batch);
        h.assertTrue(parts.stream().map(ItemStack::getCount).toList().equals(List.of(4, 4, 4, 4, 4, 2))
                        && parts.get(0).is(GTMachines.HULL[tier].asItem()) && parts.get(1).is(motor.getItem())
                        && parts.get(5).is(CustomTags.CIRCUITS_ARRAY[tier])
                        && batch.getInputContents(ItemRecipeCapability.CAP).stream().allMatch(c -> c.chance() == c.maxChance())
                        && products.size() == 1 && products.getFirst().is(machine.getItem()) && products.getFirst().getCount() == 4
                        && batch.duration == 400 && batch.getInputEUt().voltage() == VA[tier],
                "Invalid reactor batch or circuit discount for " + id);

        // Use the very same six components, in hand-crafting order, one of each.
        var shaped = h.getLevel().recipeAccess().recipeMap()
                .byKey(ResourceKey.create(Registries.RECIPE, id.withPrefix("shaped/")));
        h.assertTrue(shaped != null && shaped.value() instanceof ShapedRecipe, "Missing hand craft for " + id);
        var craft = (ShapedRecipe) shaped.value();
        var grid = new ArrayList<ItemStack>();
        for (int slot : List.of(3, 2, 4, 1, 5, 0)) grid.add(parts.get(slot).copyWithCount(1));
        var hand = CraftingInput.of(2, 3, grid);
        h.assertTrue(craft.matches(hand, h.getLevel()) && ItemStack.matches(craft.assemble(hand), machine),
                "Expected one reactor from six components for " + id);
        grid.set(4, ItemStack.EMPTY);
        h.assertFalse(craft.matches(CraftingInput.of(2, 3, grid), h.getLevel()), "Missing circuit accepted for " + id);

        // Recycling must never value more hardware than one reactor costs in the cheaper batch.
        var bill = VanillaRecipeHelper.getRecyclingIngredients(1, "GR", "WE", " M",
                'G', pipe, 'R', ROTOR.get(tier), 'W', CABLE.get(tier), 'E', motor, 'M', HULL.get(tier));
        var credit = ItemMaterialData.getMaterialInfo(machine.getItem());
        h.assertTrue(credit != null && !credit.getMaterials().isEmpty() && credit.getMaterials().stream().allMatch(stack ->
                        bill.getMaterials().stream().anyMatch(max -> stack.material() == max.material() && stack.amount() <= max.amount())),
                "Incorrect recycling credit for " + id);

        var reverse = GTORecipeTypes.DISASSEMBLY_RECIPES;
        var salvage = ChemistryCatalogTest.recipe(h, reverse,
                GtoceumCore.id(reverse.get().id.getPath() + "/" + id.getNamespace() + "/" + id.getPath()));
        var input = RecipeHelper.getInputItems(salvage);
        int circuits = RecipeHelper.getOutputItems(salvage).stream()
                .filter(item -> item.is(GTOItems.UNIVERSAL_CIRCUIT[tier].asItem())).mapToInt(ItemStack::getCount).sum();
        h.assertTrue(input.size() == 1 && ItemStack.matches(input.getFirst(), machine.copyWithCount(4)) && circuits == 2,
                "Dismantling must recover two circuits from four reactors for " + id);
    }
}
