// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.recipe;

import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import dev.gtoceum.core.api.recipe.CoreRecipes;
import dev.gtoceum.core.api.research.ResearchNode;
import dev.gtoceum.core.common.data.GTOBlocks;
import dev.gtoceum.core.common.data.GTOMaterials;
import dev.gtoceum.core.common.data.machines.MultiBlockC;
import dev.gtoceum.core.common.recipe.condition.ResearchCondition;

import static com.gregtechceu.gtceu.api.data.tag.TagPrefix.*;
import static com.gregtechceu.gtceu.common.data.GTRecipeTypes.ASSEMBLY_LINE_RECIPES;

/** GTOCore has no recipe for the Magica Module. This one follows its recipes for the other three nanite modules. */
public final class MagicaModuleRecipe {
    private MagicaModuleRecipe() {}

    public static void register() {
        if (!CoreRecipes.hasMods("botania", "extrabotany", "ars_nouveau")) return;
        ASSEMBLY_LINE_RECIPES.recipeBuilder(CoreRecipes.id("magica_module"))
                .inputItems(GTItems.ROBOT_ARM_ZPM, 8)
                .inputItems(GTItems.EMITTER_ZPM, 8)
                .inputItems(GTItems.SENSOR_ZPM, 8)
                .inputItems(GTItems.FIELD_GENERATOR_ZPM, 8)
                .inputItems(GTOBlocks.SPELL_PRISM_CASING.asItem(), 32)
                .inputItems(CoreRecipes.modItem("botania:conjuration_catalyst"), 16)
                .inputItems(rod, GTOMaterials.DuraniumAlloy, 32)
                .inputItems(plate, GTOMaterials.DuraniumAlloy, 32)
                .outputItems(MultiBlockC.MAGICA_MODULE.asItem())
                .inputFluids(GTOMaterials.Indalloy140, 2304)
                .inputFluids(GTMaterials.SolderingAlloy, 2304)
                .inputFluids(GTOMaterials.DuraniumAlloy, 2304)
                .inputFluids(GTOMaterials.Trinaquadalloy, 2304)
                .EUt(122880)
                .duration(800)
                .addCondition(new ResearchCondition(ResearchNode.require("nanites_production_line")))
                .save(CoreRecipes.output());
    }
}
