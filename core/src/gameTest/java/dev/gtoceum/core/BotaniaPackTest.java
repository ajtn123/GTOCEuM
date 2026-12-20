// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.api.GTValues;
import dev.gtoceum.core.common.data.machines.MagicPorts;
import dev.gtoceum.core.common.data.machines.ManaMachine;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.neoforged.fml.ModList;
import velrondevs.botania.api.recipe.PetalApothecaryRecipe;

final class BotaniaPackTest {
    static void check(GameTestHelper helper) {
        // The standalone core profile does not load the Botania stack.
        if (Boolean.getBoolean("gtoceum.smoke.reload")) {
            for (var id : new String[] { "botania", "extrabotany", "masterfulbotany" }) {
                helper.assertTrue(ModList.get().isLoaded(id), "Missing staged mod " + id);
            }
            helper.assertTrue(BuiltInRegistries.BLOCK.containsKey(Identifier.parse("botania:mana_pool")),
                    "Missing mana pool");
            recipe(helper, "extrabotany:aerialite_hammer");
            recipe(helper, "masterfulbotany:kvasir_mead");
            recipe(helper, "masterfulbotany:masterfulbotany_rune_rituals/mjoellnir");
            recipe(helper, "botania:runic_altar/wither_mana_rose");
            var trade = (velrondevs.botania.api.recipe.ElvenTradeRecipe) recipe(helper, "botania:elven_trade/elementium");
            helper.assertTrue(trade.match(java.util.List.of(item("botania:manasteel_ingot"), item("botania:manasteel_ingot"))).isPresent(),
                    "Native elven trade accepts two Manasteel for Elementium");
            var flowerTrade = (velrondevs.botania.api.recipe.ElvenTradeRecipe) recipe(helper,
                    "gtoceum_core:elven_trade/colorful_mystical_flower");
            var fertilizer = java.util.stream.IntStream.range(0, 4).mapToObj(i -> item("botania:fertilizer")).toList();
            helper.assertTrue(flowerTrade.match(fertilizer.subList(0, 3)).isEmpty() && flowerTrade.match(fertilizer).isPresent(),
                    "Elven trade requires all four Floral Fertilizer items");
            var flowers = flowerTrade.getOutputs().getFirst();
            helper.assertTrue(flowers.is(dev.gtoceum.core.common.data.GTOItems.COLORFUL_MYSTICAL_FLOWER.asItem()) &&
                    flowers.getCount() == 16, "Elven trade yields sixteen Colorful Mystical Flowers");
            var alfsteel = (velrondevs.masterfulbotany.common.crafting.InfuserRecipe) recipe(helper,
                    "masterfulbotany:masterfulbotany_infusion/alfsteel_ingot");
            helper.assertValueEqual(alfsteel.getManaUsage(), 1_500_000, "Native Alfsteel retains its full infusion cost");
            // The native plate makes the first Gaiasteel; the Mana Condenser needs its fluid as a catalyst.
            var gaiasteel = (velrondevs.botania.common.crafting.RecipeTerraPlate) recipe(helper,
                    "gtoceum_core:terrestrial_agglomeration/gaiasteel_ingot");
            var ingredients = gaiasteel.getIngredients();
            var result = gaiasteel.getResultItem(helper.getLevel().registryAccess());
            helper.assertTrue(gaiasteel.getMana() == 2_500_000 && ingredients.size() == 15 &&
                    result.is(item("gtoceum_core:gaiasteel_ingot").getItem()) &&
                    result.getCount() == 3 &&
                    ingredients.stream().filter(i -> i.test(item("masterfulbotany:alfsteel_ingot"))).count() == 3 &&
                    ingredients.stream().filter(i -> i.test(item("gtoceum_core:runerock_ingot"))).count() == 3 &&
                    ingredients.stream().anyMatch(i -> i.test(item("masterfulbotany:helheim_rune"))),
                    "Native Gaiasteel takes nine realm runes, three Alfsteel and three Runerock for three ingots");
            recipe(helper, "extrabotany:runic_altar/photonium_ingot");
            recipe(helper, "extrabotany:runic_altar/shadowium_ingot");
            recipe(helper, "extrabotany:pedestal_smash/spirit_fragment");
            recipe(helper, "extrabotany:pedestal_smash/gilded_potato_mashed");
            flower(helper, "munchdew", "light");
            flower(helper, "gourmaryllis", "shadow");
            flower(helper, "thermalily", "storm");
            flower(helper, "unactivated_wither_mana_rose", "light", "shadow", "storm");
            for (int tier = GTValues.ULV; tier <= GTValues.HV; tier++) {
                crafting(helper, ManaMachine.MANA_HULL[tier].getId());
                crafting(helper, ManaMachine.MANA_GENERATOR[tier].getId());
                if (tier == GTValues.ULV) continue;
                crafting(helper, ManaMachine.MANA_INPUT_HATCH[tier].getId());
                crafting(helper, ManaMachine.MANA_OUTPUT_HATCH[tier].getId());
                crafting(helper, MagicPorts.SOURCE_INPUT_HATCH[tier].getId());
                crafting(helper, MagicPorts.SOURCE_OUTPUT_HATCH[tier].getId());
            }
            crafting(helper, ManaMachine.PRIMITIVE_MAGIC_ENERGY[GTValues.LV].getId());
            crafting(helper, ManaMachine.PRIMITIVE_MAGIC_ENERGY[GTValues.MV].getId());
        }
        helper.succeed();
    }

    private static void flower(GameTestHelper helper, String flower, String... runes) {
        var recipe = recipe(helper, "botania:petal_apothecary/" + flower);
        helper.assertTrue(recipe instanceof PetalApothecaryRecipe, "Expected apothecary recipe for " + flower);
        var ingredients = ((PetalApothecaryRecipe) recipe).getIngredients();
        for (var rune : runes) {
            var id = Identifier.parse("botania:rune_" + rune);
            helper.assertTrue(BuiltInRegistries.ITEM.containsKey(id), "Missing rune " + id);
            var stack = new ItemStack(BuiltInRegistries.ITEM.getValue(id));
            helper.assertTrue(ingredients.stream().anyMatch(ingredient -> ingredient.test(stack)),
                    flower + " must require " + id);
        }
    }

    static void checkCreativeCrafting(GameTestHelper helper) {
        var core = item("gtoceum_core:max_integrated_control_core");
        for (String name : java.util.List.of("creative_pool", "creative_mana_tablet", "creative_corporea_spark",
                "infrangible_platform")) {
            var plate = (velrondevs.botania.api.recipe.TerrestrialAgglomerationRecipe)
                    recipe(helper, "botania:creative/terra_plate/" + name);
            var stacks = new java.util.ArrayList<ItemStack>();
            for (var ingredient : plate.getIngredients()) {
                if (!ingredient.test(core))
                    stacks.add(com.gregtechceu.gtceu.api.recipe.ingredient.SizedIngredientExtensions.getItems(ingredient)[0]);
            }
            var level = helper.getLevel();
            helper.assertFalse(plate.matches(net.minecraft.world.item.crafting.CraftingInput.of(stacks.size(), 1, stacks), level),
                    name + " accepted the old ingredients");
            stacks.add(core);
            var input = net.minecraft.world.item.crafting.CraftingInput.of(stacks.size(), 1, stacks);
            helper.assertTrue(plate.matches(input, level), name + " must accept exactly one MAX core");
            var result = plate.assemble(input, level.registryAccess());
            int mana = name.equals("creative_pool") || name.equals("creative_mana_tablet") ? 1_000_000 : 500_000;
            helper.assertTrue(plate.getMana() == mana && result.getCount() == (name.equals("infrangible_platform") ? 4 : 1),
                    name + " mana cost or output count changed");
            if (name.equals("creative_mana_tablet")) {
                var data = result.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
                helper.assertTrue(data != null && data.copyTag().getIntOr("creative", 0) == 1 &&
                        data.copyTag().getIntOr("mana", 0) == 500_000, "Lost creative tablet components");
            }
        }
    }

    private static ItemStack item(String id) {
        return BuiltInRegistries.ITEM.getOptional(Identifier.parse(id)).orElseThrow().getDefaultInstance();
    }

    private static void crafting(GameTestHelper helper, Identifier output) {
        recipe(helper, output.withPrefix("shaped/").toString());
    }

    private static Recipe<?> recipe(GameTestHelper helper, String id) {
        var key = ResourceKey.create(Registries.RECIPE, Identifier.parse(id));
        var loaded = helper.getLevel().getServer().getRecipeManager().byKey(key);
        helper.assertTrue(loaded.isPresent(), "Missing recipe " + id);
        return loaded.orElseThrow().value();
    }
}
