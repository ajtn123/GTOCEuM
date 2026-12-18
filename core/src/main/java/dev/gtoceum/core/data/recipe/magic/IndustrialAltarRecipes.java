// Adapted from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef:
// src/main/java/com/gtocore/data/recipe/magic/{BotaniaRecipes,MagicRecipesA}.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Rendered by scripts/core-port/port_recipes.py. The controller recipe is a hand-authored adaptation.
package dev.gtoceum.core.data.recipe.magic;

import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.data.recipe.CustomTags;
import dev.gtoceum.core.api.recipe.CoreRecipes;
import dev.gtoceum.core.common.data.GTOMaterials;
import dev.gtoceum.core.common.data.machines.MagicMultiblocks;
import dev.gtoceum.core.common.data.machines.ManaMachine;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.fml.ModList;

import static com.gregtechceu.gtceu.api.GTValues.HV;
import static com.gregtechceu.gtceu.api.data.tag.TagPrefix.block;
import static com.gregtechceu.gtceu.api.data.tag.TagPrefix.ingot;
import static com.gregtechceu.gtceu.common.data.GTRecipeTypes.ASSEMBLER_RECIPES;
import static dev.gtoceum.core.common.data.GTORecipeTypes.INDUSTRIAL_ALTAR_RECIPES;

public final class IndustrialAltarRecipes {
    private IndustrialAltarRecipes() {}

    public static void init() {
        if (!ModList.get().isLoaded("botania") || !ModList.get().isLoaded("extrabotany")) return;
        ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("industrial_altar"))
                .inputItems(ManaMachine.MANA_HULL[HV].asItem()).inputItems(GTItems.FIELD_GENERATOR_MV, 2)
                .inputItems(CustomTags.MV_CIRCUITS).inputItems(block, GTOMaterials.Runerock, 4)
                .inputItems(ingot, GTOMaterials.Elementium, 4)
                .inputItems(item("botania:runic_altar")).inputItems(item("botania:apothecary_livingrock"))
                .inputItems(item("botania:brewery")).outputItems(MagicMultiblocks.INDUSTRIAL_ALTAR.asItem())
                .EUt(480).duration(200).save(CoreRecipes.output());
        INDUSTRIAL_ALTAR_RECIPES.recipeBuilder(CoreRecipes.id("gilded_potato"))
                .inputItems(item("botania:livingrock"), 4)
                .inputItems(Items.POTATO, 4)
                .inputItems(Items.GOLD_NUGGET, 4)
                .outputItems(item("extrabotany:gilded_potato"), 4)
                .circuitMeta(1).duration(300).MANAt(16).save(CoreRecipes.output());
        INDUSTRIAL_ALTAR_RECIPES.recipeBuilder(CoreRecipes.id("photonium_ingot"))
                .inputItems(item("botania:livingrock"), 4)
                .inputItems(item("botania:elementium_ingot"), 4)
                .inputItems(item("extrabotany:gilded_potato_mashed"), 4)
                .inputItems(item("extrabotany:spirit_fragment"), 12)
                .outputItems(item("extrabotany:photonium_ingot"), 8)
                .circuitMeta(1).duration(300).MANAt(84).save(CoreRecipes.output());
        INDUSTRIAL_ALTAR_RECIPES.recipeBuilder(CoreRecipes.id("shadowium_ingot"))
                .inputItems(item("botania:livingrock"), 4)
                .inputItems(item("botania:elementium_ingot"), 4)
                .inputItems(item("extrabotany:gilded_potato_mashed"), 4)
                .inputItems(item("extrabotany:nightmare_fuel"), 12)
                .outputItems(item("extrabotany:shadowium_ingot"), 8)
                .circuitMeta(1).duration(300).MANAt(84).save(CoreRecipes.output());
    }

    private static Item item(String id) {
        return java.util.Objects.requireNonNull(CoreRecipes.optionalItem(id), id);
    }
}
