// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 66e57625:
// src/main/java/com/gtocore/common/data/machines/MultiBlockG.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Uses GregTech Modern 8's electric multiblock, core registrate and satellite launch recipe type.
package dev.gtoceum.core.api.space;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.registry.registrate.entry.MachineEntry;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.data.recipe.VanillaRecipeHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.data.chemical.material.stack.MaterialEntry;
import com.gregtechceu.gtceu.data.recipe.CustomTags;
import dev.gtoceum.core.common.data.translation.GTOMachineStories;
import dev.gtoceum.core.common.data.translation.GTOMachineTooltips;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import dev.gtoceum.core.api.pattern.GTOPredicates;
import dev.gtoceum.core.api.pattern.MultiBlockFileReader;
import dev.gtoceum.core.api.pattern.Structure;
import dev.gtoceum.core.api.pattern.Symbols;
import dev.gtoceum.core.api.recipe.CoreRecipes;
import dev.gtoceum.core.common.data.GTOBlocks;
import dev.gtoceum.core.common.data.GTORecipeTypes;

import static com.gregtechceu.gtceu.api.machine.multiblock.PartAbility.*;
import static com.gregtechceu.gtceu.api.multiblock.Predicates.*;
import static dev.gtoceum.core.api.registry.MachineRegisterUtils.multiblock;

/** Space launch control multiblock and its crafting recipe. */
public final class SatelliteCenter {
    private SatelliteCenter() {}

    public static final MachineEntry<MultiblockMachineDefinition> CONTROLLER = multiblock(
                    "satellite_control_center", "Satellite Control Center", ElectricMultiblockMachine::new)
            .tips(GTOMachineStories.SatelliteControlCenterTooltips)
            .tips(GTOMachineTooltips.SatelliteControlCenterTooltips)
            .nonYAxisRotation()
            .recipeTypes(GTORecipeTypes.SATELLITE_LAUNCH_RECIPES)
            .block(GTBlocks.CASING_STAINLESS_CLEAN)
            .structure(definition -> Structure
                    .root(MultiBlockFileReader.piece("satellite_control_center").build())
                    .symbols(Symbols.create()
                            .where('A', blocks(GTBlocks.CASING_STAINLESS_CLEAN.get()))
                            .where('B', blocks(GTOBlocks.MULTI_FUNCTIONAL_CASING.get()))
                            .where('C', blocks(GTBlocks.CASING_STEEL_PIPE.get()))
                            .where('D', blocks(GTBlocks.CASING_STEEL_GEARBOX.get()))
                            .where('E', GTOPredicates.frame(GTMaterials.Steel))
                            .where('F', blocks(GTBlocks.CASING_STEEL_SOLID.get()))
                            .where('G', GTOPredicates.frame(GTMaterials.StainlessSteel))
                            .wherePart('H', blocks(GTBlocks.CASING_STAINLESS_CLEAN.get())
                                    .or(abilities(IMPORT_ITEMS).setExactLimit(1))
                                    .or(abilities(IMPORT_FLUIDS).setExactLimit(1))
                                    .or(abilities(EXPORT_ITEMS).setMinGlobalLimited(1).setMaxGlobalLimited(2))
                                    .or(abilities(INPUT_ENERGY).setMinGlobalLimited(1).setMaxGlobalLimited(2))
                                    .or(abilities(MAINTENANCE).setExactLimit(1)))
                            .where('I', blocks(GTBlocks.CASING_STAINLESS_STEEL_GEARBOX.get()))
                            .where('J', blocks(GTBlocks.HERMETIC_CASING_HV.get()))
                            .where('K', controller(definition)))
                    .build())
            .workableCasingRenderer(GTCEu.id("block/casings/solid/machine_casing_clean_stainless_steel"),
                    GTCEu.id("block/multiblock/data_bank"))
            .register();

    public static void init() {}

    public static void recipes() {
        VanillaRecipeHelper.addShapedRecipe(CoreRecipes.output(), GtoceumCore.id("satellite_control_center"),
                CONTROLLER.asStack(), "ABA", "CDC", "EFE",
                'A', GTItems.SENSOR_HV.asStack(), 'B', GTItems.EMITTER_HV.asStack(),
                'C', CustomTags.HV_CIRCUITS, 'D', GTMachines.HULL[GTValues.HV].asStack(),
                'E', new MaterialEntry(TagPrefix.rodLong, GTMaterials.StainlessSteel),
                'F', GTItems.FIELD_GENERATOR_HV.asItem());
    }
}
