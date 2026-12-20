// Adapted from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6:
// src/main/java/com/gtocore/data/recipe/{magic/MagicRecipesA,magic/MagicRecipesB,classified/Polarizer}.java
// Changes: Use Modern components, craftable starter hatches and native Source ports.
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package dev.gtoceum.core.common.recipe;

import com.gregtechceu.gtceu.api.data.chemical.material.stack.MaterialEntry;
import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.api.registry.registrate.entry.MachineEntry;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.data.recipe.CustomTags;
import com.gregtechceu.gtceu.data.recipe.VanillaRecipeHelper;
import dev.gtoceum.core.api.recipe.CoreRecipes;
import dev.gtoceum.core.common.data.GTOItems;
import dev.gtoceum.core.common.data.GTOMachines;
import dev.gtoceum.core.common.data.GTOMaterials;
import dev.gtoceum.core.common.data.machines.MagicPorts;
import dev.gtoceum.core.common.data.machines.ManaMachine;

import net.minecraft.world.item.Items;

import java.util.List;

import static com.gregtechceu.gtceu.api.GTValues.*;
import static com.gregtechceu.gtceu.api.data.tag.TagPrefix.*;

/** Craftable starter ports before the pack has a mana-capable assembler. */
public final class StarterMagicRecipes {
    private StarterMagicRecipes() {}

    public static void register() {
        var endoflame = CoreRecipes.optionalItem("botania:endoflame");
        if (endoflame == null) return;
        var manaPool = CoreRecipes.optionalItem("botania:mana_pool");
        var spreader = CoreRecipes.optionalItem("botania:mana_spreader");
        var sourceJar = CoreRecipes.optionalItem("ars_nouveau:source_jar");
        var sourceGem = CoreRecipes.optionalItem("ars_nouveau:source_gem");
        // GTOCore's hull metals, with Naquadah standing in at ZPM as it does there. Generators stop at HV, and the
        // magic loaders make the hatches above it.
        var materials = List.of(GTMaterials.Bronze, GTOMaterials.Manasteel, GTOMaterials.Terrasteel,
                GTOMaterials.Elementium, GTOMaterials.Alfsteel, GTOMaterials.Gaiasteel, GTOMaterials.Orichalcos,
                GTMaterials.Naquadah);
        for (int tier = ULV; tier <= ZPM; tier++) {
            var hull = ManaMachine.MANA_HULL[tier].asItem();
            var shell = new MaterialEntry(plate, materials.get(tier));
            shaped(ManaMachine.MANA_HULL[tier], "CBC", "BAB", "CBC",
                    'A', GTMachines.HULL[tier].asItem(), 'B', shell, 'C', new MaterialEntry(rod, materials.get(tier)));
            if (tier > HV) continue;
            shaped(ManaMachine.MANA_GENERATOR[tier], "ABA", "CHC", "ABA",
                    'A', shell, 'B', endoflame, 'C', CustomTags.CIRCUITS_ARRAY[tier], 'H', hull);
            if (tier == ULV) continue;
            // Upstream hatches are made in an assembler that already consumes mana. Use native Botania
            // receivers/senders and the matching GT fluid hatches to bootstrap the first magic multiblock instead.
            shaped(ManaMachine.MANA_INPUT_HATCH[tier], " P ", "SHS", " I ",
                    'P', manaPool, 'H', hull, 'S', shell, 'I', GTMachines.FLUID_IMPORT_HATCH[tier].asItem());
            shaped(ManaMachine.MANA_OUTPUT_HATCH[tier], " P ", "SHS", " O ",
                    'P', spreader, 'H', hull, 'S', shell, 'O', GTMachines.FLUID_EXPORT_HATCH[tier].asItem());
        }
        if (sourceJar != null && sourceGem != null) {
            shaped(MagicPorts.MANA_TO_SOURCE_CONVERTER, " G ", "IHO", " J ",
                    'G', sourceGem, 'I', ManaMachine.MANA_INPUT_HATCH[LV].asItem(),
                    'H', ManaMachine.MANA_HULL[LV].asItem(), 'O', MagicPorts.SOURCE_OUTPUT_HATCH[LV].asItem(), 'J', sourceJar);
        }
        if (CoreRecipes.hasMods("ars_nouveau", "extrabotany", "endrem", "apothic_enchanting")) {
            shaped(dev.gtoceum.core.common.data.machines.MagicMultiblocks.PULSE_PEDESTAL, "ABA", "CDC", "AEA",
                    'A', Items.ANDESITE, 'B', CoreRecipes.modItem("endrem:magical_eye"),
                    'C', new MaterialEntry(gear, GTOMaterials.Terrasteel),
                    'D', CoreRecipes.modItem("ars_nouveau:manipulation_essence"), 'E', CoreRecipes.modItem("botania:spark"));
        }
        shaped(dev.gtoceum.core.common.data.machines.MagicMultiblocks.MANA_BEAM_ASSEMBLER, "ABC", "DED", "FGH",
                'A', CoreRecipes.modItem("botania:lens_speed"), 'B', new MaterialEntry(plate, GTOMaterials.Thaumium),
                'C', CoreRecipes.modItem("botania:lens_power"), 'D', CoreRecipes.modItem("botania:tiny_planet_block"),
                'E', new MaterialEntry(frameGt, GTOMaterials.Elementium), 'F', CoreRecipes.modItem("botania:lens_time"),
                'G', CoreRecipes.modItem("botania:pump"), 'H', CoreRecipes.modItem("botania:lens_efficiency"));
        shaped(MagicPorts.EXP_OBELISK, "AAA", "ABC", "ADA",
                'A', CoreRecipes.modItem("botania:mana_glass_pane"),
                'B', dev.gtoceum.core.common.data.GTOBlocks.ORIGINAL_BRONZE_CASING.asItem(),
                'C', Items.DISPENSER, 'D', CoreRecipes.modItem("botania:mana_bottle"));
        var stopgap = GTOItems.STOPGAP_MEASURES;
        VanillaRecipeHelper.addShapedRecipe(CoreRecipes.output(), stopgap.getId(), stopgap.asStack(),
                "BBB", "BAB", "BBB", 'A', Items.DIAMOND, 'B', Items.NETHER_STAR);
        var wreath = GTOItems.WREATH;
        VanillaRecipeHelper.addShapedRecipe(CoreRecipes.output(), wreath.getId(), wreath.asStack(8),
                "AAA", "ABA", "AAA", 'A', net.minecraft.tags.ItemTags.FLOWERS,
                'B', GTOItems.COLORFUL_MYSTICAL_FLOWER.asItem());
        com.gregtechceu.gtceu.common.data.GTRecipeTypes.POLARIZER_RECIPES
                .recipeBuilder(CoreRecipes.id("magnetized_mana_cookie"))
                .inputItems(CoreRecipes.modItem("botania:mana_cookie"))
                .outputItems(GTOItems.MAGNETIZED_MANA_COOKIE)
                .EUt(VA[ULV]).duration(100).save(CoreRecipes.output());
        for (int tier = ZPM; tier <= OpV; tier++) {
            shaped(ManaMachine.MANA_INPUT_HATCH[tier], "AAA", "ABA", "AAA",
                    'A', stopgap.asItem(), 'B', GTMachines.SUBSTATION_ENERGY_INPUT_HATCH[tier].asItem());
            shaped(ManaMachine.MANA_OUTPUT_HATCH[tier], "AAA", "ABA", "AAA",
                    'A', stopgap.asItem(), 'B', GTMachines.SUBSTATION_ENERGY_OUTPUT_HATCH[tier].asItem());
            shaped(MagicPorts.MANA_EXTRACT_HATCH[tier], "AEA", "CDC", "AEA",
                    'A', stopgap.asItem(), 'C', GTMachines.BATTERY_BUFFER_16[tier].asItem(),
                    'D', GTMachines.CHARGER_4[tier].asItem(), 'E', GTMachines.ENERGY_INPUT_HATCH[tier].asItem());
        }
        if (sourceJar != null && sourceGem != null) {
            for (int tier = LV; tier <= OpV; tier++) {
                shaped(MagicPorts.SOURCE_INPUT_HATCH[tier], " G ", "JHJ", " G ",
                        'H', ManaMachine.MANA_INPUT_HATCH[tier].asItem(), 'G', sourceGem, 'J', sourceJar);
                shaped(MagicPorts.SOURCE_OUTPUT_HATCH[tier], " G ", "JHJ", " G ",
                        'H', ManaMachine.MANA_OUTPUT_HATCH[tier].asItem(), 'G', sourceGem, 'J', sourceJar);
            }
        }
        if (CoreRecipes.hasMods("easy_villagers")) {
            shaped(MagicPorts.VILLAGE_TRADING_STATION, "ABA", "CDC", "EFE",
                    'A', CoreRecipes.modItem("easy_villagers:villager"),
                    'B', new MaterialEntry(foil, GTMaterials.Polytetrafluoroethylene),
                    'C', Items.RED_CARPET, 'D', CoreRecipes.modItem("gtceu:chemical_cyan_dye"),
                    'E', CoreRecipes.modItem("easy_villagers:auto_trader"),
                    'F', dev.gtoceum.core.common.data.GTOBlocks.INFUSED_GOLD_REINFORCED_WOODEN_CASING.asItem());
        }
        // Botania GTO Edition's recipe.
        VanillaRecipeHelper.addShapedRecipe(CoreRecipes.output(), CoreRecipes.id("large_mana_pool"),
                CoreRecipes.optionalItem("gtoceum_core:large_mana_pool").getDefaultInstance(), "PTP", "TDT", "PTP",
                'P', manaPool, 'T', CoreRecipes.optionalItem("botania:terrasteel_ingot"),
                'D', CoreRecipes.optionalItem("botania:mana_diamond_block"));
        shaped(ManaMachine.PRIMITIVE_MAGIC_ENERGY[LV], "ABA", "BCB", "DBD",
                'A', CoreRecipes.optionalItem("botania:mana_glass"), 'B', CoreRecipes.optionalItem("botania:rune_mana"),
                'C', GTOMachines.THERMAL_GENERATOR[LV].asItem(), 'D', CoreRecipes.optionalItem("botania:lens_bounce"));
        shaped(ManaMachine.PRIMITIVE_MAGIC_ENERGY[MV], "ABA", "CDC", "EFE",
                'A', new MaterialEntry(plate, GTMaterials.Aluminium), 'B', CoreRecipes.optionalItem("botania:mana_bomb"),
                'C', GTOMachines.THERMAL_GENERATOR[MV].asItem(), 'D', ManaMachine.PRIMITIVE_MAGIC_ENERGY[LV].asItem(),
                'E', CoreRecipes.optionalItem("botania:lens_piston"), 'F', new MaterialEntry(plateDense, GTMaterials.SteelMagnetic));
    }

    private static void shaped(MachineEntry<? extends MachineDefinition> machine, Object... ingredients) {
        for (Object ingredient : ingredients) if (ingredient == null) return;
        VanillaRecipeHelper.addShapedRecipe(CoreRecipes.output(), machine.getId(), machine.asStack(), ingredients);
    }
}
