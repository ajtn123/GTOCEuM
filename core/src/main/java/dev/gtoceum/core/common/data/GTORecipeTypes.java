// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 89da3af6:
// src/main/java/com/gtocore/common/data/GTORecipeTypes.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core. Recipe types register through GTOCEuM Core's registrate, under
//   gtoceum_core, with GregTech Modern 8's recipe type builder. Names are data, so the Chinese names are not repeated
//   here.
// - Progress bars and slot overlays use GregTech Modern 8's UI layout builder. The bath and mixer bars are circular, as
//   GregTech Modern 8's own are. Slot overlays name their slots: GTOCore's "last slot" overlays become ranges over the
//   recipe type's slots.
// - Visible types with a generic arrow or no explicit bar use an illustrated Core progress strip.
// - Three Core machine loops and process-specific GregTech sounds replace the explosion, the two upstream recordings
//   and uses of ARC outside electrical processes.
// - Original GTOCEuM progress bars:
//   ARC_FURNACE: STELLAR_FORGE_RECIPES, DIMENSIONALLY_TRANSCENDENT_PLASMA_FORGE_RECIPES, LAVA_FURNACE_RECIPES.
//   DRILLING_MODULE: DRILLING_MODULE_RECIPES.
//   MINING_MODULE: MINER_MODULE_RECIPES, SPACE_STATION_CONSTRUCTION_RECIPES.
//   RECYCLER: RECYCLER_RECIPES.
//   REPLICATOR: MASS_FABRICATOR_RECIPES.
//   UNPACKER: UNPACKER_RECIPES.
// - Only the options GregTech Modern 8's builder has are ported. Left out until their features:
//   addCustomRecipeLogic: RECYCLER_RECIPES.
//   addDataInfo: DIMENSIONALLY_TRANSCENDENT_PLASMA_FORGE_RECIPES, NANITES_INTEGRATED_PROCESSING_CENTER_RECIPES,
//     FUEL_REFINING_RECIPES, ATOMIC_ENERGY_EXCITATION_RECIPES, VACUUM_DRYING_RECIPES, DIGESTION_TREATMENT_RECIPES,
//     LIQUEFACTION_FURNACE_RECIPES, REACTION_FURNACE_RECIPES, SINTERING_FURNACE_RECIPES, FIBER_EXTRUSION_RECIPES,
//     SPACE_SMELTING_RECIPES, DRAWING_RECIPES, CRYSTALLIZATION_RECIPES, SPACE_STATION_CONSTRUCTION_RECIPES,
//     ALCHEMY_CAULDRON_RECIPES, CELESTIAL_CONDENSER_RECIPES.
//   addDataProperty: NEUTRON_ACTIVATOR_RECIPES, FISSION_REACTOR_RECIPES, FAST_NEUTRON_BREEDER_REACTOR_RECIPES,
//     FUEL_CELL_ENERGY_ABSORPTION_RECIPES, DATA_TESTING_RECIPES, BEAM_GENERATE_RECIPES, BEAM_POLARIZE_RECIPES,
//     BIO_RESEARCH_RECIPES, ALCHEMY_CAULDRON_RECIPES.
//   addDataRequirement: RADIATION_HATCH_RECIPES, NEUTRON_ACTIVATOR_RECIPES, STELLAR_FORGE_RECIPES,
//     COMPONENT_ASSEMBLY_RECIPES, ASSEMBLER_MODULE_RECIPES, MINER_MODULE_RECIPES, DRILLING_MODULE_RECIPES,
//     INCUBATOR_RECIPES, PCB_FACTORY_RECIPES, NANO_FORGE_RECIPES, ISA_MILL_RECIPES,
//     FAST_NEUTRON_BREEDER_REACTOR_RECIPES, BIOCHEMICAL_REACTION_RECIPES, BIO_RESEARCH_RECIPES,
//     NEUTRON_IRRADIATION_RECIPES.
//   half reaction UI: ELECTROPLATING_RECIPES, FUEL_CELL_ENERGY_ABSORPTION_RECIPES.
//   ingredientConverter: ELEMENT_COPYING_RECIPES, COSMOS_SIMULATION_RECIPES, LARGE_GAS_COLLECTOR_RECIPES,
//     THREE_DIMENSIONAL_PRINTER_RECIPES.
//   itemConverter: ELEMENT_COPYING_RECIPES, COSMOS_SIMULATION_RECIPES, LARGE_GAS_COLLECTOR_RECIPES,
//     THREE_DIMENSIONAL_PRINTER_RECIPES.
//   noSearch: BLOCK_CONVERSIONRECIPES, WATER_PURIFICATION_PLANT_RECIPES, SPACE_STATION_CONSTRUCTION_RECIPES.
//   onRecipeBuild: LASER_WELDER_RECIPES, ROCKET_ENGINE_FUELS, INTEGRATED_ORE_PROCESSOR, STELLAR_FORGE_RECIPES,
//     CIRCUIT_ASSEMBLY_LINE_RECIPES, SUPRACHRONAL_ASSEMBLY_LINE_RECIPES, ASSEMBLER_MODULE_RECIPES, PCB_FACTORY_RECIPES.
//   prepareBuilder: COMPONENT_ASSEMBLY_RECIPES.
//   setIconSupplier: SPACE_STATION_CONSTRUCTION_RECIPES.
//   setPlaceholderEnergy: FUEL_CELL_ENERGY_ABSORPTION_RECIPES.
//   setSlotLayout: SATELLITE_LAUNCH_RECIPES, HEAT_EXCHANGER_RECIPES, COMPONENT_ASSEMBLY_RECIPES, RANDOM_ORE_RECIPES,
//     COSMOS_SIMULATION_RECIPES, CIRCUIT_ASSEMBLY_LINE_RECIPES, SUPRACHRONAL_ASSEMBLY_LINE_RECIPES,
//     PRECISION_ASSEMBLER_RECIPES, ASSEMBLER_MODULE_RECIPES, DIMENSIONAL_FOCUS_ENGRAVING_ARRAY_RECIPES.
//   setSmallRecipeMap: MANA_FLOW_ASSEMBLER_RECIPES.
//   setUiBuilder: DIMENSIONALLY_TRANSCENDENT_PLASMA_FORGE_RECIPES, COSMOS_SIMULATION_RECIPES,
//     NANITES_INTEGRATED_PROCESSING_CENTER_RECIPES, FUEL_REFINING_RECIPES, ATOMIC_ENERGY_EXCITATION_RECIPES,
//     VACUUM_DRYING_RECIPES, DIGESTION_TREATMENT_RECIPES, LIQUEFACTION_FURNACE_RECIPES, REACTION_FURNACE_RECIPES,
//     SINTERING_FURNACE_RECIPES, FIBER_EXTRUSION_RECIPES, SPACE_SMELTING_RECIPES, DRAWING_RECIPES,
//     WATER_PURIFICATION_PLANT_RECIPES, CRYSTALLIZATION_RECIPES, ELEMENTAL_RESONANCE.
// - GTOCore's names for GregTech's recipe types are aliases of GregTech Modern 8's entries.
// - GTOCore's edits to GregTech's own recipe types are left out until GregTech Modern 8 can take them:
//   GregTech recipe types: CANNER_RECIPES (setMaxIOSize), CHEMICAL_BATH_RECIPES (setMaxIOSize), PACKER_RECIPES
//     (prepareBuilder), GAS_COLLECTOR_RECIPES (onRecipeBuild), COMBUSTION_GENERATOR_FUELS (onRecipeBuild),
//     GAS_TURBINE_FUELS (onRecipeBuild), FUSION_RECIPES (setMaxIOSize, onRecipeBuild).
// Generated by dev.ps1 port-recipe-types.
package dev.gtoceum.core.common.data;

import brachy.modularui.drawable.progress.CircularProgressDrawable;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.registry.registrate.builder.GTRecipeTypeBuilder;
import com.gregtechceu.gtceu.api.registry.registrate.entry.GTRecipeTypeEntry;
import com.gregtechceu.gtceu.common.data.GCYMRecipeTypes;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import com.gregtechceu.gtceu.common.data.GTSoundEntries;
import com.gregtechceu.gtceu.common.mui.GTGuiTextures;

import static com.gregtechceu.gtceu.common.data.GTRecipeTypes.*;
import static dev.gtoceum.core.CoreRegistration.REGISTRATE;

@SuppressWarnings("unused")
public final class GTORecipeTypes {

    private GTORecipeTypes() {}

    /** GTOCore's group for its magic recipe types. */
    public static final String MAGIC = "magic";

    // GregTech's recipe types, under the names GTOCore's recipes use
    public static final GTRecipeTypeEntry ALLOY_BLAST_RECIPES = GCYMRecipeTypes.ALLOY_BLAST_RECIPES;
    public static final GTRecipeTypeEntry STEAM_BOILER_RECIPES = GTRecipeTypes.STEAM_BOILER_RECIPES;
    public static final GTRecipeTypeEntry FURNACE_RECIPES = GTRecipeTypes.FURNACE_RECIPES;
    public static final GTRecipeTypeEntry ALLOY_SMELTER_RECIPES = GTRecipeTypes.ALLOY_SMELTER_RECIPES;
    public static final GTRecipeTypeEntry ARC_FURNACE_RECIPES = GTRecipeTypes.ARC_FURNACE_RECIPES;
    public static final GTRecipeTypeEntry ASSEMBLER_RECIPES = GTRecipeTypes.ASSEMBLER_RECIPES;
    public static final GTRecipeTypeEntry AUTOCLAVE_RECIPES = GTRecipeTypes.AUTOCLAVE_RECIPES;
    public static final GTRecipeTypeEntry BENDER_RECIPES = GTRecipeTypes.BENDER_RECIPES;
    public static final GTRecipeTypeEntry BREWING_RECIPES = GTRecipeTypes.BREWING_RECIPES;
    public static final GTRecipeTypeEntry MACERATOR_RECIPES = GTRecipeTypes.MACERATOR_RECIPES;
    public static final GTRecipeTypeEntry CANNER_RECIPES = GTRecipeTypes.CANNER_RECIPES;
    public static final GTRecipeTypeEntry CENTRIFUGE_RECIPES = GTRecipeTypes.CENTRIFUGE_RECIPES;
    public static final GTRecipeTypeEntry CHEMICAL_BATH_RECIPES = GTRecipeTypes.CHEMICAL_BATH_RECIPES;
    public static final GTRecipeTypeEntry CHEMICAL_RECIPES = GTRecipeTypes.CHEMICAL_RECIPES;
    public static final GTRecipeTypeEntry COMPRESSOR_RECIPES = GTRecipeTypes.COMPRESSOR_RECIPES;
    public static final GTRecipeTypeEntry CUTTER_RECIPES = GTRecipeTypes.CUTTER_RECIPES;
    public static final GTRecipeTypeEntry DISTILLERY_RECIPES = GTRecipeTypes.DISTILLERY_RECIPES;
    public static final GTRecipeTypeEntry ELECTROLYZER_RECIPES = GTRecipeTypes.ELECTROLYZER_RECIPES;
    public static final GTRecipeTypeEntry ELECTROMAGNETIC_SEPARATOR_RECIPES = GTRecipeTypes.ELECTROMAGNETIC_SEPARATOR_RECIPES;
    public static final GTRecipeTypeEntry EXTRACTOR_RECIPES = GTRecipeTypes.EXTRACTOR_RECIPES;
    public static final GTRecipeTypeEntry EXTRUDER_RECIPES = GTRecipeTypes.EXTRUDER_RECIPES;
    public static final GTRecipeTypeEntry FERMENTING_RECIPES = GTRecipeTypes.FERMENTING_RECIPES;
    public static final GTRecipeTypeEntry FLUID_HEATER_RECIPES = GTRecipeTypes.FLUID_HEATER_RECIPES;
    public static final GTRecipeTypeEntry FLUID_SOLIDFICATION_RECIPES = GTRecipeTypes.FLUID_SOLIDFICATION_RECIPES;
    public static final GTRecipeTypeEntry FORGE_HAMMER_RECIPES = GTRecipeTypes.FORGE_HAMMER_RECIPES;
    public static final GTRecipeTypeEntry FORMING_PRESS_RECIPES = GTRecipeTypes.FORMING_PRESS_RECIPES;
    public static final GTRecipeTypeEntry LATHE_RECIPES = GTRecipeTypes.LATHE_RECIPES;
    public static final GTRecipeTypeEntry MIXER_RECIPES = GTRecipeTypes.MIXER_RECIPES;
    public static final GTRecipeTypeEntry ORE_WASHER_RECIPES = GTRecipeTypes.ORE_WASHER_RECIPES;
    public static final GTRecipeTypeEntry PACKER_RECIPES = GTRecipeTypes.PACKER_RECIPES;
    public static final GTRecipeTypeEntry POLARIZER_RECIPES = GTRecipeTypes.POLARIZER_RECIPES;
    public static final GTRecipeTypeEntry LASER_ENGRAVER_RECIPES = GTRecipeTypes.LASER_ENGRAVER_RECIPES;
    public static final GTRecipeTypeEntry SIFTER_RECIPES = GTRecipeTypes.SIFTER_RECIPES;
    public static final GTRecipeTypeEntry THERMAL_CENTRIFUGE_RECIPES = GTRecipeTypes.THERMAL_CENTRIFUGE_RECIPES;
    public static final GTRecipeTypeEntry WIREMILL_RECIPES = GTRecipeTypes.WIREMILL_RECIPES;
    public static final GTRecipeTypeEntry CIRCUIT_ASSEMBLER_RECIPES = GTRecipeTypes.CIRCUIT_ASSEMBLER_RECIPES;
    public static final GTRecipeTypeEntry GAS_COLLECTOR_RECIPES = GTRecipeTypes.GAS_COLLECTOR_RECIPES;
    public static final GTRecipeTypeEntry AIR_SCRUBBER_RECIPES = GTRecipeTypes.AIR_SCRUBBER_RECIPES;
    public static final GTRecipeTypeEntry ROCK_BREAKER_RECIPES = GTRecipeTypes.ROCK_BREAKER_RECIPES;
    public static final GTRecipeTypeEntry SCANNER_RECIPES = GTRecipeTypes.SCANNER_RECIPES;
    public static final GTRecipeTypeEntry COMBUSTION_GENERATOR_FUELS = GTRecipeTypes.COMBUSTION_GENERATOR_FUELS;
    public static final GTRecipeTypeEntry GAS_TURBINE_FUELS = GTRecipeTypes.GAS_TURBINE_FUELS;
    public static final GTRecipeTypeEntry STEAM_TURBINE_FUELS = GTRecipeTypes.STEAM_TURBINE_FUELS;
    public static final GTRecipeTypeEntry PLASMA_GENERATOR_FUELS = GTRecipeTypes.PLASMA_GENERATOR_FUELS;
    public static final GTRecipeTypeEntry LARGE_BOILER_RECIPES = GTRecipeTypes.LARGE_BOILER_RECIPES;
    public static final GTRecipeTypeEntry COKE_OVEN_RECIPES = GTRecipeTypes.COKE_OVEN_RECIPES;
    public static final GTRecipeTypeEntry PRIMITIVE_BLAST_FURNACE_RECIPES = GTRecipeTypes.PRIMITIVE_BLAST_FURNACE_RECIPES;
    public static final GTRecipeTypeEntry BLAST_RECIPES = GTRecipeTypes.BLAST_RECIPES;
    public static final GTRecipeTypeEntry DISTILLATION_RECIPES = GTRecipeTypes.DISTILLATION_RECIPES;
    public static final GTRecipeTypeEntry PYROLYSE_RECIPES = GTRecipeTypes.PYROLYSE_RECIPES;
    public static final GTRecipeTypeEntry CRACKING_RECIPES = GTRecipeTypes.CRACKING_RECIPES;
    public static final GTRecipeTypeEntry IMPLOSION_RECIPES = GTRecipeTypes.IMPLOSION_RECIPES;
    public static final GTRecipeTypeEntry VACUUM_RECIPES = GTRecipeTypes.VACUUM_RECIPES;
    public static final GTRecipeTypeEntry ASSEMBLY_LINE_RECIPES = GTRecipeTypes.ASSEMBLY_LINE_RECIPES;
    public static final GTRecipeTypeEntry LARGE_CHEMICAL_RECIPES = GTRecipeTypes.LARGE_CHEMICAL_RECIPES;
    public static final GTRecipeTypeEntry FUSION_RECIPES = GTRecipeTypes.FUSION_RECIPES;
    public static final GTRecipeTypeEntry DUMMY_RECIPES = GTRecipeTypes.DUMMY_RECIPES;

    public static final GTRecipeTypeEntry HATCH_COMBINED = register("hatch_combined", DUMMY)
            .setXEIVisible(false)
            .register();

    public static final GTRecipeTypeEntry RADIATION_HATCH_RECIPES = register("radiation_hatch", MULTIBLOCK)
            .setMaxIOSize(1, 0, 0, 0)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("radiation_hatch")))
            .register();

    public static final GTRecipeTypeEntry ARC_GENERATOR_RECIPES = register("arc_generator", ELECTRIC)
            .setMaxIOSize(6, 1, 6, 1)
            .setEUIO(IO.IN)
            .setSound(GTSoundEntries.ARC)
            .UI(b -> b.setItemSlotsOverlay(IO.IN, 0, 4, GTGuiTextures.LIGHTNING_OVERLAY_2).setProgressBar(ProgressBarTextures.bar("arc_generator")))
            .register();

    public static final GTRecipeTypeEntry DEHYDRATOR_RECIPES = register("dehydrator", ELECTRIC)
            .setMaxIOSize(2, 6, 2, 2)
            .setEUIO(IO.IN)
            .setSound(GTSoundEntries.BOILER)
            .UI(b -> b.setProgressBar(GTGuiTextures.PROGRESS_EXTRACT))
            .register();

    public static final GTRecipeTypeEntry UNPACKER_RECIPES = register("unpacker", ELECTRIC)
            .setMaxIOSize(2, 2, 0, 0)
            .setEUIO(IO.IN)
            .prepareBuilder(recipeBuilder -> recipeBuilder.EUt(12).duration(10))
            .setSound(GTSoundEntries.ASSEMBLER)
            .UI(b -> b.setItemSlotOverlay(IO.IN, 1, GTGuiTextures.BOX_OVERLAY).setItemSlotsOverlay(IO.OUT, 0, 1, GTGuiTextures.BOXED_OVERLAY).setProgressBar(ProgressBarTextures.UNPACKER))
            .register();

    public static final GTRecipeTypeEntry CLUSTER_RECIPES = register("cluster", ELECTRIC)
            .setMaxIOSize(1, 1, 0, 0)
            .setEUIO(IO.IN)
            .setSound(GTSoundEntries.MOTOR)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("cluster")))
            .register();

    public static final GTRecipeTypeEntry ROLLING_RECIPES = register("rolling", ELECTRIC)
            .setMaxIOSize(2, 1, 0, 0)
            .setEUIO(IO.IN)
            .setSound(GTSoundEntries.MOTOR)
            .UI(b -> b.setProgressBar(GTGuiTextures.PROGRESS_BENDING))
            .register();

    public static final GTRecipeTypeEntry LAMINATOR_RECIPES = register("laminator", ELECTRIC)
            .setMaxIOSize(3, 1, 1, 0)
            .setEUIO(IO.IN)
            .setSound(GTSoundEntries.BATH)
            .UI(b -> b.setItemSlotsOverlay(IO.IN, 0, 2, GTGuiTextures.CIRCUIT_OVERLAY).setProgressBar(GTGuiTextures.PROGRESS_CIRCUIT_ASSEMBLER))
            .register();

    public static final GTRecipeTypeEntry SATELLITE_LAUNCH_RECIPES = register("satellite_launch", ELECTRIC)
            .setMaxIOSize(4, 1, 1, 0)
            .setEUIO(IO.IN)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("satellite_launch")))
            .register();

    public static final GTRecipeTypeEntry LOOM_RECIPES = register("loom", ELECTRIC)
            .setMaxIOSize(2, 1, 0, 0)
            .setEUIO(IO.IN)
            .setSound(GTSoundEntries.MOTOR)
            .UI(b -> b.setProgressBar(GTGuiTextures.PROGRESS_WIREMILL))
            .register();

    public static final GTRecipeTypeEntry LASER_WELDER_RECIPES = register("laser_welder", ELECTRIC)
            .setMaxIOSize(3, 1, 0, 0)
            .setEUIO(IO.IN)
            .setSound(GTSoundEntries.ARC)
            .UI(b -> b.setProgressBar(GTGuiTextures.PROGRESS_WIREMILL))
            .register();

    public static final GTRecipeTypeEntry WORLD_DATA_SCANNER_RECIPES = register("world_data_scanner", ELECTRIC)
            .setEUIO(IO.IN)
            .setMaxIOSize(3, 1, 2, 0)
            .setSound(GTSoundEntries.COMPUTATION)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("world_data_scanner")))
            .register();

    public static final GTRecipeTypeEntry VACUUM_PUMP_RECIPES = register("vacuum_pump", STEAM)
            .setEUIO(IO.IN)
            .setMaxIOSize(1, 0, 0, 0)
            .setSound(GTSoundEntries.TURBINE)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("vacuum_pump")))
            .register();

    public static final GTRecipeTypeEntry THERMAL_GENERATOR_FUELS = register("thermal_generator", GENERATOR)
            .setMaxIOSize(1, 0, 1, 0)
            .setEUIO(IO.OUT)
            .setSound(GTSoundEntries.COMBUSTION)
            .UI(b -> b.setFluidSlotOverlay(IO.IN, 0, GTGuiTextures.FURNACE_OVERLAY_2).setProgressBar(ProgressBarTextures.bar("thermal_generator")))
            .register();

    public static final GTRecipeTypeEntry SEMI_FLUID_GENERATOR_FUELS = register("semi_fluid_generator", GENERATOR)
            .setMaxIOSize(0, 0, 2, 0)
            .setEUIO(IO.OUT)
            .setSound(GTSoundEntries.COMBUSTION)
            .UI(b -> b.setFluidSlotOverlay(IO.IN, 1, GTGuiTextures.FURNACE_OVERLAY_2).setProgressBar(ProgressBarTextures.bar("semi_fluid_generator")))
            .register();

    public static final GTRecipeTypeEntry SUPERCRITICAL_STEAM_TURBINE_FUELS = register("supercritical_steam_turbine", GENERATOR)
            .setMaxIOSize(0, 0, 1, 1)
            .setEUIO(IO.OUT)
            .setSound(GTSoundEntries.TURBINE)
            .UI(b -> b.setFluidSlotOverlay(IO.IN, 0, GTGuiTextures.CENTRIFUGE_OVERLAY).setProgressBar(GTGuiTextures.PROGRESS_GAS_COLLECTOR))
            .register();

    public static final GTRecipeTypeEntry ROCKET_ENGINE_FUELS = register("rocket_engine", GENERATOR)
            .setEUIO(IO.OUT)
            .setMaxIOSize(0, 0, 1, 0)
            .setSound(GTSoundEntries.JET_ENGINE)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("rocket_engine")))
            .register();

    public static final GTRecipeTypeEntry NAQUADAH_REACTOR = register("naquadah_reactor", GENERATOR)
            .setEUIO(IO.OUT)
            .setMaxIOSize(0, 0, 1, 0)
            .setSound(GTSoundEntries.COMBUSTION)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("naquadah_reactor")))
            .register();

    public static final GTRecipeTypeEntry EVAPORATION_RECIPES = register("evaporation", ELECTRIC)
            .setMaxIOSize(0, 0, 1, 1)
            .setEUIO(IO.IN)
            .setSound(GTSoundEntries.MOTOR)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("evaporation")))
            .register();

    public static final GTRecipeTypeEntry ELECTRIC_IMPLOSION_COMPRESSOR_RECIPES = register("electric_implosion_compressor", MULTIBLOCK)
            .setMaxIOSize(2, 1, 0, 0)
            .setEUIO(IO.IN)
            .prepareBuilder(recipeBuilder -> recipeBuilder.duration(20).EUt(GTValues.VA[GTValues.UV]))
            .setSound(REGISTRATE.sound("electric_implosion_compressor").register())
            .UI(b -> b.setItemSlotOverlay(IO.IN, 1, GTGuiTextures.IMPLOSION_OVERLAY_1).setItemSlotOverlay(IO.IN, 0, GTGuiTextures.IMPLOSION_OVERLAY_2).setItemSlotOverlay(IO.OUT, 0, GTGuiTextures.DUST_OVERLAY).setProgressBar(ProgressBarTextures.bar("electric_implosion_compressor")))
            .register();

    public static final GTRecipeTypeEntry DISASSEMBLY_RECIPES = register("disassembly", MULTIBLOCK)
            .setMaxIOSize(1, 16, 0, 4)
            .setEUIO(IO.IN)
            .setSound(GTSoundEntries.ASSEMBLER)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("disassembly")))
            .register();

    public static final GTRecipeTypeEntry NEUTRON_ACTIVATOR_RECIPES = register("neutron_activator", MULTIBLOCK)
            .setMaxIOSize(6, 3, 1, 1)
            .setSound(GTSoundEntries.COOLING)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("neutron_activator")))
            .register();

    public static final GTRecipeTypeEntry HEAT_EXCHANGER_RECIPES = register("heat_exchanger", MULTIBLOCK)
            .setMaxIOSize(0, 0, 2, 3)
            .setSound(GTSoundEntries.COOLING)
            .UI(b -> b.setProgressBarSupplier((l, v, m) -> new CircularProgressDrawable().emptyTexture(GTGuiTextures.PROGRESS_MIXER[0]).filledTexture(GTGuiTextures.PROGRESS_MIXER[1]).clockwise().asWidget().value(v)))
            .register();

    public static final GTRecipeTypeEntry ELEMENT_COPYING_RECIPES = register("element_copying", MULTIBLOCK)
            .setMaxIOSize(1, 1, 1, 1)
            .setEUIO(IO.IN)
            .setSound(GTSoundEntries.REPLICATOR)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("element_copying")))
            .register();

    public static final GTRecipeTypeEntry INTEGRATED_ORE_PROCESSOR = register("integrated_ore_processor", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(2, 9, 1, 0)
            .setSound(GTSoundEntries.MACERATOR)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("integrated_ore_processor")))
            .register();

    public static final GTRecipeTypeEntry FISSION_REACTOR_RECIPES = register("fission_reactor", MULTIBLOCK)
            .setMaxIOSize(1, 1, 0, 0)
            .setEUIO(IO.IN)
            .setSound(GTSoundEntries.TURBINE)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("fission_reactor")))
            .register();

    public static final GTRecipeTypeEntry STELLAR_FORGE_RECIPES = register("stellar_forge", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(3, 2, 9, 2)
            .setSound(GTSoundEntries.ARC)
            .UI(b -> b.setProgressBar(ProgressBarTextures.ARC_FURNACE))
            .register();

    public static final GTRecipeTypeEntry COMPONENT_ASSEMBLY_RECIPES = register("component_assembly", MULTIBLOCK)
            .setMaxIOSize(9, 1, 9, 0)
            .setEUIO(IO.IN)
            .setSound(GTSoundEntries.ASSEMBLER)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("component_assembly")))
            .register();

    public static final GTRecipeTypeEntry GREENHOUSE_RECIPES = register("greenhouse", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(3, 1, 1, 0)
            .setSound(GTSoundEntries.COOLING)
            .UI(b -> b.setProgressBarSupplier((l, v, m) -> new CircularProgressDrawable().emptyTexture(GTGuiTextures.PROGRESS_BATH[0]).filledTexture(GTGuiTextures.PROGRESS_BATH[1]).clockwise().asWidget().value(v)))
            .register();

    public static final GTRecipeTypeEntry DIMENSIONALLY_TRANSCENDENT_PLASMA_FORGE_RECIPES = register("dimensionally_transcendent_plasma_forge", MULTIBLOCK)
            .setMaxIOSize(2, 2, 2, 2)
            .setEUIO(IO.IN)
            .setSound(REGISTRATE.sound("dimensionally_transcendent_plasma_forge").register())
            .UI(b -> b.setProgressBar(ProgressBarTextures.ARC_FURNACE))
            .register();

    public static final GTRecipeTypeEntry PLASMA_CONDENSER_RECIPES = register("plasma_condenser", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(2, 2, 2, 2)
            .setSound(GTSoundEntries.COOLING)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("plasma_condenser")))
            .register();

    public static final GTRecipeTypeEntry RARE_EARTH_CENTRIFUGAL_RECIPES = register("rare_earth_centrifugal", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(1, 17, 1, 1)
            .setSound(GTSoundEntries.CENTRIFUGE)
            .UI(b -> b.setProgressBar(GTGuiTextures.PROGRESS_EXTRACT))
            .register();

    public static final GTRecipeTypeEntry TRANSCENDING_CRAFTING_RECIPES = register("transcending_crafting", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(3, 1, 3, 1)
            .setSound(GTSoundEntries.SCIENCE)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("transcending_crafting")))
            .register();

    public static final GTRecipeTypeEntry MATTER_FABRICATOR_RECIPES = register("matter_fabricator", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(2, 1, 0, 1)
            .setSound(GTSoundEntries.COOLING)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("matter_fabricator")))
            .register();

    public static final GTRecipeTypeEntry LARGE_VOID_MINER_RECIPES = register("large_void_miner", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(1, 4, 1, 0)
            .setSound(GTSoundEntries.MINER)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("large_void_miner")))
            .register();

    public static final GTRecipeTypeEntry RANDOM_ORE_RECIPES = register("random_ore", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(0, 200, 1, 0)
            .setXEIVisible(false)
            .setSound(GTSoundEntries.MINER)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("random_ore")))
            .register();

    public static final GTRecipeTypeEntry ANNIHILATE_GENERATOR_RECIPES = register("annihilate_generator", MULTIBLOCK)
            .setEUIO(IO.OUT)
            .setMaxIOSize(1, 1, 0, 0)
            .setSound(GTSoundEntries.ARC)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("annihilate_generator")))
            .register();

    public static final GTRecipeTypeEntry HYPER_REACTOR_RECIPES = register("hyper_reactor", MULTIBLOCK)
            .setEUIO(IO.OUT)
            .setMaxIOSize(0, 0, 2, 0)
            .setSound(GTSoundEntries.TURBINE)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("hyper_reactor")))
            .register();

    public static final GTRecipeTypeEntry ADVANCED_HYPER_REACTOR_RECIPES = register("advanced_hyper_reactor", MULTIBLOCK)
            .setEUIO(IO.OUT)
            .setMaxIOSize(0, 0, 1, 0)
            .setSound(GTSoundEntries.TURBINE)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("advanced_hyper_reactor")))
            .register();

    public static final GTRecipeTypeEntry LARGE_NAQUADAH_REACTOR_RECIPES = register("large_naquadah_reactor", MULTIBLOCK)
            .setEUIO(IO.OUT)
            .setMaxIOSize(0, 0, 2, 0)
            .setSound(GTSoundEntries.COMBUSTION)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("large_naquadah_reactor")))
            .register();

    public static final GTRecipeTypeEntry COSMOS_SIMULATION_RECIPES = register("cosmos_simulation", MULTIBLOCK)
            .setMaxIOSize(1, 120, 3, 24)
            .setSound(GTSoundEntries.COMPUTATION)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("cosmos_simulation")))
            .register();

    public static final GTRecipeTypeEntry SPACE_PROBE_SURFACE_RECEPTION_RECIPES = register("space_probe_surface_reception", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(2, 0, 0, 1)
            .setSound(GTSoundEntries.COMPUTATION)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("space_probe_surface_reception")))
            .register();

    public static final GTRecipeTypeEntry DECAY_HASTENER_RECIPES = register("decay_hastener", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(0, 1, 1, 1)
            .setSound(GTSoundEntries.SCIENCE)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("decay_hastener")))
            .register();

    public static final GTRecipeTypeEntry RECYCLER_RECIPES = register("recycler", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(1, 1, 0, 0)
            .setSound(GTSoundEntries.MACERATOR)
            .UI(b -> b.setProgressBar(ProgressBarTextures.RECYCLER))
            .register();

    public static final GTRecipeTypeEntry MASS_FABRICATOR_RECIPES = register("mass_fabricator", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(1, 0, 1, 1)
            .setSound(GTSoundEntries.REPLICATOR)
            .UI(b -> b.setProgressBar(ProgressBarTextures.REPLICATOR))
            .register();

    public static final GTRecipeTypeEntry CIRCUIT_ASSEMBLY_LINE_RECIPES = register("circuit_assembly_line", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(16, 1, 4, 0)
            .setSound(GTSoundEntries.ASSEMBLER)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("circuit_assembly_line")))
            .register();

    public static final GTRecipeTypeEntry SUPRACHRONAL_ASSEMBLY_LINE_RECIPES = register("suprachronal_assembly_line", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(16, 1, 4, 0)
            .setSound(GTSoundEntries.ASSEMBLER)
            .setHasResearchSlot(true)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("suprachronal_assembly_line")))
            .register();

    public static final GTRecipeTypeEntry PRECISION_ASSEMBLER_RECIPES = register("precision_assembler", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(4, 1, 4, 0)
            .setSound(GTSoundEntries.ASSEMBLER)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("precision_assembler")))
            .register();

    public static final GTRecipeTypeEntry ASSEMBLER_MODULE_RECIPES = register("assembler_module", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(16, 1, 4, 0)
            .setSound(GTSoundEntries.ASSEMBLER)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("assembler_module")))
            .register();

    public static final GTRecipeTypeEntry MINER_MODULE_RECIPES = register("miner_module", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(2, 6, 1, 0)
            .setSound(GTSoundEntries.MINER)
            .UI(b -> b.setProgressBar(ProgressBarTextures.MINING_MODULE))
            .register();

    public static final GTRecipeTypeEntry DRILLING_MODULE_RECIPES = register("drilling_module", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(2, 0, 1, 1)
            .setSound(GTSoundEntries.MINER)
            .UI(b -> b.setProgressBar(ProgressBarTextures.DRILLING_MODULE))
            .register();

    public static final GTRecipeTypeEntry FISHING_GROUND_RECIPES = register("fishing_ground", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(2, 2, 0, 0)
            .setSound(GTSoundEntries.MINER)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("fishing_ground")))
            .register();

    public static final GTRecipeTypeEntry BLOCK_CONVERSIONRECIPES = register("block_conversion", MULTIBLOCK)
            .setMaxIOSize(1, 1, 0, 0)
            .setSound(GTSoundEntries.REPLICATOR)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("block_conversion")))
            .register();

    public static final GTRecipeTypeEntry INCUBATOR_RECIPES = register("incubator", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(6, 1, 2, 1)
            .setSound(GTSoundEntries.COOLING)
            .UI(b -> b.setProgressBarSupplier((l, v, m) -> new CircularProgressDrawable().emptyTexture(GTGuiTextures.PROGRESS_BATH[0]).filledTexture(GTGuiTextures.PROGRESS_BATH[1]).clockwise().asWidget().value(v)))
            .register();

    public static final GTRecipeTypeEntry PCB_FACTORY_RECIPES = register("pcb_factory", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(2, 1, 2, 0)
            .setSound(GTSoundEntries.CHEMICAL)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("pcb_factory")))
            .register();

    public static final GTRecipeTypeEntry LAVA_FURNACE_RECIPES = register("lava_furnace", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(1, 0, 0, 1)
            .setSound(GTSoundEntries.FURNACE)
            .UI(b -> b.setProgressBar(ProgressBarTextures.ARC_FURNACE))
            .register();

    public static final GTRecipeTypeEntry LARGE_GAS_COLLECTOR_RECIPES = register("large_gas_collector", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(2, 0, 0, 1)
            .setSound(GTSoundEntries.COOLING)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("large_gas_collector")))
            .register();

    public static final GTRecipeTypeEntry SPACE_GAS_COLLECTOR_RECIPES = register("space_gas_collector", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(2, 0, 0, 1)
            .setSound(GTSoundEntries.COOLING)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("space_gas_collector")))
            .register();

    public static final GTRecipeTypeEntry AGGREGATION_DEVICE_RECIPES = register("aggregation_device", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(9, 1, 0, 0)
            .setSound(GTSoundEntries.REPLICATOR)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("aggregation_device")))
            .register();

    public static final GTRecipeTypeEntry SUPER_PARTICLE_COLLIDER_RECIPES = register("super_particle_collider", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(2, 1, 2, 1)
            .setSound(REGISTRATE.sound("super_particle_collider").register())
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("super_particle_collider")))
            .register();

    public static final GTRecipeTypeEntry DIMENSIONAL_FOCUS_ENGRAVING_ARRAY_RECIPES = register("dimensional_focus_engraving_array", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(2, 1, 2, 1)
            .setSound(GTSoundEntries.ARC)
            .setHasResearchSlot(true)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("dimensional_focus_engraving_array")))
            .register();

    public static final GTRecipeTypeEntry PRECISION_LASER_ENGRAVER_RECIPES = register("precision_laser_engraver", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(9, 1, 1, 0)
            .setSound(GTSoundEntries.ARC)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("precision_laser_engraver")))
            .register();

    public static final GTRecipeTypeEntry DIMENSIONALLY_TRANSCENDENT_SHOCK_RECIPES = register("dimensionally_transcendent_shock", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(9, 1, 6, 1)
            .setSound(GTSoundEntries.MIXER)
            .UI(b -> b.setProgressBarSupplier((l, v, m) -> new CircularProgressDrawable().emptyTexture(GTGuiTextures.PROGRESS_BATH[0]).filledTexture(GTGuiTextures.PROGRESS_BATH[1]).clockwise().asWidget().value(v)))
            .register();

    public static final GTRecipeTypeEntry NEUTRON_COMPRESSOR_RECIPES = register("neutron_compressor", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(2, 1, 0, 0)
            .setSound(GTSoundEntries.COMPRESSOR)
            .UI(b -> b.setProgressBar(GTGuiTextures.PROGRESS_COMPRESS))
            .register();

    public static final GTRecipeTypeEntry QUANTUM_FORCE_TRANSFORMER_RECIPES = register("quantum_force_transformer", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(18, 1, 3, 1)
            .setSound(GTSoundEntries.REPLICATOR)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("quantum_force_transformer")))
            .register();

    public static final GTRecipeTypeEntry DRAGON_EGG_COPIER_RECIPES = register("dragon_egg_copier", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(1, 2, 1, 0)
            .setSound(GTSoundEntries.COOLING)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("dragon_egg_copier")))
            .register();

    public static final GTRecipeTypeEntry BEDROCK_DRILLING_RIG_RECIPES = register("bedrock_drilling_rig", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(2, 1, 0, 0)
            .prepareBuilder(b -> b.EUt(7864320).duration(400))
            .setSound(GTSoundEntries.MACERATOR)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("bedrock_drilling_rig")))
            .register();

    public static final GTRecipeTypeEntry ULTIMATE_MATERIAL_FORGE_RECIPES = register("ultimate_material_forge", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(2, 2, 2, 0)
            .setSound(GTSoundEntries.MACERATOR)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("ultimate_material_forge")))
            .register();

    public static final GTRecipeTypeEntry DYSON_SPHERE_RECIPES = register("dyson_sphere", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(1, 0, 0, 0)
            .setSound(GTSoundEntries.COMPUTATION)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("dyson_sphere")))
            .register();

    public static final GTRecipeTypeEntry PETROCHEMICAL_PLANT_RECIPES = register("petrochemical_plant", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(0, 0, 2, 12)
            .setSound(GTSoundEntries.COOLING)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("petrochemical_plant")))
            .register();

    public static final GTRecipeTypeEntry NANITES_INTEGRATED_PROCESSING_CENTER_RECIPES = register("nanites_integrated_processing_center", MULTIBLOCK)
            .setMaxIOSize(9, 9, 9, 9)
            .setEUIO(IO.IN)
            .setSound(GTSoundEntries.ASSEMBLER)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("nanites_integrated_processing_center")))
            .register();

    public static final GTRecipeTypeEntry NANO_FORGE_RECIPES = register("nano_forge", MULTIBLOCK)
            .setMaxIOSize(6, 1, 3, 0)
            .setEUIO(IO.IN)
            .setSound(GTSoundEntries.FORGE_HAMMER)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("nano_forge")))
            .register();

    public static final GTRecipeTypeEntry FUEL_REFINING_RECIPES = register("fuel_refining", MULTIBLOCK)
            .setMaxIOSize(3, 0, 6, 1)
            .setEUIO(IO.IN)
            .setSound(GTSoundEntries.CHEMICAL)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("fuel_refining")))
            .register();

    public static final GTRecipeTypeEntry ATOMIC_ENERGY_EXCITATION_RECIPES = register("atomic_energy_excitation", MULTIBLOCK)
            .setMaxIOSize(3, 0, 6, 2)
            .setEUIO(IO.IN)
            .setSound(GTSoundEntries.ARC)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("atomic_energy_excitation")))
            .register();

    public static final GTRecipeTypeEntry ISA_MILL_RECIPES = register("isa_mill", MULTIBLOCK)
            .setMaxIOSize(2, 1, 1, 0)
            .setEUIO(IO.IN)
            .setSound(GTSoundEntries.MACERATOR)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("isa_mill")))
            .register();

    public static final GTRecipeTypeEntry FLOTATING_BENEFICIATION_RECIPES = register("flotating_beneficiation", MULTIBLOCK)
            .setMaxIOSize(2, 0, 2, 1)
            .setEUIO(IO.IN)
            .setSound(GTSoundEntries.CHEMICAL)
            .UI(b -> b.setProgressBarSupplier((l, v, m) -> new CircularProgressDrawable().emptyTexture(GTGuiTextures.PROGRESS_BATH[0]).filledTexture(GTGuiTextures.PROGRESS_BATH[1]).clockwise().asWidget().value(v)))
            .register();

    public static final GTRecipeTypeEntry VACUUM_DRYING_RECIPES = register("vacuum_drying", MULTIBLOCK)
            .setMaxIOSize(0, 9, 1, 2)
            .setEUIO(IO.IN)
            .setSound(GTSoundEntries.COOLING)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("vacuum_drying")))
            .register();

    public static final GTRecipeTypeEntry ULTRA_FINE_GRINDING_RECIPES = register("ultra_fine_grinding", MULTIBLOCK)
            .setMaxIOSize(1, 3, 0, 0)
            .setEUIO(IO.IN)
            .setSound(GTSoundEntries.MACERATOR)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("ultra_fine_grinding")))
            .register();

    public static final GTRecipeTypeEntry DISSOLUTION_TREATMENT_RECIPES = register("dissolution_treatment", MULTIBLOCK)
            .setMaxIOSize(2, 2, 2, 1)
            .setEUIO(IO.IN)
            .setSound(GTSoundEntries.CHEMICAL)
            .UI(b -> b.setProgressBar(GTGuiTextures.PROGRESS_EXTRACT))
            .register();

    public static final GTRecipeTypeEntry DIGESTION_TREATMENT_RECIPES = register("digestion_treatment", MULTIBLOCK)
            .setMaxIOSize(1, 1, 1, 1)
            .setEUIO(IO.IN)
            .setSound(GTSoundEntries.COOLING)
            .UI(b -> b.setProgressBar(GTGuiTextures.PROGRESS_EXTRACT))
            .register();

    public static final GTRecipeTypeEntry WOOD_DISTILLATION_RECIPES = register("wood_distillation", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(2, 1, 1, 20)
            .setSound(GTSoundEntries.BATH)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("wood_distillation")))
            .register();

    public static final GTRecipeTypeEntry DESULFURIZER_RECIPES = register("desulfurizer", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(0, 1, 1, 1)
            .setSound(GTSoundEntries.MIXER)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("desulfurizer")))
            .register();

    public static final GTRecipeTypeEntry LIQUEFACTION_FURNACE_RECIPES = register("liquefaction_furnace", MULTIBLOCK)
            .setMaxIOSize(1, 0, 0, 1)
            .setEUIO(IO.IN)
            .setSound(GTSoundEntries.FURNACE)
            .UI(b -> b.setProgressBar(GTGuiTextures.PROGRESS_EXTRACT))
            .register();

    public static final GTRecipeTypeEntry REACTION_FURNACE_RECIPES = register("reaction_furnace", MULTIBLOCK)
            .setMaxIOSize(3, 3, 3, 3)
            .setEUIO(IO.IN)
            .setSound(GTSoundEntries.FURNACE)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("reaction_furnace")))
            .register();

    public static final GTRecipeTypeEntry STEAM_CRACKING_RECIPES = register("steam_cracker", MULTIBLOCK)
            .setMaxIOSize(0, 0, 1, 2)
            .setEUIO(IO.IN)
            .setSound(GTSoundEntries.FIRE)
            .UI(b -> b.setFluidSlotOverlay(IO.IN, 0, GTGuiTextures.CRACKING_OVERLAY_1).setFluidSlotsOverlay(IO.OUT, 0, 1, GTGuiTextures.CRACKING_OVERLAY_2).setProgressBar(GTGuiTextures.PROGRESS_CRACKING))
            .register();

    public static final GTRecipeTypeEntry CRUSHER_RECIPES = register("crusher", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(1, 3, 0, 0)
            .setSound(GTSoundEntries.MACERATOR)
            .UI(b -> b.setItemSlotOverlay(IO.IN, 0, GTGuiTextures.CRUSHED_ORE_OVERLAY).setProgressBar(ProgressBarTextures.bar("crusher")))
            .register();

    public static final GTRecipeTypeEntry MOLECULAR_TRANSFORMER_RECIPES = register("molecular_transformer", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(1, 1, 0, 0)
            .setSound(GTSoundEntries.REPLICATOR)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("molecular_transformer")))
            .register();

    public static final GTRecipeTypeEntry THREE_DIMENSIONAL_PRINTER_RECIPES = register("three_dimensional_printer", MULTIBLOCK)
            .setMaxIOSize(3, 1, 3, 0)
            .setEUIO(IO.IN)
            .setSound(GTSoundEntries.ASSEMBLER)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("three_dimensional_printer")))
            .register();

    public static final GTRecipeTypeEntry SINTERING_FURNACE_RECIPES = register("sintering_furnace", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(4, 1, 3, 0)
            .setSound(GTSoundEntries.FURNACE)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("sintering_furnace")))
            .register();

    public static final GTRecipeTypeEntry ISOSTATIC_PRESSING_RECIPES = register("isostatic_pressing", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(3, 3, 3, 1)
            .setSound(GTSoundEntries.COMPRESSOR)
            .UI(b -> b.setProgressBar(GTGuiTextures.PROGRESS_COMPRESS))
            .register();

    public static final GTRecipeTypeEntry CHEMICAL_VAPOR_DEPOSITION_RECIPES = register("chemical_vapor_deposition", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(3, 1, 3, 1)
            .setSound(GTSoundEntries.CHEMICAL)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("chemical_vapor_deposition")))
            .register();

    public static final GTRecipeTypeEntry TREE_GROWTH_SIMULATOR_RECIPES = register("tree_growth_simulator", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(3, 2, 1, 0)
            .setSound(GTSoundEntries.COOLING)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("tree_growth_simulator")))
            .register();

    public static final GTRecipeTypeEntry ELECTRIC_COOKING_RECIPES = register("electric_cooking", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(8, 3, 2, 0)
            .setSound(GTSoundEntries.FURNACE)
            .UI(b -> b.setProgressBarSupplier((l, v, m) -> new CircularProgressDrawable().emptyTexture(GTGuiTextures.PROGRESS_BATH[0]).filledTexture(GTGuiTextures.PROGRESS_BATH[1]).clockwise().asWidget().value(v)))
            .register();

    public static final GTRecipeTypeEntry ELECTROPLATING_RECIPES = register("electrochemical_deposition", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(4, 2, 3, 2)
            .setSound(GTSoundEntries.CHEMICAL)
            .UI(b -> b.setProgressBarSupplier((l, v, m) -> new CircularProgressDrawable().emptyTexture(GTGuiTextures.PROGRESS_BATH[0]).filledTexture(GTGuiTextures.PROGRESS_BATH[1]).clockwise().asWidget().value(v)))
            .register();

    public static final GTRecipeTypeEntry FIBER_EXTRUSION_RECIPES = register("fiber_extrusion", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(4, 1, 3, 0)
            .setSound(GTSoundEntries.COMPRESSOR)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("fiber_extrusion")))
            .register();

    public static final GTRecipeTypeEntry BRICK_FURNACE_RECIPES = register("brick_furnace", MULTIBLOCK)
            .setMaxIOSize(3, 1, 1, 0)
            .setSound(GTSoundEntries.FURNACE)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("brick_furnace")))
            .register();

    public static final GTRecipeTypeEntry SPACE_SMELTING_RECIPES = register("space_smelting", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(12, 1, 6, 2)
            .setSound(GTSoundEntries.FURNACE)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("space_smelting")))
            .register();

    public static final GTRecipeTypeEntry SPACE_DEBRIS_COLLECTION_RECIPES = register("space_debris_collection", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(3, 16, 0, 0)
            .setSound(GTSoundEntries.COOLING)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("space_debris_collection")))
            .register();

    public static final GTRecipeTypeEntry SUPERMATERIAL_FORGING_RECIPES = register("supermaterial_forging", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(6, 1, 3, 1)
            .setSound(GTSoundEntries.MACERATOR)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("supermaterial_forging")))
            .register();

    public static final GTRecipeTypeEntry MICROGRAVITY_NANOFABRICATION_RECIPES = register("microgravity_nanofabrication", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(6, 1, 3, 1)
            .setSound(GTSoundEntries.ASSEMBLER)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("microgravity_nanofabrication")))
            .register();

    public static final GTRecipeTypeEntry DRAWING_RECIPES = register("drawing", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(2, 1, 0, 0)
            .setSound(GTSoundEntries.COMPRESSOR)
            .UI(b -> b.setProgressBar(GTGuiTextures.PROGRESS_WIREMILL))
            .register();

    public static final GTRecipeTypeEntry ROCKET_ASSEMBLER_RECIPES = register("rocket_assembler", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(9, 1, 3, 0)
            .setHasResearchSlot(true)
            .setSound(GTSoundEntries.ASSEMBLER)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("rocket_assembler")))
            .register();

    public static final GTRecipeTypeEntry POLYMERIZATION_REACTOR_RECIPES = register("polymerization_reactor", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(2, 1, 3, 2)
            .setSound(GTSoundEntries.CHEMICAL)
            .UI(b -> b.setProgressBarSupplier((l, v, m) -> new CircularProgressDrawable().emptyTexture(GTGuiTextures.PROGRESS_BATH[0]).filledTexture(GTGuiTextures.PROGRESS_BATH[1]).clockwise().asWidget().value(v)))
            .register();

    public static final GTRecipeTypeEntry WATER_PURIFICATION_PLANT_RECIPES = register("water_purification_plant", MULTIBLOCK)
            .setMaxIOSize(0, 0, 1, 1)
            .setSound(GTSoundEntries.BATH)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("water_purification_plant")))
            .register();

    public static final GTRecipeTypeEntry PHYSICAL_VAPOR_DEPOSITION_RECIPES = register("physical_vapor_deposition", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(3, 1, 3, 1)
            .setSound(GTSoundEntries.MOTOR)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("physical_vapor_deposition")))
            .register();

    public static final GTRecipeTypeEntry CRYSTALLIZATION_RECIPES = register("crystallization", MULTIBLOCK)
            .setMaxIOSize(3, 1, 2, 0)
            .setEUIO(IO.IN)
            .setSound(GTSoundEntries.FURNACE)
            .UI(b -> b.setProgressBar(GTGuiTextures.PROGRESS_CRYSTALLIZATION))
            .register();

    public static final GTRecipeTypeEntry FAST_NEUTRON_BREEDER_REACTOR_RECIPES = register("fast_neutron_breeder_reactor", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(2, 2, 1, 1)
            .setSound(GTSoundEntries.TURBINE)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("fast_neutron_breeder_reactor")))
            .register();

    public static final GTRecipeTypeEntry BIOCHEMICAL_REACTION_RECIPES = register("biochemical_reaction", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(3, 2, 5, 1)
            .setSound(GTSoundEntries.COOLING)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("biochemical_reaction")))
            .register();

    public static final GTRecipeTypeEntry FUEL_CELL_ENERGY_ABSORPTION_RECIPES = register("fuel_cell_energy_absorption", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(6, 6, 6, 6)
            .setSound(GTSoundEntries.CHEMICAL)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("fuel_cell_energy_absorption")))
            .register();

    public static final GTRecipeTypeEntry FUEL_CELL_ENERGY_RELEASE_RECIPES = register("fuel_cell_energy_release", MULTIBLOCK)
            .setEUIO(IO.OUT)
            .setMaxIOSize(1, 1, 2, 2)
            .setSound(GTSoundEntries.ELECTROLYZER)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("fuel_cell_energy_release")))
            .register();

    public static final GTRecipeTypeEntry BIOCHEMICAL_EXTRACTION_RECIPES = register("biochemical_extraction", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(1, 6, 2, 1)
            .setSound(GTSoundEntries.CHEMICAL)
            .UI(b -> b.setProgressBar(GTGuiTextures.PROGRESS_EXTRACT))
            .register();

    public static final GTRecipeTypeEntry GAS_COMPRESSOR_RECIPES = register("gas_compressor", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(0, 0, 1, 1)
            .setSound(GTSoundEntries.COMPRESSOR)
            .UI(b -> b.setProgressBar(GTGuiTextures.PROGRESS_COMPRESS))
            .register();

    public static final GTRecipeTypeEntry RARITY_FORGE_RECIPES = register("rarity_forge", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(4, 1, 0, 0)
            .setSound(GTSoundEntries.FORGE_HAMMER)
            .UI(b -> b.setProgressBar(GTGuiTextures.PROGRESS_COMPRESS))
            .register();

    public static final GTRecipeTypeEntry THERMO_PRESSING_RECIPES = register("thermo_pressing", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(3, 1, 3, 0)
            .setSound(GTSoundEntries.CHEMICAL)
            .UI(b -> b.setProgressBarSupplier((l, v, m) -> new CircularProgressDrawable().emptyTexture(GTGuiTextures.PROGRESS_BATH[0]).filledTexture(GTGuiTextures.PROGRESS_BATH[1]).clockwise().asWidget().value(v)))
            .register();

    public static final GTRecipeTypeEntry ATOMIZATION_CONDENSATION_RECIPES = register("atomization_condensation", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(2, 2, 3, 3)
            .setSound(GTSoundEntries.COOLING)
            .UI(b -> b.setProgressBar(GTGuiTextures.PROGRESS_MACERATE))
            .register();

    public static final GTRecipeTypeEntry PLASMA_CENTRIFUGE_RECIPES = register("plasma_centrifuge", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(1, 0, 1, 9)
            .setSound(GTSoundEntries.CENTRIFUGE)
            .UI(b -> b.setProgressBar(GTGuiTextures.PROGRESS_EXTRACT))
            .register();

    public static final GTRecipeTypeEntry PLASMA_EXTRACTION_RECIPES = register("plasma_extraction", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(0, 0, 2, 2)
            .setSound(GTSoundEntries.ELECTROLYZER)
            .UI(b -> b.setProgressBar(GTGuiTextures.PROGRESS_EXTRACT))
            .register();

    public static final GTRecipeTypeEntry CRYSTAL_SCAN_RECIPES = register("crystal_scan", ELECTRIC)
            .setMaxIOSize(1, 0, 0, 0)
            .setEUIO(IO.IN)
            .setSound(GTSoundEntries.COMPUTATION)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("crystal_scan")))
            .register();

    public static final GTRecipeTypeEntry DATA_TESTING_RECIPES = register("data_form_density_testing", ELECTRIC)
            .setMaxIOSize(2, 0, 0, 0)
            .setEUIO(IO.IN)
            .setSound(GTSoundEntries.COMPUTATION)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("data_form_density_testing")))
            .register();

    public static final GTRecipeTypeEntry BEAM_GENERATE_RECIPES = register("beam_generate", ELECTRIC)
            .setMaxIOSize(2, 0, 0, 0)
            .setEUIO(IO.IN)
            .setSound(GTSoundEntries.MOTOR)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("beam_generate")))
            .register();

    public static final GTRecipeTypeEntry BEAM_POLARIZE_RECIPES = register("beam_polarize", DUMMY)
            .setMaxIOSize(1, 0, 1, 0)
            .setSound(GTSoundEntries.MOTOR)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("beam_polarize")))
            .register();

    public static final GTRecipeTypeEntry BEAM_GUIDED_COMPUTATION_TESTING_RECIPES = register("beam_guided_computation_testing", ELECTRIC)
            .setMaxIOSize(2, 1, 2, 0)
            .setEUIO(IO.IN)
            .setSound(GTSoundEntries.COMPUTATION)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("beam_guided_computation_testing")))
            .register();

    public static final GTRecipeTypeEntry BIO_RESEARCH_RECIPES = register("bio_research", ELECTRIC)
            .setMaxIOSize(4, 1, 2, 0)
            .setSound(GTSoundEntries.COMPUTATION)
            .setEUIO(IO.IN)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("bio_research")))
            .register();

    public static final GTRecipeTypeEntry NEUTRON_IRRADIATION_RECIPES = register("neutron_irradiation", ELECTRIC)
            .setMaxIOSize(1, 1, 0, 0)
            .setSound(GTSoundEntries.MOTOR)
            .setEUIO(IO.IN)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("neutron_irradiation")))
            .register();

    public static final GTRecipeTypeEntry SOLAR_STORM_AGGREGATION_REACTOR_RECIPES = register("solar_storm_aggregation_reactor", MULTIBLOCK)
            .setMaxIOSize(16, 1, 6, 1)
            .setSound(GTSoundEntries.ARC)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("solar_storm_aggregation_reactor")))
            .register();

    public static final GTRecipeTypeEntry SPACE_STATION_CONSTRUCTION_RECIPES = register("space_station_construction", MULTIBLOCK)
            .setMaxIOSize(9, 0, 0, 0)
            .setSound(GTSoundEntries.ASSEMBLER)
            .UI(b -> b.setProgressBar(ProgressBarTextures.MINING_MODULE))
            .register();

    public static final GTRecipeTypeEntry PIGMENT_MIXING_RECIPES = register("pigment_mixing", MULTIBLOCK)
            .setMaxIOSize(5, 1, 1, 1)
            .setEUIO(IO.IN)
            .setSound(GTSoundEntries.MIXER)
            .UI(b -> b.setProgressBarSupplier((l, v, m) -> new CircularProgressDrawable().emptyTexture(GTGuiTextures.PROGRESS_MIXER[0]).filledTexture(GTGuiTextures.PROGRESS_MIXER[1]).clockwise().asWidget().value(v)))
            .register();

    public static final GTRecipeTypeEntry ALCHEMY_CAULDRON_RECIPES = register("alchemy_cauldron", MAGIC)
            .setMaxIOSize(6, 6, 3, 3)
            .setSound(GTSoundEntries.COOLING)
            .UI(b -> b.setProgressBarSupplier((l, v, m) -> new CircularProgressDrawable().emptyTexture(GTGuiTextures.PROGRESS_BATH[0]).filledTexture(GTGuiTextures.PROGRESS_BATH[1]).clockwise().asWidget().value(v)))
            .register();

    public static final GTRecipeTypeEntry CELESTIAL_CONDENSER_RECIPES = register("celestial_condenser", MAGIC)
            .setMaxIOSize(1, 1, 0, 0)
            .setSound(GTSoundEntries.COOLING)
            .UI(b -> b.setProgressBarSupplier((l, v, m) -> new CircularProgressDrawable().emptyTexture(GTGuiTextures.PROGRESS_BATH[0]).filledTexture(GTGuiTextures.PROGRESS_BATH[1]).clockwise().asWidget().value(v)))
            .register();

    public static final GTRecipeTypeEntry MANA_HEATER_RECIPES = register("mana_heater", MAGIC)
            .setMaxIOSize(0, 0, 1, 0)
            .setSound(GTSoundEntries.FURNACE)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("mana_heater")))
            .register();

    public static final GTRecipeTypeEntry MANA_INFUSER_RECIPES = register("mana_infuser", MAGIC)
            .setMaxIOSize(18, 1, 1, 0)
            .setSound(GTSoundEntries.BATH)
            .UI(b -> b.setProgressBarSupplier((l, v, m) -> new CircularProgressDrawable().emptyTexture(GTGuiTextures.PROGRESS_BATH[0]).filledTexture(GTGuiTextures.PROGRESS_BATH[1]).clockwise().asWidget().value(v)))
            .register();

    public static final GTRecipeTypeEntry MANA_CONDENSER_RECIPES = register("mana_condenser", MAGIC)
            .setMaxIOSize(15, 1, 3, 0)
            .setSound(GTSoundEntries.FIRE)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("mana_condenser")))
            .register();

    public static final GTRecipeTypeEntry INDUSTRIAL_ALTAR_RECIPES = register("industrial_altar", MAGIC)
            .setMaxIOSize(18, 1, 3, 0)
            .setSound(GTSoundEntries.SCIENCE)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("industrial_altar")))
            .register();

    public static final GTRecipeTypeEntry RUNE_ENGRAVING_RECIPES = register("rune_engraving", MAGIC)
            .setMaxIOSize(6, 1, 3, 0)
            .setSound(GTSoundEntries.REPLICATOR)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("rune_engraving")))
            .register();

    public static final GTRecipeTypeEntry MANA_GARDEN_RECIPES = register("mana_garden", MAGIC)
            .setEUIO(IO.IN)
            .setMaxIOSize(2, 2, 2, 2)
            .setSound(GTSoundEntries.BATH)
            .UI(b -> b.setProgressBarSupplier((l, v, m) -> new CircularProgressDrawable().emptyTexture(GTGuiTextures.PROGRESS_BATH[0]).filledTexture(GTGuiTextures.PROGRESS_BATH[1]).clockwise().asWidget().value(v)))
            .register();

    public static final GTRecipeTypeEntry MANA_GARDEN_FUEL = register("mana_garden_fuel", MAGIC)
            .setEUIO(IO.IN)
            .setMaxIOSize(2, 0, 1, 0)
            .setSound(GTSoundEntries.FIRE)
            .UI(b -> b.setFluidSlotOverlay(IO.IN, 0, GTGuiTextures.FURNACE_OVERLAY_2).setProgressBar(ProgressBarTextures.bar("mana_garden_fuel")))
            .register();

    public static final GTRecipeTypeEntry INFUSER_CORE_RECIPES = register("infuser_core", MAGIC)
            .setMaxIOSize(18, 1, 3, 0)
            .setSound(GTSoundEntries.BATH)
            .UI(b -> b.setProgressBarSupplier((l, v, m) -> new CircularProgressDrawable().emptyTexture(GTGuiTextures.PROGRESS_BATH[0]).filledTexture(GTGuiTextures.PROGRESS_BATH[1]).clockwise().asWidget().value(v)))
            .register();

    public static final GTRecipeTypeEntry MANA_FLOW_ASSEMBLER_RECIPES = register("manaflow_assemble", MAGIC)
            .setMaxIOSize(9, 1, 1, 0)
            .setSound(GTSoundEntries.REPLICATOR)
            .UI(b -> b.setProgressBarSupplier((l, v, m) -> new CircularProgressDrawable().emptyTexture(GTGuiTextures.PROGRESS_BATH[0]).filledTexture(GTGuiTextures.PROGRESS_BATH[1]).clockwise().asWidget().value(v)))
            .register();

    public static final GTRecipeTypeEntry ELEMENTAL_RESONANCE = register("elemental_resonance", MAGIC)
            .setMaxIOSize(6, 6, 3, 3)
            .setSound(GTSoundEntries.BATH)
            .UI(b -> b.setProgressBarSupplier((l, v, m) -> new CircularProgressDrawable().emptyTexture(GTGuiTextures.PROGRESS_BATH[0]).filledTexture(GTGuiTextures.PROGRESS_BATH[1]).clockwise().asWidget().value(v)))
            .register();

    public static final GTRecipeTypeEntry PURE_DAISY_RECIPES = register("pure_daisy", MAGIC)
            .setMaxIOSize(1, 1, 0, 0)
            .setSound(GTSoundEntries.COOLING)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("pure_daisy")))
            .register();

    public static final GTRecipeTypeEntry MANA_POOL_RECIPES = register("mana_pool", MAGIC)
            .setMaxIOSize(2, 1, 0, 0)
            .setSound(GTSoundEntries.BATH)
            .UI(b -> b.setProgressBarSupplier((l, v, m) -> new CircularProgressDrawable().emptyTexture(GTGuiTextures.PROGRESS_BATH[0]).filledTexture(GTGuiTextures.PROGRESS_BATH[1]).clockwise().asWidget().value(v)))
            .register();

    public static final GTRecipeTypeEntry PETAL_APOTHECARY_RECIPES = register("petal_apothecary", MAGIC)
            .setMaxIOSize(17, 1, 1, 0)
            .setSound(GTSoundEntries.MIXER)
            .UI(b -> b.setProgressBarSupplier((l, v, m) -> new CircularProgressDrawable().emptyTexture(GTGuiTextures.PROGRESS_BATH[0]).filledTexture(GTGuiTextures.PROGRESS_BATH[1]).clockwise().asWidget().value(v)))
            .register();

    public static final GTRecipeTypeEntry RUNIC_ALTAR_RECIPES = register("runic_altar", MAGIC)
            .setMaxIOSize(17, 1, 0, 0)
            .setSound(GTSoundEntries.SCIENCE)
            .UI(b -> b.setProgressBar(GTGuiTextures.PROGRESS_CRYSTALLIZATION))
            .register();

    public static final GTRecipeTypeEntry TERRA_PLATE_RECIPES = register("terra_plate", MAGIC)
            .setMaxIOSize(18, 1, 1, 0)
            .setSound(GTSoundEntries.REPLICATOR)
            .UI(b -> b.setProgressBar(GTGuiTextures.PROGRESS_CRYSTALLIZATION))
            .register();

    public static final GTRecipeTypeEntry PEDESTAL_RECIPES = register("pedestal", MAGIC)
            .setMaxIOSize(2, 1, 0, 0)
            .setSound(GTSoundEntries.FORGE_HAMMER)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("pedestal")))
            .register();

    public static final GTRecipeTypeEntry ELVEN_PORTAL_RECIPES = register("elven_portal", MAGIC)
            .setMaxIOSize(2, 1, 0, 0)
            .setSound(GTSoundEntries.PORTAL_OPENING)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("elven_portal")))
            .register();

    public static final GTRecipeTypeEntry IMBUEMENT_CHAMBER_RECIPES = register("imbuement_chamber", MAGIC)
            .setMaxIOSize(6, 1, 0, 0)
            .setSound(GTSoundEntries.BATH)
            .UI(b -> b.setProgressBarSupplier((l, v, m) -> new CircularProgressDrawable().emptyTexture(GTGuiTextures.PROGRESS_BATH[0]).filledTexture(GTGuiTextures.PROGRESS_BATH[1]).clockwise().asWidget().value(v)))
            .register();

    public static final GTRecipeTypeEntry ENCHANTING_APPARATUS_RECIPES = register("enchanting_apparatus", MAGIC)
            .setMaxIOSize(19, 1, 2, 0)
            .setSound(GTSoundEntries.REPLICATOR)
            .UI(b -> b.setProgressBar(GTGuiTextures.PROGRESS_CRYSTALLIZATION))
            .register();

    public static final GTRecipeTypeEntry F1A1B = register("f1a1b", MAGIC)
            .setMaxIOSize(0, 0, 1, 1)
            .setSound(GTSoundEntries.FURNACE)
            .UI(b -> b.setProgressBar(ProgressBarTextures.bar("f1a1b")))
            .register();

    // Per-job extraction plans never enter the recipe lookup index.
    public static final GTRecipeTypeEntry ENCAPSULATED_JOB = register("encapsulated_job", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(81, 27, 81, 27)
            .setXEIVisible(false)
            .register();

    public static final GTRecipeTypeEntry EXTRACTION_JOB = register("extraction_job", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(2, 4, 1, 25)
            .setXEIVisible(false)
            .register();

    public static void init() {}

    private static GTRecipeTypeBuilder register(String name, String group) {
        return REGISTRATE.recipeType(name, group);
    }
}
