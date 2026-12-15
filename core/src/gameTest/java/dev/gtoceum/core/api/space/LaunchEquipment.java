// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.space;

import com.gregtechceu.gtceu.api.recipe.ingredient.SizedIngredientExtensions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.ShapedRecipe;
import org.exodusstudio.stellaris.common.data.recipes.RocketStationRecipe;
import org.exodusstudio.stellaris.common.data.recipes.input.RocketStationInput;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;

/** Exercise the loaded crafting patterns with tag representatives, then use their parts in the engineering station. */
final class LaunchEquipment {
    static void check(GameTestHelper helper) {
        var level = helper.getLevel();
        var recipes = level.getServer().getRecipeManager().getRecipes();
        var parts = new HashMap<String, ItemStack>();
        for (String name : List.of("space_suit_helmet", "space_suit_chestplate", "space_suit_leggings",
                "space_suit_boots", "space_suit_oxygen_module_tier_1", "fluid_cell", "engineering_station",
                "titanium_plating_block", "rocket_launch_pad", "rocket_fin", "rocket_engine", "rocket_nose_cone")) {
            var id = Identifier.fromNamespaceAndPath("stellaris", name);
            var recipe = (ShapedRecipe) recipes.stream().filter(h -> h.id().identifier().equals(id))
                    .findFirst().orElseThrow(() -> new AssertionError("Missing " + id)).value();
            var grid = CraftingInput.of(recipe.getWidth(), recipe.getHeight(), recipe.getIngredients().stream()
                    .map(slot -> slot.map(LaunchEquipment::sample).orElse(ItemStack.EMPTY)).toList());
            helper.assertTrue(recipe.matches(grid, level), "Uncraftable " + id);
            var result = recipe.assemble(grid);
            helper.assertTrue(BuiltInRegistries.ITEM.getKey(result.getItem()).equals(id), "Wrong output for " + id);
            parts.put(name, result);
        }
        var pos = new BlockPos(7, 2, 10);
        helper.setBlock(pos, BuiltInRegistries.BLOCK.getValue(Identifier.parse("stellaris:engineering_station")));
        var station = helper.getBlockEntity(pos, org.exodusstudio.stellaris.common.blocks.entities.machines.EngineeringStationBlockEntity.class);
        var rocket = (RocketStationRecipe) recipes.stream()
                .filter(h -> h.id().identifier().equals(Identifier.parse("stellaris:rocket"))).findFirst().orElseThrow().value();
        var slots = NonNullList.<ItemStack>create();
        for (var ingredient : rocket.recipeItems()) {
            slots.add(parts.values().stream().filter(ingredient::test).findFirst()
                    .orElseGet(() -> sample(ingredient)).copyWithCount(1));
        }
        var input = new RocketStationInput(station, slots);
        helper.assertTrue(rocket.matches(input, level) && rocket.assemble(input).is(
                BuiltInRegistries.ITEM.getValue(Identifier.parse("stellaris:rocket"))), "Engineering station rocket");
    }

    private static ItemStack sample(Ingredient ingredient) {
        return Arrays.stream(SizedIngredientExtensions.getItems(ingredient)).filter(ingredient::test)
                .findFirst().orElseThrow(() -> new AssertionError("Empty launch ingredient " + ingredient));
    }
}
