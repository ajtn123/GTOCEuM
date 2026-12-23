// Ported from GTOCore-Main at 7c444ff6. See scripts/core-port/port_ae.py for source files.
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: normal preset, modern IDs and APIs, optional add-on guards, equivalent network parts.
package dev.gtoceum.core.ae;

import dev.gtoceum.core.common.recipe.condition.ResearchCondition;

import dev.gtoceum.core.api.research.ResearchNode;

import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.data.chemical.material.stack.MaterialEntry;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.machines.GTAEMachines;
import com.gregtechceu.gtceu.data.recipe.CustomTags;
import com.gregtechceu.gtceu.data.recipe.GTCraftingComponents;
import com.gregtechceu.gtceu.data.recipe.VanillaRecipeHelper;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.api.data.tag.GTOTagPrefix;
import dev.gtoceum.core.api.recipe.CoreRecipes;
import dev.gtoceum.core.common.data.GTOBlocks;
import dev.gtoceum.core.common.data.GTOItems;
import dev.gtoceum.core.common.data.GTOMachines;
import dev.gtoceum.core.common.data.GTOMaterials;
import dev.gtoceum.core.utils.RLUtils;
import dev.gtoceum.core.utils.RegistriesUtils;
import dev.gtoceum.core.utils.TagUtils;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.fml.ModList;

import static com.gregtechceu.gtceu.api.GTValues.*;
import static dev.gtoceum.core.common.data.GTORecipeTypes.*;

final class GeneratedAERecipes {
    static void init() {
        VanillaRecipeHelper.addShapedRecipe(CoreRecipes.output(), true, GtoceumCore.id("matter_condenser"), new ItemStack(AEBlocks.CONDENSER.asItem()),
                "BAB",
                "A A",
                "BAB",
                'A', Items.IRON_INGOT,
                'B', Items.GLASS);

        VanillaRecipeHelper.addShapedRecipe(CoreRecipes.output(), GtoceumCore.id("import_bus"), RegistriesUtils.getItemStack("ae2:import_bus"),
                "ABC",
                'A', AEItems.ANNIHILATION_CORE.asItem(),
                'B', GTItems.ROBOT_ARM_LV.asItem(),
                'C', RegistriesUtils.getItemStack("ae2:fluix_glass_cable"));

        VanillaRecipeHelper.addShapedRecipe(CoreRecipes.output(), GtoceumCore.id("export_bus"), RegistriesUtils.getItemStack("ae2:export_bus"),
                "ABC",
                'A', AEItems.FORMATION_CORE.asItem(),
                'B', GTItems.ROBOT_ARM_LV.asItem(),
                'C', RegistriesUtils.getItemStack("ae2:fluix_glass_cable"));

        VanillaRecipeHelper.addShapedRecipe(CoreRecipes.output(), true, GtoceumCore.id("advanced_card"), new ItemStack(AEItems.ADVANCED_CARD.asItem(), 2),
                "AB ",
                "CDB",
                "EB ",
                'A', new MaterialEntry(TagPrefix.wireFine, GTMaterials.RedAlloy),
                'B', new MaterialEntry(TagPrefix.plate, GTMaterials.StainlessSteel),
                'C', new ItemStack(AEItems.ENGINEERING_PROCESSOR.asItem()),
                'D', CustomTags.HV_CIRCUITS,
                'E', new MaterialEntry(TagPrefix.wireFine, GTMaterials.Silver));

        VanillaRecipeHelper.addShapedRecipe(CoreRecipes.output(), true, GtoceumCore.id("basic_card"), new ItemStack(AEItems.BASIC_CARD.asItem(), 2),
                "AB ",
                "CDB",
                "EB ",
                'A', new MaterialEntry(TagPrefix.wireFine, GTMaterials.RedAlloy),
                'B', new MaterialEntry(TagPrefix.plate, GTMaterials.Aluminium),
                'C', new ItemStack(AEItems.ENGINEERING_PROCESSOR.asItem()),
                'D', CustomTags.MV_CIRCUITS,
                'E', new MaterialEntry(TagPrefix.wireFine, GTMaterials.Gold));

        LASER_ENGRAVER_RECIPES.recipeBuilder(CoreRecipes.id("printed_calculation_processor"))
                .inputItems(TagPrefix.plate, GTMaterials.CertusQuartz)
                .notConsumable(AEItems.CALCULATION_PROCESSOR_PRESS.asItem())
                .outputItems(AEItems.CALCULATION_PROCESSOR_PRINT.asItem())
                .EUt(30)
                .duration(200)
                .save(CoreRecipes.output());

        LASER_ENGRAVER_RECIPES.recipeBuilder(CoreRecipes.id("printed_engineering_processor"))
                .inputItems(TagPrefix.plate, GTMaterials.Diamond)
                .notConsumable(AEItems.ENGINEERING_PROCESSOR_PRESS.asItem())
                .outputItems(AEItems.ENGINEERING_PROCESSOR_PRINT.asItem())
                .EUt(30)
                .duration(200)
                .save(CoreRecipes.output());

        LASER_ENGRAVER_RECIPES.recipeBuilder(CoreRecipes.id("printed_logic_processor"))
                .inputItems(TagPrefix.plate, GTMaterials.Gold)
                .notConsumable(AEItems.LOGIC_PROCESSOR_PRESS.asItem())
                .outputItems(AEItems.LOGIC_PROCESSOR_PRINT.asItem())
                .EUt(30)
                .duration(200)
                .save(CoreRecipes.output());

        LASER_ENGRAVER_RECIPES.recipeBuilder(CoreRecipes.id("printed_silicon"))
                .inputItems(TagPrefix.plate, GTMaterials.Silicon)
                .notConsumable(AEItems.SILICON_PRESS.asItem())
                .outputItems(AEItems.SILICON_PRINT.asItem())
                .EUt(30)
                .duration(200)
                .save(CoreRecipes.output());

        CIRCUIT_ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("calculation_processor"))
                .inputItems(AEItems.CALCULATION_PROCESSOR_PRINT.asItem())
                .inputItems(AEItems.SILICON_PRINT.asItem())
                .inputItems(TagPrefix.dust, GTMaterials.Redstone)
                .inputItems(CustomTags.ULV_CIRCUITS)
                .outputItems(AEItems.CALCULATION_PROCESSOR.asItem())
                .inputFluids(GTMaterials.SolderingAlloy, 144)
                .duration(200)
                .EUt(30)
                .save(CoreRecipes.output());

        CIRCUIT_ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("engineering_processor"))
                .inputItems(AEItems.ENGINEERING_PROCESSOR_PRINT.asItem())
                .inputItems(AEItems.SILICON_PRINT.asItem())
                .inputItems(TagPrefix.dust, GTMaterials.Redstone)
                .inputItems(CustomTags.ULV_CIRCUITS)
                .outputItems(AEItems.ENGINEERING_PROCESSOR.asItem())
                .inputFluids(GTMaterials.SolderingAlloy, 144)
                .duration(200)
                .EUt(30)
                .save(CoreRecipes.output());

        CIRCUIT_ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("logic_processor"))
                .inputItems(AEItems.LOGIC_PROCESSOR_PRINT.asItem())
                .inputItems(AEItems.SILICON_PRINT.asItem())
                .inputItems(TagPrefix.dust, GTMaterials.Redstone)
                .inputItems(CustomTags.ULV_CIRCUITS)
                .outputItems(AEItems.LOGIC_PROCESSOR.asItem())
                .inputFluids(GTMaterials.SolderingAlloy, 144)
                .duration(200)
                .EUt(30)
                .save(CoreRecipes.output());

        ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("annihilation_core"))
                .inputItems(GTOTagPrefix.FIELD_GENERATOR_CASING, GTMaterials.Steel)
                .inputItems(AEItems.LOGIC_PROCESSOR.asItem())
                .inputItems(CustomTags.ULV_CIRCUITS)
                .inputItems(TagPrefix.dust, GTMaterials.NetherQuartz, 2)
                .outputItems(AEItems.ANNIHILATION_CORE.asItem())
                .inputFluids(GTMaterials.SolderingAlloy, 72)
                .EUt(30)
                .duration(200)
                .save(CoreRecipes.output());

        ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("annihilation_core_better"))
                .inputItems(TagPrefix.plate, GTMaterials.Aluminium, 4)
                .inputItems(AEItems.LOGIC_PROCESSOR.asItem(), 4)
                .inputItems(CustomTags.LV_CIRCUITS)
                .inputItems(TagPrefix.dust, GTMaterials.NetherQuartz, 4)
                .outputItems(AEItems.ANNIHILATION_CORE.asItem(), 4)
                .inputFluids(GTMaterials.SolderingAlloy, 72)
                .EUt(480)
                .duration(200)
                .save(CoreRecipes.output());

        ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("formation_core"))
                .inputItems(GTOTagPrefix.FIELD_GENERATOR_CASING, GTMaterials.Steel)
                .inputItems(AEItems.LOGIC_PROCESSOR.asItem())
                .inputItems(CustomTags.ULV_CIRCUITS)
                .inputItems(TagPrefix.dust, GTMaterials.CertusQuartz, 2)
                .outputItems(AEItems.FORMATION_CORE.asItem())
                .inputFluids(GTMaterials.SolderingAlloy, 72)
                .EUt(30)
                .duration(200)
                .save(CoreRecipes.output());

        ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("formation_core_better"))
                .inputItems(TagPrefix.plate, GTMaterials.Aluminium, 4)
                .inputItems(AEItems.LOGIC_PROCESSOR.asItem(), 4)
                .inputItems(CustomTags.LV_CIRCUITS)
                .inputItems(TagPrefix.dust, GTMaterials.CertusQuartz, 4)
                .outputItems(AEItems.FORMATION_CORE.asItem(), 4)
                .inputFluids(GTMaterials.SolderingAlloy, 72)
                .EUt(480)
                .duration(200)
                .save(CoreRecipes.output());

        ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("controller"))
                .inputItems(AEBlocks.ENERGY_ACCEPTOR.block().asItem())
                .inputItems(AEBlocks.SMOOTH_SKY_STONE_BLOCK.block().asItem(), 4)
                .inputItems(TagPrefix.plate, GTOMaterials.Fluix, 4)
                .inputItems(AEItems.LOGIC_PROCESSOR.asItem())
                .inputItems(AEItems.CALCULATION_PROCESSOR.asItem())
                .inputItems(AEItems.ENGINEERING_PROCESSOR.asItem())
                .outputItems(AEBlocks.CONTROLLER.block().asItem())
                .inputFluids(GTMaterials.SolderingAlloy, 288)
                .EUt(120)
                .duration(100)
                .save(CoreRecipes.output());

        ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("drive"))
                .inputItems(TagPrefix.frameGt, GTMaterials.Aluminium)
                .inputItems(TagPrefix.plate, GTMaterials.VanadiumSteel, 6)
                .inputItems(AEItems.ENGINEERING_PROCESSOR.asItem(), 4)
                .inputItems(RegistriesUtils.getItem("ae2:fluix_glass_cable"), 4)
                .inputItems(CustomTags.MV_CIRCUITS)
                .inputItems(TagPrefix.rotor, GTMaterials.Aluminium)
                .inputItems(GTItems.ELECTRIC_MOTOR_MV)
                .inputItems(TagPrefix.gem, GTMaterials.CertusQuartz, 4)
                .outputItems(AEBlocks.DRIVE.block().asItem())
                .inputFluids(GTMaterials.SolderingAlloy, 288)
                .EUt(120)
                .duration(200)
                .save(CoreRecipes.output());

        ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("molecular_assembler"))
                .inputItems(TagPrefix.frameGt, GTMaterials.Steel)
                .inputItems(AEItems.FORMATION_CORE.asItem(), 2)
                .inputItems(AEItems.ANNIHILATION_CORE.asItem(), 2)
                .inputItems(GTItems.ROBOT_ARM_LV)
                .inputItems(GTItems.CONVEYOR_MODULE_LV)
                .inputItems(TagPrefix.plate, GTMaterials.Invar, 6)
                .outputItems(AEBlocks.MOLECULAR_ASSEMBLER.block().asItem())
                .inputFluids(GTMaterials.Glass, 288)
                .EUt(30)
                .duration(200)
                .save(CoreRecipes.output());

        ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("energy_acceptor"))
                .inputItems(GTMachines.DIODE[GTValues.LV].asItem())
                .inputItems(GTItems.BATTERY_HULL_LV)
                .inputItems(AEBlocks.QUARTZ_GLASS.block().asItem(), 4)
                .inputItems(CustomTags.LV_CIRCUITS, 4)
                .inputItems(TagPrefix.cableGtQuadruple, GTMaterials.Nickel, 4)
                .inputItems(TagPrefix.plate, GTMaterials.Steel, 8)
                .outputItems(AEBlocks.ENERGY_ACCEPTOR.block().asItem())
                .inputFluids(GTMaterials.SolderingAlloy, 288)
                .EUt(30)
                .duration(400)
                .save(CoreRecipes.output());

        ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("interface_mv"))
                .inputItems(GTMachines.HULL[GTValues.MV].asItem())
                .inputItems(AEItems.FORMATION_CORE.asItem())
                .inputItems(AEItems.ANNIHILATION_CORE.asItem())
                .inputItems(GTItems.CONVEYOR_MODULE_MV)
                .inputItems(CustomTags.MV_CIRCUITS, 2)
                .inputItems(TagPrefix.plateDouble, GTMaterials.Aluminium, 4)
                .inputItems(GTOBlocks.BOROSILICATE_GLASS.asItem(), 2)
                .outputItems(AEBlocks.INTERFACE.block().asItem(), 8)
                .inputFluids(GTMaterials.Polyethylene, 576)
                .EUt(120)
                .duration(200)
                .save(CoreRecipes.output());

        ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("cell_component_1k"))
                .inputItems(CustomTags.ULV_CIRCUITS, 2)
                .inputItems(TagPrefix.plate, GTMaterials.NetherQuartz, 2)
                .inputItems(AEItems.LOGIC_PROCESSOR.asItem())
                .inputItems(TagPrefix.plate, GTMaterials.Redstone, 2)
                .inputItems(AEItems.SKY_DUST.asItem(), 2)
                .inputItems(TagPrefix.plate, GTMaterials.CertusQuartz, 2)
                .inputFluids(GTMaterials.Tin, 72)
                .outputItems(AEItems.CELL_COMPONENT_1K.asItem())
                .EUt(7)
                .duration(200)
                .save(CoreRecipes.output());

        ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("cell_component_4k"))
                .inputItems(AEItems.CELL_COMPONENT_1K.asItem())
                .inputItems(CustomTags.LV_CIRCUITS, 2)
                .inputItems(AEItems.LOGIC_PROCESSOR.asItem())
                .inputItems(TagPrefix.plate, GTMaterials.Redstone)
                .inputItems(AEItems.CALCULATION_PROCESSOR.asItem())
                .inputItems(TagPrefix.plate, GTMaterials.Quartzite)
                .inputFluids(GTMaterials.SolderingAlloy, 72)
                .outputItems(AEItems.CELL_COMPONENT_4K.asItem())
                .EUt(30)
                .duration(200)
                .save(CoreRecipes.output());

        ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("cell_component_16k"))
                .inputItems(AEItems.CELL_COMPONENT_4K.asItem())
                .inputItems(CustomTags.MV_CIRCUITS, 2)
                .inputItems(AEItems.LOGIC_PROCESSOR.asItem())
                .inputItems(TagPrefix.plate, GTMaterials.Redstone)
                .inputItems(AEItems.CALCULATION_PROCESSOR.asItem())
                .inputItems(TagPrefix.plate, GTMaterials.Quartzite)
                .inputFluids(GTMaterials.SolderingAlloy, 72)
                .outputItems(AEItems.CELL_COMPONENT_16K.asItem())
                .EUt(30)
                .duration(300)
                .save(CoreRecipes.output());

        ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("cell_component_64k"))
                .inputItems(AEItems.CELL_COMPONENT_16K.asItem())
                .inputItems(CustomTags.HV_CIRCUITS, 2)
                .inputItems(AEItems.LOGIC_PROCESSOR.asItem())
                .inputItems(TagPrefix.plate, GTMaterials.Redstone)
                .inputItems(AEItems.CALCULATION_PROCESSOR.asItem())
                .inputItems(TagPrefix.plate, GTMaterials.Quartzite)
                .inputFluids(GTMaterials.SolderingAlloy, 72)
                .outputItems(AEItems.CELL_COMPONENT_64K.asItem())
                .EUt(120)
                .duration(200)
                .save(CoreRecipes.output());

        ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("cell_component_256k"))
                .inputItems(AEItems.CELL_COMPONENT_64K.asItem())
                .inputItems(CustomTags.EV_CIRCUITS, 2)
                .inputItems(AEItems.LOGIC_PROCESSOR.asItem())
                .inputItems(TagPrefix.plate, GTMaterials.Redstone)
                .inputItems(AEItems.CALCULATION_PROCESSOR.asItem())
                .inputItems(TagPrefix.plate, GTMaterials.Quartzite)
                .inputFluids(GTMaterials.SolderingAlloy, 72)
                .outputItems(AEItems.CELL_COMPONENT_256K.asItem())
                .EUt(120)
                .duration(300)
                .save(CoreRecipes.output());

        ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("blank_pattern_less"))
                .inputItems(TagPrefix.plate, GTOMaterials.Manasteel, 3)
                .inputItems(TagPrefix.plate, GTMaterials.Polyethylene, 2)
                .inputItems(TagPrefix.foil, GTMaterials.Aluminium, 8)
                .inputItems(GTItems.NAND_MEMORY_CHIP, 1)
                .inputItems(CustomTags.LV_CIRCUITS)
                .outputItems(AEItems.BLANK_PATTERN.asItem())
                .EUt(GTValues.VA[GTValues.HV])
                .duration(400)
                .save(CoreRecipes.output());

        ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("blank_pattern"))
                .inputItems(TagPrefix.plate, GTMaterials.StainlessSteel, 3)
                .inputItems(TagPrefix.plate, GTMaterials.PolyvinylChloride, 2)
                .inputItems(TagPrefix.foil, GTMaterials.Aluminium, 16)
                .inputItems(GTItems.NAND_MEMORY_CHIP, 2)
                .inputItems(CustomTags.HV_CIRCUITS)
                .outputItems(AEItems.BLANK_PATTERN.asItem(), 4)
                .EUt(GTValues.VA[GTValues.EV])
                .duration(400)
                .save(CoreRecipes.output());

        ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("blank_pattern_better"))
                .inputItems(TagPrefix.plate, GTMaterials.TungstenSteel, 3)
                .inputItems(TagPrefix.plate, GTMaterials.Polytetrafluoroethylene, 2)
                .inputItems(TagPrefix.foil, GTMaterials.Aluminium, 32)
                .inputItems(GTItems.NAND_MEMORY_CHIP, 4)
                .inputItems(CustomTags.IV_CIRCUITS)
                .outputItems(AEItems.BLANK_PATTERN.asItem(), 16)
                .EUt(GTValues.VA[GTValues.IV])
                .duration(400)
                .save(CoreRecipes.output());

        ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("blank_pattern_best"))
                .inputItems(TagPrefix.plate, GTMaterials.RhodiumPlatedPalladium, 3)
                .inputItems(TagPrefix.plate, GTMaterials.Polybenzimidazole, 2)
                .inputItems(TagPrefix.foil, GTMaterials.Aluminium, 64)
                .inputItems(GTItems.NAND_MEMORY_CHIP, 8)
                .inputItems(CustomTags.LuV_CIRCUITS)
                .outputItems(AEItems.BLANK_PATTERN.asItem(), 64)
                .EUt(GTValues.VA[GTValues.LuV])
                .duration(400)
                .save(CoreRecipes.output());

        ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("pattern_provider"))
                .inputItems(GTMachines.HULL[GTValues.HV].asItem())
                .inputItems(AEItems.FORMATION_CORE.asItem(), 2)
                .inputItems(AEItems.ANNIHILATION_CORE.asItem(), 2)
                .inputItems(GTItems.ROBOT_ARM_MV, 2)
                .inputItems(GTItems.CONVEYOR_MODULE_MV, 2)
                .inputItems(AEItems.ENGINEERING_PROCESSOR.asItem(), 4)
                .inputItems(CustomTags.HV_CIRCUITS)
                .outputItems(AEBlocks.PATTERN_PROVIDER.asItem(), 1)
                .inputFluids(GTMaterials.PolyvinylChloride, 288)
                .duration(600)
                .EUt(GTValues.VA[GTValues.HV])
                .save(CoreRecipes.output());

        ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("pattern_provider_better"))
                .inputItems(GTMachines.HULL[GTValues.EV].asItem())
                .inputItems(AEItems.FORMATION_CORE.asItem(), 4)
                .inputItems(AEItems.ANNIHILATION_CORE.asItem(), 4)
                .inputItems(GTItems.ROBOT_ARM_EV, 2)
                .inputItems(GTItems.CONVEYOR_MODULE_EV, 2)
                .inputItems(AEItems.ENGINEERING_PROCESSOR.asItem(), 4)
                .inputItems(CustomTags.EV_CIRCUITS)
                .outputItems(AEBlocks.PATTERN_PROVIDER.asItem(), 8)
                .inputFluids(GTMaterials.Polytetrafluoroethylene, 288)
                .duration(600)
                .EUt(GTValues.VA[GTValues.EV])
                .save(CoreRecipes.output());

        ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("crafting_unit"))
                .inputItems(GTMachines.HULL[GTValues.HV].asItem())
                .inputItems(AEItems.LOGIC_PROCESSOR.asItem(), 4)
                .inputItems(AEItems.CALCULATION_PROCESSOR.asItem(), 4)
                .inputItems(CustomTags.EV_CIRCUITS)
                .inputItems(RegistriesUtils.getItem("ae2:fluix_glass_cable"), 4)
                .outputItems(AEBlocks.CRAFTING_UNIT.block().asItem())
                .inputFluids(GTMaterials.PolyvinylChloride, 288)
                .EUt(480)
                .duration(100)
                .save(CoreRecipes.output());

        VanillaRecipeHelper.addShapedRecipe(CoreRecipes.output(), GtoceumCore.id("wireless_receiver"), new ItemStack(AEItems.WIRELESS_RECEIVER.asItem()),
                "ABA",
                "CDC",
                'A', CustomTags.EV_CIRCUITS,
                'B', new ItemStack(AEItems.FLUIX_PEARL.asItem()),
                'C', new MaterialEntry(GTOTagPrefix.CURVED_PLATE, GTMaterials.StainlessSteel),
                'D', GTItems.SENSOR_HV.asItem());

        VanillaRecipeHelper.addShapedRecipe(CoreRecipes.output(), GtoceumCore.id("speed_card"), new ItemStack(AEItems.SPEED_CARD.asItem(), 2),
                "ABF",
                "CDB",
                "EBF",
                'A', new MaterialEntry(TagPrefix.wireFine, GTMaterials.RedAlloy),
                'B', new MaterialEntry(TagPrefix.plate, GTMaterials.StainlessSteel),
                'C', new ItemStack(AEItems.ENGINEERING_PROCESSOR.asItem()),
                'D', CustomTags.MV_CIRCUITS,
                'E', new MaterialEntry(TagPrefix.wireFine, GTMaterials.Silver),
                'F', AEItems.FLUIX_CRYSTAL.asItem());

        VanillaRecipeHelper.addShapedRecipe(CoreRecipes.output(), true, GtoceumCore.id("me_disk_storage"), new ItemStack(CoreAE.ARRAY.get().asItem()),
                "PCP",
                "CAC",
                "PCP",
                'P', new MaterialEntry(TagPrefix.plateDouble, GTMaterials.StainlessSteel),
                'C', CustomTags.HV_CIRCUITS,
                'A', CoreAE.DISK.get().asItem());

        VanillaRecipeHelper.addShapedRecipe(CoreRecipes.output(), true, GtoceumCore.id("me_disk_box"), new ItemStack(CoreAE.DISK.get().asItem()),
                "PDP",
                "CHC",
                "PPP",
                'P', new MaterialEntry(TagPrefix.plateDouble, GTMaterials.Aluminium),
                'C', CustomTags.MV_CIRCUITS,
                'D', AEBlocks.DRIVE.block().asItem(),
                'H', GTMachines.HULL[MV].asItem());

        VanillaRecipeHelper.addShapedRecipe(CoreRecipes.output(), true, GtoceumCore.id("me_void_box"), new ItemStack(RegistriesUtils.getItem("gtoceum_core:me_void_box")),
                "PDP",
                "CHC",
                "PEP",
                'P', new MaterialEntry(TagPrefix.plateDouble, GTMaterials.Aluminium),
                'C', CustomTags.MV_CIRCUITS,
                'D', GTOMachines.VOID_OUTPUT_BUS.asItem(),
                'H', GTMachines.HULL[MV].asItem(),
                'E', AEBlocks.QUARTZ_VIBRANT_GLASS.block().asItem());

        ASSEMBLY_LINE_RECIPES.recipeBuilder(CoreRecipes.id("me_muffler_hatch"))
                .inputItems(GTMachines.MUFFLER_HATCH[GTValues.LuV].asItem())
                .inputItems(GTOBlocks.INTEGRAL_FRAMEWORK_LUV.asItem())
                .inputItems(GTAEMachines.ITEM_EXPORT_BUS_ME.asItem())
                .inputItems(GTItems.FIELD_GENERATOR_LuV, 16)
                .inputItems(GTItems.ROBOT_ARM_LuV, 16)
                .inputItems(AEParts.ANNIHILATION_PLANE.asItem(), 8)
                .inputItems(GTOItems.IV_DRONE)
                .outputItems(RegistriesUtils.getItem("gtoceum_core:me_muffler_hatch_v2"))
                .inputFluids(GTMaterials.SolderingAlloy, 9216)
                .EUt(GTValues.VA[LuV])
                .addCondition(new ResearchCondition(ResearchNode.require("me_waste_recycling")))
                .duration(400)
                .save(CoreRecipes.output());

        ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("me_export_buffer"))
                .inputItems(GTMachines.BUFFER[HV].asItem())
                .inputItems(GTAEMachines.ITEM_EXPORT_BUS_ME.asItem())
                .inputItems(GTAEMachines.FLUID_EXPORT_HATCH_ME.asItem())
                .inputFluids(GTMaterials.SolderingAlloy, 576)
                .inputItems(GTCraftingComponents.FIELD_GENERATOR.get(MV))
                .outputItems(RegistriesUtils.getItem("gtoceum_core:me_export_buffer_v2"))
                .duration(400)
                .EUt(GTValues.VA[HV])
                .save(CoreRecipes.output());

        ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("me_tag_filter_stock_bus_part_machine"))
                .inputItems(GTAEMachines.STOCKING_IMPORT_BUS_ME.asItem())
                .inputItems(GTItems.TAG_FILTER, 16)
                .inputItems(GTItems.SMART_ITEM_FILTER, 16)
                .inputItems(GTCraftingComponents.ROBOT_ARM.get(MV))
                .outputItems(RegistriesUtils.getItem("gtoceum_core:me_tag_filter_stock_bus_v2"))
                .inputFluids(GTMaterials.SolderingAlloy, 576)
                .EUt(480)
                .duration(400)
                .save(CoreRecipes.output());

        ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("me_tag_filter_stock_hatch_part_machine"))
                .inputItems(GTAEMachines.STOCKING_IMPORT_HATCH_ME.asItem())
                .inputItems(GTItems.FLUID_FILTER, 16)
                .inputItems(GTCraftingComponents.ROBOT_ARM.get(MV))
                .inputItems(GTItems.SMART_ITEM_FILTER, 16)
                .outputItems(RegistriesUtils.getItem("gtoceum_core:me_tag_filter_stock_hatch_v2"))
                .inputFluids(GTMaterials.SolderingAlloy, 576)
                .EUt(480)
                .duration(400)
                .save(CoreRecipes.output());

        ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("me_tag_filter_input_bus_part_machine"))
                .inputItems(GTAEMachines.ITEM_IMPORT_BUS_ME.asItem())
                .inputItems(GTItems.TAG_FILTER, 16)
                .inputItems(GTItems.SMART_ITEM_FILTER, 16)
                .inputItems(GTCraftingComponents.ROBOT_ARM.get(MV))
                .outputItems(RegistriesUtils.getItem("gtoceum_core:me_tag_filter_input_bus_v2"))
                .inputFluids(GTMaterials.SolderingAlloy, 576)
                .EUt(480)
                .duration(400)
                .save(CoreRecipes.output());

        ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("me_tag_filter_input_hatch_part_machine"))
                .inputItems(GTAEMachines.FLUID_IMPORT_HATCH_ME.asItem())
                .inputItems(GTItems.FLUID_FILTER, 16)
                .inputItems(GTCraftingComponents.ROBOT_ARM.get(MV))
                .inputItems(GTItems.SMART_ITEM_FILTER, 16)
                .outputItems(RegistriesUtils.getItem("gtoceum_core:me_tag_filter_input_hatch_v2"))
                .inputFluids(GTMaterials.SolderingAlloy, 576)
                .EUt(480)
                .duration(400)
                .save(CoreRecipes.output());

        ASSEMBLY_LINE_RECIPES.recipeBuilder(CoreRecipes.id("me_requestable_input_bus_machine"))
                .inputItems(GTAEMachines.ITEM_IMPORT_BUS_ME.asItem())
                .inputItems(AEItems.CRAFTING_CARD.asItem())
                .inputItems(TagPrefix.plateDouble, GTMaterials.RhodiumPlatedPalladium, 4)
                .inputItems(GTItems.ROBOT_ARM_IV, 2)
                .outputItems(RegistriesUtils.getItem("gtoceum_core:me_requestable_input_bus_machine_v2"))
                .inputFluids(GTMaterials.SolderingAlloy, 1296)
                .EUt(480)
                .duration(1440)
                .addCondition(new ResearchCondition(ResearchNode.require("base_me_machines")))
                .save(CoreRecipes.output());

        ASSEMBLY_LINE_RECIPES.recipeBuilder(CoreRecipes.id("me_requestable_input_hatch_machine"))
                .inputItems(GTAEMachines.FLUID_IMPORT_HATCH_ME.asItem())
                .inputItems(AEItems.CRAFTING_CARD.asItem())
                .inputItems(TagPrefix.plateDouble, GTMaterials.RhodiumPlatedPalladium, 4)
                .inputItems(GTItems.ROBOT_ARM_IV, 2)
                .outputItems(RegistriesUtils.getItem("gtoceum_core:me_requestable_input_hatch_machine_v2"))
                .inputFluids(GTMaterials.SolderingAlloy, 1296)
                .EUt(480)
                .duration(1440)
                .addCondition(new ResearchCondition(ResearchNode.require("base_me_machines")))
                .save(CoreRecipes.output());

        ASSEMBLY_LINE_RECIPES.recipeBuilder(CoreRecipes.id("me_input_buffer_part_machine"))
                .inputItems(RegistriesUtils.getItem("gtoceum_core:me_requestable_input_bus_machine_v2"), 2)
                .inputItems(RegistriesUtils.getItem("gtoceum_core:me_requestable_input_hatch_machine_v2"), 2)
                .inputItems(GTAEMachines.ME_PATTERN_BUFFER.asItem())
                .inputItems(GTItems.FIELD_GENERATOR_LuV, 4)
                .inputItems(GTMachines.BUFFER[GTValues.LuV].asItem(), 2)
                .inputItems(TagPrefix.pipeNonupleFluid, GTMaterials.NiobiumTitanium, 2)
                .inputItems(GTBlocks.CASING_LAMINATED_GLASS.asItem(), 2)
                .inputItems(AEItems.SPEED_CARD.asItem(), 8)
                .inputItems(AEItems.CAPACITY_CARD.asItem(), 4)
                .inputItems(TagPrefix.wireFine, GTMaterials.Europium, 64)
                .inputItems(TagPrefix.wireFine, GTMaterials.Europium, 64)
                .outputItems(RegistriesUtils.getItem("gtoceum_core:me_input_buffer_part_machine_v2"))
                .inputFluids(GTMaterials.SolderingAlloy, 1296)
                .inputFluids(GTMaterials.Lubricant, 500)
                .EUt(480)
                .duration(1440)
                .addCondition(new ResearchCondition(ResearchNode.require("me_smart_gating_clustering")))
                .save(CoreRecipes.output());

        ASSEMBLY_LINE_RECIPES.recipeBuilder(CoreRecipes.id("me_extend_pattern_buffer"))
                .inputItems(GTMachines.DUAL_IMPORT_HATCH[UV], 1)
                .inputItems(GTAEMachines.ME_PATTERN_BUFFER, 1)
                .inputItems(RegistriesUtils.getItem("gtoceum_core:cell_component_16m"), 4)
                .inputItems(ModList.get().isLoaded("extendedae") ? RegistriesUtils.getItem("extendedae:ex_pattern_provider") : AEBlocks.PATTERN_PROVIDER.asItem(), 4)
                .inputItems(AEBlocks.INTERFACE.asItem(), 4)
                .inputItems(AEItems.SPEED_CARD.asItem(), 6)
                .inputItems(AEItems.CAPACITY_CARD.asItem(), 4)
                .inputItems(TagPrefix.wireFine, GTMaterials.Europium, 64)
                .inputFluids(GTMaterials.SolderingAlloy, L << 2)
                .outputItems(RegistriesUtils.getItem("gtoceum_core:me_extend_pattern_buffer_v2"))
                .duration(600).EUt(VA[UV])
                .addCondition(new ResearchCondition(ResearchNode.require("me_capacity_expansion")))
                .save(CoreRecipes.output());

        ASSEMBLY_LINE_RECIPES.recipeBuilder(CoreRecipes.id("me_extend_pattern_buffer_ultra"))
                .inputItems(GTMachines.DUAL_IMPORT_HATCH[UHV], 1)
                .inputItems(RegistriesUtils.getItem("gtoceum_core:me_extend_pattern_buffer_v2"), 4)
                .inputItems(RegistriesUtils.getItem("gtoceum_core:cell_component_256m"), 16)
                .inputItems(ModList.get().isLoaded("extendedae") ? RegistriesUtils.getItem("extendedae:ex_pattern_provider") : AEBlocks.PATTERN_PROVIDER.asItem(), 16)
                .inputItems(AEBlocks.INTERFACE.asItem(), 16)
                .inputItems(AEItems.SPEED_CARD.asItem(), 6)
                .inputItems(AEItems.CAPACITY_CARD.asItem(), 4)
                .inputItems(TagPrefix.wireFine, GTMaterials.Europium, 64)
                .inputFluids(GTMaterials.SolderingAlloy, L << 2)
                .outputItems(RegistriesUtils.getItem("gtoceum_core:me_extend_pattern_buffer_ultra_v2"))
                .duration(2400).EUt(VA[UHV])
                .addCondition(new ResearchCondition(ResearchNode.require("me_capacity_expansion")))
                .save(CoreRecipes.output());

        VanillaRecipeHelper.addShapedRecipe(CoreRecipes.output(), GtoceumCore.id("me_2in1_terminal"), new ItemStack(CoreAE.DUAL.get()),
                "   ",
                "ABA",
                "DDD",
                'A', AEItems.ENGINEERING_PROCESSOR,
                'B', ModList.get().isLoaded("extendedae") ? RegistriesUtils.getItem("extendedae:ex_pattern_access_part") : AEParts.PATTERN_ACCESS_TERMINAL.asItem(),
                'D', TagUtils.createItemTag(RLUtils.ae("illuminated_panel")));

        VanillaRecipeHelper.addShapedRecipe(CoreRecipes.output(), GtoceumCore.id("wireless_facility_management_terminal"), new ItemStack(CoreAE.WIRELESS.get().asItem()),
                "A",
                "B",
                "C",
                'A', AEItems.WIRELESS_RECEIVER.asItem(),
                'B', RegistriesUtils.getItem("ae2:facility_terminal"),
                'C', AEBlocks.DENSE_ENERGY_CELL.asItem());

        VanillaRecipeHelper.addShapedRecipe(CoreRecipes.output(), true, GtoceumCore.id("ancient_reactor_core"), new ItemStack(CoreAE.REACTOR.get().asItem()),
                "ABA",
                "BCB",
                "ABA",
                'A', new MaterialEntry(TagPrefix.plate, GTMaterials.Steel),
                'B', new MaterialEntry(TagPrefix.plate, GTMaterials.Gold),
                'C', new MaterialEntry(TagPrefix.block, GTOMaterials.PulsatingAlloy));

        VanillaRecipeHelper.addShapedRecipe(CoreRecipes.output(), GtoceumCore.id("tesseract_target_marker"), new ItemStack(CoreAE.MARKER.get().asItem()),
                "ABC",
                " DE",
                " FE",
                'A', GTItems.SENSOR_LV.asItem(),
                'B', GTItems.COVER_SCREEN.asItem(),
                'C', new MaterialEntry(TagPrefix.frameGt, GTOMaterials.EnergeticAlloy),
                'D', AEItems.MEMORY_CARD.asItem(),
                'E', new MaterialEntry(TagPrefix.rod, GTOMaterials.EnergeticAlloy),
                'F', CustomTags.MV_CIRCUITS);

        ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("cell_component_256m"))
                .inputItems(RegistriesUtils.getItem("gtoceum_core:cell_component_64m"))
                .inputItems(CustomTags.UHV_CIRCUITS, 2)
                .inputItems(AEItems.LOGIC_PROCESSOR.asItem())
                .inputItems(AEItems.ENGINEERING_PROCESSOR.asItem())
                .inputItems(AEItems.CALCULATION_PROCESSOR.asItem())
                .inputItems(TagPrefix.plate, GTMaterials.Quartzite)
                .inputFluids(GTMaterials.SolderingAlloy, 72)
                .outputItems(RegistriesUtils.getItem("gtoceum_core:cell_component_256m"))
                .EUt(122880)
                .duration(200)
                .save(CoreRecipes.output());

        ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("cell_component_1m"))
                .inputItems(AEItems.CELL_COMPONENT_256K.asItem())
                .inputItems(CustomTags.IV_CIRCUITS, 2)
                .inputItems(AEItems.LOGIC_PROCESSOR.asItem())
                .inputItems(AEItems.ENGINEERING_PROCESSOR.asItem())
                .inputItems(AEItems.CALCULATION_PROCESSOR.asItem())
                .inputItems(TagPrefix.plate, GTMaterials.Quartzite)
                .inputFluids(GTMaterials.SolderingAlloy, 72)
                .outputItems(RegistriesUtils.getItem("gtoceum_core:cell_component_1m"))
                .EUt(480)
                .duration(200)
                .save(CoreRecipes.output());

        ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("cell_component_4m"))
                .inputItems(RegistriesUtils.getItem("gtoceum_core:cell_component_1m"))
                .inputItems(CustomTags.LuV_CIRCUITS, 2)
                .inputItems(AEItems.LOGIC_PROCESSOR.asItem())
                .inputItems(AEItems.ENGINEERING_PROCESSOR.asItem())
                .inputItems(AEItems.CALCULATION_PROCESSOR.asItem())
                .inputItems(TagPrefix.plate, GTMaterials.Quartzite)
                .inputFluids(GTMaterials.SolderingAlloy, 72)
                .outputItems(RegistriesUtils.getItem("gtoceum_core:cell_component_4m"))
                .EUt(1920)
                .duration(200)
                .save(CoreRecipes.output());

        ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("cell_component_64m"))
                .inputItems(RegistriesUtils.getItem("gtoceum_core:cell_component_16m"))
                .inputItems(CustomTags.UV_CIRCUITS, 2)
                .inputItems(AEItems.LOGIC_PROCESSOR.asItem())
                .inputItems(AEItems.ENGINEERING_PROCESSOR.asItem())
                .inputItems(AEItems.CALCULATION_PROCESSOR.asItem())
                .inputItems(TagPrefix.plate, GTMaterials.Quartzite)
                .inputFluids(GTMaterials.SolderingAlloy, 72)
                .outputItems(RegistriesUtils.getItem("gtoceum_core:cell_component_64m"))
                .EUt(30720)
                .duration(200)
                .save(CoreRecipes.output());

        ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("cell_component_16m"))
                .inputItems(RegistriesUtils.getItem("gtoceum_core:cell_component_4m"))
                .inputItems(CustomTags.ZPM_CIRCUITS, 2)
                .inputItems(AEItems.LOGIC_PROCESSOR.asItem())
                .inputItems(AEItems.ENGINEERING_PROCESSOR.asItem())
                .inputItems(AEItems.CALCULATION_PROCESSOR.asItem())
                .inputItems(TagPrefix.plate, GTMaterials.Quartzite)
                .inputFluids(GTMaterials.SolderingAlloy, 72)
                .outputItems(RegistriesUtils.getItem("gtoceum_core:cell_component_16m"))
                .EUt(7680)
                .duration(200)
                .save(CoreRecipes.output());

        ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("t1_me_storage_core"))
                .inputItems(AEBlocks.CRAFTING_STORAGE_256K.block().asItem())
                .inputItems(RegistriesUtils.getItem("gtoceum_core:cell_component_1m"))
                .inputItems(GTItems.EMITTER_EV)
                .inputItems(GTItems.SENSOR_EV)
                .inputItems(TagPrefix.plateDouble, GTMaterials.Titanium, 4)
                .outputItems(CoreAE.STORAGE.get(0).get().asItem())
                .inputFluids(GTMaterials.SolderingAlloy, 576)
                .EUt(1920)
                .duration(200)
                .save(CoreRecipes.output());

        ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("t2_me_storage_core"))
                .inputItems(AEBlocks.CRAFTING_STORAGE_256K.block().asItem())
                .inputItems(RegistriesUtils.getItem("gtoceum_core:cell_component_4m"))
                .inputItems(GTItems.EMITTER_IV)
                .inputItems(GTItems.SENSOR_IV)
                .inputItems(TagPrefix.plateDouble, GTMaterials.TungstenSteel, 4)
                .outputItems(CoreAE.STORAGE.get(1).get().asItem())
                .inputFluids(GTMaterials.SolderingAlloy, 576)
                .EUt(7680)
                .duration(200)
                .save(CoreRecipes.output());

        ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("t3_me_storage_core"))
                .inputItems(AEBlocks.CRAFTING_STORAGE_256K.block().asItem())
                .inputItems(RegistriesUtils.getItem("gtoceum_core:cell_component_16m"))
                .inputItems(GTItems.EMITTER_LuV)
                .inputItems(GTItems.SENSOR_LuV)
                .inputItems(TagPrefix.plateDouble, GTMaterials.RhodiumPlatedPalladium, 4)
                .outputItems(CoreAE.STORAGE.get(2).get().asItem())
                .inputFluids(GTMaterials.SolderingAlloy, 576)
                .EUt(30720)
                .duration(200)
                .save(CoreRecipes.output());

        ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("t4_me_storage_core"))
                .inputItems(AEBlocks.CRAFTING_STORAGE_256K.block().asItem())
                .inputItems(RegistriesUtils.getItem("gtoceum_core:cell_component_64m"))
                .inputItems(GTItems.EMITTER_ZPM)
                .inputItems(GTItems.SENSOR_ZPM)
                .inputItems(TagPrefix.plateDouble, GTMaterials.NaquadahAlloy, 4)
                .outputItems(CoreAE.STORAGE.get(3).get().asItem())
                .inputFluids(GTMaterials.SolderingAlloy, 576)
                .EUt(122880)
                .duration(200)
                .save(CoreRecipes.output());

        ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("t5_me_storage_core"))
                .inputItems(AEBlocks.CRAFTING_STORAGE_256K.block().asItem())
                .inputItems(RegistriesUtils.getItem("gtoceum_core:cell_component_256m"))
                .inputItems(GTItems.EMITTER_UV)
                .inputItems(GTItems.SENSOR_UV)
                .inputItems(TagPrefix.plateDouble, GTMaterials.Darmstadtium, 4)
                .outputItems(CoreAE.STORAGE.get(4).get().asItem())
                .inputFluids(GTMaterials.SolderingAlloy, 576)
                .EUt(491520)
                .duration(200)
                .save(CoreRecipes.output());

        ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("me_storage_access_hatch"))
                .inputItems(GTMachines.HULL[HV].asItem())
                .inputItems(AEBlocks.INTERFACE.asItem())
                .inputItems(RegistriesUtils.getItem("ae2:storage_bus"), 4)
                .inputItems(GTItems.SENSOR_HV, 4)
                .outputItems(CoreAE.ACCESS.get().asItem())
                .inputFluids(GTMaterials.SolderingAlloy, 1000)
                .EUt(VA[HV])
                .duration(400)
                .save(CoreRecipes.output());

        ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("me_configurable_storage_access_hatch"))
                .inputItems(CoreAE.ACCESS.get().asItem())
                .inputItems(RegistriesUtils.getItem("ae2:fuzzy_card"), 4)
                .inputItems(CustomTags.EV_CIRCUITS, 4)
                .inputItems(GTItems.SENSOR_EV, 4)
                .outputItems(RegistriesUtils.getItem("gtoceum_core:me_configurable_storage_access_hatch"))
                .inputFluids(GTMaterials.SolderingAlloy, 1000)
                .EUt(VA[EV])
                .duration(400)
                .save(CoreRecipes.output());

        ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("me_energy_substation"))
                .inputItems(GTBlocks.HIGH_POWER_CASING.asItem())
                .inputItems(GTItems.SENSOR_EV, 32)
                .inputItems(GTItems.FIELD_GENERATOR_EV, 16)
                .inputItems(AEBlocks.DENSE_ENERGY_CELL.block().asItem(), 64)
                .inputItems(GTItems.HIGH_POWER_INTEGRATED_CIRCUIT, 16)
                .inputItems(CustomTags.LuV_CIRCUITS, 16)
                .inputItems(TagPrefix.wireFine, GTMaterials.Iridium, 64)
                .inputItems(TagPrefix.wireFine, GTMaterials.Iridium, 64)
                .outputItems(RegistriesUtils.getItem("gtoceum_core:me_energy_substation"))
                .EUt(VA[EV])
                .duration(400)
                .save(CoreRecipes.output());

        ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("me_energy_access_hatch"))
                .inputItems(GTMachines.SUBSTATION_ENERGY_OUTPUT_HATCH[GTValues.EV].asItem())
                .inputItems(GTItems.FIELD_GENERATOR_EV, 2)
                .inputItems(GTItems.EMITTER_EV, 16)
                .inputItems(AEBlocks.ENERGY_ACCEPTOR.block().asItem(), 16)
                .inputItems(RegistriesUtils.getItem("ae2:fluix_smart_dense_cable"), 16)
                .inputItems(AEItems.SINGULARITY.asItem())
                .outputItems(RegistriesUtils.getItem("gtoceum_core:me_energy_access_hatch"))
                .EUt(VA[EV])
                .duration(400)
                .save(CoreRecipes.output());

        ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("advanced_tesseract_generator"))
                .inputItems(AEBlocks.QUANTUM_RING.asItem(), 4)
                .inputItems(GTItems.FIELD_GENERATOR_HV, 2)
                .inputItems(GTItems.QUANTUM_STAR, 1)
                .outputItems(CoreAE.ROUTER.get().asItem())
                .EUt(1920)
                .duration(200)
                .save(CoreRecipes.output());

        ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("me_big_storage_access_hatch"))
                .inputItems(CoreAE.ACCESS.get().asItem())
                .inputItems(AEBlocks.INTERFACE.asItem(), 16)
                .inputItems(AEItems.CAPACITY_CARD.asItem(), 32)
                .inputItems(AEItems.SPEED_CARD.asItem(), 32)
                .inputItems(GTItems.FIELD_GENERATOR_IV)
                .outputItems(RegistriesUtils.getItem("gtoceum_core:me_big_storage_access_hatch"))
                .EUt(7680)
                .duration(400)
                .save(CoreRecipes.output());

        ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("me_io_storage_access_hatch"))
                .inputItems(CoreAE.ACCESS.get().asItem())
                .inputItems(ModList.get().isLoaded("extendedae") ? RegistriesUtils.getItem("extendedae:ex_io_port") : AEBlocks.IO_PORT.asItem(), 32)
                .inputItems(AEItems.SPEED_CARD.asItem(), 64)
                .inputItems(GTItems.FIELD_GENERATOR_IV, 4)
                .inputItems(GTItems.FIELD_GENERATOR_LuV, 4)
                .outputItems(RegistriesUtils.getItem("gtoceum_core:me_io_storage_access_hatch"))
                .EUt(VA[LuV])
                .duration(400)
                .save(CoreRecipes.output());

        ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("crafting_cpu_interface"))
                .inputItems(GTMachines.HULL[GTValues.HV].asItem())
                .inputItems(AEBlocks.INTERFACE.asItem())
                .inputItems(RegistriesUtils.getItem("ae2:storage_bus"), 4)
                .inputItems(GTItems.EMITTER_HV, 4)
                .outputItems(CoreAE.CPU.get().asItem())
                .EUt(480)
                .duration(400)
                .save(CoreRecipes.output());

        ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("me_cpu"))
                .inputItems(AEBlocks.CRAFTING_MONITOR.block().asItem())
                .inputItems(GTItems.QUBIT_CENTRAL_PROCESSING_UNIT, 32)
                .inputItems(GTItems.TOOL_DATA_STICK, 16)
                .inputItems(GTItems.EMITTER_EV, 8)
                .inputItems(GTItems.SENSOR_EV, 8)
                .inputItems(CustomTags.IV_CIRCUITS, 16)
                .inputItems(TagPrefix.plateDouble, GTMaterials.Titanium, 32)
                .outputItems(CoreAE.SUPER.get().asItem())
                .EUt(1920)
                .duration(800)
                .save(CoreRecipes.output());

        ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("t1_crafting_storage_core"))
                .inputItems(AEBlocks.CRAFTING_UNIT.block().asItem())
                .inputItems(CoreAE.STORAGE.get(0).get().asItem())
                .inputItems(AEBlocks.CRAFTING_ACCELERATOR.block().asItem())
                .inputItems(AEItems.ADVANCED_CARD.asItem(), 4)
                .outputItems(CoreAE.CORES.get(0).get().asItem())
                .EUt(1920)
                .duration(200)
                .save(CoreRecipes.output());

        ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("t2_crafting_storage_core"))
                .inputItems(AEBlocks.CRAFTING_UNIT.block().asItem())
                .inputItems(CoreAE.STORAGE.get(1).get().asItem())
                .inputItems(AEBlocks.CRAFTING_ACCELERATOR.block().asItem())
                .inputItems(AEItems.ADVANCED_CARD.asItem(), 4)
                .outputItems(CoreAE.CORES.get(1).get().asItem())
                .EUt(7680)
                .duration(200)
                .save(CoreRecipes.output());

        ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("t3_crafting_storage_core"))
                .inputItems(AEBlocks.CRAFTING_UNIT.block().asItem())
                .inputItems(CoreAE.STORAGE.get(2).get().asItem())
                .inputItems(AEBlocks.CRAFTING_ACCELERATOR.block().asItem())
                .inputItems(AEItems.ADVANCED_CARD.asItem(), 4)
                .outputItems(CoreAE.CORES.get(2).get().asItem())
                .EUt(30720)
                .duration(200)
                .save(CoreRecipes.output());

        ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("t4_crafting_storage_core"))
                .inputItems(AEBlocks.CRAFTING_UNIT.block().asItem())
                .inputItems(CoreAE.STORAGE.get(3).get().asItem())
                .inputItems(AEBlocks.CRAFTING_ACCELERATOR.block().asItem())
                .inputItems(AEItems.ADVANCED_CARD.asItem(), 4)
                .outputItems(CoreAE.CORES.get(3).get().asItem())
                .EUt(122880)
                .duration(200)
                .save(CoreRecipes.output());

        ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("t5_crafting_storage_core"))
                .inputItems(AEBlocks.CRAFTING_UNIT.block().asItem())
                .inputItems(CoreAE.STORAGE.get(4).get().asItem())
                .inputItems(AEBlocks.CRAFTING_ACCELERATOR.block().asItem())
                .inputItems(AEItems.ADVANCED_CARD.asItem(), 4)
                .outputItems(CoreAE.CORES.get(4).get().asItem())
                .EUt(491520)
                .duration(200)
                .save(CoreRecipes.output());

        VanillaRecipeHelper.addShapelessRecipe(CoreRecipes.output(), GtoceumCore.id("me_storage_access_hatch_replacer"), RegistriesUtils.getItemStack("gtoceum_core:me_storage_access_hatch_replacer"), TagUtils.createCItemTag("ingots"), RegistriesUtils.getItem("gtoceum_core:me_storage_access_hatch"));

        VanillaRecipeHelper.addShapelessRecipe(CoreRecipes.output(), GtoceumCore.id("me_bigint_storage_access_hatch_replacer"), RegistriesUtils.getItemStack("gtoceum_core:me_bigint_storage_access_hatch_replacer"), TagUtils.createCItemTag("ingots"), RegistriesUtils.getItem("gtoceum_core:me_big_storage_access_hatch"));

        VanillaRecipeHelper.addShapelessRecipe(CoreRecipes.output(), GtoceumCore.id("me_io_port_storage_access_hatch_replacer"), RegistriesUtils.getItemStack("gtoceum_core:me_io_port_storage_access_hatch_replacer"), TagUtils.createCItemTag("ingots"), RegistriesUtils.getItem("gtoceum_core:me_io_storage_access_hatch"));

        VanillaRecipeHelper.addShapelessRecipe(CoreRecipes.output(), GtoceumCore.id("ex_pattern_buffer_upgrader"), RegistriesUtils.getItemStack("gtoceum_core:ex_pattern_buffer_upgrader"), TagUtils.createCItemTag("ingots"), RegistriesUtils.getItem("gtoceum_core:me_extend_pattern_buffer_v2"));

        VanillaRecipeHelper.addShapelessRecipe(CoreRecipes.output(), GtoceumCore.id("ex_pattern_buffer_ultra_upgrader"), RegistriesUtils.getItemStack("gtoceum_core:ex_pattern_buffer_ultra_upgrader"), TagUtils.createCItemTag("ingots"), RegistriesUtils.getItem("gtoceum_core:me_extend_pattern_buffer_ultra_v2"));
        if (ModList.get().isLoaded("extendedae")) {
            VanillaRecipeHelper.addShapelessRecipe(CoreRecipes.output(), GtoceumCore.id("aesilicon"), RegistriesUtils.getItemStack("extendedae:silicon_block"), AEItems.SILICON.asItem(), AEItems.SILICON.asItem(), AEItems.SILICON.asItem(), AEItems.SILICON.asItem(), AEItems.SILICON.asItem(), AEItems.SILICON.asItem(), AEItems.SILICON.asItem(), AEItems.SILICON.asItem(), AEItems.SILICON.asItem());

            ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("assembler_matrix_frame"))
                    .inputItems(GTBlocks.PLASTCRETE.asItem())
                    .inputItems(AEBlocks.QUARTZ_GLASS.block().asItem())
                    .inputItems(TagPrefix.dust, GTMaterials.Lapis, 8)
                    .inputItems(TagPrefix.frameGt, GTMaterials.StainlessSteel)
                    .outputItems(RegistriesUtils.getItem("extendedae:assembler_matrix_frame"))
                    .inputFluids(GTMaterials.Polytetrafluoroethylene, 288)
                    .EUt(GTValues.VA[GTValues.HV])
                    .duration(100)
                    .save(CoreRecipes.output());

            ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("assembler_matrix_wall"))
                    .inputItems(RegistriesUtils.getItem("extendedae:assembler_matrix_frame"))
                    .inputItems(AEItems.LOGIC_PROCESSOR.asItem(), 2)
                    .inputItems(RegistriesUtils.getItem("ae2:fluix_smart_cable"), 4)
                    .inputItems(TagPrefix.gemFlawless, GTMaterials.NetherQuartz, 4)
                    .inputItems(CustomTags.HV_CIRCUITS)
                    .outputItems(RegistriesUtils.getItem("extendedae:assembler_matrix_wall"), 2)
                    .inputFluids(GTMaterials.PolyvinylChloride, 288)
                    .EUt(GTValues.VA[GTValues.HV])
                    .duration(100)
                    .save(CoreRecipes.output());

            ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("assembler_matrix_glass"))
                    .inputItems(RegistriesUtils.getItem("extendedae:assembler_matrix_frame"))
                    .inputItems(AEItems.LOGIC_PROCESSOR.asItem(), 2)
                    .inputItems(RegistriesUtils.getItem("ae2:fluix_smart_cable"), 4)
                    .inputItems(TagPrefix.gemFlawless, GTMaterials.NetherQuartz, 4)
                    .inputItems(CustomTags.HV_CIRCUITS)
                    .outputItems(RegistriesUtils.getItem("extendedae:assembler_matrix_glass"), 4)
                    .inputFluids(GTOMaterials.FiberglassReinforcedPlastic, 288)
                    .EUt(480)
                    .duration(100)
                    .save(CoreRecipes.output());

            ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("assembler_matrix_pattern"))
                    .inputItems(RegistriesUtils.getItem("extendedae:assembler_matrix_wall"))
                    .inputItems(RegistriesUtils.getItem("extendedae:ex_pattern_provider"), 2)
                    .inputItems(RegistriesUtils.getItem("ae2:blue_lumen_paint_ball"), 6)
                    .inputItems(CustomTags.EV_CIRCUITS)
                    .inputItems(AEItems.LOGIC_PROCESSOR.asItem(), 4)
                    .outputItems(RegistriesUtils.getItem("extendedae:assembler_matrix_pattern"))
                    .inputFluids(GTMaterials.SolderingAlloy, 288)
                    .EUt(GTValues.VA[GTValues.HV])
                    .duration(100)
                    .save(CoreRecipes.output());

            ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("assembler_matrix_crafter"))
                    .inputItems(RegistriesUtils.getItem("extendedae:assembler_matrix_wall"))
                    .inputItems(RegistriesUtils.getItem("extendedae:ex_molecular_assembler"), 2)
                    .inputItems(RegistriesUtils.getItem("ae2:purple_lumen_paint_ball"), 6)
                    .inputItems(CustomTags.EV_CIRCUITS)
                    .inputItems(AEItems.CALCULATION_PROCESSOR.asItem(), 4)
                    .outputItems(RegistriesUtils.getItem("extendedae:assembler_matrix_crafter"))
                    .inputFluids(GTMaterials.SolderingAlloy, 576)
                    .EUt(GTValues.VA[GTValues.HV])
                    .duration(100)
                    .save(CoreRecipes.output());

            VanillaRecipeHelper.addShapedRecipe(CoreRecipes.output(), GtoceumCore.id("me_packing_tape"), RegistriesUtils.getItemStack("extendedae:me_packing_tape"),
                "ABC",
                "BDB",
                "CBA",
                'A', new MaterialEntry(TagPrefix.dust, GTOMaterials.Fluix),
                'B', GTItems.DUCT_TAPE.asItem(),
                'C', new ItemStack(Items.SLIME_BALL.asItem()),
                'D', new MaterialEntry(TagPrefix.dust, GTMaterials.EnderPearl));

            VanillaRecipeHelper.addShapelessRecipe(CoreRecipes.output(), GtoceumCore.id("ex_pattern_provider_up"), RegistriesUtils.getItemStack("extendedae:pattern_provider_upgrade"), new ItemStack(RegistriesUtils.getItemStack("extendedae:ex_pattern_provider").getItem()), new ItemStack(Items.IRON_INGOT));

            VanillaRecipeHelper.addShapedRecipe(CoreRecipes.output(), GtoceumCore.id("ex_pattern_provider"), RegistriesUtils.getItemStack("extendedae:ex_pattern_provider"),
                "ABA",
                "CDC",
                "ABA",
                'A', new ItemStack(AEBlocks.PATTERN_PROVIDER.block().asItem()),
                'B', new ItemStack(AEItems.ENGINEERING_PROCESSOR.asItem()),
                'C', new ItemStack(AEItems.CAPACITY_CARD.asItem()),
                'D', CustomTags.HV_CIRCUITS);

            ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("assembler_matrix_speed"))
                    .inputItems(RegistriesUtils.getItem("extendedae:assembler_matrix_wall"))
                    .inputItems(AEItems.SPEED_CARD.asItem(), 2)
                    .inputItems(RegistriesUtils.getItem("ae2:red_lumen_paint_ball"), 6)
                    .inputItems(CustomTags.EV_CIRCUITS)
                    .inputItems(AEItems.ENGINEERING_PROCESSOR.asItem(), 8)
                    .outputItems(RegistriesUtils.getItem("extendedae:assembler_matrix_speed"))
                    .inputFluids(GTMaterials.SolderingAlloy, 288)
                    .EUt(GTValues.VA[GTValues.HV])
                    .duration(100)
                    .save(CoreRecipes.output());

            VanillaRecipeHelper.addShapedRecipe(CoreRecipes.output(), true, GtoceumCore.id("infinite_resource_provider"), new ItemStack(RegistriesUtils.getItem("gtoceum_core:infinite_resource_provider")),
                "ABA",
                "CDC",
                "FEF",
                'A', Items.WATER_BUCKET,
                'B', Items.LAVA_BUCKET,
                'C', CustomTags.MV_CIRCUITS,
                'D', GTMachines.HULL[GTValues.MV].asItem(),
                'E', GTItems.ELECTRIC_PUMP_MV,
                'F', GTItems.ROBOT_ARM_MV);
        }
        if (ModList.get().isLoaded("merequester")) {
            ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("requester"))
                    .inputItems(GTItems.TOOL_DATA_STICK, 8)
                    .inputItems(TagPrefix.frameGt, GTMaterials.Titanium)
                    .inputItems(AEItems.ENGINEERING_PROCESSOR.asItem(), 4)
                    .inputItems(RegistriesUtils.getItem("ae2:cable_interface"))
                    .inputItems(AEBlocks.CRAFTING_ACCELERATOR.block().asItem())
                    .inputItems(TagPrefix.gemExquisite, GTMaterials.Amethyst, 2)
                    .inputItems(RegistriesUtils.getItem("ae2:fluix_glass_cable"), 4)
                    .inputItems(TagPrefix.plate, GTMaterials.StainlessSteel, 6)
                    .inputItems(AEBlocks.INTERFACE.block().asItem())
                    .outputItems(RegistriesUtils.getItem("merequester:requester"))
                    .inputFluids(GTMaterials.SolderingAlloy, 576)
                    .EUt(GTValues.VA[GTValues.EV])
                    .duration(400)
                    .save(CoreRecipes.output());
        }
    }
}
