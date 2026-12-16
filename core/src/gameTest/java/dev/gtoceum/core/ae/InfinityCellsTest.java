// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.storage.StorageCells;
import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.ingredient.SizedIngredientExtensions;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import java.util.HashSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

final class InfinityCellsTest {
    private static final IActionSource SOURCE = IActionSource.empty();

    private InfinityCellsTest() {}

    static void check(GameTestHelper helper) {
        var recipes = helper.getLevel().getServer().getRecipeManager().recipeMap()
                .byType(GTORecipeTypes.ASSEMBLER_RECIPES.get()).stream()
                .map(holder -> (GTRecipe) holder.value())
                .filter(recipe -> recipe.id.getPath().contains("infinity_")).toList();
        var colors = new HashSet<DyeColor>();
        for (var color : DyeColor.values()) {
            var name = color.getName() + "_concrete";
            var cell = item("gtoceum_core:infinity_" + name + "_cell");
            var expected = AEItemKey.of(BuiltInRegistries.ITEM.getValue(
                    Identifier.parse("minecraft:" + name)));
            helper.assertTrue(cell instanceof com.glodblock.github.extendedae.common.items.ItemInfinityCell,
                    "Registered infinity cell for " + name);
            var actual = new ItemStack(cell);
            var inventory = StorageCells.getCellInventory(actual, null);
            helper.assertTrue(inventory != null && inventory.isInfinite(), "Infinite storage cell for " + name);
            helper.assertTrue(expected.equals(((com.glodblock.github.extendedae.common.items.ItemInfinityCell) cell).getRecord()),
                    "Correct resource mapping for " + name);
            helper.assertTrue(inventory.isInfinite(expected) && !inventory.isInfinite(AEItemKey.of(Items.STONE))
                    && inventory.getAvailableStacks().get(expected) == Integer.MAX_VALUE, "Only matching resource is infinite");
            helper.assertTrue(inventory.insert(expected, 7, Actionable.SIMULATE, SOURCE) == 7
                    && inventory.extract(expected, 11, Actionable.SIMULATE, SOURCE) == 11,
                    "Matching item accepts and supplies stock for " + name);
            helper.assertTrue(inventory.insert(expected, Long.MAX_VALUE, Actionable.SIMULATE, SOURCE) == Long.MAX_VALUE
                    && inventory.extract(expected, Long.MAX_VALUE, Actionable.SIMULATE, SOURCE) == Long.MAX_VALUE,
                    "Long-quantity matching item access for " + name);
            helper.assertTrue(inventory.insert(AEItemKey.of(Items.STONE), 1, Actionable.SIMULATE, SOURCE) == 0
                    && inventory.extract(AEItemKey.of(Items.STONE), 1, Actionable.SIMULATE, SOURCE) == 0
                    && inventory.insert(AEFluidKey.of(net.minecraft.world.level.material.Fluids.WATER), 1,
                            Actionable.SIMULATE, SOURCE) == 0,
                    "Rejects unrelated item for " + name);

            var recipe = recipes.stream().filter(candidate -> candidate.id.getPath().endsWith("/infinity_" + name + "_cell"))
                    .findFirst().orElse(null);
            helper.assertTrue(recipe != null, "Assembler recipe for " + name);
            if (recipe != null) {
                helper.assertTrue(recipe.getOutputContents(ItemRecipeCapability.CAP).stream()
                        .anyMatch(entry -> ItemRecipeCapability.CAP.of(entry.content()).test(new ItemStack(cell))),
                        "Recipe outputs matching cell for " + name);
                var fluids = recipe.getInputContents(FluidRecipeCapability.CAP);
                var dye = com.gregtechceu.gtceu.common.data.GTMaterials.DYE_MATERIALS.get(color).getFluid(64 * 144);
                helper.assertTrue(fluids.size() == 1 && SizedIngredientExtensions.getFluids(
                        FluidRecipeCapability.CAP.of(fluids.getFirst().content()))[0].is(dye.getFluid())
                        && SizedIngredientExtensions.getFluids(FluidRecipeCapability.CAP.of(
                                fluids.getFirst().content()))[0].getAmount() == 64 * 144,
                        "Correct dye fluid and quantity for " + name);
            }
            colors.add(color);
        }
        helper.assertTrue(colors.size() == 16, "All concrete colors covered");

        var mods = net.neoforged.fml.ModList.get();
        if (mods.isLoaded("factory_blocks") && mods.isLoaded("easy_villagers")) {
            var cell = item("gtoceum_core:infinity_factory_cell");
            var target = item("factory_blocks:factory");
            helper.assertTrue(cell instanceof com.glodblock.github.extendedae.common.items.ItemInfinityCell
                    && AEItemKey.of(target).equals(((com.glodblock.github.extendedae.common.items.ItemInfinityCell) cell).getRecord()),
                    "Optional Factory cell resource mapping");
            var recipe = recipes.stream().filter(r -> r.id.getPath().endsWith("/infinity_factory_cell"))
                    .findFirst().orElseThrow();
            var villager = helper.spawn(net.minecraft.world.entity.EntityType.VILLAGER, 3, 3, 3);
            var player = net.neoforged.neoforge.common.util.FakePlayerFactory.get(helper.getLevel(),
                    new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "Villager-Test"));
            de.maxhenkel.easyvillagers.events.VillagerEvents.pickUp(villager, player);
            var captured = player.getMainHandItem();
            helper.assertTrue(villager.isRemoved() && captured.is(item("easy_villagers:villager"))
                    && recipe.getInputContents(ItemRecipeCapability.CAP).stream().anyMatch(input -> {
                        var ingredient = ItemRecipeCapability.CAP.of(input.content());
                        return ingredient.count() == 6 && ingredient.ingredient().test(captured);
                    }), "The Factory recipe accepts the six villagers obtainable through pickup");
        }
    }

    private static Item item(String id) {
        return BuiltInRegistries.ITEM.getOptional(Identifier.parse(id)).orElseThrow();
    }
}
