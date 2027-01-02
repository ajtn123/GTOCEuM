// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.space;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.multiblock.util.RelativeDirection;
import com.gregtechceu.gtceu.api.registry.registrate.entry.MachineEntry;
import com.gregtechceu.gtceu.api.registry.registrate.entry.GTRecipeTypeEntry;
import com.gregtechceu.gtceu.common.data.*;
import dev.gtoceum.core.common.data.translation.GTOMachineStories;
import dev.gtoceum.core.common.data.translation.GTOMachineTooltips;
import dev.gtoceum.core.common.data.translation.GTOMachineTooltipsA;
import dev.gtoceum.core.api.pattern.Piece;
import dev.gtoceum.core.api.pattern.Structure;
import dev.gtoceum.core.api.pattern.Symbols;
import dev.gtoceum.core.api.recipe.CoreRecipes;
import dev.gtoceum.core.api.research.ResearchNode;
import dev.gtoceum.core.common.recipe.condition.ResearchCondition;
import dev.gtoceum.core.api.registry.MachineRegisterUtils;
import dev.gtoceum.core.api.tooltip.Tips;
import dev.gtoceum.core.common.data.GTOBlocks;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.ItemLike;

import static com.gregtechceu.gtceu.api.machine.multiblock.PartAbility.*;
import static com.gregtechceu.gtceu.api.multiblock.Predicates.*;

public final class SpaceInfrastructure {
    private SpaceInfrastructure() {}
    public static void init() {}

    public enum Part {
        CORE("space_station"), EXPANSION("space_station_extension_module"),
        DOCK("space_station_docking_module"), ENVIRONMENT("space_station_environmental_maintenance_module"),
        CONNECTOR("space_elevator_connector_module"),
        LARGE_CORE("large_expandable_space_station_core_module"),
        GLASS_DOCK("space_station_transparent_docking_module"),
        OBSERVATORY("space_station_observation_deck_module"),
        CONVERTER("space_station_energy_conversion_module");

        public final String id;
        Part(String id) { this.id = id; }
        public boolean isCore() { return this == CORE || this == LARGE_CORE; }
        public boolean isDock() { return this == DOCK || this == GLASS_DOCK || this == OBSERVATORY; }
        public int tier() { return this == CONVERTER ? GTValues.UXV : GTValues.HV; }
    }

    private static MachineEntry<MachineDefinition> module(Part part, String overlay) {
        var builder = MachineRegisterUtils.machine(part.id, null, info -> new StationNode(info, part));
        if (part == Part.CORE) builder.tips(GTOMachineStories.SpaceStationTooltips);
        if (part == Part.LARGE_CORE) builder.tips(GTOMachineStories.LargeSpaceStationTooltips);
        return builder.tier(part.tier()).nonYAxisRotation().recipeType(GTORecipeTypes.DUMMY_RECIPES)
                .workableTieredHullRenderer(GTCEu.id("block/machines/" + overlay)).register();
    }

    public static final MachineEntry<MachineDefinition> CORE = module(Part.CORE, "assembler");
    public static final MachineEntry<MachineDefinition> EXTENSION = module(Part.EXPANSION, "packer");
    public static final MachineEntry<MachineDefinition> DOCK = module(Part.DOCK, "item_collector");
    public static final MachineEntry<MachineDefinition> ENVIRONMENT = module(Part.ENVIRONMENT, "air_scrubber");
    public static final MachineEntry<MachineDefinition> CONNECTOR = module(Part.CONNECTOR, "wiremill");
    public static final MachineEntry<MachineDefinition> LARGE_CORE = module(Part.LARGE_CORE, "assembler");
    public static final MachineEntry<MachineDefinition> GLASS_DOCK = module(Part.GLASS_DOCK, "item_collector");
    public static final MachineEntry<MachineDefinition> OBSERVATORY = module(Part.OBSERVATORY, "scanner");
    public static final MachineEntry<MachineDefinition> CONVERTER = module(Part.CONVERTER, "transformer");

    public static final MachineEntry<MultiblockMachineDefinition> COLLECTOR = MachineRegisterUtils.multiblock(
            "planetary_gas_collector", null, OrbitalMachine::new)
            .tips(GTOMachineTooltipsA.planetaryGasCollectorTooltips)
            .nonYAxisRotation().recipeTypes(GTORecipeTypes.SPACE_GAS_COLLECTOR_RECIPES)
            .block(GTOBlocks.SPACE_STATION_CONTROL_CASING)
            .structure(definition -> Structure.root(Piece.start(RelativeDirection.RIGHT, RelativeDirection.UP,
                            RelativeDirection.BACK)
                    .aisle("CCC", "C~C", "CCC").aisle("CCC", "CPC", "CCC").aisle("CCC", "CCC", "CCC").build())
                    .symbols(Symbols.create().where('~', controller(definition))
                            .where('P', blocks(GTBlocks.CASING_STEEL_PIPE.get()))
                            .where('C', blocks(GTOBlocks.SPACE_STATION_CONTROL_CASING.get())
                                    .or(abilities(IMPORT_ITEMS).setExactLimit(1))
                                    .or(abilities(EXPORT_FLUIDS).setExactLimit(1))
                                    .or(abilities(INPUT_ENERGY).setExactLimit(1))))
                    .build())
            .workableCasingRenderer(GTCEu.id("block/casings/solid/machine_casing_clean_stainless_steel"),
                    GTCEu.id("block/multiblock/gcym/large_assembler")).register();

    public static final MachineEntry<MultiblockMachineDefinition> SMELTER = industry(
            "orbital_smelting_facility", "electric_blast_furnace", 6, GTORecipeTypes.SPACE_SMELTING_RECIPES,
            GTORecipeTypes.ALLOY_BLAST_RECIPES, GTORecipeTypes.BLAST_RECIPES);
    public static final MachineEntry<MultiblockMachineDefinition> FORGE = industry(
            "orbital_fine_materials_factory", "implosion_compressor", 3, GTORecipeTypes.SUPERMATERIAL_FORGING_RECIPES);
    public static final MachineEntry<MultiblockMachineDefinition> NANO = industry(
            "orbital_nanoprecision_processing_chamber", "hpca", 3, GTORecipeTypes.MICROGRAVITY_NANOFABRICATION_RECIPES);
    public static final MachineEntry<MultiblockMachineDefinition> DRONES = industry(
            "space_drone_dock", "large_miner", 0, GTORecipeTypes.SPACE_DEBRIS_COLLECTION_RECIPES);
    public static final MachineEntry<MultiblockMachineDefinition> BIO = industry(
            "space_bio_research_module", "large_chemical_reactor", 5, GTORecipeTypes.BIOCHEMICAL_REACTION_RECIPES,
            GTORecipeTypes.INCUBATOR_RECIPES, GTORecipeTypes.BIO_RESEARCH_RECIPES);
    public static final MachineEntry<MultiblockMachineDefinition> PRINTER = industry(
            "space_3d_printer", "assembly_line", 3, GTORecipeTypes.THREE_DIMENSIONAL_PRINTER_RECIPES);

    private static MachineEntry<MultiblockMachineDefinition> industry(String id, String overlay, int tanks,
                                                                     GTRecipeTypeEntry... types) {
        boolean smelting = types[0] == GTORecipeTypes.SPACE_SMELTING_RECIPES;
        var builder = smelting ? MachineRegisterUtils.multiblock(id, null, OrbitalSmelter::new)
                : MachineRegisterUtils.multiblock(id, null, OrbitalMachine::new);
        if (id.equals("space_3d_printer")) builder.tips(GTOMachineTooltipsA.space3DPrinterTooltips);
        if (smelting) builder.tips(Tips.bonus(Component.translatable("gtceu.machine.electric_blast_furnace.tooltip.2")));
        return builder
                .nonYAxisRotation().recipeTypes(types).block(GTOBlocks.SPACE_STATION_CONTROL_CASING)
                .structure((MultiblockMachineDefinition definition) -> {
                    var shell = blocks(GTOBlocks.SPACE_STATION_CONTROL_CASING.get())
                            .or(abilities(IMPORT_ITEMS).setExactLimit(1))
                            .or(abilities(EXPORT_ITEMS).setExactLimit(1))
                            .or(abilities(INPUT_ENERGY).setExactLimit(1))
                            .or(abilities(INPUT_LASER).setMaxGlobalLimited(1, 0))
                            .or(machines(dev.gtoceum.core.common.data.GTOMachines.SPACE_SHIELD_HATCH).setMaxGlobalLimited(1, 0))
                            .or(machines(dev.gtoceum.core.common.data.GTOMachines.VACUUM_INTERFACE).setMaxGlobalLimited(1, 0));
                    if (types[0] == GTORecipeTypes.BIOCHEMICAL_REACTION_RECIPES) {
                        shell = shell.or(machines(dev.gtoceum.core.common.data.machines.ExResearchMachines
                                .BIOLOGY_DATA_HOLDER.get()).setMaxGlobalLimited(1))
                                .or(abilities(dev.gtoceum.core.api.machine.part.GTOPartAbility.RADIATION_HATCH)
                                        .setMaxGlobalLimited(8));
                    }
                    if (tanks > 0) shell = shell.or(abilities(IMPORT_FLUIDS).setExactLimit(tanks))
                            .or(abilities(EXPORT_FLUIDS).setExactLimit(tanks == 6 ? 2 : 1));
                    return Structure.root(Piece.start(RelativeDirection.RIGHT, RelativeDirection.UP, RelativeDirection.BACK)
                            .aisle("CCC", "C~C", "CCC").aisle("CCC", "CPC", "CCC").aisle("CCC", "CCC", "CCC").build())
                            .symbols(Symbols.create().where('~', controller(definition)).where('C', shell)
                                    .where('P', smelting ? heatingCoils() : blocks(GTOBlocks.SPACE_ELEVATOR_MODULE_BASE.get()))).build();
                })
                .workableCasingRenderer(GTCEu.id("block/casings/solid/machine_casing_clean_stainless_steel"),
                        GTCEu.id("block/multiblock/" + overlay)).register();
    }

    public static final MachineEntry<MultiblockMachineDefinition> RECEIVER = MachineRegisterUtils.multiblock(
            "space_probe_surface_reception", null, ProbeReceiver::new)
            .tips(GTOMachineTooltips.SpaceProbeSurfaceReceptionTooltips)
            .nonYAxisRotation().perfectOverclock().recipeTypes(GTORecipeTypes.SPACE_PROBE_SURFACE_RECEPTION_RECIPES)
            .block(GTOBlocks.NAQUADAH_REINFORCED_PLANT_CASING)
            .structure(definition -> Structure.root(Piece.start(RelativeDirection.RIGHT, RelativeDirection.UP,
                            RelativeDirection.BACK)
                    .aisle("CCC", "C~C", "CCC").aisle("CCC", "CPC", "CCC").aisle("CCC", "CCC", "CCC").build())
                    .symbols(Symbols.create().where('~', controller(definition))
                            .where('P', blocks(GTOBlocks.COSMIC_DETECTION_RECEIVER_MATERIAL_RAY_ABSORBING_ARRAY.get()))
                            .where('C', blocks(GTOBlocks.NAQUADAH_REINFORCED_PLANT_CASING.get())
                                    .or(abilities(IMPORT_ITEMS).setExactLimit(1))
                                    .or(abilities(EXPORT_FLUIDS).setExactLimit(1))
                                    .or(abilities(INPUT_ENERGY).setExactLimit(1))))
                    .build())
            .workableCasingRenderer(GTCEu.id("block/casings/solid/machine_casing_robust_tungstensteel"),
                    GTCEu.id("block/multiblock/research_station")).register();

    public static final MachineEntry<MultiblockMachineDefinition> STARCORE = MachineRegisterUtils.multiblock(
            "planet_core_drilling", null, dev.gtoceum.core.api.mining.MineController::planetary)
            .nonYAxisRotation().recipeTypes(GTRecipeTypes.DUMMY_RECIPES).block(GTOBlocks.MOLECULAR_CASING)
            .structure(definition -> Structure.root(Piece.start(RelativeDirection.RIGHT, RelativeDirection.UP,
                            RelativeDirection.BACK)
                    .aisle("CCC", "C~C", "CCC").aisle("CCC", "CPC", "CCC").aisle("CCC", "CCC", "CCC").build())
                    .symbols(Symbols.create().where('~', controller(definition))
                            .where('P', blocks(GTBlocks.CASING_STEEL_PIPE.get()))
                            .where('C', blocks(GTOBlocks.MOLECULAR_CASING.get())
                                    .or(abilities(IMPORT_ITEMS).setMaxGlobalLimited(1))
                                    .or(abilities(EXPORT_ITEMS).setMinGlobalLimited(1))
                                    .or(abilities(INPUT_ENERGY).setExactLimit(1))))
                    .build())
            .workableCasingRenderer(GTCEu.id("block/casings/solid/machine_casing_robust_tungstensteel"),
                    GTCEu.id("block/multiblock/bedrock_ore_miner")).register();

    private static void station(Part part, ItemLike component, ItemLike output, int circuit) {
        GTORecipeTypes.ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id(part.id))
                .inputItems(GTOBlocks.SPACE_STATION_CONTROL_CASING.asItem(), 4)
                .inputItems(GTMachines.HULL[GTValues.HV].asItem())
                .inputItems(component, 2).circuitMeta(circuit)
                .inputFluids(GTMaterials.SolderingAlloy, 576)
                .outputItems(output).duration(400).EUt(480).save(CoreRecipes.output());
    }

    public static void recipes() {
        ComponentPrinting.recipes();
        industrial("orbital_smelting_facility", GTItems.FIELD_GENERATOR_UV.asItem(), SMELTER.asItem(), 1, 1);
        industrial("orbital_fine_materials_factory", GTItems.ELECTRIC_PISTON_UV.asItem(), FORGE.asItem(), 2, 2);
        industrial("orbital_nanoprecision_processing_chamber", GTItems.EMITTER_UV.asItem(), NANO.asItem(), 3, 2);
        industrial("space_drone_dock", GTItems.CONVEYOR_MODULE_UV.asItem(), DRONES.asItem(), 4, 1);
        industrial("space_bio_research_module", GTItems.ELECTRIC_PUMP_UV.asItem(), BIO.asItem(), 5, 1);
        industrial("space_probe_surface_reception", GTItems.SENSOR_UIV.asItem(), RECEIVER.asItem(), 7, 3);
        industrial("planet_core_drilling", GTItems.ELECTRIC_MOTOR_OpV.asItem(), STARCORE.asItem(), 8, 5);
        GTORecipeTypes.ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("resource_collection_module"))
                .addCondition(new ResearchCondition(ResearchNode.require("space_elevator")))
                .inputItems(GTOBlocks.SPACE_ELEVATOR_MODULE_BASE.asItem(), 4)
                .inputItems(GTMachines.HULL[GTValues.UV].asItem()).inputItems(GTItems.ELECTRIC_PUMP_UV, 4)
                .inputItems(GTItems.CONVEYOR_MODULE_UV, 4).inputFluids(GTMaterials.SolderingAlloy, 2304)
                .outputItems(ElevatorMachines.RESOURCES.asItem()).duration(1200).EUt(491520).save(CoreRecipes.output());
        station(Part.CORE, GTItems.SENSOR_HV.asItem(), CORE.asItem(), 1);
        station(Part.EXPANSION, GTItems.ELECTRIC_MOTOR_HV.asItem(), EXTENSION.asItem(), 2);
        station(Part.DOCK, GTItems.ROBOT_ARM_HV.asItem(), DOCK.asItem(), 3);
        station(Part.ENVIRONMENT, GTItems.ELECTRIC_PUMP_HV.asItem(), ENVIRONMENT.asItem(), 4);
        station(Part.CONNECTOR, GTOBlocks.HIGH_STRENGTH_SPACE_ELEVATOR_CABLE.asItem(), CONNECTOR.asItem(), 5);
        station(Part.LARGE_CORE, CORE.asItem(), LARGE_CORE.asItem(), 6);
        station(Part.GLASS_DOCK, GTOBlocks.TUNGSTEN_BOROSILICATE_GLASS.asItem(), GLASS_DOCK.asItem(), 7);
        station(Part.OBSERVATORY, GLASS_DOCK.asItem(), OBSERVATORY.asItem(), 8);
        GTORecipeTypes.ASSEMBLY_LINE_RECIPES.recipeBuilder(CoreRecipes.id("space_elevator"))
                .addCondition(new ResearchCondition(ResearchNode.require("space_elevator")))
                .inputItems(GTOBlocks.SPACE_ELEVATOR_POWER_CORE.asItem())
                .inputItems(GTOBlocks.SPACE_ELEVATOR_MECHANICAL_CASING.asItem(), 16)
                .inputItems(GTOBlocks.HIGH_STRENGTH_SPACE_ELEVATOR_CABLE.asItem(), 16)
                .inputItems(GTItems.ELECTRIC_MOTOR_UV, 8).inputItems(GTItems.FIELD_GENERATOR_ZPM, 4)
                .inputFluids(GTMaterials.SolderingAlloy, 5760).inputFluids(GTMaterials.Lubricant, 8000)
                .outputItems(ElevatorMachines.ELEVATOR.asItem()).duration(2400).EUt(491520).save(CoreRecipes.output());
        GTORecipeTypes.ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("assembler_module"))
                .addCondition(new ResearchCondition(ResearchNode.require("space_elevator")))
                .inputItems(GTOBlocks.SPACE_ELEVATOR_MODULE_BASE.asItem(), 4)
                .inputItems(GTMachines.HULL[GTValues.UV].asItem()).inputItems(GTItems.ROBOT_ARM_UV, 4)
                .inputItems(GTItems.CONVEYOR_MODULE_UV, 4).inputFluids(GTMaterials.SolderingAlloy, 2304)
                .outputItems(ElevatorMachines.ASSEMBLER.asItem()).duration(1200).EUt(491520).save(CoreRecipes.output());
    }

    private static void industrial(String id, ItemLike part, ItemLike result, int circuit, int tier) {
        var recipe = GTORecipeTypes.ASSEMBLER_MODULE_RECIPES.recipeBuilder(CoreRecipes.id(id))
                .inputItems(GTOBlocks.SPACE_ELEVATOR_MODULE_BASE.asItem(), 4)
                .inputItems(GTOBlocks.SPACE_STATION_CONTROL_CASING.asItem(), 8)
                .inputItems(part, 4).circuitMeta(circuit).inputFluids(GTMaterials.SolderingAlloy, 2304)
                .addData(dev.gtoceum.core.common.data.GTORecipeDataKeys.POWER_MODULE_TIER, tier)
                .outputItems(result).duration(1200).EUt(GTValues.VA[GTValues.UV + tier - 1]);
        if (result == RECEIVER.asItem())
            recipe.addCondition(new ResearchCondition(ResearchNode.require("space_probe_surface_reception")));
        recipe.save(CoreRecipes.output());
    }
}
