// Adapted from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef:
// src/main/java/com/gtocore/data/recipe/magic/MagicRecipesA.java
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
import dev.gtoceum.core.common.data.GTOMachines;
import dev.gtoceum.core.common.data.GTOMaterials;
import dev.gtoceum.core.common.data.machines.MagicPorts;
import dev.gtoceum.core.common.data.machines.ManaMachine;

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
            if (sourceJar != null && sourceGem != null) {
                shaped(MagicPorts.SOURCE_INPUT_HATCH[tier], " G ", "JHJ", " G ",
                        'H', ManaMachine.MANA_INPUT_HATCH[tier].asItem(), 'G', sourceGem, 'J', sourceJar);
                shaped(MagicPorts.SOURCE_OUTPUT_HATCH[tier], " G ", "JHJ", " G ",
                        'H', ManaMachine.MANA_OUTPUT_HATCH[tier].asItem(), 'G', sourceGem, 'J', sourceJar);
            }
        }
        if (sourceJar != null && sourceGem != null) {
            shaped(MagicPorts.MANA_TO_SOURCE_CONVERTER, " G ", "IHO", " J ",
                    'G', sourceGem, 'I', ManaMachine.MANA_INPUT_HATCH[LV].asItem(),
                    'H', ManaMachine.MANA_HULL[LV].asItem(), 'O', MagicPorts.SOURCE_OUTPUT_HATCH[LV].asItem(), 'J', sourceJar);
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

    private static void shaped(MachineEntry<MachineDefinition> machine, Object... ingredients) {
        for (Object ingredient : ingredients) if (ingredient == null) return;
        VanillaRecipeHelper.addShapedRecipe(CoreRecipes.output(), machine.getId(), machine.asStack(), ingredients);
    }
}
