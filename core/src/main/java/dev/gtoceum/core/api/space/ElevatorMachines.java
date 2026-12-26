// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 66e57625.
// Source: src/main/java/com/gtocore/common/data/machines/MultiBlockD.java and the Space Elevator pattern.
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: compact NeoForge structures with side-mounted modules and GregTech Modern hatches.
package dev.gtoceum.core.api.space;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.registry.registrate.entry.MachineEntry;
import com.gregtechceu.gtceu.api.multiblock.util.RelativeDirection;

import com.gregtechceu.gtceu.common.data.GTRecipeModifiers;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import dev.gtoceum.core.common.data.translation.GTOMachineStories;
import dev.gtoceum.core.common.data.translation.GTOMachineTooltipsA;
import dev.gtoceum.core.api.pattern.Piece;
import dev.gtoceum.core.api.pattern.GTOPredicates;
import dev.gtoceum.core.common.block.BlockMap;
import dev.gtoceum.core.common.data.GTORecipeDataKeys;
import dev.gtoceum.core.api.pattern.Structure;
import dev.gtoceum.core.api.pattern.Symbols;

import dev.gtoceum.core.common.data.GTOBlocks;
import dev.gtoceum.core.common.data.GTORecipeTypes;

import static com.gregtechceu.gtceu.api.machine.multiblock.PartAbility.INPUT_ENERGY;
import static com.gregtechceu.gtceu.api.machine.multiblock.PartAbility.IMPORT_ITEMS;
import static com.gregtechceu.gtceu.api.machine.multiblock.PartAbility.IMPORT_FLUIDS;
import static com.gregtechceu.gtceu.api.machine.multiblock.PartAbility.EXPORT_ITEMS;
import static com.gregtechceu.gtceu.api.multiblock.Predicates.abilities;
import static com.gregtechceu.gtceu.api.multiblock.Predicates.blocks;
import static com.gregtechceu.gtceu.api.multiblock.Predicates.controller;
import static dev.gtoceum.core.api.registry.MachineRegisterUtils.multiblock;

/** Space elevator controller and its tier-8 drive assembler module. */
public final class ElevatorMachines {
    private ElevatorMachines() {}

    public static final MachineEntry<MultiblockMachineDefinition> ELEVATOR = elevator("space_elevator", "Space Elevator", false);
    public static final MachineEntry<MultiblockMachineDefinition> SUPER = elevator("road_of_heaven", "Road of Heaven", true);

    private static MachineEntry<MultiblockMachineDefinition> elevator(String id, String title, boolean mega) {
        return multiblock(id, title, info -> new SpaceElevatorMachine(info, mega))
            .tips(mega ? GTOMachineStories.RoadOfHeavenTooltips : GTOMachineStories.SpaceElevatorTooltips)
            .nonYAxisRotation()
            .recipeTypes(GTRecipeTypes.DUMMY_RECIPES)
            .block(GTOBlocks.SPACE_ELEVATOR_MECHANICAL_CASING)
            .structure(definition -> Structure.root(Piece.start(RelativeDirection.RIGHT, RelativeDirection.UP,
                            RelativeDirection.BACK)
                    .aisle("CCC", "C~C", "CCC")
                    .aisle("CBC", "BDB", "CBC")
                    .aisle("CCC", "CFC", "CCC").build())
                    .symbols(Symbols.create()
                            .where('~', controller(definition))
                            .where('B', blocks(GTOBlocks.SPACE_ELEVATOR_INTERNAL_SUPPORT.get()))
                            .where('C', blocks(GTOBlocks.SPACE_ELEVATOR_MECHANICAL_CASING.get())
                                    .or(abilities(IMPORT_ITEMS).setExactLimit(1))
                                    .or(abilities(INPUT_ENERGY).setExactLimit(1)))
                            .where('D', GTOPredicates.tierBlock(BlockMap.SEPMMAP, GTORecipeDataKeys.POWER_MODULE_TIER))
                            .where('F', blocks(GTOBlocks.SPACE_ELEVATOR_MODULE_BASE.get())))
                    .build())
            .workableCasingRenderer(GTCEu.id("block/casings/solid/machine_casing_robust_tungstensteel"),
                    GTCEu.id("block/multiblock/assembly_line"))
            .effect(mega ? "great_elevator" : "elevator")
            .register();
    }

    public static final MachineEntry<MultiblockMachineDefinition> ASSEMBLER = assembler("assembler_module", "Space Elevator Assembler", false);
    public static final MachineEntry<MultiblockMachineDefinition> MEGA_ASSEMBLER = assembler("mega_se_assembler", "Mega Space Elevator Assembler", true);
    public static final MachineEntry<MultiblockMachineDefinition> MEGA_LINE =
            assembler("mega_se_assembly_line", "Mega Space Elevator Assembly Line", true);

    private static MachineEntry<MultiblockMachineDefinition> assembler(String id, String title, boolean mega) {
        boolean line = id.equals("mega_se_assembly_line");
        return multiblock(id, title, info -> new ElevatorModuleMachine(info, mega, line))
            .nonYAxisRotation()
            .recipeTypes(line ? GTORecipeTypes.ASSEMBLY_LINE_RECIPES : GTORecipeTypes.ASSEMBLER_MODULE_RECIPES)
            .block(GTOBlocks.SPACE_ELEVATOR_MECHANICAL_CASING)
            .structure(definition -> Structure.root(Piece.start(RelativeDirection.RIGHT, RelativeDirection.UP,
                            RelativeDirection.BACK)
                    .aisle("CCC", "C~C", "CCC")
                    .aisle("CIC", "IFI", "CIC")
                    .aisle(line ? "CDC" : "CCC", "COC", "CCC").build())
                    .symbols(Symbols.create()
                            .where('~', controller(definition))
                            .where('D', abilities(com.gregtechceu.gtceu.api.machine.multiblock.PartAbility.DATA_ACCESS))
                            .where('C', blocks(GTOBlocks.SPACE_ELEVATOR_MECHANICAL_CASING.get())
                                    .or(abilities(IMPORT_ITEMS).setExactLimit(1))
                                    .or(abilities(INPUT_ENERGY).setExactLimit(1)))
                            .where('I', abilities(IMPORT_FLUIDS))
                            .where('O', abilities(EXPORT_ITEMS))
                            .where('F', blocks(GTOBlocks.SPACE_ELEVATOR_MODULE_BASE.get())))
                    .build())
            .workableCasingRenderer(GTCEu.id("block/casings/solid/machine_casing_stable_titanium"),
                    GTCEu.id("block/multiblock/gcym/large_assembler"))
            .register();
    }

    public static final MachineEntry<MultiblockMachineDefinition> RESOURCES = resources("resource_collection_module", "Space Elevator Resource Collection Module", false);
    public static final MachineEntry<MultiblockMachineDefinition> MEGA_RESOURCES = resources("mega_se_mining", "Mega Space Elevator Resource Module", true);

    private static MachineEntry<MultiblockMachineDefinition> resources(String id, String title, boolean mega) {
        return multiblock(id, title, info -> new ElevatorModuleMachine(info, mega))
            .nonYAxisRotation()
            .recipeTypes(GTORecipeTypes.MINER_MODULE_RECIPES, GTORecipeTypes.DRILLING_MODULE_RECIPES)
            // Sub-tick overclocking can multiply a shipment even with the normal parallel limit set to one.
            .overclock((machine, recipe) -> (recipe.recipeType == GTORecipeTypes.MINER_MODULE_RECIPES.get() ?
                    GTRecipeModifiers.OC_NON_PERFECT : GTRecipeModifiers.OC_NON_PERFECT_SUBTICK).getModifier(machine, recipe))
            .block(GTOBlocks.SPACE_ELEVATOR_MECHANICAL_CASING)
            .structure(definition -> Structure.root(Piece.start(RelativeDirection.RIGHT, RelativeDirection.UP,
                            RelativeDirection.BACK)
                    .aisle("CCC", "C~C", "CCC")
                    .aisle("CIC", "CFC", "COC")
                    .aisle("CCC", "CCC", "CCC").build())
                    .symbols(Symbols.create().where('~', controller(definition))
                            .where('C', blocks(GTOBlocks.SPACE_ELEVATOR_MECHANICAL_CASING.get())
                                    .or(abilities(IMPORT_ITEMS).setExactLimit(1))
                                    .or(abilities(EXPORT_ITEMS).setExactLimit(1))
                                    .or(abilities(INPUT_ENERGY).setExactLimit(1)))
                            .where('I', abilities(IMPORT_FLUIDS))
                            .where('O', abilities(com.gregtechceu.gtceu.api.machine.multiblock.PartAbility.EXPORT_FLUIDS))
                            .where('F', blocks(GTOBlocks.SPACE_ELEVATOR_MODULE_BASE.get())))
                    .build())
            .workableCasingRenderer(GTCEu.id("block/casings/solid/machine_casing_stable_titanium"),
                    GTCEu.id("block/multiblock/large_miner"))
            .register();
    }

    public static final MachineEntry<MultiblockMachineDefinition> DATA = multiblock(
            "engineered_data_module", "Space Elevator Interstellar Engineering Module", EngineeringModule::new)
            .tips(GTOMachineTooltipsA.SpaceElevatorEngineeringDataModule)
            .nonYAxisRotation().recipeTypes(GTRecipeTypes.DUMMY_RECIPES)
            .block(GTOBlocks.SPACE_ELEVATOR_MECHANICAL_CASING)
            .structure(definition -> Structure.root(Piece.start(RelativeDirection.RIGHT, RelativeDirection.UP,
                            RelativeDirection.BACK)
                    .aisle("CCC", "C~C", "CCC").aisle("CCC", "CFC", "CCC").aisle("CCC", "CHC", "CCC").build())
                    .symbols(Symbols.create().where('~', controller(definition))
                            .where('C', blocks(GTOBlocks.SPACE_ELEVATOR_MECHANICAL_CASING.get()))
                            .where('F', blocks(GTOBlocks.SPACE_ELEVATOR_MODULE_BASE.get()))
                            .where('H', blocks(dev.gtoceum.core.common.data.machines.ExResearchMachines
                                    .INTERSTELLAR_ENGINEERING_DATA_HOLDER.get().getBlock())))
                    .build())
            .workableCasingRenderer(GTCEu.id("block/casings/solid/machine_casing_stable_titanium"),
                    GTCEu.id("block/multiblock/data_bank")).register();

    public static void init() {}
}
