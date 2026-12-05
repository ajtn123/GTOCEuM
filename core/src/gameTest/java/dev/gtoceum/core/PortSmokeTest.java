package dev.gtoceum.core;

import java.util.Arrays;
import java.util.List;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;

@EventBusSubscriber(modid = GtoceumCore.ID)
public final class PortSmokeTest {
    private PortSmokeTest() {}

    @SubscribeEvent
    public static void register(RegisterEvent event) {
        event.register(Registries.TEST_FUNCTION, tests ->
            tests.register(Identifier.fromNamespaceAndPath(GtoceumCore.ID, "core_loaded"), PortSmokeTest::checkProfile)
        );
    }

    private static void checkProfile(GameTestHelper helper) {
        helper.assertTrue(ModList.get().isLoaded(GtoceumCore.ID), "GTOCEuM Core must load");
        var level = helper.getLevel();
        var recipes = level.getServer().getRecipeManager();
        if (Boolean.getBoolean("gtoceum.smoke.vanilla_crafting_table")) {
            checkVanillaCraftingTable(helper, level);
        }

        for (var id : expectedIds("gtoceum.smoke.items")) {
            helper.assertTrue(BuiltInRegistries.ITEM.containsKey(id), "Missing pack item " + id);
        }
        for (var id : expectedIds("gtoceum.smoke.recipes")) {
            helper.assertTrue(recipes.byKey(ResourceKey.create(Registries.RECIPE, id)).isPresent(),
                "Missing pack recipe " + id);
        }
        helper.succeed();
    }

    private static void checkVanillaCraftingTable(GameTestHelper helper, ServerLevel level) {
        var key = ResourceKey.create(Registries.RECIPE, Identifier.withDefaultNamespace("crafting_table"));
        var recipe = level.getServer().getRecipeManager().byKey(key).orElseThrow();
        var planks = CraftingInput.of(2, 2, List.of(
            new ItemStack(Items.OAK_PLANKS), new ItemStack(Items.OAK_PLANKS),
            new ItemStack(Items.OAK_PLANKS), new ItemStack(Items.OAK_PLANKS)
        ));
        helper.assertTrue(recipe.value() instanceof CraftingRecipe craftingRecipe && craftingRecipe.matches(planks, level),
            "The vanilla crafting-table recipe must accept four planks");
    }

    private static List<Identifier> expectedIds(String property) {
        return Arrays.stream(System.getProperty(property, "").split(","))
            .map(String::strip)
            .filter(id -> !id.isEmpty())
            .map(Identifier::parse)
            .toList();
    }
}
