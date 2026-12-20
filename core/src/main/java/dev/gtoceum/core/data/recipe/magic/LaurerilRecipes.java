// Adapted from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6:
// src/main/java/com/gtocore/data/recipe/magic/{ArsNouveauRecipes,BotaniaRecipes,MagicRecipesA}.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Rendered by scripts/core-port/port_recipes.py from templates/laureril.java.in.
// The converter extracts the Thaumium and final Laureril infusion recipes from the reference.
// All other recipes here are hand-authored adaptations in the template. Herbs comes from the Alchemy Cauldron.
package dev.gtoceum.core.data.recipe.magic;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.data.chemical.material.stack.MaterialEntry;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.data.recipe.CustomTags;
import com.gregtechceu.gtceu.data.recipe.VanillaRecipeHelper;
import dev.gtoceum.core.api.recipe.CoreRecipes;
import dev.gtoceum.core.api.registry.CoreItems;
import dev.gtoceum.core.common.data.GTOBlocks;
import dev.gtoceum.core.common.data.GTOItems;
import dev.gtoceum.core.common.data.GTOMaterials;
import dev.gtoceum.core.common.data.machines.MagicMultiblocks;
import dev.gtoceum.core.common.data.machines.MagicPorts;
import dev.gtoceum.core.common.data.machines.ManaMachine;
import dev.gtoceum.core.integration.magic.ManaPools;
import dev.gtoceum.core.integration.magic.SourceJars;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.neoforged.fml.ModList;

import static com.gregtechceu.gtceu.api.data.tag.TagPrefix.*;
import static com.gregtechceu.gtceu.common.data.GTRecipeTypes.ASSEMBLER_RECIPES;
import static com.gregtechceu.gtceu.common.data.GTRecipeTypes.MIXER_RECIPES;
import static dev.gtoceum.core.common.data.GTORecipeTypes.INFUSER_CORE_RECIPES;
import static dev.gtoceum.core.common.data.GTORecipeTypes.MANA_INFUSER_RECIPES;

public final class LaurerilRecipes {
    private LaurerilRecipes() {}

    public static void init() {
        if (!ModList.get().isLoaded("botania") || !ModList.get().isLoaded("ars_nouveau") ||
                !ModList.get().isLoaded("masterfulbotany")) return;
        var sourceGem = required("ars_nouveau:source_gem");
        var manipulation = required("ars_nouveau:manipulation_essence");
        var pureDaisy = required("botania:pure_daisy");
        var livingrock = required("botania:livingrock");
        var manaPearl = required("botania:mana_pearl");
        var manaDiamond = required("botania:mana_diamond");

        // Bootstrap using a powered assembler: no mana-capable assembler or magic casing is required beforehand.
        ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("mana_infuser"))
                .inputItems(frameGt, GTOMaterials.Manasteel)
                .inputItems(CustomTags.MV_CIRCUITS).inputItems(GTItems.ELECTRIC_PUMP_MV, 2)
                .inputItems(manaDiamond, 8).inputItems(manaPearl, 8)
                .inputItems(plate, GTOMaterials.Livingwood, 4)
                .outputItems(MagicMultiblocks.MANA_INFUSER.asItem()).EUt(120).duration(200)
                .save(CoreRecipes.output());
        ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("manasteel_casing"))
                .inputItems(frameGt, GTOMaterials.Manasteel).inputItems(plate, GTOMaterials.Manasteel, 6)
                .circuitMeta(6).outputItems(GTOBlocks.MANASTEEL_CASING.asItem(), 4).EUt(16).duration(50)
                .save(CoreRecipes.output());

        MANA_INFUSER_RECIPES.recipeBuilder(CoreRecipes.id("infused_gold"))
                .inputItems(Items.GOLD_INGOT).outputItems(ingot, GTOMaterials.InfusedGold)
                .duration(200).MANAt(40).save(CoreRecipes.output());
        MANA_INFUSER_RECIPES.recipeBuilder(CoreRecipes.id("original_bronze"))
                .inputItems(ingot, GTMaterials.Bronze).outputItems(ingot, GTOMaterials.OriginalBronze)
                .duration(200).MANAt(30).save(CoreRecipes.output());
        MANA_INFUSER_RECIPES.recipeBuilder(CoreRecipes.id("mana_pearl"))
                .inputItems(CoreItems.FROZEN_PEARL.asItem()).outputItems(manaPearl)
                .duration(200).MANAt(30).save(CoreRecipes.output());
        MANA_INFUSER_RECIPES.recipeBuilder(CoreRecipes.id("livingclay"))
                .inputItems(Items.DIRT, 32).notConsumable(pureDaisy).outputItems(dust, GTOMaterials.Livingclay, 32)
                .duration(600).MANAt(1).save(CoreRecipes.output());
        MIXER_RECIPES.recipeBuilder(CoreRecipes.id("living_dust"))
                .inputItems(dust, GTMaterials.Steel, 6).inputItems(dust, GTOMaterials.Livingclay)
                .inputItems(dust, GTOMaterials.Livingwood).inputItems(dust, GTOMaterials.Livingrock)
                .outputItems(dust, GTOMaterials.Livingsteel, 6).EUt(16).duration(100).save(CoreRecipes.output());
        MIXER_RECIPES.recipeBuilder(CoreRecipes.id("white_wax"))
                .inputItems(Items.HONEYCOMB, 2).inputItems(required("botania:white_petal"), 2)
                .inputItems(dust, GTOMaterials.Livingrock, 4).outputItems(dust, GTOMaterials.WhiteWax, 4)
                .EUt(16).duration(100).save(CoreRecipes.output());

        var runerock = MANA_INFUSER_RECIPES.recipeBuilder(CoreRecipes.id("runerock_block")).inputItems(livingrock);
        for (String rune : new String[]{"earth", "air", "fire", "water", "spring", "summer", "autumn", "winter",
                "mana", "lust", "gluttony", "greed", "sloth", "wrath", "envy", "pride"}) {
            runerock.inputItems(required("botania:rune_" + rune));
        }
        runerock.outputItems(block, GTOMaterials.Runerock, 8).duration(10000).MANAt(100).save(CoreRecipes.output());

        MANA_INFUSER_RECIPES.recipeBuilder(CoreRecipes.id("thaumium_ingot"))
                .inputItems(ingot, GTOMaterials.Livingsteel)
                .inputItems(sourceGem)
                .inputItems(ingot, GTOMaterials.OriginalBronze)
                .inputItems(manipulation)
                .outputItems(ingot, GTOMaterials.Thaumium)
                .MANAt(500)
                .duration(500000 / 500)
                .save(CoreRecipes.output());

        ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("source_stone_casing"))
                .inputItems(sourceGem).inputItems(required("ars_nouveau:smooth_sourcestone"), 4)
                .inputItems(screw, GTOMaterials.InfusedGold, 8).inputItems(plate, GTOMaterials.InfusedGold, 2)
                .circuitMeta(6).outputItems(GTOBlocks.SOURCE_STONE_CASING.asItem(), 4).EUt(16).duration(50)
                .save(CoreRecipes.output());
        ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("large_perfusion_device"))
                .inputItems(GTOBlocks.SOURCE_STONE_CASING.asItem()).inputItems(required("ars_nouveau:source_gem_block"), 4)
                .inputItems(required("ars_nouveau:imbuement_chamber"), 2).inputItems(required("ars_nouveau:arcane_core"), 2)
                .inputItems(required("ars_nouveau:enchanting_apparatus")).inputItems(CustomTags.MV_CIRCUITS, 4)
                .outputItems(MagicMultiblocks.LARGE_PERFUSION_DEVICE.asItem()).EUt(120).duration(800)
                .save(CoreRecipes.output());

        INFUSER_CORE_RECIPES.recipeBuilder(CoreRecipes.id("enchanting_laureril_ingot"))
                .inputItems(plate, GTOMaterials.Runerock)
                .inputItems(ingot, GTOMaterials.Thaumium)
                .inputItems(ingot, GTOMaterials.WhiteWax)
                .inputItems(ingot, GTOMaterials.InfusedGold)
                .inputItems(ingot, GTOMaterials.Herbs)
                .circuitMeta(5).outputItems(ingot, GTOMaterials.Laureril)
                .duration(25).MANAt(400).save(CoreRecipes.output());

        // GTOCore's Laureril containers, with its recipes.
        clad("laureril_mana_pool", ManaPools.LAURERIL, plate.get(), "botania:mana_pool");
        clad("large_laureril_mana_pool", ManaPools.LARGE_LAURERIL, plateDouble.get(), "gtoceum_core:large_mana_pool");
        // The ME Mana Interface and the pool it is made from.
        VanillaRecipeHelper.addShapelessRecipe(CoreRecipes.output(), CoreRecipes.id("fluix_mana_pool"),
                new ItemStack(ManaPools.FLUIX), required("botania:fabulous_pool"), required("ae2:interface"));
        ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("me_mana_interface"))
                .inputItems(ManaMachine.MANA_HULL[GTValues.ZPM].asItem()).inputItems(required("ars_nouveau:me_source_jar"))
                .inputItems(ManaPools.FLUIX.asItem()).inputItems(MagicMultiblocks.ADVANCED_MANA_DISTRIBUTOR.asItem(), 32)
                .inputItems(GTOItems.SOURCE_ENERGY_CATALYST_CRYSTAL.asItem())
                .inputFluids(GTOMaterials.StarVeinCatalyst, 1000)
                .outputItems(MagicPorts.ME_MANA_INTERFACE.asItem()).duration(450).MANAt(5240)
                .save(CoreRecipes.output());
        clad("standard_laureril_source_jar", SourceJars.LAURERIL, plate.get(), "ars_nouveau:source_jar");
        clad("large_laureril_source_jar", SourceJars.LARGE_LAURERIL, plateDouble.get(), "ars_nouveau:large_source_jar");
    }

    private static void clad(String id, ItemLike result, TagPrefix part, String container) {
        VanillaRecipeHelper.addShapedRecipe(CoreRecipes.output(), CoreRecipes.id(id), new ItemStack(result),
                "AAA", "ABA", "AAA", 'A', new MaterialEntry(part, GTOMaterials.Laureril), 'B', required(container));
    }

    private static Item required(String id) {
        return java.util.Objects.requireNonNull(CoreRecipes.optionalItem(id), "Missing Laureril ingredient " + id);
    }
}
