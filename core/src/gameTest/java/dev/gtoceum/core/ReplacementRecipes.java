// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import dev.gtoceum.core.api.recipe.CoreRecipes;
import dev.gtoceum.core.common.data.GTOMaterials;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.fml.ModList;

import java.util.List;

/** Exercise the installed replacements against the live recipe manager, including after a data reload. */
final class ReplacementRecipes {
    private ReplacementRecipes() {}

    static void check(GameTestHelper helper) {
        var mods = ModList.get();
        if (mods.isLoaded("botania")) BotaniaPackTest.checkCreativeCrafting(helper);
        if (mods.isLoaded("stellaris")) checkSpaceResearch(helper);
        if (mods.isLoaded("farmersdelight")) IntegrationChecks.cooking(helper);
        if (mods.isLoaded("world_of_silence")) silence(helper);
        if (mods.isLoaded("endrem")) {
            var eye = craft(helper, 2, Items.ENDER_EYE.getDefaultInstance(), item("endrem:witch_pupil"));
            helper.assertTrue(eye.is(item("endrem:witch_eye").getItem()) && !eye.isDamageableItem(),
                    "End Remastered custom eye crafting or durability changed");
        }
        if (mods.isLoaded("rechiseledae")) {
            var encoder = craft(helper, 3, Items.GLASS.getDefaultInstance(), item("rechiseled:chisel"),
                    Items.GLASS.getDefaultInstance(), Items.IRON_INGOT.getDefaultInstance(),
                    Items.COPPER_INGOT.getDefaultInstance(), Items.IRON_INGOT.getDefaultInstance());
            helper.assertTrue(encoder.is(item("rechiseledae:chiseling_pattern_encoder").getItem()), "AE pattern encoder");
            for (String block : List.of("certus_quartz_block_brick_bordered", "fluix_block_bricks", "sky_stone_block_bordered"))
                helper.assertTrue(item("rechiseledae:" + block).getItem() instanceof net.minecraft.world.item.BlockItem,
                        "Missing chiseling family " + block);
        }
    }

    private static void checkSpaceResearch(GameTestHelper helper) {
        var recipes = helper.getLevel().getServer().getRecipeManager();
        for (String path : List.of("assembler/planetary_gas_collector", "assembler_module/space_3d_printer",
                "assembler/space_station_energy_conversion_module"))
            helper.assertTrue(recipes.byKey(ResourceKey.create(Registries.RECIPE, GtoceumCore.id(path))).isEmpty(),
                    "Duplicate space recipe " + path);
        java.util.Map.of(
                "rocket_assembler/planetary_gas_collector", "laser_space_engineering",
                "rocket_assembler/space_3d_printer", "laser_space_engineering",
                "rocket_assembler/space_station_energy_conversion_module", "laser_space_engineering",
                "assembly_line/rocket_drive_7", "super_rocket_tech",
                "assembly_line/space_elevator", "space_elevator",
                "assembler/assembler_module", "space_elevator",
                "assembler/resource_collection_module", "space_elevator",
                "assembler_module/space_probe_surface_reception", "space_probe_surface_reception")
                .forEach((path, node) -> helper.assertTrue(job(helper, path).conditions.stream().anyMatch(c ->
                        c instanceof dev.gtoceum.core.common.recipe.condition.ResearchCondition research &&
                                !research.isReverse() && research.node().getSerializedName().equals(node)),
                        "Missing " + node + " gate on " + path));
    }

    private static ItemStack craft(GameTestHelper helper, int width, ItemStack... slots) {
        var input = CraftingInput.of(width, slots.length / width, List.of(slots));
        var level = helper.getLevel();
        return level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level)
                .orElseThrow(() -> new IllegalStateException("No recipe for " + input.items())).value().assemble(input);
    }

    private static GTRecipe job(GameTestHelper helper, String path) {
        return (GTRecipe) helper.getLevel().getServer().getRecipeManager()
                .byKey(ResourceKey.create(Registries.RECIPE, GtoceumCore.id(path)))
                .orElseThrow(() -> new IllegalStateException("Missing progression recipe " + path)).value();
    }

    private static ItemStack item(String id) {
        return BuiltInRegistries.ITEM.getOptional(Identifier.parse(id))
                .orElseThrow(() -> new IllegalStateException("Missing item " + id)).getDefaultInstance();
    }

    private static void silence(GameTestHelper helper) {
        var seed = job(helper, "autoclave/resonarium_seed");
        var quartz = item("world_of_silence:resonant_quarz");
        var dust = ChemicalHelper.get(TagPrefix.dust, GTMaterials.EchoShard);
        var inputs = RecipeHelper.getInputItems(seed);
        var medium = RecipeHelper.getInputFluids(seed).getFirst();
        helper.assertTrue(inputs.size() == 2 && inputs.stream().allMatch(stack -> stack.getCount() == 16)
                && inputs.stream().anyMatch(stack -> stack.is(quartz.getItem()))
                && inputs.stream().anyMatch(stack -> stack.is(dust.getItem()))
                && medium.getAmount() == 1000 && medium.getFluid() == GTOMaterials.TranscendingMatter.getFluid()
                && RecipeHelper.getOutputItems(seed).getFirst().is(ChemicalHelper.get(TagPrefix.gem,
                        GTOMaterials.Resonarium).getItem()), "Resonarium must use World of Silence quartz");
        if (!ModList.get().isLoaded("apothic_enchanting")) return;
        var soul = job(helper, "crystallization/soul_crystal");
        var product = RecipeHelper.getOutputItems(soul).getFirst();
        helper.assertTrue(product.getCount() == 4 && product.is(ChemicalHelper.get(TagPrefix.gem, GTOMaterials.SoulCrystal).getItem())
                && soul.getInputContents(ItemRecipeCapability.CAP).stream().anyMatch(input -> input.chance() == 0
                        && ItemRecipeCapability.CAP.of(input.content()).test(CoreRecipes.soulShelf().getDefaultInstance()))
                && RecipeHelper.getInputItems(soul).stream().anyMatch(stack -> stack.is(CoreRecipes.echoGrass())),
                "Soul Crystal requires Echo Grass and a reusable Soul-Touched Sculkshelf");
    }
}
