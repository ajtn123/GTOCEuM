// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/data/recipe/gtm/misc/ComputerRecipes.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: port the data bank and scanning station with team conditions and the modern recipe builder.
package dev.gtoceum.core.common.recipe;

import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.machines.GTResearchMachines;
import com.gregtechceu.gtceu.data.recipe.CustomTags;
import dev.gtoceum.core.api.recipe.CoreRecipes;
import dev.gtoceum.core.api.research.ResearchNode;
import dev.gtoceum.core.common.data.GTOItems;
import dev.gtoceum.core.common.data.GTOBlocks;
import dev.gtoceum.core.common.data.GTOMachines;
import dev.gtoceum.core.common.data.machines.MultiBlockD;
import dev.gtoceum.core.common.data.machines.MultiBlockH;
import dev.gtoceum.core.common.data.machines.ExResearchMachines;
import dev.gtoceum.core.common.recipe.condition.ResearchCondition;

import static dev.gtoceum.core.common.data.GTORecipeTypes.ASSEMBLY_LINE_RECIPES;

public final class ResearchRecipes {
    private ResearchRecipes() {}

    public static void init() {
        // The advanced center shares the sample upload protocol, so upgrade an existing station.
        var assembler = dev.gtoceum.core.common.data.GTORecipeTypes.ASSEMBLER_RECIPES;
        // GTOLib's production-line recipes are absent from the public loader. Upgrade the existing array interface.
        assembler.recipeBuilder(CoreRecipes.id("machine_access_terminal"))
                .inputItems(GTOMachines.MACHINE_ACCESS_INTERFACE.asItem()).inputItems(GTItems.TOOL_DATA_ORB, 4)
                .inputItems(CustomTags.UEV_CIRCUITS, 2).inputItems(GTItems.SENSOR_UV, 4)
                .inputFluids(GTMaterials.SolderingAlloy, 1152).outputItems(GTOMachines.MACHINE_ACCESS_TERMINAL.asItem())
                .duration(400).EUt(1966080).save(CoreRecipes.output());
        assembler.recipeBuilder(CoreRecipes.id("machine_access_link"))
                .inputItems(GTOMachines.MACHINE_ACCESS_TERMINAL.asItem()).inputItems(GTItems.EMITTER_UV, 4)
                .inputItems(CustomTags.UIV_CIRCUITS, 2).inputFluids(GTMaterials.SolderingAlloy, 1152)
                .outputItems(GTOMachines.MACHINE_ACCESS_LINK.asItem()).duration(400).EUt(7864320).save(CoreRecipes.output());
        assembler.recipeBuilder(CoreRecipes.id("processing_encapsulator"))
                .inputItems(MultiBlockD.PROCESSING_PLANT.asItem(), 4).inputItems(GTOMachines.MACHINE_ACCESS_TERMINAL.asItem(), 4)
                .inputItems(GTOBlocks.CONTAINMENT_FIELD_GENERATOR.asItem(), 4).inputItems(CustomTags.UIV_CIRCUITS, 8)
                .inputFluids(GTMaterials.SolderingAlloy, 4608).outputItems(MultiBlockH.PROCESSING_ENCAPSULATOR.asItem())
                .duration(1200).EUt(31457280).save(CoreRecipes.output());
        assembler.recipeBuilder(CoreRecipes.id("encapsulator_execution_module"))
                .inputItems(MultiBlockD.PROCESSING_PLANT.asItem()).inputItems(GTOMachines.MACHINE_ACCESS_LINK.asItem())
                .inputItems(GTOBlocks.NAQUADAH_REINFORCED_PLANT_CASING.asItem(), 4).inputItems(CustomTags.UIV_CIRCUITS, 4)
                .inputFluids(GTMaterials.SolderingAlloy, 2304).outputItems(MultiBlockH.ENCAPSULATOR_EXECUTION_MODULE.asItem())
                .duration(600).EUt(7864320).save(CoreRecipes.output());
        ASSEMBLY_LINE_RECIPES.recipeBuilder(CoreRecipes.id("me_craft_pattern_part_machine"))
                .inputItems(com.gregtechceu.gtceu.common.data.machines.GTAEMachines.ME_PATTERN_BUFFER.asItem())
                .inputItems(appeng.core.definitions.AEBlocks.MOLECULAR_ASSEMBLER.block().asItem())
                .inputItems(appeng.core.definitions.AEItems.SPEED_CARD.asItem(), 4)
                .inputItems(GTItems.EMITTER_ZPM, 2).inputItems(CustomTags.UV_CIRCUITS, 4)
                .inputItems(TagPrefix.wireFine, GTMaterials.YttriumBariumCuprate, 64)
                .inputItems(TagPrefix.wireFine, GTMaterials.YttriumBariumCuprate, 64)
                .inputFluids(dev.gtoceum.core.common.data.GTOMaterials.Indalloy140, 288)
                .inputFluids(GTMaterials.Polybenzimidazole, 576)
                .outputItems(dev.gtoceum.core.ae.CraftPatternHatch.HATCH)
                .addCondition(new ResearchCondition(ResearchNode.require("me_advanced_assembly")))
                .duration(600).EUt(122880).save(CoreRecipes.output());
        assembler.recipeBuilder(CoreRecipes.id("analyze_holder"))
                .inputItems(ExResearchMachines.RESEARCH_HOLDER).inputItems(GTItems.SENSOR_IV, 2)
                .inputFluids(GTMaterials.SolderingAlloy, 576).outputItems(ExResearchMachines.ANALYZE_HOLDER)
                .duration(300).EUt(7680).save(CoreRecipes.output());
        assembler.recipeBuilder(CoreRecipes.id("data_generate_holder"))
                .inputItems(ExResearchMachines.ANALYZE_HOLDER).inputItems(GTItems.TOOL_DATA_ORB, 8)
                .inputFluids(GTMaterials.SolderingAlloy, 1152).outputItems(ExResearchMachines.DATA_GENERATE_HOLDER)
                .duration(400).EUt(30720).save(CoreRecipes.output());
        ASSEMBLY_LINE_RECIPES.recipeBuilder(CoreRecipes.id("analysis_and_research_center"))
                .inputItems(ExResearchMachines.PRIMORDIAL_SCANNING_STATION)
                .inputItems(ExResearchMachines.ANALYZE_HOLDER).inputItems(ExResearchMachines.DATA_GENERATE_HOLDER)
                .inputItems(CustomTags.UV_CIRCUITS, 4).inputItems(GTItems.SENSOR_ZPM, 4)
                .inputFluids(GTMaterials.SolderingAlloy, 2304)
                .outputItems(ExResearchMachines.ANALYSIS_AND_RESEARCH_CENTER)
                .addCondition(new ResearchCondition(ResearchNode.require("scanner_innovation")))
                .duration(1200).EUt(122880).save(CoreRecipes.output());
        ASSEMBLY_LINE_RECIPES.recipeBuilder(CoreRecipes.id("data_bank"))
                .inputItems(GTBlocks.COMPUTER_CASING.asItem())
                .inputItems(CustomTags.LuV_CIRCUITS, 8)
                .inputItems(GTItems.TOOL_DATA_ORB)
                .inputItems(TagPrefix.wireFine, GTMaterials.Cobalt, 64)
                .inputItems(TagPrefix.wireFine, GTMaterials.Copper, 64)
                .inputItems(GTBlocks.OPTICAL_PIPES[0].asItem(), 4)
                .inputItems(TagPrefix.wireGtDouble, GTMaterials.IndiumTinBariumTitaniumCuprate, 16)
                .inputFluids(GTMaterials.SolderingAlloy, 288)
                .inputFluids(GTMaterials.Lubricant, 500)
                .outputItems(GTResearchMachines.DATA_BANK)
                .addCondition(new ResearchCondition(ResearchNode.require("data_base")))
                .duration(1200).EUt(6000).save(CoreRecipes.output());

        ASSEMBLY_LINE_RECIPES.recipeBuilder(CoreRecipes.id("scan__station"))
                .inputItems(GTResearchMachines.DATA_BANK)
                .inputItems(GTItems.SENSOR_LuV, 8)
                .inputItems(CustomTags.ZPM_CIRCUITS, 8)
                .inputItems(GTItems.FIELD_GENERATOR_LuV, 2)
                .inputItems(GTOItems.DATA_CRYSTAL_MK1)
                .inputItems(TagPrefix.wireGtDouble, GTMaterials.UraniumRhodiumDinaquadide, 32)
                .inputItems(TagPrefix.foil, GTMaterials.Trinium, 32)
                .inputItems(GTBlocks.OPTICAL_PIPES[0].asItem(), 16)
                .inputFluids(GTMaterials.SolderingAlloy, 1152)
                .inputFluids(GTMaterials.VanadiumGallium, 1152)
                .outputItems(ExResearchMachines.PRIMORDIAL_SCANNING_STATION)
                .addCondition(new ResearchCondition(ResearchNode.require("scan_station")))
                .duration(1200).EUt(100000).save(CoreRecipes.output());
    }
}
