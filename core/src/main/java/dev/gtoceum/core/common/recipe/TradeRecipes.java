// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/data/transaction/data/GTOTrade.java
// Source: src/main/java/com/gtocore/data/recipe/classified/AssemblyLineA.java
// Source: src/main/java/com/gtocore/data/recipe/processing/ColaRecipes.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Only the recipes of the bank, the first Trading Station, the Virtual Coin Miner and the Overseer Cokes.
// - The drinks use plain golden apples, Mineralogy's lunar cheese and Farmer's Delight's apple cider.
// - Fluid amounts stop at the largest that a fluid stack can hold, which the UXV Coke and the ones above exceed.
// Declare chemical workpieces through the installed Chemistry recipe writer.
package dev.gtoceum.core.common.recipe;

import cc.aoii.chemistry.reaction.SpecialReaction.Process;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.chemical.material.stack.MaterialEntry;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.fluids.store.FluidStorageKeys;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import com.gregtechceu.gtceu.common.data.machines.GTResearchMachines;
import com.gregtechceu.gtceu.data.recipe.CustomTags;
import com.gregtechceu.gtceu.data.recipe.VanillaRecipeHelper;
import dev.gtoceum.core.api.recipe.CoreRecipes;
import dev.gtoceum.core.api.research.ResearchNode;
import dev.gtoceum.core.common.data.ArcadeItems;
import dev.gtoceum.core.common.data.GTOMaterials;
import dev.gtoceum.core.common.data.machines.ArcadeMachines;
import dev.gtoceum.core.common.recipe.condition.ResearchCondition;
import dev.gtoceum.core.config.GTORules;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import static cc.aoii.chemistry.recipe.SpecialRecipe.special;
import static dev.gtoceum.core.api.data.tag.GTOTagPrefix.COIN;

final class TradeRecipes {
    private TradeRecipes() {}

    static void register() {
        machines();
        cokes();
    }

    private static void cokes() {
        var cider = CoreRecipes.optionalItem("farmersdelight:apple_cider");
        var cheese = CoreRecipes.optionalItem("gregtech_mineralogy:cheese");
        if (cider == null || cheese == null) return;
        flavoring("golden_apple_flavoring", Items.GOLDEN_APPLE, cider, 75, 300);
        flavoring("enchanted_golden_apple_flavoring", Items.ENCHANTED_GOLDEN_APPLE, cider, 1000, 700);
        special(Process.FERMENTATION, GTRecipeTypes.FERMENTING_RECIPES,
                CoreRecipes.id("gto_exclusive_cola_lactic_acid"), 400, 30)
                .feed(cheese)
                .feedFluid(GTOMaterials.GoldenAppleFlavoring, 1)
                .yieldFluid(GTOMaterials.GTOExclusiveColaLacticAcid.getFluid(10))
                .register(CoreRecipes.output());
        for (int tier = GTValues.ULV; tier <= GTValues.MAX; tier++) {
            var recipe = GTRecipeTypes.CANNER_RECIPES.recipeBuilder(CoreRecipes.id("gto_overseer_coke_" + tier))
                    .inputItems(cider)
                    .outputItems(ArcadeItems.COKE[tier].asItem())
                    .inputFluids(GTOMaterials.GTOExclusiveColaLacticAcid, (int) Math.min(Integer.MAX_VALUE, 1000L << tier * 2))
                    .EUt(GTValues.VA[tier] * 4L * GTORules.RECIPE_TIER.level()).duration(200 * (tier + 1));
            if (tier > GTValues.ULV) {
                recipe.inputFluids(tier >= GTValues.ZPM ? GTOMaterials.SupercriticalCarbonDioxide : GTMaterials.CarbonDioxide,
                        1000 * tier * tier);
                if (!GTORules.RECIPE_TIER.isEasy()) recipe.inputItems(ArcadeItems.COKE[tier - 1].asItem());
            }
            recipe.save(CoreRecipes.output());
        }
    }

    private static void flavoring(String name, Item apple, Item cider, int amount, int duration) {
        special(Process.WORKPIECE, GTRecipeTypes.CHEMICAL_BATH_RECIPES,
                CoreRecipes.id(name), duration, 300)
                .feed(apple)
                .feed(Items.GLASS_BOTTLE)
                .feedFluid(GTOMaterials.IsopropylAlcohol, 1000)
                .feedFluid(GTMaterials.Water, 1000)
                .yieldItem(cider)
                .recover(ChemicalHelper.get(TagPrefix.dust, GTOMaterials.MalicAcid), 1000)
                .yieldFluid(GTOMaterials.GoldenAppleFlavoring.getFluid(amount))
                .register(CoreRecipes.output());
    }

    private static void machines() {
        var coin = new MaterialEntry(COIN, GTMaterials.Copper);
        VanillaRecipeHelper.addShapedRecipe(CoreRecipes.output(), CoreRecipes.id("palm_sized_bank"),
                ArcadeItems.PALM_SIZED_BANK.asStack(), " A ", "ABA", " A ", 'A', coin, 'B', GTItems.TERMINAL.asItem());
        // Any card will do, whoever it was issued to.
        VanillaRecipeHelper.addShapedRecipe(CoreRecipes.output(), CoreRecipes.id("lv_trading_station"),
                ArcadeMachines.TRADING_STATION[GTValues.LV].asStack(), " A ", "ABA", " A ", 'A', coin,
                'B', ArcadeItems.MEMBERSHIP_CARD.asItem());
        GTRecipeTypes.ASSEMBLY_LINE_RECIPES.recipeBuilder(CoreRecipes.id("virtual_coin_miner"))
                .inputItems(GTResearchMachines.HIGH_PERFORMANCE_COMPUTING_ARRAY.asItem())
                .inputItems(CustomTags.UHV_CIRCUITS, 2)
                .inputItems(GTItems.TOOL_DATA_ORB, 8)
                .inputItems(GTItems.TOOL_DATA_MODULE, 8)
                .inputItems(ArcadeItems.MEMBERSHIP_CARD.asItem())
                .inputItems(ArcadeItems.PALM_SIZED_BANK.asItem())
                .inputItems(TagPrefix.pipeTinyFluid, GTMaterials.StainlessSteel, 16)
                .inputItems(GTItems.CRYSTAL_SYSTEM_ON_CHIP, 32)
                .inputItems(GTItems.COVER_SCREEN, 32)
                .inputItems(TagPrefix.wireGtOctal, GTMaterials.UraniumRhodiumDinaquadide, 8)
                .outputItems(ArcadeMachines.VIRTUAL_COIN_MINER.asItem())
                .inputFluids(GTMaterials.PCBCoolant, 1000)
                .inputFluids(GTMaterials.Helium.getFluid(FluidStorageKeys.LIQUID, 3000))
                .inputFluids(GTMaterials.Lubricant, 4000)
                .EUt(122880).duration(800)
                .addCondition(new ResearchCondition(ResearchNode.require("virtual_coin_currency")))
                .save(CoreRecipes.output());
    }
}
