// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.chemistry;

import cc.aoii.chemistry.machine.structure.IndustrialPlant;
import cc.aoii.chemistry.machine.structure.PlantLayout;
import cc.aoii.chemistry.machine.structure.ProductionSection;
import cc.aoii.chemistry.recipe.ChemicalProcess;
import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.api.machine.MachineInstanceFactory;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.PartAbility;
import com.gregtechceu.gtceu.api.multiblock.MultiPredicate;
import com.gregtechceu.gtceu.api.multiblock.pattern.BlockPattern;
import com.gregtechceu.gtceu.api.multiblock.pattern.IBlockPattern;
import com.gregtechceu.gtceu.api.registry.registrate.entry.GTRecipeTypeEntry;
import com.gregtechceu.gtceu.api.registry.registrate.entry.MaterialRegistryEntry;
import dev.gtoceum.core.CoreRegistration;
import dev.gtoceum.core.api.machine.part.GTOPartAbility;
import dev.gtoceum.core.api.pattern.*;
import dev.gtoceum.core.api.registry.MultiblockBuilder;
import dev.gtoceum.core.common.data.GTOBlocks;
import dev.gtoceum.core.common.data.GTOMachines;
import dev.gtoceum.core.common.data.GTOMaterials;
import dev.gtoceum.core.common.data.machines.ExResearchMachines;
import dev.gtoceum.core.common.data.machines.MultiBlockA;
import dev.gtoceum.core.common.data.machines.MultiBlockB;
import dev.gtoceum.core.common.data.machines.MultiBlockC;
import dev.gtoceum.core.common.data.machines.MultiBlockG;
import dev.gtoceum.core.common.data.machines.MultiBlockH;
import dev.gtoceum.core.common.machine.multiblock.electric.processing.IndustrialFlotationCellMachine;
import dev.gtoceum.core.common.recipe.CoreChemistry;
import net.minecraft.world.level.block.Block;

import static com.gregtechceu.gtceu.api.multiblock.util.RelativeDirection.*;
import static dev.gtoceum.core.api.pattern.StructureModuleKeys.*;

/** Use the pack's machine registry and its licensed pieces with Chemistry's multiblock definitions. */
public enum CorePlants implements IndustrialPlant.Platform {
    INSTANCE;

    public static <M extends MultiblockControllerMachine> MultiblockBuilder create(
            IndustrialPlant plant, MachineInstanceFactory<M> factory) {
        return new MultiblockBuilder(plant.create(CoreRegistration.REGISTRATE, factory, INSTANCE));
    }

    @Override
    public GTRecipeTypeEntry type(ChemicalProcess process) {
        return CoreChemistry.machine(process);
    }

    @Override
    public IBlockPattern assemble(PlantLayout layout, MultiblockMachineDefinition definition) {
        var root = piece(layout.base);
        var symbols = Symbols.create();
        layout.symbols.forEach(symbols::where);
        var tower = layout.tower;
        if (tower != null) {
            var layer = piece(tower.layer()).portBefore(PortKey.IN).portAfter(PortKey.OUT);
            var top = piece(tower.top()).portBefore(PortKey.IN);
            return Structure.root(root.portAfter(PortKey.OUT).build()).symbols(symbols)
                    .atPort(PortKey.OUT, Slot.tower(layer.build(), top.build(), tower.min(), tower.max())).build();
        }

        var extension = layout.extension;
        if (extension == null) return Structure.root(root.build()).symbols(symbols).build();
        var key = switch (extension.module()) {
            case EVAPORATION -> EVAPORATION_EXTENSION;
            case PETROCHEMICAL_PLANT -> PETROCHEMICAL_PLANT_EXTENSION;
            case FLOTATION -> IndustrialFlotationCellMachine.EXTENSION;
            case CROSS_RECIPE -> CROSS_RECIPE_MODULE;
            case DESULFURIZER -> DESULFURIZER_EXTENSION;
            case LIQUEFACTION_FURNACE -> LIQUEFACTION_FURNACE_EXTENSION;
            case REACTION_FURNACE -> REACTION_FURNACE_EXTENSION;
            case DISSOLVING_TANK -> DISSOLVING_TANK_EXTENSION;
            case CRYSTALLIZATION_CHAMBER -> CRYSTALLIZATION_CHAMBER_EXTENSION;
        };
        boolean side = switch (extension.module()) {
            case EVAPORATION, PETROCHEMICAL_PLANT, FLOTATION -> true;
            default -> false;
        };
        var link = side ? EXT_IN : MODULE_IN;
        var port = side ? EXT_OUT : MODULE_OUT;
        var extra = extension.module() == PlantLayout.Module.FLOTATION
                ? FlotationModule.piece(symbols, definition) : piece(extension.section());
        return Structure.root(root.port(extension.anchor(), port, BACK).build()).symbols(symbols)
                .atPort(port, Slot.optional(extra.port('@', link, FRONT).build(), link).count(key)).build();
    }

    public static BlockPattern section(ProductionSection section, MultiblockMachineDefinition host) {
        var layout = section.layout(host, INSTANCE);
        var root = piece(layout.base).controllerInFrontOf(section.fitting, ProductionSection.HOST);
        var symbols = Symbols.create();
        layout.symbols.forEach(symbols::where);
        return (BlockPattern) Structure.root(root.build()).symbols(symbols).build();
    }

    private static Piece.Builder piece(PlantLayout.Section section) {
        Piece.Builder result;
        if (section.template != null) {
            result = MultiBlockFileReader.piece(section.template);
        } else {
            result = Piece.start(section.columns, section.rows, section.depth);
            section.aisles.forEach(result::aisle);
        }
        if (!section.from.isEmpty()) result.portBehind(section.behind).replace(section.from, section.to);
        return result;
    }

    @Override public MultiPredicate track(MultiPredicate predicate) {
        return GTOPredicates.recordPosition(GTOPredicates.DataKeys.A, predicate);
    }

    @Override public MultiPredicate glass() { return GTOPredicates.glass(); }
    @Override public MultiPredicate light() { return GTOPredicates.light(); }
    @Override public MultiPredicate absBlocks() { return GTOPredicates.absBlocks(); }
    @Override public MultiPredicate integralFramework() { return GTOPredicates.integralFramework(); }
    @Override public MultiPredicate frame(MaterialRegistryEntry material) { return GTOPredicates.frame(material); }

    @Override
    public MultiPredicate autoIOAbilities(MultiblockMachineDefinition definition) {
        return GTOPredicates.autoIOAbilities(definition.getRecipeTypes());
    }

    @Override
    public MultiPredicate autoLaserAbilities(MultiblockMachineDefinition definition) {
        return GTOPredicates.autoLaserAbilities(definition.getRecipeTypes());
    }

    @Override
    public MultiPredicate autoAccelerateAbilities(MultiblockMachineDefinition definition) {
        return GTOPredicates.autoAccelerateAbilities(definition.getRecipeTypes());
    }

    @Override
    public MultiPredicate autoThreadLaserAbilities(MultiblockMachineDefinition definition) {
        return GTOPredicates.autoThreadLaserAbilities(definition.getRecipeTypes());
    }

    @Override
    public MultiPredicate autoGCYMAbilities(MultiblockMachineDefinition definition) {
        return GTOPredicates.autoGCYMAbilities(definition.getRecipeTypes());
    }

    @Override
    public Block casing(Casing key) {
        return switch (key) {
            case ADVANCED_ASSEMBLY_LINE_UNIT -> GTOBlocks.ADVANCED_ASSEMBLY_LINE_UNIT.get();
            case AMPROSIUM_ACTIVE_CASING -> GTOBlocks.AMPROSIUM_ACTIVE_CASING.get();
            case AMPROSIUM_GEARBOX -> GTOBlocks.AMPROSIUM_GEARBOX.get();
            case AMPROSIUM_PIPE_CASING -> GTOBlocks.AMPROSIUM_PIPE_CASING.get();
            case ANTIFREEZE_HEATPROOF_MACHINE_CASING -> GTOBlocks.ANTIFREEZE_HEATPROOF_MACHINE_CASING.get();
            case BIOLOGICAL_MECHANICAL_CASING -> GTOBlocks.BIOLOGICAL_MECHANICAL_CASING.get();
            case COBALT_OXIDE_CERAMIC_STRONG_THERMALLY_CONDUCTIVE_MECHANICAL_BLOCK -> GTOBlocks.COBALT_OXIDE_CERAMIC_STRONG_THERMALLY_CONDUCTIVE_MECHANICAL_BLOCK.get();
            case CONTAINMENT_FIELD_GENERATOR -> GTOBlocks.CONTAINMENT_FIELD_GENERATOR.get();
            case COOLANT_PIPE_CASING -> GTOBlocks.COOLANT_PIPE_CASING.get();
            case DIMENSION_INJECTION_CASING -> GTOBlocks.DIMENSION_INJECTION_CASING.get();
            case ELECTRIC_POWER_TRANSMISSION_CASING -> GTOBlocks.ELECTRIC_POWER_TRANSMISSION_CASING.get();
            case ELECTRON_PERMEABLE_AMPROSIUM_COATED_GLASS -> GTOBlocks.ELECTRON_PERMEABLE_AMPROSIUM_COATED_GLASS.get();
            case ENERGY_CONTROL_CASING_MK2 -> GTOBlocks.ENERGY_CONTROL_CASING_MK2.get();
            case HASTELLOY_N_75_CASING -> GTOBlocks.HASTELLOY_N_75_CASING.get();
            case HASTELLOY_N_75_GEARBOX -> GTOBlocks.HASTELLOY_N_75_GEARBOX.get();
            case HASTELLOY_N_75_PIPE -> GTOBlocks.HASTELLOY_N_75_PIPE.get();
            case HERMETIC_CASING_UEV -> GTOBlocks.HERMETIC_CASING_UEV.get();
            case HIGH_STRENGTH_CONCRETE -> GTOBlocks.HIGH_STRENGTH_CONCRETE.get();
            case HIGH_STRENGTH_SUPPORT_MECHANICAL_CASING -> GTOBlocks.HIGH_STRENGTH_SUPPORT_MECHANICAL_CASING.get();
            case HOLLOW_CASING -> GTOBlocks.HOLLOW_CASING.get();
            case HYPER_MECHANICAL_CASING -> GTOBlocks.HYPER_MECHANICAL_CASING.get();
            case IMPROVED_SUPERCONDUCTOR_COIL -> GTOBlocks.IMPROVED_SUPERCONDUCTOR_COIL.get();
            case INDUSTRIAL_FRAMELESS_GLASS -> GTOBlocks.INDUSTRIAL_FRAMELESS_GLASS.get();
            case INSULATION_TILE_MECHANICAL_BLOCK -> GTOBlocks.INSULATION_TILE_MECHANICAL_BLOCK.get();
            case IRIDIUM_CASING -> GTOBlocks.IRIDIUM_CASING.get();
            case IRIDIUM_PIPE_CASING -> GTOBlocks.IRIDIUM_PIPE_CASING.get();
            case LAFIUM_MECHANICAL_CASING -> GTOBlocks.LAFIUM_MECHANICAL_CASING.get();
            case LASER_CASING -> GTOBlocks.LASER_CASING.get();
            case LOAD_BEARING_STRUCTURAL_STEEL_MECHANICAL_BLOCK -> GTOBlocks.LOAD_BEARING_STRUCTURAL_STEEL_MECHANICAL_BLOCK.get();
            case LOW_TEMPERATURE_FUEL_PIPE_CASING -> GTOBlocks.LOW_TEMPERATURE_FUEL_PIPE_CASING.get();
            case MACHINING_CONTROL_CASING_MK2 -> GTOBlocks.MACHINING_CONTROL_CASING_MK2.get();
            case MACHINING_CONTROL_CASING_MK3 -> GTOBlocks.MACHINING_CONTROL_CASING_MK3.get();
            case MAGTECH_CASING -> GTOBlocks.MAGTECH_CASING.get();
            case MOLECULAR_CASING -> GTOBlocks.MOLECULAR_CASING.get();
            case NAQUADAH_ALLOY_CASING -> GTOBlocks.NAQUADAH_ALLOY_CASING.get();
            case NEUTRONIUM_STABLE_CASING -> GTOBlocks.NEUTRONIUM_STABLE_CASING.get();
            case NON_PHOTONIC_MATTER_EXCLUSION_GLASS -> GTOBlocks.NON_PHOTONIC_MATTER_EXCLUSION_GLASS.get();
            case OMNI_PURPOSE_INFINITY_FUSED_GLASS -> GTOBlocks.OMNI_PURPOSE_INFINITY_FUSED_GLASS.get();
            case OXIDATION_RESISTANT_HASTELLOY_N_MECHANICAL_CASING -> GTOBlocks.OXIDATION_RESISTANT_HASTELLOY_N_MECHANICAL_CASING.get();
            case PIKYONIUM_MACHINE_CASING -> GTOBlocks.PIKYONIUM_MACHINE_CASING.get();
            case PRESSURE_CONTAINMENT_CASING -> GTOBlocks.PRESSURE_CONTAINMENT_CASING.get();
            case PRESSURE_RESISTANT_HOUSING_MECHANICAL_BLOCK -> GTOBlocks.PRESSURE_RESISTANT_HOUSING_MECHANICAL_BLOCK.get();
            case PROCESS_MACHINE_CASING -> GTOBlocks.PROCESS_MACHINE_CASING.get();
            case QUANTUM_GLASS -> GTOBlocks.QUANTUM_GLASS.get();
            case QUARK_EXCLUSION_CASING -> GTOBlocks.QUARK_EXCLUSION_CASING.get();
            case RED_STEEL_CASING -> GTOBlocks.RED_STEEL_CASING.get();
            case RESTRAINT_DEVICE -> GTOBlocks.RESTRAINT_DEVICE.get();
            case SENSOR_PROTECTIVE_COVER_CASING -> GTOBlocks.SENSOR_PROTECTIVE_COVER_CASING.get();
            case SMELTING_CONTROL_CASING -> GTOBlocks.SMELTING_CONTROL_CASING.get();
            case SPACE_ELEVATOR_MECHANICAL_CASING -> GTOBlocks.SPACE_ELEVATOR_MECHANICAL_CASING.get();
            case SPEEDING_PIPE -> GTOBlocks.SPEEDING_PIPE.get();
            case SPS_CASING -> GTOBlocks.SPS_CASING.get();
            case STABLE_BASE_CASING -> GTOBlocks.STABLE_BASE_CASING.get();
            case STAINLESS_STEEL_CORROSION_RESISTANT_CASING -> GTOBlocks.STAINLESS_STEEL_CORROSION_RESISTANT_CASING.get();
            case STRENGTHEN_THE_BASE_BLOCK -> GTOBlocks.STRENGTHEN_THE_BASE_BLOCK.get();
            case STRONTIUM_CARBONATE_CERAMIC_RAY_ABSORBING_MECHANICAL_CUBE -> GTOBlocks.STRONTIUM_CARBONATE_CERAMIC_RAY_ABSORBING_MECHANICAL_CUBE.get();
            case SUPERCRITICAL_TURBINE_CASING -> GTOBlocks.SUPERCRITICAL_TURBINE_CASING.get();
            case THREE_PROOF_COMPUTER_CASING -> GTOBlocks.THREE_PROOF_COMPUTER_CASING.get();
            case TITANIUM_ALLOY_FRAME_INTERNAL -> GTOBlocks.TITANIUM_ALLOY_FRAME_INTERNAL.get();
            case TRANSCENDENTALLY_AMPLIFIED_MAGNETIC_CONFINEMENT_CASING -> GTOBlocks.TRANSCENDENTALLY_AMPLIFIED_MAGNETIC_CONFINEMENT_CASING.get();
            case TUNGSTEN_ALLOY_IMPACT_RESISTANT_MECHANICAL_BLOCK -> GTOBlocks.TUNGSTEN_ALLOY_IMPACT_RESISTANT_MECHANICAL_BLOCK.get();
        };
    }

    @Override
    public MaterialRegistryEntry alloy(Alloy key) {
        return switch (key) {
            case BabbittAlloy -> GTOMaterials.BabbittAlloy;
            case HastelloyN -> GTOMaterials.HastelloyN;
            case Inconel242 -> GTOMaterials.Inconel242;
            case Laurenium -> GTOMaterials.Laurenium;
            case StainlessSteelGC4 -> GTOMaterials.StainlessSteelGC4;
            case StainlessSteelJbk75 -> GTOMaterials.StainlessSteelJbk75;
            case UltraLightweightCompositeSteel -> GTOMaterials.UltraLightweightCompositeSteel;
        };
    }

    @Override
    public MachineDefinition hatch(Hatch key) {
        return switch (key) {
            case CATALYSIS_DATA_HOLDER -> ExResearchMachines.CATALYSIS_DATA_HOLDER.get();
            case DEGASSING_CONTROL_HATCH -> GTOMachines.DEGASSING_CONTROL_HATCH.get();
            case CRACKING_BANK -> MultiBlockA.LARGE_CRACKER.get();
            case PYROLYSIS_SECTION -> MultiBlockC.CRACKER_HUB.get();
            case WASHING_SECTION -> MultiBlockB.MEGA_BATH_TANK.get();
            case DIGESTION_LID -> MultiBlockB.DIGESTION_TANK.get();
            case LEACHING_MANIFOLD -> MultiBlockH.DISSOLUTION_CORE.get();
            case DRYING_TRAYS -> MultiBlockB.MEGA_VACUUM_DRYING_FURNACE.get();
            case VIBRATION_UNIT -> MultiBlockB.MOLECULAR_OSCILLATION_DEHYDRATOR.get();
            case FLOTATION_AERATOR -> MultiBlockH.GIANT_FLOTATION_TANK.get();
            case RARE_EARTH_CASCADE -> MultiBlockA.ADVANCED_RARE_EARTH_CENTRIFUGAL.get();
            case PRECISION_COOLING -> MultiBlockG.LARGE_CRYSTALLIZATION_CHAMBER.get();
            case VACUUM_INTERFACE -> GTOMachines.VACUUM_INTERFACE.get();
            case ENERGY_DATA_HOLDER -> ExResearchMachines.ENERGY_DATA_HOLDER.get();
            case HEAT_HATCH -> GTOMachines.HEAT_HATCH.get();
            case HEAT_SENSOR -> GTOMachines.HEAT_SENSOR.get();
            case LENS_HOUSING -> GTOMachines.LENS_HOUSING.get();
            case LENS_INDICATOR_HATCH -> GTOMachines.LENS_INDICATOR_HATCH.get();
            case MACHINE_ACCESS_LINK -> GTOMachines.MACHINE_ACCESS_LINK.get();
            case PH_SENSOR -> GTOMachines.PH_SENSOR.get();
        };
    }

    @Override
    public PartAbility ability(Ability key) {
        return switch (key) {
            case ACCELERATE_HATCH -> GTOPartAbility.ACCELERATE_HATCH;
            case HEAT_CONDUCTION -> GTOPartAbility.HEAT_CONDUCTION;
            case OVERCLOCK_HATCH -> GTOPartAbility.OVERCLOCK_HATCH;
            case RADIATION_HATCH -> GTOPartAbility.RADIATION_HATCH;
            case STEAM_EXPORT_FLUIDS -> GTOPartAbility.STEAM_EXPORT_FLUIDS;
            case STEAM_IMPORT_FLUIDS -> GTOPartAbility.STEAM_IMPORT_FLUIDS;
            case THREAD_HATCH -> GTOPartAbility.THREAD_HATCH;
        };
    }
}
