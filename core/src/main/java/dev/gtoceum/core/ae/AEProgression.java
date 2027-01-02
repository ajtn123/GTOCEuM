// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;
import com.gregtechceu.gtceu.api.data.chemical.material.stack.MaterialEntry;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.data.GTMachines;
import dev.gtoceum.core.common.data.GTOMachines;
import dev.gtoceum.core.common.data.GTOMaterials;
import dev.gtoceum.core.config.GTORules;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.machines.GTAEMachines;
import com.gregtechceu.gtceu.data.recipe.CustomTags;
import com.gregtechceu.gtceu.data.recipe.VanillaRecipeHelper;
import dev.gtoceum.core.api.recipe.CoreRecipes;
import dev.gtoceum.core.utils.RegistriesUtils;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import static dev.gtoceum.core.common.data.GTORecipeTypes.ASSEMBLER_RECIPES;

/** Native recipes for the core machines whose old research and multiblock parts have no equivalent yet. */
public final class AEProgression {
    private AEProgression() {}

    static void add() {
        ManaAE.recipes();
        // Every player is issued one. This replaces a lost one, and nobody can recycle it.
        VanillaRecipeHelper.addShapedRecipe(CoreRecipes.output(), CoreAE.id("gregtech_spatial_cell"),
                new ItemStack(CoreAE.ISSUE_SPATIAL_CELL.get()), "ABA", "BCB", "ABA",
                'A', new MaterialEntry(TagPrefix.plate, GTMaterials.Steel), 'B', new MaterialEntry(TagPrefix.plate, GTMaterials.Gold),
                'C', new MaterialEntry(TagPrefix.block, GTOMaterials.PulsatingAlloy));
        if (CoreAE.QUEST != null) {
            VanillaRecipeHelper.addShapedRecipe(CoreRecipes.output(), CoreAE.id("quest_ae_detector"),
                    new ItemStack(CoreAE.QUEST.get()), "ABA", "CDC", "ABA",
                    'A', AEParts.LEVEL_EMITTER.asItem(), 'B', CustomTags.LV_CIRCUITS,
                    'C', AEItems.LOGIC_PROCESSOR.asItem(), 'D', AEBlocks.INTERFACE.asItem());
        }
        VanillaRecipeHelper.addShapedRecipe(CoreRecipes.output(), CoreAE.id("exchange_storage_monitor"),
                new ItemStack(CoreAE.MONITOR.get()), "ABA", 'A', CustomTags.MV_CIRCUITS, 'B', AEParts.STORAGE_MONITOR.asItem());
        VanillaRecipeHelper.addShapedRecipe(CoreRecipes.output(), CoreAE.id("me_pattern_content_sort_machine"),
                new ItemStack(CoreAE.CONTENT.get()), "ABA", "BCB", "DBD", 'A', GTItems.ROBOT_ARM_HV.asItem(),
                'B', CustomTags.HV_CIRCUITS, 'C', com.gregtechceu.gtceu.common.data.GTBlocks.MACHINE_CASING_HV.asItem(),
                'D', AEItems.BLANK_PATTERN.asItem());
        var circuits = java.util.List.of(CustomTags.EV_CIRCUITS, CustomTags.LuV_CIRCUITS, CustomTags.UV_CIRCUITS, CustomTags.UEV_CIRCUITS);
        for (int tier = 0; tier < CoreAE.INTERFACES.size(); tier++) {
            var card = CoreAE.SPEED_CARDS.get(tier).get();
            VanillaRecipeHelper.addShapedRecipe(CoreRecipes.output(),
                    net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(card),
                    new ItemStack(card), " A ", "ACA", " A ", 'A', AEItems.SPEED_CARD.asItem(), 'C', circuits.get(tier));
            var block = CoreAE.INTERFACES.get(tier);
            var part = CoreAE.INTERFACE_PARTS.get(tier).get();
            VanillaRecipeHelper.addShapelessRecipe(CoreRecipes.output(), block.getId().withSuffix("_part"),
                    new ItemStack(part), block.get().asItem());
            VanillaRecipeHelper.addShapelessRecipe(CoreRecipes.output(), block.getId().withSuffix("_from_part"),
                    new ItemStack(block.get()), part);
            var previous = tier == 0 ? AEBlocks.INTERFACE.asItem() : CoreAE.INTERFACES.get(tier - 1).get().asItem();
            VanillaRecipeHelper.addShapedRecipe(CoreRecipes.output(), block.getId(),
                    new ItemStack(block.get()), " A ", "ACA", " A ", 'A', previous, 'C', circuits.get(tier));
        }
        VanillaRecipeHelper.addShapelessRecipe(CoreRecipes.output(), CoreAE.id("pattern_wildcard"),
                new ItemStack(CoreAE.WILDCARD.get()), AEItems.FUZZY_CARD.asItem(), AEItems.BLANK_PATTERN.asItem());
        VanillaRecipeHelper.addShapedRecipe(CoreRecipes.output(), CoreAE.id("me_wireless_access_control"),
                new ItemStack(CoreAE.SECURITY.get()), "ACA", "BDB", "AEA",
                'A', AEItems.LOGIC_PROCESSOR.asItem(), 'B', GTItems.SENSOR_HV.asItem(),
                'C', AEBlocks.WIRELESS_ACCESS_POINT.asItem(), 'D', AEBlocks.INTERFACE.asItem(),
                'E', CustomTags.HV_CIRCUITS);
        VanillaRecipeHelper.addShapedRecipe(CoreRecipes.output(), CoreAE.id("industrial_platform_deployment_tools"),
                new ItemStack(GTOMachines.INDUSTRIAL_PLATFORM_DEPLOYMENT_TOOLS.asItem()), "AAA", "ABA", "AAA",
                'A', AEItems.MATTER_BALL.asItem(), 'B', dev.gtoceum.core.common.data.GTOItems.INDUSTRIAL_COMPONENTS[0][0].asItem());
        for (boolean pull : new boolean[]{false, true}) {
            var hatch = pull ? CraftPatternHatch.PULL : CraftPatternHatch.FACTORY;
            VanillaRecipeHelper.addShapedRecipe(CoreRecipes.output(), hatch.getId(), new ItemStack(hatch.asItem()),
                    "ABA", "CDE", "ABA", 'A', new MaterialEntry(TagPrefix.plate, GTMaterials.StainlessSteel),
                    'B', AEBlocks.PATTERN_PROVIDER.asItem(), 'C', (pull ? AEItems.CRAFTING_CARD : AEItems.CAPACITY_CARD).asItem(),
                    'D', GTMachines.DUAL_IMPORT_HATCH[GTValues.MV].asItem(), 'E', AEItems.SPEED_CARD.asItem());
        }
        boolean expert = GTORules.RECIPE_TIER.isExpert();
        int tier = expert ? GTValues.EV : GTValues.MV;
        ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("huge_item_import_bus"))
                .inputItems(GTMachines.ITEM_IMPORT_BUS[tier].asItem())
                .inputItems(expert ? GTItems.ROBOT_ARM_EV : GTItems.ROBOT_ARM_MV, expert ? 16 : 4)
                .inputItems(GTMachines.SUPER_CHEST[tier].asItem(), expert ? 16 : 4)
                .inputFluids(expert ? GTMaterials.RhodiumPlatedPalladium.getFluid(2160)
                        : GTOMaterials.StainlessSteel155Ph.getFluid(288))
                .outputItems(GTOMachines.HUGE_ITEM_IMPORT_BUS.asItem())
                .EUt(GTValues.VA[tier]).duration(600).save(CoreRecipes.output());
        ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("me_wildcard_pattern_buffer_v2"))
                .inputItems(GTAEMachines.ME_PATTERN_BUFFER.asItem())
                .inputItems(CustomTags.ZPM_CIRCUITS, 4)
                .inputItems(AEParts.PATTERN_ACCESS_TERMINAL.asItem(), 4)
                .inputItems(CoreAE.WILDCARD.get(), 4)
                .inputItems(GTItems.SMART_ITEM_FILTER, 4)
                .inputItems(GTItems.FLUID_FILTER, 4)
                .inputItems(TagPrefix.wireFine, GTMaterials.Europium, 64)
                .inputFluids(GTMaterials.Lubricant, 1000)
                .outputItems(RegistriesUtils.getItem("gtoceum_core:me_wildcard_pattern_buffer_v2"))
                .duration(600).EUt(67000).save(CoreRecipes.output());
        ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("me_catalyst_pattern_buffer_v2"))
                .inputItems(GTAEMachines.ME_PATTERN_BUFFER.asItem())
                .inputItems(CustomTags.UHV_CIRCUITS, 16)
                .inputItems(RegistriesUtils.getItem("gtoceum_core:cell_component_4m"))
                .inputItems(AEBlocks.PATTERN_PROVIDER.asItem(), 3)
                .inputItems(AEBlocks.INTERFACE.asItem(), 3)
                .inputItems(AEItems.SPEED_CARD.asItem(), 4)
                .inputItems(AEItems.CAPACITY_CARD.asItem(), 2)
                .inputItems(TagPrefix.wireFine, GTMaterials.Europium, 64)
                .inputFluids(GTMaterials.SolderingAlloy, 576)
                .outputItems(RegistriesUtils.getItem("gtoceum_core:me_catalyst_pattern_buffer_v2"))
                .duration(600).EUt(491520).save(CoreRecipes.output());
    }

    // Recipe paths differ from the old fork. Keep block/part conversions, press duplication, and
    // specialized ExtendedAE circuits. Only replace a shortcut when the corresponding loader ran.
    static Map<String, String> replacements() {
        var result = new LinkedHashMap<String, String>();
        result.put("ae2:network/blocks/io_condenser", "shaped/matter_condenser");
        result.put("ae2:network/blocks/controller", "assembler/controller");
        result.put("ae2:network/blocks/storage_drive", "assembler/drive");
        result.put("ae2:network/blocks/energy_energy_acceptor", "assembler/energy_acceptor");
        result.put("ae2:network/blocks/interfaces_interface", "assembler/interface_mv");
        result.put("ae2:network/blocks/pattern_providers_interface", "assembler/pattern_provider");
        result.put("ae2:network/cables/glass_fluix", "assembler/glass_fluix_cable");
        result.put("ae2:network/cables/dense_covered_fluix", "loom/fluix_covered_dense_cable");
        result.put("ae2:network/cables/dense_smart_from_smart", "loom/fluix_smart_dense_cable");
        result.put("ae2:network/cables/dense_smart_fluix", "loom/fluix_smart_dense_cable");
        result.put("ae2:network/crafting/cpu_crafting_unit", "assembler/crafting_unit");
        result.put("ae2:network/crafting/molecular_assembler", "assembler/molecular_assembler");
        result.put("ae2:network/crafting/patterns_blank", "assembler/blank_pattern");
        result.put("ae2:network/parts/import_bus", "shaped/import_bus");
        result.put("ae2:network/parts/export_bus", "shaped/export_bus");
        result.put("ae2:network/wireless_part", "shaped/wireless_receiver");
        result.put("ae2:materials/advancedcard", "shaped/advanced_card");
        result.put("ae2:materials/basiccard", "shaped/basic_card");
        result.put("ae2:materials/cardspeed", "shaped/speed_card");
        result.put("ae2:materials/annihilationcore", "assembler/annihilation_core");
        result.put("ae2:materials/formationcore", "assembler/formation_core");
        for (int size : new int[] {1, 4, 16, 64, 256}) {
            result.put("ae2:network/cells/item_storage_components_cell_" + size + "k_part",
                    "assembler/cell_component_" + size + "k");
        }
        for (String name : new String[] {"logic_processor", "engineering_processor", "calculation_processor"}) {
            result.put("ae2:inscriber/" + name, "circuit_assembler/" + name);
            result.put("ae2:inscriber/" + name + "_print", "laser_engraver/printed_" + name);
            result.put("extendedae:cutter/" + name, "laser_engraver/printed_" + name);
            result.put("extendedae:assembler/" + name, "circuit_assembler/" + name);
        }
        result.put("ae2:inscriber/silicon_print", "laser_engraver/printed_silicon");
        result.put("extendedae:cutter/silicon_print", "laser_engraver/printed_silicon");
        for (String path : java.util.List.of("ex_interface", "ex_interface_part", "interface_upgrade", "assembler/ex_interface"))
            result.put("extendedae:" + path, "shaped/me_interface_ii");
        for (String path : java.util.List.of("oversize_interface", "oversize_interface_part", "assembler/oversize_interface"))
            result.put("extendedae:" + path, "shaped/me_interface_iii");
        result.put("extendedae:assembler/ex_pattern_provider", "shaped/ex_pattern_provider");
        result.put("extendedae:pattern_provider_upgrade", "shapeless/ex_pattern_provider_up");
        result.put("extendedae:me_packing_tape", "shaped/me_packing_tape");
        for (String part : new String[] {"frame", "glass", "wall", "crafter", "pattern", "speed"}) {
            var folder = switch (part) {
                case "frame", "glass", "wall" -> "";
                default -> "assembler/";
            };
            result.put("extendedae:" + folder + "assembler_matrix_" + part, "assembler/assembler_matrix_" + part);
        }
        result.put("merequester:requester", "assembler/requester");
        return result;
    }

    public static void removeReplaced(Consumer<Identifier> removal) {
        replacements().forEach((original, replacement) -> {
            if (CoreRecipes.wasAdded(replacement)) removal.accept(Identifier.parse(original));
        });
    }
}
