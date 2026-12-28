// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.chemical.material.ItemMaterialData;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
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
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.ShapedRecipe;

import java.util.ArrayList;
import java.util.List;

import static com.gregtechceu.gtceu.api.GTValues.ULV;
import static com.gregtechceu.gtceu.api.GTValues.VA;
import static com.gregtechceu.gtceu.data.recipe.GTCraftingComponents.*;

/** Check each enabled tier in the final map, including both ways to reclaim materials. */
final class ChemistryCraftTest {
    private ChemistryCraftTest() {}

    static void check(GameTestHelper h) {
        large(h);
        check(h, ULV, GTOMachines.ULV_CHEMICAL_REACTOR[0].asStack(), GTOItems.ULV_ELECTRIC_MOTOR.asStack(), Items.GLASS);
        for (var entry : GTMachines.CHEMICAL_REACTOR) {
            if (entry == null) continue;
            int tier = entry.get().getTier();
            check(h, tier, entry.asStack(), (ItemStack) MOTOR.get(tier), PIPE_REACTOR.get(tier));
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
