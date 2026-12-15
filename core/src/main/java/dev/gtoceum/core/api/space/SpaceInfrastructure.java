// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.space;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.multiblock.util.RelativeDirection;
import com.gregtechceu.gtceu.api.registry.registrate.entry.MachineEntry;
import com.gregtechceu.gtceu.common.data.*;
import dev.gtoceum.core.api.pattern.Piece;
import dev.gtoceum.core.api.pattern.Structure;
import dev.gtoceum.core.api.pattern.Symbols;
import dev.gtoceum.core.api.recipe.CoreRecipes;
import dev.gtoceum.core.api.registry.MachineRegisterUtils;
import dev.gtoceum.core.common.data.GTOBlocks;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import net.minecraft.world.level.ItemLike;

import static com.gregtechceu.gtceu.api.machine.multiblock.PartAbility.*;
import static com.gregtechceu.gtceu.api.multiblock.Predicates.*;

public final class SpaceInfrastructure {
    private SpaceInfrastructure() {}
    public static void init() {}

    public enum Part {
        CORE("space_station"), EXPANSION("space_station_extension_module"),
        DOCK("space_station_docking_module"), ENVIRONMENT("space_station_environmental_maintenance_module"),
        CONNECTOR("space_elevator_connector_module");

        public final String id;
        Part(String id) { this.id = id; }
    }

    private static MachineEntry<MachineDefinition> module(Part part, String overlay) {
        return MachineRegisterUtils.machine(part.id, null, info -> new StationNode(info, part))
                .tier(GTValues.HV).nonYAxisRotation().recipeType(GTORecipeTypes.DUMMY_RECIPES)
                .workableTieredHullRenderer(GTCEu.id("block/machines/" + overlay)).register();
    }

    public static final MachineEntry<MachineDefinition> CORE = module(Part.CORE, "assembler");
    public static final MachineEntry<MachineDefinition> EXTENSION = module(Part.EXPANSION, "packer");
    public static final MachineEntry<MachineDefinition> DOCK = module(Part.DOCK, "item_collector");
    public static final MachineEntry<MachineDefinition> ENVIRONMENT = module(Part.ENVIRONMENT, "air_scrubber");
    public static final MachineEntry<MachineDefinition> CONNECTOR = module(Part.CONNECTOR, "wiremill");

    public static final MachineEntry<MultiblockMachineDefinition> COLLECTOR = MachineRegisterUtils.multiblock(
            "planetary_gas_collector", null, OrbitalCollector::new)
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

    private static void station(Part part, ItemLike component, ItemLike output, int circuit) {
        GTORecipeTypes.ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id(part.id))
                .inputItems(GTOBlocks.SPACE_STATION_CONTROL_CASING.asItem(), 4)
                .inputItems(GTMachines.HULL[GTValues.HV].asItem())
                .inputItems(component, 2).circuitMeta(circuit)
                .inputFluids(GTMaterials.SolderingAlloy, 576)
                .outputItems(output).duration(400).EUt(480).save(CoreRecipes.output());
    }

    public static void recipes() {
        station(Part.CORE, GTItems.SENSOR_HV.asItem(), CORE.asItem(), 1);
        station(Part.EXPANSION, GTItems.ELECTRIC_MOTOR_HV.asItem(), EXTENSION.asItem(), 2);
        station(Part.DOCK, GTItems.ROBOT_ARM_HV.asItem(), DOCK.asItem(), 3);
        station(Part.ENVIRONMENT, GTItems.ELECTRIC_PUMP_HV.asItem(), ENVIRONMENT.asItem(), 4);
        station(Part.CONNECTOR, GTOBlocks.HIGH_STRENGTH_SPACE_ELEVATOR_CABLE.asItem(), CONNECTOR.asItem(), 5);
        GTORecipeTypes.ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("planetary_gas_collector"))
                .inputItems(DOCK.asItem()).inputItems(GTItems.ELECTRIC_PUMP_IV, 4).inputItems(GTItems.SENSOR_IV, 2)
                .inputFluids(GTMaterials.SolderingAlloy, 1152).outputItems(COLLECTOR.asItem())
                .duration(600).EUt(30720).save(CoreRecipes.output());
        GTORecipeTypes.ASSEMBLY_LINE_RECIPES.recipeBuilder(CoreRecipes.id("space_elevator"))
                .inputItems(GTOBlocks.SPACE_ELEVATOR_POWER_CORE.asItem())
                .inputItems(GTOBlocks.SPACE_ELEVATOR_MECHANICAL_CASING.asItem(), 16)
                .inputItems(GTOBlocks.HIGH_STRENGTH_SPACE_ELEVATOR_CABLE.asItem(), 16)
                .inputItems(GTItems.ELECTRIC_MOTOR_UV, 8).inputItems(GTItems.FIELD_GENERATOR_ZPM, 4)
                .inputFluids(GTMaterials.SolderingAlloy, 5760).inputFluids(GTMaterials.Lubricant, 8000)
                .outputItems(ElevatorMachines.ELEVATOR.asItem()).duration(2400).EUt(491520).save(CoreRecipes.output());
        GTORecipeTypes.ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("assembler_module"))
                .inputItems(GTOBlocks.SPACE_ELEVATOR_MODULE_BASE.asItem(), 4)
                .inputItems(GTMachines.HULL[GTValues.UV].asItem()).inputItems(GTItems.ROBOT_ARM_UV, 4)
                .inputItems(GTItems.CONVEYOR_MODULE_UV, 4).inputFluids(GTMaterials.SolderingAlloy, 2304)
                .outputItems(ElevatorMachines.ASSEMBLER.asItem()).duration(1200).EUt(491520).save(CoreRecipes.output());
    }
}
