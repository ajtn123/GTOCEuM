// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/data/transaction/data/GTOTrade.java
// Source: src/main/java/com/gtocore/data/recipe/classified/AssemblyLineA.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Only the recipes of the bank, the first Trading Station and the Virtual Coin Miner.
package dev.gtoceum.core.common.recipe;

import com.gregtechceu.gtceu.api.GTValues;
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
import dev.gtoceum.core.common.data.machines.ArcadeMachines;
import dev.gtoceum.core.common.recipe.condition.ResearchCondition;

import static dev.gtoceum.core.api.data.tag.GTOTagPrefix.COIN;

final class TradeRecipes {
    private TradeRecipes() {}

    static void register() {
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
