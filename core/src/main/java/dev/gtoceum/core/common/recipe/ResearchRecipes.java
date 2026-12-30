// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef:
// src/main/java/com/gtocore/data/recipe/gtm/misc/ComputerRecipes.java
// src/main/java/com/gtocore/data/recipe/gtm/misc/CircuitRecipes.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: port the data bank, scanning station and circuit gates with team conditions, add scanner upgrades
// and complete the normal crystal component chain with the Modern recipe builder.
// Only credit UV scanner materials shared by its hand craft and early upgrade.
package dev.gtoceum.core.common.recipe;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.data.chemical.material.ItemMaterialData;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.fluids.store.FluidStorageKeys;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.machines.GTMultiMachines;
import com.gregtechceu.gtceu.common.data.machines.GTResearchMachines;
import com.gregtechceu.gtceu.data.recipe.CustomTags;
import com.gregtechceu.gtceu.data.recipe.GTCraftingComponents;
import com.gregtechceu.gtceu.data.recipe.VanillaRecipeHelper;
import dev.gtoceum.core.api.recipe.CoreRecipes;
import dev.gtoceum.core.api.research.ResearchNode;
import dev.gtoceum.core.common.data.GTOItems;
import dev.gtoceum.core.common.data.GTOBlocks;
import dev.gtoceum.core.common.data.GTOMachines;
import dev.gtoceum.core.common.data.GTOMaterials;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import dev.gtoceum.core.common.data.machines.MultiBlockD;
import dev.gtoceum.core.common.data.machines.MultiBlockH;
import dev.gtoceum.core.common.data.machines.AnalysisMachines;
import dev.gtoceum.core.common.data.machines.ExResearchMachines;
import dev.gtoceum.core.common.recipe.condition.ResearchCondition;

import static dev.gtoceum.core.common.data.GTORecipeTypes.ASSEMBLY_LINE_RECIPES;

public final class ResearchRecipes {
    private ResearchRecipes() {}

    public static void init() {
        crystalComponents();
        circuitAssemblies();
        var assembler = GTORecipeTypes.ASSEMBLER_RECIPES;
        // A UV scanner is needed for the first Biology samples, before Wetware Technology.
        // Pair ZPM instruments with a UV hull while retaining the crystal mainframe prerequisite.
        assembler.recipeBuilder(CoreRecipes.id("upgrade_zpm_scanner"))
                .inputItems(GTMachines.SCANNER[GTValues.ZPM].asItem(), 2)
                .inputItems(GTMachines.HULL[GTValues.UV].asItem())
                .inputItems(GTItems.SENSOR_ZPM, 2).inputItems(GTItems.EMITTER_ZPM, 2)
                .inputItems(GTItems.CRYSTAL_MAINFRAME_UV, 8)
                .inputItems(TagPrefix.cableGtSingle, GTMaterials.YttriumBariumCuprate, 2)
                .inputFluids(GTOMaterials.Indalloy140, 1152)
                .outputItems(GTMachines.SCANNER[GTValues.UV].asItem())
                .duration(1200).EUt(GTValues.VA[GTValues.ZPM]).save(CoreRecipes.output());
        // Both paths use the same hull and cables. Only the hand craft pays for UV
        // instruments, whose americium used to come back even from the ZPM upgrade.
        ItemMaterialData.registerMaterialInfo(GTMachines.SCANNER[GTValues.UV].asItem(),
                VanillaRecipeHelper.getRecyclingIngredients(1, "WHW",
                        'W', GTCraftingComponents.CABLE.get(GTValues.UV), 'H', GTMachines.HULL[GTValues.UV].asItem()));
        // A first optics or heart-cluster scan exceeds UV. The normal UHV scanner takes UEV
        // circuits whose own research requires those scans. Retain UHV hardware and scan costs.
        assembler.recipeBuilder(CoreRecipes.id("upgrade_uv_scanner"))
                .inputItems(GTMachines.SCANNER[GTValues.UV].asItem(), 2)
                .inputItems(GTMachines.HULL[GTValues.UHV].asItem())
                .inputItems(GTItems.SENSOR_UHV).inputItems(GTItems.EMITTER_UHV)
                .inputItems(GTItems.WETWARE_MAINFRAME_UHV, 8)
                .inputItems(TagPrefix.cableGtSingle, GTMaterials.Europium, 2)
                .inputFluids(GTOMaterials.MutatedLivingSolder, 1152)
                .outputItems(GTMachines.SCANNER[GTValues.UHV].asItem())
                .duration(1200).EUt(GTValues.VA[GTValues.UV]).save(CoreRecipes.output());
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
                .inputFluids(GTMaterials.SolderingAlloy, 576).outputItems(AnalysisMachines.ANALYZE_HOLDER)
                .duration(300).EUt(7680).save(CoreRecipes.output());
        assembler.recipeBuilder(CoreRecipes.id("data_generate_holder"))
                .inputItems(AnalysisMachines.ANALYZE_HOLDER).inputItems(GTItems.TOOL_DATA_ORB, 8)
                .inputFluids(GTMaterials.SolderingAlloy, 1152).outputItems(AnalysisMachines.DATA_GENERATE_HOLDER)
                .duration(400).EUt(30720).save(CoreRecipes.output());
        ASSEMBLY_LINE_RECIPES.recipeBuilder(CoreRecipes.id("analysis_and_research_center"))
                .inputItems(ExResearchMachines.PRIMORDIAL_SCANNING_STATION)
                .inputItems(AnalysisMachines.ANALYZE_HOLDER).inputItems(AnalysisMachines.DATA_GENERATE_HOLDER)
                .inputItems(CustomTags.UV_CIRCUITS, 4).inputItems(GTItems.SENSOR_ZPM, 4)
                .inputFluids(GTMaterials.SolderingAlloy, 2304)
                .outputItems(AnalysisMachines.ANALYSIS_AND_RESEARCH_CENTER)
                .addCondition(new ResearchCondition(ResearchNode.require("scanner_innovation")))
                .duration(1200).EUt(122880).save(CoreRecipes.output());
        ASSEMBLY_LINE_RECIPES.recipeBuilder(CoreRecipes.id("active_transformer"))
                .inputItems(GTMachines.POWER_TRANSFORMER[GTValues.LuV].asItem())
                .inputItems(CustomTags.LuV_CIRCUITS, 2)
                .inputItems(TagPrefix.wireGtSingle, GTMaterials.IndiumTinBariumTitaniumCuprate, 8)
                .inputItems(GTItems.ULTRA_HIGH_POWER_INTEGRATED_CIRCUIT, 2)
                .inputFluids(GTMaterials.PCBCoolant, 1000)
                .outputItems(GTMultiMachines.ACTIVE_TRANSFORMER)
                .addCondition(new ResearchCondition(ResearchNode.require("laser_foundations")))
                .duration(300).EUt(GTValues.VA[GTValues.LuV]).save(CoreRecipes.output());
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

    private static void circuitAssemblies() {
        ASSEMBLY_LINE_RECIPES.recipeBuilder(CoreRecipes.id("crystal_mainframe_uv")).EUt(GTValues.VA[GTValues.LuV]).duration(800)
                .inputItems(TagPrefix.frameGt, GTMaterials.HSSE, 2)
                .inputItems(GTItems.CRYSTAL_COMPUTER_ZPM, 2)
                .inputItems(GTItems.RANDOM_ACCESS_MEMORY, 32)
                .inputItems(GTItems.HIGH_POWER_INTEGRATED_CIRCUIT, 2)
                .inputItems(TagPrefix.wireGtSingle, GTMaterials.NiobiumTitanium, 8)
                .inputItems(GTItems.ADVANCED_SMD_INDUCTOR, 8)
                .inputItems(GTItems.ADVANCED_SMD_CAPACITOR, 16)
                .inputItems(GTItems.ADVANCED_SMD_DIODE, 8)
                .inputFluids(GTMaterials.SolderingAlloy.getFluid(1440))
                .inputFluids(GTMaterials.Polybenzimidazole.getFluid(576))
                .inputFluids(GTMaterials.Neon.getFluid(FluidStorageKeys.PLASMA, 1000))
                .outputItems(GTItems.CRYSTAL_MAINFRAME_UV)
                .addCondition(new ResearchCondition(ResearchNode.require("crystal_tech_mainframe")))
                .save(CoreRecipes.output());
        ASSEMBLY_LINE_RECIPES.recipeBuilder(CoreRecipes.id("wetware_super_computer_uv")).EUt(38400).duration(400)
                .inputItems(GTItems.WETWARE_CIRCUIT_BOARD)
                .inputItems(GTItems.WETWARE_PROCESSOR_ASSEMBLY_ZPM, 3)
                .inputItems(GTItems.ADVANCED_SMD_DIODE, 8)
                .inputItems(GTItems.NOR_MEMORY_CHIP, 16)
                .inputItems(GTItems.RANDOM_ACCESS_MEMORY, 32)
                .inputItems(TagPrefix.wireFine, GTMaterials.YttriumBariumCuprate, 24)
                .inputItems(TagPrefix.foil, GTMaterials.Polybenzimidazole, 32)
                .inputItems(TagPrefix.plate, GTMaterials.Europium, 4)
                .inputFluids(GTMaterials.SolderingAlloy, 1152)
                .inputFluids(GTMaterials.Polybenzimidazole.getFluid(576))
                .inputFluids(GTMaterials.Zinc.getFluid(FluidStorageKeys.PLASMA, 144))
                .outputItems(GTItems.WETWARE_SUPER_COMPUTER_UV)
                .addCondition(new ResearchCondition(ResearchNode.require("wetware_tech")))
                .save(CoreRecipes.output());
        ASSEMBLY_LINE_RECIPES.recipeBuilder(CoreRecipes.id("wetware_mainframe_uhv"))
                .inputItems(TagPrefix.frameGt, GTMaterials.Tritanium, 2)
                .inputItems(GTItems.WETWARE_SUPER_COMPUTER_UV, 2)
                .inputItems(GTItems.ADVANCED_SMD_DIODE, 32)
                .inputItems(GTItems.ADVANCED_SMD_CAPACITOR, 32)
                .inputItems(GTItems.ADVANCED_SMD_TRANSISTOR, 32)
                .inputItems(GTItems.ADVANCED_SMD_RESISTOR, 32)
                .inputItems(GTItems.ADVANCED_SMD_INDUCTOR, 32)
                .inputItems(TagPrefix.foil, GTMaterials.Polybenzimidazole, 64)
                .inputItems(GTItems.RANDOM_ACCESS_MEMORY, 32)
                .inputItems(TagPrefix.wireGtDouble, GTMaterials.EnrichedNaquadahTriniumEuropiumDuranide, 16)
                .inputItems(TagPrefix.plate, GTMaterials.Europium, 8)
                .inputFluids(GTMaterials.SolderingAlloy.getFluid(2880))
                .inputFluids(GTMaterials.Polybenzimidazole.getFluid(1152))
                .inputFluids(GTMaterials.Titanium.getFluid(FluidStorageKeys.PLASMA, 576))
                .inputFluids(GTMaterials.Xenon.getFluid(FluidStorageKeys.PLASMA, 576))
                .outputItems(GTItems.WETWARE_MAINFRAME_UHV)
                .addCondition(new ResearchCondition(ResearchNode.require("wetware_tech")))
                .EUt(300000).duration(2000).save(CoreRecipes.output());
    }

    // The public loader defines both final assemblies but stops after the MK III circuit.
    // Continue its six-input pattern at the voltage and solder cost of each final assembly.
    private static void crystalComponents() {
        GTORecipeTypes.CIRCUIT_ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("assembler_data_crystal_component_mk4"))
                .inputItems(GTOItems.EXOTIC_PRINTED_CIRCUIT_BOARD, 8)
                .inputItems(GTOItems.EXOTIC_RAM_CHIP, 32)
                .inputItems(GTOItems.PM_CHIP, 16)
                .inputItems(GTOItems.EXOTIC_CHIP, 64)
                .inputItems(GTOItems.OPTICAL_SLICE, 64)
                .inputItems(TagPrefix.plate, GTMaterials.Emerald, 12)
                .inputFluids(GTOMaterials.MutatedLivingSolder, GTValues.L * 128)
                .outputItems(GTOItems.DATA_CRYSTAL_COMPONENT_MK4)
                .EUt(GTValues.VA[GTValues.UIV]).duration(2000).save(CoreRecipes.output());
        GTORecipeTypes.CIRCUIT_ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("assembler_data_crystal_component_mk5"))
                .inputItems(GTOItems.COSMIC_PRINTED_CIRCUIT_BOARD, 8)
                .inputItems(GTOItems.COSMIC_RAM_CHIP, 32)
                .inputItems(GTOItems.FM_CHIP, 16)
                .inputItems(GTOItems.EXOTIC_CHIP, 64)
                .inputItems(GTOItems.EXOTIC_RAM_CHIP, 64)
                .inputItems(TagPrefix.plate, GTMaterials.NetherStar, 12)
                .inputFluids(GTOMaterials.SuperMutatedLivingSolder, GTValues.L * 128)
                .outputItems(GTOItems.DATA_CRYSTAL_COMPONENT_MK5)
                .EUt(GTValues.VA[GTValues.OpV]).duration(2000).save(CoreRecipes.output());
    }
}
