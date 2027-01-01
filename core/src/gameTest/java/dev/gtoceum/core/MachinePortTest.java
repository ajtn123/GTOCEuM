// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import dev.gtoceum.core.api.recipe.CoreRecipes;
import dev.gtoceum.core.api.machine.multiblock.ProductionModifiers;

import com.gregtechceu.gtceu.api.GTCEuAPI;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.machine.multiblock.CleanroomType;
import com.gregtechceu.gtceu.common.machine.trait.CleanroomProviderTrait;
import com.gregtechceu.gtceu.common.recipe.condition.CleanroomCondition;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.registry.registrate.entry.MaterialRegistryEntry;
import com.gregtechceu.gtceu.api.capability.recipe.IRecipeHandler;
import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.SimpleTieredMachine;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.machines.GTResearchMachines;
import com.gregtechceu.gtceu.common.blockentity.OpticalPipeBlockEntity;
import com.gregtechceu.gtceu.common.machine.multiblock.electric.research.HPCAMachine;
import com.gregtechceu.gtceu.api.fluids.store.FluidStorageKeys;
import com.gregtechceu.gtceu.api.machine.multiblock.PartAbility;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableComputationContainer;
import dev.gtoceum.core.common.block.BlockMap;
import dev.gtoceum.core.common.machine.multiblock.part.research.computer.ComputationalDataHolderMachine;
import dev.gtoceum.core.api.research.DataCrystal;
import dev.gtoceum.core.api.research.ResearchNode;
import cc.aoii.chemistry.electrochemistry.*;
import dev.gtoceum.core.common.machine.multiblock.electric.ElectrochemicalMachine;
import dev.gtoceum.core.common.machine.multiblock.electric.ElectrochemicalWorkstation;
import dev.gtoceum.core.common.machine.multiblock.generator.FlowFuelCellGenerator;
import dev.gtoceum.core.common.machine.multiblock.generator.ChemicalEnergyDevourerMachine;
import cc.aoii.chemistry.fluid.ChemicalPhases;
import cc.aoii.chemistry.machine.SemipermeableMembraneHatch;
import dev.gtoceum.core.common.machine.multiblock.part.ProgrammableHatchPartMachine;
import dev.gtoceum.core.api.research.ResearchTemplate;
import dev.gtoceum.core.common.machine.electric.DataExportMachine;
import com.gregtechceu.gtceu.common.data.machines.GTMultiMachines;
import com.gregtechceu.gtceu.common.machine.multiblock.electric.AssemblyLineMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.DataAccessHatchMachine;
import dev.gtoceum.core.api.research.ResearchPoints;
import dev.gtoceum.core.api.research.ResearchQueue;
import dev.gtoceum.core.api.research.ResearchTag;
import dev.gtoceum.core.api.research.TeamResearch;
import dev.gtoceum.core.api.research.scanning.CrystalScanner;
import dev.gtoceum.core.api.research.scanning.DataScanningManager;
import dev.gtoceum.core.common.data.machines.AnalysisMachines;
import dev.gtoceum.core.common.data.machines.ExResearchMachines;
import dev.gtoceum.core.common.machine.multiblock.part.research.ResearchHolderMachine;
import dev.gtoceum.core.common.machine.multiblock.part.research.SimpleResearchTagPartMachine;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import dev.gtoceum.core.common.machine.multiblock.electric.research.DataCenter;
import dev.gtoceum.core.common.machine.multiblock.electric.research.ScanningStationMachine;
import dev.gtoceum.core.common.recipe.condition.ResearchCondition;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.api.multiblock.pattern.BlockPattern;
import com.gregtechceu.gtceu.api.multiblock.util.AbstractStructureHelper;
import com.gregtechceu.gtceu.api.multiblock.util.BlockInfo;
import com.gregtechceu.gtceu.api.mui.MultiblockSchemaInfo;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.GTRecipeModifiers;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import com.gregtechceu.gtceu.common.data.item.GTDataComponents;
import com.gregtechceu.gtceu.utils.ResearchManager;
import dev.gtoceum.core.common.machine.multiblock.part.research.AdvancedDataAccessHatch;
import com.gregtechceu.gtceu.data.recipe.CustomTags;
import com.gregtechceu.gtceu.common.item.behavior.TurbineRotorBehaviour;
import com.gregtechceu.gtceu.common.machine.multiblock.part.LaserHatchPartMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.RotorHolderPartMachine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.registries.RegisterEvent;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import dev.gtoceum.core.api.machine.multiblock.IParallelMachine;
import dev.gtoceum.core.api.machine.multiblock.ITierCasingMachine;
import dev.gtoceum.core.api.machine.multiblock.TierCasingCrossRecipeMultiblockMachine;
import dev.gtoceum.core.common.data.GTOMachines;
import dev.gtoceum.core.api.space.OrbitalComputing;
import dev.gtoceum.core.common.data.GTORecipeDataKeys;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import dev.gtoceum.core.common.data.machines.MultiBlockA;
import dev.gtoceum.core.common.data.machines.GeneratorMultiblock;
import dev.gtoceum.core.common.data.machines.MultiBlockB;
import dev.gtoceum.core.common.data.machines.MultiBlockH;
import dev.gtoceum.core.common.data.machines.MultiBlockC;
import dev.gtoceum.core.common.data.machines.MultiBlockD;
import dev.gtoceum.core.common.data.machines.MultiBlockI;
import dev.gtoceum.core.common.machine.multiblock.electric.DissolvingTankMachine;
import dev.gtoceum.core.common.machine.multiblock.electric.bioengineering.BiologicalExtractionMachine;
import dev.gtoceum.core.common.data.machines.MultiBlockF;
import dev.gtoceum.core.common.block.CleanroomFilterType;
import dev.gtoceum.core.common.data.GTOBlocks;
import dev.gtoceum.core.common.machine.multiblock.electric.GreenhouseMachine;
import dev.gtoceum.core.common.data.GTOItems;
import dev.gtoceum.core.common.data.GTOMaterials;
import dev.gtoceum.core.common.data.GTOCleanroomTypes;
import dev.gtoceum.core.common.machine.multiblock.part.maintenance.ACMHatchPartMachine;
import cc.aoii.chemistry.machine.CatalystHatchPartMachine;
import dev.gtoceum.core.common.machine.multiblock.part.IndicatorHatchPartMachine;
import dev.gtoceum.core.common.machine.multiblock.part.NeutronAcceleratorPartMachine;
import dev.gtoceum.core.common.machine.multiblock.part.SensorPartMachine;
import dev.gtoceum.core.common.machine.multiblock.part.BallHatchPartMachine;
import dev.gtoceum.core.common.machine.multiblock.electric.IsaMillMachine;
import dev.gtoceum.core.common.machine.multiblock.electric.processing.ColdIceFreezerMachine;
import dev.gtoceum.core.common.machine.multiblock.electric.smelter.BlazeBlastFurnaceMachine;
import dev.gtoceum.core.common.machine.multiblock.noenergy.LargeCokeOvenMachine;
import dev.gtoceum.core.common.machine.multiblock.noenergy.ThermalPowerPumpMachine;
import dev.gtoceum.core.common.machine.multiblock.noenergy.AlgaeFarmMachine;
import dev.gtoceum.core.common.machine.multiblock.water.ClarifierPurificationUnitMachine;
import dev.gtoceum.core.common.machine.multiblock.water.FlocculationPurificationUnitMachine;
import dev.gtoceum.core.common.machine.multiblock.water.ExtremeTemperatureFluctuationPurificationUnitMachine;
import dev.gtoceum.core.common.machine.multiblock.water.HighEnergyLaserPurificationUnitMachine;
import dev.gtoceum.core.common.machine.multiblock.water.ResidualDecontaminantDegasserPurificationUnitMachine;
import dev.gtoceum.core.common.machine.multiblock.water.OzonationPurificationUnitMachine;
import dev.gtoceum.core.common.machine.multiblock.water.WaterPurificationPlantMachine;
import dev.gtoceum.core.common.machine.multiblock.water.WaterPurificationUnitMachine;
import dev.gtoceum.core.common.machine.multiblock.storage.LargeSteamStorageTank;
import dev.gtoceum.core.common.data.machines.MultiBlockG;
import dev.gtoceum.core.common.machine.multiblock.storage.WirelessEnergySubstationMachine;
import dev.gtoceum.core.common.wireless.energy.WirelessEnergyHatch;
import dev.gtoceum.core.common.wireless.energy.WirelessGrid;
import dev.gtoceum.core.common.machine.multiblock.noenergy.HarmonyMachine;
import dev.gtoceum.core.common.wireless.energy.WirelessReceivers;
import com.gregtechceu.gtceu.common.machine.multiblock.part.FluidHatchPartMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.ItemBusPartMachine;
import dev.gtoceum.core.common.machine.multiblock.part.CreativeRadiationHatch;
import dev.gtoceum.core.common.machine.multiblock.part.RadiationHatchPartMachine;
import dev.gtoceum.core.common.machine.multiblock.electric.bioengineering.IncubatorMachine;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import dev.gtoceum.core.common.machine.multiblock.noenergy.NeutronActivatorMachine;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import dev.gtoceum.core.api.data.tag.GTOTagPrefix;
import dev.gtoceum.core.common.machine.multiblock.part.maintenance.CCMHatchPartMachine;
import dev.gtoceum.core.common.machine.multiblock.part.maintenance.CGCHatchPartMachine;
import dev.gtoceum.core.common.machine.multiblock.part.maintenance.CMHatchPartMachine;
import dev.gtoceum.core.common.machine.multiblock.part.maintenance.CVCHatchPartMachine;
import dev.gtoceum.core.common.machine.electric.VacuumPumpMachine;
import dev.gtoceum.core.common.machine.multiblock.part.maintenance.GravityHatchPartMachine;
import dev.gtoceum.core.common.machine.multiblock.part.maintenance.VacuumHatchPartMachine;
import dev.gtoceum.core.common.recipe.condition.GravityCondition;
import dev.gtoceum.core.common.recipe.condition.VacuumCondition;
import dev.gtoceum.core.common.machine.multiblock.electric.BedrockDrillingRigMachine;
import dev.gtoceum.core.common.machine.multiblock.electric.MoltenCoreMachine;
import dev.gtoceum.core.common.machine.multiblock.electric.assembly.ComponentAssemblerMachine;
import dev.gtoceum.core.common.machine.multiblock.electric.assembly.PrecisionAssemblerMachine;
import dev.gtoceum.core.common.machine.multiblock.electric.nano.NanoPhagocytosisPlantMachine;
import dev.gtoceum.core.common.machine.multiblock.electric.nano.NanitesIntegratedMachine;
import dev.gtoceum.core.common.machine.multiblock.generator.CombustionEngineMachine;
import dev.gtoceum.core.common.machine.multiblock.generator.TurbineMachine;
import dev.gtoceum.core.common.machine.multiblock.part.LargeSteamHatchPartMachine;
import dev.gtoceum.core.common.machine.multiblock.part.SteamFluidHatchPartMachine;
import dev.gtoceum.core.common.machine.multiblock.part.SteamVentHatchMachine;
import dev.gtoceum.core.common.machine.multiblock.part.voiding.VoidOutputBusPartMachine;

import io.netty.buffer.Unpooled;
import it.unimi.dsi.fastutil.ints.Int2IntArrayMap;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.neoforged.neoforge.network.connection.ConnectionType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine.DEFAULT_STRUCTURE;

/** GameTests for the machines ported from GTOCore. */
@EventBusSubscriber(modid = GtoceumCore.ID)
public final class MachinePortTest {

    /** The multiblocks the converter keeps at GTOCore c63ceb70; docs/generated/left-out-machines.md lists the rest. */
    private static final int MIN_PORTED_MULTIBLOCKS = 161;
    /** The single-block machines the converter keeps at GTOCore c63ceb70, one per tier. */
    private static final int MIN_PORTED_SINGLE_BLOCKS = 626;

    private MachinePortTest() {}

    @SubscribeEvent
    public static void register(RegisterEvent event) {
        event.register(Registries.TEST_FUNCTION, tests -> {
            tests.register(Identifier.fromNamespaceAndPath(GtoceumCore.ID, "gto_machines"),
                    MachinePortTest::checkMachines);
            tests.register(Identifier.fromNamespaceAndPath(GtoceumCore.ID, "gto_multiblock_forms"),
                    MachinePortTest::checkMultiblockForms);
            tests.register(Identifier.fromNamespaceAndPath(GtoceumCore.ID, "gto_single_block_machines"),
                    MachinePortTest::checkSingleBlockMachines);
            tests.register(Identifier.fromNamespaceAndPath(GtoceumCore.ID, "gto_steam_multiblock_forms"),
                    MachinePortTest::checkSteamMultiblockForms);
            tests.register(Identifier.fromNamespaceAndPath(GtoceumCore.ID, "gto_multiblock_parts"),
                    MachinePortTest::checkMultiblockParts);
            tests.register(Identifier.fromNamespaceAndPath(GtoceumCore.ID, "gto_tier_casing_forms"),
                    MachinePortTest::checkTierCasingForms);
            tests.register(Identifier.fromNamespaceAndPath(GtoceumCore.ID, "gto_turbines"),
                    MachinePortTest::checkTurbines);
            tests.register(Identifier.fromNamespaceAndPath(GtoceumCore.ID, "gto_precision_assembler"),
                    MachinePortTest::checkPrecisionAssembler);
            tests.register(Identifier.fromNamespaceAndPath(GtoceumCore.ID, "gto_component_assembler"),
                    MachinePortTest::checkComponentAssembler);
            tests.register(Identifier.fromNamespaceAndPath(GtoceumCore.ID, "gto_module_locks"),
                    MachinePortTest::checkModuleLocks);
            tests.register(Identifier.fromNamespaceAndPath(GtoceumCore.ID, "gto_vacuum_and_gravity"),
                    MachinePortTest::checkVacuumAndGravity);
            tests.register(Identifier.fromNamespaceAndPath(GtoceumCore.ID, "gto_law_cleanroom"),
                    MachinePortTest::checkLawCleanroom);
            tests.register(Identifier.fromNamespaceAndPath(GtoceumCore.ID, "gto_configurable_maintenance"),
                    MachinePortTest::checkConfigurableMaintenance);
            tests.register(Identifier.fromNamespaceAndPath(GtoceumCore.ID, "gto_catalysts"),
                    MachinePortTest::checkCatalysts);
            tests.register(Identifier.fromNamespaceAndPath(GtoceumCore.ID, "gto_circuits_and_chances"),
                    MachinePortTest::checkCircuitsAndChances);
            tests.register(Identifier.fromNamespaceAndPath(GtoceumCore.ID, "gto_neutron_activator"),
                    MachinePortTest::checkNeutronActivator);
            tests.register(Identifier.fromNamespaceAndPath(GtoceumCore.ID, "gto_radiation"),
                    MachinePortTest::checkRadiation);
            tests.register(Identifier.fromNamespaceAndPath(GtoceumCore.ID, "gto_isa_mill"),
                    MachinePortTest::checkIsaMill);
            tests.register(Identifier.fromNamespaceAndPath(GtoceumCore.ID, "gto_blaze_blast_furnace"),
                    MachinePortTest::checkBlazeBlastFurnace);
            tests.register(Identifier.fromNamespaceAndPath(GtoceumCore.ID, "gto_large_coke_oven_and_steam_tank"),
                    MachinePortTest::checkLargeCokeOvenAndSteamTank);
            tests.register(Identifier.fromNamespaceAndPath(GtoceumCore.ID, "gto_cold_ice_freezer"),
                    MachinePortTest::checkColdIceFreezer);
            tests.register(Identifier.fromNamespaceAndPath(GtoceumCore.ID, "gto_thermal_power_pump"),
                    MachinePortTest::checkThermalPowerPump);
            tests.register(Identifier.fromNamespaceAndPath(GtoceumCore.ID, "gto_electric_pumps"),
                    WaterSupplyTest::check);
            tests.register(Identifier.fromNamespaceAndPath(GtoceumCore.ID, "gto_algae_farm"),
                    MachinePortTest::checkAlgaeFarm);
            tests.register(Identifier.fromNamespaceAndPath(GtoceumCore.ID, "gto_greenhouse"),
                    MachinePortTest::checkGreenhouse);
            tests.register(Identifier.fromNamespaceAndPath(GtoceumCore.ID, "gto_processing_tanks"),
                    MachinePortTest::checkProcessingTanks);
            tests.register(GtoceumCore.id("gto_line_cracker_hub"),
                    dev.gtoceum.core.api.pattern.ProductionLinesTest::hub);
            tests.register(GtoceumCore.id("gto_line_washing_section"),
                    dev.gtoceum.core.api.pattern.ProductionLinesTest::washing);
            tests.register(GtoceumCore.id("gto_membrane_bath"), SpecialChemistryTest::bath);
            tests.register(GtoceumCore.id("gto_catalyst_power"), CatalystPowerTest::run);
            tests.register(Identifier.fromNamespaceAndPath(GtoceumCore.ID, "gto_pigment_mixer"),
                    MachinePortTest::checkPigmentMixer);
            tests.register(GtoceumCore.id("gto_harmony_bulk"), HarmonyBulkTest::run);
            tests.register(Identifier.fromNamespaceAndPath(GtoceumCore.ID, "gto_harmony"),
                    MachinePortTest::checkHarmony);
            tests.register(Identifier.fromNamespaceAndPath(GtoceumCore.ID, "gto_water_purification"),
                    MachinePortTest::checkWaterPurification);
            tests.register(Identifier.fromNamespaceAndPath(GtoceumCore.ID, "gto_water_purification_upper"),
                    MachinePortTest::checkUpperPurificationUnits);
            tests.register(GtoceumCore.id("gto_water_purification_boost"), MachinePortTest::checkPurificationBoost);
            tests.register(Identifier.fromNamespaceAndPath(GtoceumCore.ID, "gto_coil_temperature"),
                    MachinePortTest::checkCoilTemperature);
            tests.register(Identifier.fromNamespaceAndPath(GtoceumCore.ID, "gto_brick_kiln"),
                    MachinePortTest::checkBrickKiln);
            tests.register(GtoceumCore.id("gto_wireless_energy"), MachinePortTest::checkWirelessEnergy);
            tests.register(GtoceumCore.id("gto_me_power"), WirelessRoutingTest::ports);
            tests.register(GtoceumCore.id("gto_portable_cells"), PortableCellTest::check);
            tests.register(GtoceumCore.id("gto_research"), MachinePortTest::checkResearch);
            tests.register(GtoceumCore.id("gto_automated_scanning"), MachinePortTest::checkAutomatedScanning);
            tests.register(GtoceumCore.id("gto_supercomputing"), MachinePortTest::checkSupercomputing);
            tests.register(GtoceumCore.id("gto_void_extraction"), MachinePortTest::checkVoidExtraction);
            tests.register(GtoceumCore.id("gto_reactors"), MachinePortTest::checkReactors);
            tests.register(GtoceumCore.id("gto_plant_extensions"), MachinePortTest::checkPlantExtensions);
            tests.register(GtoceumCore.id("gto_infinite_drilling"), MachinePortTest::checkDrilling);
            tests.register(GtoceumCore.id("gto_drones"), MachinePortTest::checkDrones);
            tests.register(GtoceumCore.id("gto_heat_exchange"), MachinePortTest::checkExchange);
            tests.register(GtoceumCore.id("gto_craft_hatch"), dev.gtoceum.core.ae.AssemblerTest::hatch);
            tests.register(GtoceumCore.id("gto_utility_covers"), UtilityCoverTest::check);
            tests.register(GtoceumCore.id("gto_equipment_storage"), EquipmentStorageTest::check);
            tests.register(GtoceumCore.id("gto_utility_machines"), UtilityMachinesTest::check);
            tests.register(GtoceumCore.id("gto_production_recovery"), ProductionRecoveryTest::check);
            tests.register(GtoceumCore.id("gto_bio_oscillation"), OscillationTest::check);
            tests.register(GtoceumCore.id("gto_mob_processing"), MobProcessingTest::check);
            tests.register(GtoceumCore.id("gto_platform_deployment"), PlatformTest::check);
            tests.register(GtoceumCore.id("gto_me_connector"), dev.gtoceum.core.ae.AssemblerTest::connector);
            tests.register(GtoceumCore.id("gto_molecular_factory"), dev.gtoceum.core.ae.AssemblerTest::factory);
            tests.register(GtoceumCore.id("gto_electrochemistry"), MachinePortTest::checkElectrochemistry);
            tests.register(GtoceumCore.id("gto_electrochemical_workstation"), MachinePortTest::checkWorkstation);
            tests.register(GtoceumCore.id("gto_programmable_inputs"), MachinePortTest::checkProgrammableInputs);
            tests.register(GtoceumCore.id("gto_space_progression"), dev.gtoceum.core.api.space.SpaceProgressionTest::check);
            tests.register(GtoceumCore.id("gto_satellite_center"), dev.gtoceum.core.api.space.SatelliteCenterTest::check);
            tests.register(GtoceumCore.id("gto_elevator"), dev.gtoceum.core.api.space.ElevatorTest::check);
            tests.register(GtoceumCore.id("gto_dyson"), dev.gtoceum.core.api.space.DysonTest::check);
            tests.register(GtoceumCore.id("gto_optical_grid"), dev.gtoceum.core.api.space.OpticalGridTest::check);
            tests.register(GtoceumCore.id("gto_flow_fuel_cell"), MachinePortTest::checkFlowFuelCell);
            tests.register(GtoceumCore.id("gto_chemical_energy_devourer"), MachinePortTest::checkChemicalGenerator);
            tests.register(GtoceumCore.id("gto_research_queue"), MachinePortTest::checkResearchQueue);
            tests.register(GtoceumCore.id("gto_research_branches"), MachinePortTest::checkResearchBranches);
            tests.register(GtoceumCore.id("gto_research_export"), MachinePortTest::checkResearchExport);
            tests.register(GtoceumCore.id("gto_storage_research"), StorageResearchTest::check);
            tests.register(GtoceumCore.id("gto_thermal_research"), ThermalResearchTest::check);
            tests.register(GtoceumCore.id("gto_me_vault"), VaultTest::check);
            tests.register(GtoceumCore.id("gto_threaded_wiremill"), WiremillTest::check);
            tests.register(GtoceumCore.id("gto_optional_structure"), MachinePortTest::checkOptionalStructure);
            tests.register(GtoceumCore.id("gto_pattern_helpers"),
                    dev.gtoceum.core.api.pattern.PatternHelpersTest::check);
            tests.register(GtoceumCore.id("gto_plant_throughput"),
                    dev.gtoceum.core.api.pattern.ChemistryLoadTest::check);
            tests.register(GtoceumCore.id("gto_chamber_products"),
                    dev.gtoceum.core.api.pattern.ChamberProductsTest::check);
            tests.register(GtoceumCore.id("gto_plant_recovery"),
                    dev.gtoceum.core.api.pattern.PlantRecoveryTest::check);
            tests.register(GtoceumCore.id("gto_chamber_acceptance"),
                    dev.gtoceum.core.api.pattern.ChamberAcceptanceTest::check);
            tests.register(GtoceumCore.id("gto_chamber_links"),
                    dev.gtoceum.core.api.pattern.FactoryLines::checkChamberLinks);
            tests.register(GtoceumCore.id("gto_flotation_drying"),
                    dev.gtoceum.core.api.pattern.FactoryLines::checkFlotationDrying);
            tests.register(GtoceumCore.id("gto_vibration_drying"),
                    dev.gtoceum.core.api.pattern.FactoryLines::checkVibrationDrying);
            tests.register(GtoceumCore.id("gto_rare_earth_cascade"),
                    dev.gtoceum.core.api.pattern.FactoryLines::checkRareEarths);
            tests.register(GtoceumCore.id("gto_crystal_cooling"),
                    dev.gtoceum.core.api.pattern.FactoryLines::checkCrystalCooling);
            tests.register(GtoceumCore.id("gto_heat_recovery"),
                    dev.gtoceum.core.api.pattern.FactoryLines::checkHeatRecovery);
            tests.register(GtoceumCore.id("gto_refinery_banks"),
                    dev.gtoceum.core.api.pattern.FactoryLines::checkRefineryBanks);
            tests.register(GtoceumCore.id("gto_steam_piston_hammer"),
                    dev.gtoceum.core.api.pattern.SteamPistonHammerTest::check);
            tests.register(GtoceumCore.id("gto_block_conversion"), MachinePortTest::checkConversion);
            tests.register(GtoceumCore.id("gto_optical_samples"), OpticalSamplingTest::check);
            tests.register(GtoceumCore.id("gto_max_production"), MaxProductionTest::check);
            tests.register(GtoceumCore.id("gto_nanite_module"), NaniteModuleTest::check);
            tests.register(GtoceumCore.id("gto_swarm_tiers"), MachinePortTest::checkSwarmTiers);
            tests.register(GtoceumCore.id("gto_advanced_fusion"), AdvancedControllerTest::fusion);
            tests.register(GtoceumCore.id("gto_neutron_vortex"), AdvancedControllerTest::check);
            tests.register(GtoceumCore.id("gto_forestry_and_parts"), ForestryAndPartsTest::check);
            tests.register(GtoceumCore.id("gto_industrial_machines"), IndustrialMachineTest::check);
            tests.register(GtoceumCore.id("gto_high_fusion"), MachinePortTest::checkHighFusion);
            tests.register(GtoceumCore.id("gto_primitive_hatch"), MachinePortTest::checkPrimitiveHatch);
            tests.register(GtoceumCore.id("gto_irradiation"), MachinePortTest::checkIrradiation);
            tests.register(GtoceumCore.id("gto_fishing_ground"), MachinePortTest::checkFishingGround);
            tests.register(GtoceumCore.id("gto_stellar_forge"), MachinePortTest::checkStellarForge);
            tests.register(GtoceumCore.id("gto_plasma_forge"), MachinePortTest::checkPlasmaForge);
            tests.register(GtoceumCore.id("gto_processing_array"), ArrayTest::check);
            tests.register(GtoceumCore.id("gto_drawing_tower"), MachinePortTest::checkDrawingTower);
            tests.register(GtoceumCore.id("gto_research_yield"), MachinePortTest::checkResearchYield);
            tests.register(GtoceumCore.id("gto_energy_sampling"), MachinePortTest::checkEnergySampling);
            tests.register(Identifier.fromNamespaceAndPath(GtoceumCore.ID, "gto_combustion_engine_intake"),
                    MachinePortTest::checkCombustionEngineIntake);
        });
    }

    /** Every ported multiblock registers, and its structure builds from GTOCore's pattern. */
    private static void checkMachines(GameTestHelper helper) {
        List<MultiblockMachineDefinition> multiblocks = GTRegistries.MACHINES.stream()
                .filter(definition -> definition.getId().getNamespace().equals(GtoceumCore.ID))
                .filter(MultiblockMachineDefinition.class::isInstance)
                .map(MultiblockMachineDefinition.class::cast)
                .toList();
        helper.assertTrue(multiblocks.size() >= MIN_PORTED_MULTIBLOCKS,
                "Expected at least " + MIN_PORTED_MULTIBLOCKS + " ported multiblocks, found " + multiblocks.size());
        List<String> broken = new ArrayList<>();
        for (var definition : multiblocks) {
            try {
                var pattern = definition.getStructurePatterns().get(DEFAULT_STRUCTURE);
                if (pattern == null || pattern.get() == null) broken.add(definition.getId() + ": no pattern");
            } catch (RuntimeException e) {
                broken.add(definition.getId() + ": " + e);
            }
        }
        helper.assertTrue(broken.isEmpty(), "Patterns that do not build: " + broken);
        helper.succeed();
    }

    /**
     * The Evaporation Plant, a plain GTOCore multiblock, forms from the blocks its own pattern previews, and takes its
     * parallel from the stand-in for GTOLib's electric multiblock.
     */
    private static void checkMultiblockForms(GameTestHelper helper) {
        var controller = form(helper, MultiBlockA.EVAPORATION_PLANT.get());
        helper.assertTrue(controller.isFormed(), "The Evaporation Plant must form from its previewed blocks");
        helper.assertFalse(controller.getParts().isEmpty(), "The formed Evaporation Plant must have parts");
        helper.assertTrue(controller instanceof IParallelMachine parallel && parallel.getParallelLimit() == 1,
                "Without a Parallel Hatch the Evaporation Plant runs one recipe at a time");
        helper.succeed();
    }

    /** A steam multiblock forms with the Steam Vent Hatch its structure requires. */
    private static void checkSteamMultiblockForms(GameTestHelper helper) {
        var controller = form(helper, MultiBlockA.STEAM_PRESSOR.get());
        helper.assertTrue(controller.isFormed(), "The Steam Compressor must form from its previewed blocks");
        helper.assertTrue(controller.getParts().stream().anyMatch(SteamVentHatchMachine.class::isInstance),
                "The formed Steam Compressor must have its Steam Vent Hatch");
        helper.succeed();
    }

    /**
     * The single-block machines register: simple machines with their recipe types, GTOCore's higher-amperage laser
     * hatches, and the large steam hatch that takes only steam.
     */
    private static void checkSingleBlockMachines(GameTestHelper helper) {
        long singleBlocks = GTRegistries.MACHINES.stream()
                .filter(definition -> definition.getId().getNamespace().equals(GtoceumCore.ID))
                .filter(definition -> !(definition instanceof MultiblockMachineDefinition))
                .count();
        helper.assertTrue(singleBlocks >= MIN_PORTED_SINGLE_BLOCKS,
                "Expected at least " + MIN_PORTED_SINGLE_BLOCKS + " ported single-block machines, found " + singleBlocks);
        helper.assertTrue(GTOMachines.ARC_GENERATOR[GTValues.LV].get().getRecipeTypes()[0] ==
                GTORecipeTypes.ARC_GENERATOR_RECIPES.get(), "The LV Arc Generator must run arc generator recipes");

        BlockPos laserPos = new BlockPos(1, 2, 1);
        helper.setBlock(laserPos, GTOMachines.LASER_INPUT_HATCH_16384[GTValues.IV].get().getBlock());
        helper.assertTrue(MetaMachine.getMachine(helper.getLevel(), helper.absolutePos(laserPos))
                instanceof LaserHatchPartMachine, "The IV 16384A laser target hatch must place");

        BlockPos steamPos = new BlockPos(2, 2, 1);
        helper.setBlock(steamPos, GTOMachines.LARGE_STEAM_HATCH.get().getBlock());
        var hatch = (LargeSteamHatchPartMachine) MetaMachine.getMachine(helper.getLevel(),
                helper.absolutePos(steamPos));
        helper.assertTrue(hatch != null, "The Large Steam Input Hatch must place");
        helper.assertTrue(FluidTransfers.fill(hatch.tank, GTMaterials.Steam.getFluid(1000), true) == 1000,
                "The Large Steam Input Hatch must take steam");
        helper.assertTrue(FluidTransfers.fill(hatch.tank, new FluidStack(Fluids.WATER, 1000), true) == 0,
                "The Large Steam Input Hatch must not take water");
        helper.succeed();
    }

    /**
     * GTOCore's multiblock parts: the void output bus deletes the outputs it takes and passes on its priority, the
     * filtered void buses take their kinds of filter, the EV input hatch drains its finite supply, and a screwdriver's
     * swap turns a steam fluid input hatch into the output hatch with its fluid.
     */
    @SuppressWarnings("unchecked")
    private static void checkMultiblockParts(GameTestHelper helper) {
        for (int tier = GTValues.UHV; tier <= GTValues.MAX; tier++) {
            var definition = dev.gtoceum.core.common.data.AdvancedParallelHatches.HATCH[tier].get();
            var position = new BlockPos(1, 2, 1);
            helper.setBlock(position, definition.getBlock());
            var hatch = (com.gregtechceu.gtceu.common.machine.multiblock.part.ParallelHatchPartMachine)
                    MetaMachine.getMachine(helper.getLevel(), helper.absolutePos(position));
            int limit = 1 << (2 * (tier - GTValues.EV));
            helper.assertTrue(hatch.getCurrentParallel() == limit, "Native parallel capacity at tier " + tier);
            hatch.setCurrentParallel(Integer.MAX_VALUE);
            helper.assertTrue(hatch.getCurrentParallel() == limit, "Clamp upper parallel bound");
            hatch.setCurrentParallel(0);
            helper.assertTrue(hatch.getCurrentParallel() == 1, "Clamp lower parallel bound");
            var recipes = helper.getLevel().getServer().getRecipeManager();
            var crafting = recipes.byKey(ResourceKey.create(Registries.RECIPE,
                    GtoceumCore.id("shaped/parallel_hatch_mk" + (tier - GTValues.EV)))).orElseThrow();
            var thread = recipes.byKey(ResourceKey.create(Registries.RECIPE,
                    GtoceumCore.id("shaped/" + GTValues.VNL[tier] + "_thread_hatch"))).orElseThrow();
            helper.assertTrue(((com.gregtechceu.gtceu.core.mixins.ShapedRecipeAccessor) crafting.value())
                    .getResult().create().is(definition.asItem()) &&
                    ((net.minecraft.world.item.crafting.ShapedRecipe) thread.value()).getIngredients().stream()
                            .anyMatch(i -> i.isPresent() && i.get().test(definition.asStack())),
                    "Matching parallel and thread hatch tiers");
        }
        BlockPos busPos = new BlockPos(1, 2, 1);
        helper.setBlock(busPos, GTOMachines.VOID_OUTPUT_BUS.get().getBlock());
        var bus = (VoidOutputBusPartMachine) MetaMachine.getMachine(helper.getLevel(), helper.absolutePos(busPos));
        helper.assertTrue(bus != null, "The Void Output Bus must place");
        var handler = (IRecipeHandler<SizedIngredient>) bus.getRecipeHandlers().get(0).getHandlerMap()
                .get(ItemRecipeCapability.CAP).get(0);
        var outputs = new ArrayList<>(List.of(new SizedIngredient(Ingredient.of(Items.DIAMOND), 64)));
        helper.assertTrue(handler.handleRecipeInner(IO.OUT, null, outputs, false).isEmpty(),
                "The Void Output Bus must take every output");
        bus.setPriority(-5);
        helper.assertTrue(handler.getPriority() == -5, "The Void Output Bus must pass on its output priority");

        BlockPos filterPos = new BlockPos(2, 2, 1);
        helper.setBlock(filterPos, GTOMachines.TAG_FILTER_VOID_OUTPUT_BUS.get().getBlock());
        var tagBus = (VoidOutputBusPartMachine) MetaMachine.getMachine(helper.getLevel(),
                helper.absolutePos(filterPos));
        helper.assertTrue(tagBus.getFilterHandler().canInsertFilterItem(GTItems.TAG_FILTER.asStack()),
                "The Tag Filter Void Output Bus must take an item tag filter");
        helper.assertFalse(tagBus.getFilterHandler().canInsertFilterItem(GTItems.ITEM_FILTER.asStack()),
                "The Tag Filter Void Output Bus must not take an item filter");
        helper.assertFalse(bus.getFilterHandler().canInsertFilterItem(GTItems.ITEM_FILTER.asStack()),
                "The unfiltered Void Output Bus must not take a filter");

        BlockPos waterPos = new BlockPos(3, 2, 1);
        for (var id : java.util.List.of("gtceu:reservoir_hatch", "gtceu:infinite_water_cover",
                "gtoceum_core:infinite_water_hatch")) {
            helper.assertTrue(!net.minecraft.core.registries.BuiltInRegistries.ITEM.containsKey(
                    net.minecraft.resources.Identifier.parse(id)), id + " must be absent");
        }
        helper.setBlock(waterPos, GTMachines.FLUID_IMPORT_HATCH[GTValues.EV].get().getBlock());
        var water = (FluidHatchPartMachine) MetaMachine.getMachine(helper.getLevel(), helper.absolutePos(waterPos));
        var supply = new FluidStack(Fluids.WATER, 129_000);
        helper.assertTrue(FluidTransfers.fill(water.tank, supply) == 128_000
                && water.tank.drainInternal(supply, false).getAmount() == 128_000
                && water.tank.drainInternal(supply, false).isEmpty(),
                "EV input must supply only the water inserted");

        BlockPos steamPos = new BlockPos(4, 2, 1);
        helper.setBlock(steamPos, GTOMachines.STEAM_FLUID_INPUT_HATCH.get().getBlock());
        var steam = (SteamFluidHatchPartMachine) MetaMachine.getMachine(helper.getLevel(),
                helper.absolutePos(steamPos));
        helper.assertTrue(FluidTransfers.fill(steam.tank, new FluidStack(Fluids.WATER, 1000)) == 1000,
                "The Steam Fluid Input Hatch must take water");
        helper.assertTrue(steam.swapIO(), "The Steam Fluid Input Hatch must swap");
        var swapped = MetaMachine.getMachine(helper.getLevel(), helper.absolutePos(steamPos));
        helper.assertTrue(swapped != null && swapped.getDefinition() == GTOMachines.STEAM_FLUID_OUTPUT_HATCH.get(),
                "The swap must make a Steam Fluid Output Hatch");
        helper.assertTrue(((SteamFluidHatchPartMachine) swapped).tank.getFluidInTank(0).getAmount() == 1000,
                "The swapped hatch must keep the fluid");
        helper.succeed();
    }

    /**
     * A tier-casing multiblock reads its glass tier when it forms, and a glass-tiered machine's parallel is 4 to the
     * power of that tier.
     */
    private static void checkTierCasingForms(GameTestHelper helper) {
        var controller = form(helper, MultiBlockC.PHYSICAL_VAPOR_DEPOSITION.get());
        helper.assertTrue(controller.isFormed(), "The Physical Vapor Deposition must form from its previewed blocks");
        var tiered = (ITierCasingMachine) controller;
        int tier = tiered.getCasingTier(GTORecipeDataKeys.GLASS_TIER);
        helper.assertTrue(tier >= 1, "The formed Physical Vapor Deposition must read its glass tier, read " + tier);
        helper.assertTrue(TierCasingCrossRecipeMultiblockMachine.glassParallel(tiered) == 1L << (2 * tier),
                "The glass parallel must be 4 to the power of the glass tier");
        helper.succeed();
    }

    /**
     * The Rocket Large Turbine forms with a rotor holder of its tier, makes 2.5 times its tier's voltage times the
     * rotor's power, and three times that in high speed mode. The mega turbines use the mega turbine class.
     */
    private static void checkTurbines(GameTestHelper helper) {
        var controller = form(helper, GeneratorMultiblock.ROCKET_LARGE_TURBINE.get());
        if (!controller.isFormed()) faceRotorHoldersOutward(helper, controller);
        helper.assertTrue(controller.isFormed(), "The Rocket Large Turbine must form with an outward rotor holder");
        var turbine = (TurbineMachine) controller;
        helper.assertFalse(turbine.isMega(), "The Rocket Large Turbine is not a mega turbine");
        helper.assertTrue(turbine.getOverclockVoltage() == 0, "Without a rotor the turbine makes no power");

        var holder = controller.getParts().stream().filter(RotorHolderPartMachine.class::isInstance)
                .map(RotorHolderPartMachine.class::cast).findFirst().orElseThrow();
        helper.assertTrue(holder.getTier() >= GTValues.EV, "The rotor holder must be of the turbine's tier");
        var rotor = GTItems.TURBINE_ROTOR.asStack();
        TurbineRotorBehaviour.getBehaviour(rotor).setPartMaterial(rotor, GTMaterials.Titanium.get());
        holder.setRotorStack(rotor);
        long expected = (long) (GTValues.V[GTValues.EV] * 2.5 * holder.getTotalPower() / 100.0);
        helper.assertTrue(expected > 0 && turbine.getOverclockVoltage() == expected,
                "Expected " + expected + " EU/t at most, got " + turbine.getOverclockVoltage());
        turbine.setHighSpeedMode(true);
        long highSpeed = (long) (GTValues.V[GTValues.EV] * 2.5 * holder.getTotalPower() / 100.0 *
                TurbineMachine.highSpeedOutputMultiplier());
        helper.assertTrue(turbine.getOverclockVoltage() == highSpeed,
                "Expected " + highSpeed + " EU/t at most in high speed mode, got " + turbine.getOverclockVoltage());

        BlockPos megaPos = new BlockPos(1, 2, 1);
        helper.setBlock(megaPos, GeneratorMultiblock.STEAM_MEGA_TURBINE.get().getBlock());
        helper.assertTrue(MetaMachine.getMachine(helper.getLevel(), helper.absolutePos(megaPos)) instanceof
                TurbineMachine.MegaTurbine mega && mega.isMega(), "The Steam Mega Turbine must be a mega turbine");
        helper.succeed();
    }

    /**
     * GregTech Modern 8's predicates cannot turn a previewed rotor holder, so the test turns each one until the
     * structure forms.
     */
    public static void faceRotorHoldersOutward(GameTestHelper helper, MultiblockControllerMachine controller) {
        BlockPos center = controller.getBlockPos();
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-4, -4, -4), center.offset(4, 4, 4))) {
            if (!(MetaMachine.getMachine(helper.getLevel(), pos) instanceof RotorHolderPartMachine holder)) continue;
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                holder.setFrontFacing(direction);
                controller.checkAndFormStructure();
                if (controller.isFormed()) return;
            }
        }
    }

    /**
     * The Large Semi-Fluid Generator's intakes fill its tank with the air the gas collector makes in its dimension.
     */
    private static void checkCombustionEngineIntake(GameTestHelper helper) {
        var controller = form(helper, GeneratorMultiblock.LARGE_SEMI_FLUID_GENERATOR.get());
        helper.assertTrue(controller.isFormed(), "The Large Semi-Fluid Generator must form from its previewed blocks");
        var engine = (CombustionEngineMachine) controller;
        helper.assertFalse(engine.isIntakeObstructed(), "Nothing stands in front of the intakes");
        helper.succeedWhen(() -> helper.assertTrue(
                engine.getAirTank().getFluidInTank(0).is(GTMaterials.Air.get().getFluid()),
                "The intakes must take in the overworld's air"));
    }

    /**
     * The Precision Assembler's glass sets its parallel limit, 4 to the power of the glass tier, and its machine
     * casings cap its voltage tier (ULV casings are tier 0).
     */
    private static void checkPrecisionAssembler(GameTestHelper helper) {
        var controller = form(helper, MultiBlockA.PRECISION_ASSEMBLER.get());
        helper.assertTrue(controller.isFormed(), "The Precision Assembler must form from its previewed blocks");
        var assembler = (PrecisionAssemblerMachine) controller;
        int glass = assembler.getCasingTier(GTORecipeDataKeys.GLASS_TIER);
        int casing = assembler.getCasingTier(GTORecipeDataKeys.MACHINE_CASING_TIER);
        // The preview places the lowest machine casing, ULV, which is tier 0
        helper.assertTrue(glass >= 1, "The Precision Assembler must read its glass tier, read " + glass);
        helper.assertTrue(assembler.getParallelLimit() == 1L << (2 * glass),
                "Expected a parallel limit of " + (1L << (2 * glass)) + ", got " + assembler.getParallelLimit());
        helper.assertTrue(assembler.getTier() <= casing,
                "The voltage tier " + assembler.getTier() + " must not pass the casing tier " + casing);
        helper.succeed();
    }

    /** Without the assembly module, the Component Assembler's casing tier is capped at IV. */
    private static void checkComponentAssembler(GameTestHelper helper) {
        var controller = form(helper, MultiBlockC.COMPONENT_ASSEMBLER.get());
        helper.assertTrue(controller.isFormed(), "The Component Assembler must form from its previewed blocks");
        var assembler = (ComponentAssemblerMachine) controller;
        int read = assembler.getCasingTier(GTORecipeDataKeys.COMPONENT_ASSEMBLY_CASING_TIER);
        helper.assertTrue(read >= 1, "The Component Assembler must read its casing tier");
        helper.assertTrue(assembler.getEffectiveCasingTier() == Math.min(GTValues.IV, read),
                "The casing tier must be capped at IV, got " + assembler.getEffectiveCasingTier());
        helper.succeed();
    }

    /**
     * The Molten Core and the Nano Phagocytosis Plant run only their base recipe type without their modules, and the
     * Bedrock Drilling Rig needs bedrock nine blocks below its controller.
     */
    private static void checkModuleLocks(GameTestHelper helper) {
        var booster = ChemicalHelper.get(GTOTagPrefix.NANITES.get(), GTMaterials.Iron.get(), 64);
        helper.assertTrue(NanitesIntegratedMachine.preservationChance(booster, GTValues.LuV) == 0 &&
                NanitesIntegratedMachine.preservationChance(booster, GTValues.ZPM) == 64, "Iron requires ZPM");
        var recipes = helper.getLevel().recipeAccess().recipeMap().byType(
                GTORecipeTypes.NANITES_INTEGRATED_PROCESSING_CENTER_RECIPES.get());
        var sample = recipes.stream().map(holder -> (GTRecipe) holder.value())
                .filter(r -> r.data.getIntOr("module", 0) == 3 && r.getOutputContents(ItemRecipeCapability.CAP).size() > 1)
                .findFirst().orElseThrow();
        var saved = NanitesIntegratedMachine.preserveNanites(sample);
        var cap = ItemRecipeCapability.CAP;
        helper.assertTrue(saved != sample && saved.getInputContents(cap).getFirst().chance() == 0 &&
                sample.getInputContents(cap).getFirst().chance() != 0 &&
                saved.getOutputContents(cap).size() + 1 == sample.getOutputContents(cap).size(),
                "Preservation requires the nanites and removes only waste from a private copy");
        for (var def : List.of(MultiBlockC.NANITES_INTEGRATED_PROCESSING_CENTER.get(),
                MultiBlockC.POLYMER_TWISTING_MODULE.get(), MultiBlockC.BIOENGINEERING_MODULE.get(),
                MultiBlockC.ORE_EXTRACTION_MODULE.get(), MultiBlockC.MAGICA_MODULE.get())) {
            var pos = new BlockPos(5, 2, 5);
            helper.setBlock(pos, def.getBlock());
            var machine = (com.gregtechceu.gtceu.api.machine.multiblock.WorkableMultiblockMachine)
                    MetaMachine.getMachine(helper.getLevel(), helper.absolutePos(pos));
            helper.assertTrue(machine.doModifyRecipe(sample) == null, "Disconnected controller " + def.getId());
        }
        for (var def : List.of(MultiBlockA.MOLTEN_CORE.get(), MultiBlockC.COMPONENT_ASSEMBLER.get(),
                MultiBlockA.INDUSTRIAL_FLOTATION_CELL.get(),
                MultiBlockD.COLD_ICE_FREEZER.get(), MultiBlockB.NANO_PHAGOCYTOSIS_PLANT.get()))
            helper.assertTrue(def.getStructurePatterns().get(DEFAULT_STRUCTURE).get() instanceof
                    dev.gtoceum.core.api.pattern.OptionalPattern, "Missing optional shape for " + def.getId());
        BlockPos corePos = new BlockPos(1, 2, 1);
        helper.setBlock(corePos, MultiBlockA.MOLTEN_CORE.get().getBlock());
        var core = (MoltenCoreMachine) MetaMachine.getMachine(helper.getLevel(), helper.absolutePos(corePos));
        helper.assertTrue(core.recipeTypeAvailable(GTORecipeTypes.FLUID_HEATER_RECIPES.get()),
                "The Molten Core always runs fluid heater recipes");
        helper.assertFalse(core.recipeTypeAvailable(GTORecipeTypes.DISTILLERY_RECIPES.get()),
                "The Molten Core needs its distillery chamber for distillery recipes");

        BlockPos plantPos = new BlockPos(3, 2, 1);
        helper.setBlock(plantPos, MultiBlockB.NANO_PHAGOCYTOSIS_PLANT.get().getBlock());
        var plant = (NanoPhagocytosisPlantMachine) MetaMachine.getMachine(helper.getLevel(),
                helper.absolutePos(plantPos));
        helper.assertTrue(plant.recipeTypeAvailable(GTORecipeTypes.MACERATOR_RECIPES.get()),
                "The Nano Phagocytosis Plant always runs macerator recipes");
        helper.assertFalse(plant.recipeTypeAvailable(GTORecipeTypes.ISA_MILL_RECIPES.get()),
                "The Nano Phagocytosis Plant needs its grinding module for Isa mill recipes");

        // High enough that the block nine below it is inside the test world
        BlockPos rigPos = new BlockPos(1, 12, 3);
        helper.setBlock(rigPos, MultiBlockD.BEDROCK_DRILLING_RIG.get().getBlock());
        var rig = (BedrockDrillingRigMachine) MetaMachine.getMachine(helper.getLevel(), helper.absolutePos(rigPos));
        var level = helper.getLevel();
        BlockPos bedrock = rig.bedrockPos();
        var previous = level.getBlockState(bedrock);
        level.setBlockAndUpdate(bedrock, Blocks.STONE.defaultBlockState());
        helper.assertFalse(rig.hasBedrock(), "Without bedrock below, the rig cannot drill");
        level.setBlockAndUpdate(bedrock, Blocks.BEDROCK.defaultBlockState());
        helper.assertTrue(rig.hasBedrock(), "The rig drills the bedrock nine blocks below its controller");
        level.setBlockAndUpdate(bedrock, previous);
        helper.setBlock(rigPos, Blocks.AIR);
        helper.succeed();
    }

    /**
     * GTOCore's vacuum and gravity recipes load with their conditions. A vacuum hatch beside a machine gives it vacuum
     * tier 4, and the gravity hatch switches between zero and strong gravity.
     */
    private static void checkVacuumAndGravity(GameTestHelper helper) {
        var recipes = helper.getLevel().getServer().getRecipeManager();
        var vacuumRecipe = (GTRecipe) recipes.byKey(ResourceKey.create(Registries.RECIPE,
                GtoceumCore.id("autoclave/ender_crystal"))).orElseThrow().value();
        helper.assertTrue(vacuumRecipe.conditions.stream().anyMatch(c -> c instanceof VacuumCondition v &&
                v.getTier() == 4), "The ender crystal recipe must need vacuum tier 4");
        var gravityRecipe = (GTRecipe) recipes.byKey(ResourceKey.create(Registries.RECIPE,
                GtoceumCore.id("autoclave/unstable_star"))).orElseThrow().value();
        helper.assertTrue(gravityRecipe.conditions.stream().anyMatch(c -> c instanceof GravityCondition g &&
                g.isZero()), "The unstable star recipe must need zero gravity");

        BlockPos autoclavePos = new BlockPos(1, 2, 1);
        helper.setBlock(autoclavePos, GTMachines.AUTOCLAVE[GTValues.LV].get().getBlock());
        var autoclave = (SimpleTieredMachine) MetaMachine.getMachine(helper.getLevel(),
                helper.absolutePos(autoclavePos));
        helper.assertFalse(new VacuumCondition(1).check(vacuumRecipe, autoclave.getRecipeLogic()),
                "Without a vacuum machine beside it, the autoclave has no vacuum");
        helper.setBlock(autoclavePos.east(), GTOMachines.VACUUM_HATCH.get().getBlock());
        var vacuumHatch = (VacuumHatchPartMachine) MetaMachine.getMachine(helper.getLevel(),
                helper.absolutePos(autoclavePos.east()));
        helper.assertTrue(vacuumHatch.getVacuumTier() == 4, "The vacuum hatch gives vacuum tier 4");
        helper.assertTrue(dev.gtoceum.core.integration.jade.MachineReadings.read(vacuumHatch,
                net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(helper.getLevel()))
                .getIntOr("vacuum", -1) == 4, "The overlay reads the same vacuum as the recipe");
        helper.assertTrue(new VacuumCondition(4).check(vacuumRecipe, autoclave.getRecipeLogic()),
                "A vacuum hatch beside the autoclave meets vacuum tier 4");
        helper.assertFalse(new VacuumCondition(5).check(vacuumRecipe, autoclave.getRecipeLogic()),
                "A vacuum hatch does not meet vacuum tier 5");
        helper.assertFalse(new GravityCondition(true).check(gravityRecipe, autoclave.getRecipeLogic()),
                "A single-block machine has no gravity part");

        BlockPos gravityPos = new BlockPos(3, 2, 3);
        helper.setBlock(gravityPos, GTOMachines.GRAVITY_HATCH.get().getBlock());
        var gravityHatch = (GravityHatchPartMachine) MetaMachine.getMachine(helper.getLevel(),
                helper.absolutePos(gravityPos));
        helper.assertTrue(gravityHatch.getCurrentGravity() == 0, "The gravity hatch starts at zero gravity");
        gravityHatch.setStrongGravity(true);
        helper.assertTrue(gravityHatch.getCurrentGravity() == 100, "Strong gravity is 100");

        BlockPos pumpPos = new BlockPos(3, 2, 1);
        helper.setBlock(pumpPos, GTOMachines.VACUUM_PUMP[GTValues.LV].get().getBlock());
        helper.assertTrue(MetaMachine.getMachine(helper.getLevel(), helper.absolutePos(pumpPos)) instanceof
                VacuumPumpMachine pump && pump.getVacuumTier() == 0, "An idle vacuum pump gives no vacuum");
        FirstCircuitTest.seal(helper);
    }

    /**
     * GTOCore's law cleanroom is a third cleanroom level: recipes load with it, the law cleaning maintenance hatch
     * gives it and the two below it, and the law filter casing builds it in GregTech's cleanroom.
     */
    private static void checkLawCleanroom(GameTestHelper helper) {
        var recipe = (GTRecipe) helper.getLevel().getServer().getRecipeManager().byKey(ResourceKey.create(
                Registries.RECIPE, GtoceumCore.id("assembler/insulation_wire_assembly"))).orElseThrow().value();
        helper.assertTrue(recipe.conditions.stream().anyMatch(c -> c instanceof CleanroomCondition cleanroom &&
                cleanroom.getCleanroom() == GTOCleanroomTypes.LAW_CLEANROOM),
                "The insulation wire assembly recipe must need the law cleanroom");

        BlockPos hatchPos = new BlockPos(1, 2, 1);
        helper.setBlock(hatchPos, GTOMachines.LAW_CLEANING_MAINTENANCE_HATCH.get().getBlock());
        var hatch = (CMHatchPartMachine) MetaMachine.getMachine(helper.getLevel(), helper.absolutePos(hatchPos));
        var provider = hatch.getTrait(CleanroomProviderTrait.class);
        helper.assertTrue(provider != null && provider.provides(GTOCleanroomTypes.LAW_CLEANROOM) &&
                provider.provides(CleanroomType.STERILE_CLEANROOM) && provider.provides(CleanroomType.CLEANROOM),
                "The law cleaning hatch gives the law, sterile and plain cleanroom");
        helper.assertTrue(GTCEuAPI.CLEANROOM_FILTERS.get(CleanroomFilterType.FILTER_CASING_LAW).get() ==
                GTOBlocks.LAW_FILTER_CASING.get(), "The law filter casing is one of GregTech's cleanroom filters");
        helper.assertTrue(CleanroomFilterType.FILTER_CASING_LAW.getCleanroomType() == GTOCleanroomTypes.LAW_CLEANROOM,
                "The law filter casing gives the law cleanroom");
        helper.succeed();
    }

    /**
     * GTOCore's load regulating auto maintenance hatches: the duration multiplier stays within the difficulty rules'
     * limits and scales recipes, and the cleaning, vacuum and gravity ones give their conditions.
     */
    private static void checkConfigurableMaintenance(GameTestHelper helper) {
        var recipe = (GTRecipe) helper.getLevel().getServer().getRecipeManager().byKey(ResourceKey.create(
                Registries.RECIPE, GtoceumCore.id("assembler/insulation_wire_assembly"))).orElseThrow().value();

        BlockPos acmPos = new BlockPos(1, 2, 1);
        helper.setBlock(acmPos, GTOMachines.AUTO_CONFIGURATION_MAINTENANCE_HATCH.get().getBlock());
        var acm = (ACMHatchPartMachine) MetaMachine.getMachine(helper.getLevel(), helper.absolutePos(acmPos));
        helper.assertTrue(acm.isFullAuto() && !acm.hasMaintenanceProblems(), "The hatch is fully automatic");
        BlockPos copyPos = new BlockPos(2, 2, 2);
        helper.setBlock(copyPos, GTOMachines.AUTO_CONFIGURATION_MAINTENANCE_HATCH.get().getBlock());
        var copy = (ACMHatchPartMachine) MetaMachine.getMachine(helper.getLevel(), helper.absolutePos(copyPos));
        acm.setDurationMultiplier(0.1f);
        helper.assertTrue(acm.getDurationMultiplier() == 0.8f, "The multiplier stops at the normal minimum, 0.8");
        acm.getSyncDataHolder().resyncAllFields();
        checkMaintenanceSync(helper, acm, copy);
        acm.setDurationMultiplier(5f);
        helper.assertTrue(acm.getDurationMultiplier() == 1.2f, "The multiplier stops at the normal maximum, 1.2");
        checkMaintenanceSync(helper, acm, copy);
        acm.setDurationMultiplier(Float.NaN);
        helper.assertTrue(acm.getDurationMultiplier() == 1.2f && !acm.getSyncDataHolder().needsSync(),
                "An invalid setting must keep the last valid multiplier and send no update");
        var modified = acm.modifyRecipe(recipe);
        helper.assertTrue(modified != null && modified.duration == Math.max(1, Math.round(recipe.duration * 1.2f)),
                "A multiplier of 1.2 makes recipes take 1.2 times as long");

        BlockPos ccmPos = new BlockPos(2, 2, 1);
        helper.setBlock(ccmPos, GTOMachines.LAW_CONFIGURATION_CLEANING_MAINTENANCE_HATCH.get().getBlock());
        var ccm = MetaMachine.getMachine(helper.getLevel(), helper.absolutePos(ccmPos));
        var provider = ccm.getTrait(CleanroomProviderTrait.class);
        helper.assertTrue(ccm instanceof CCMHatchPartMachine && provider != null &&
                provider.provides(GTOCleanroomTypes.LAW_CLEANROOM) && provider.provides(CleanroomType.CLEANROOM),
                "The law load regulating hatch gives the law cleanroom and those below it");

        BlockPos cvcPos = new BlockPos(3, 2, 1);
        helper.setBlock(cvcPos, GTOMachines.VACUUM_CONFIGURATION_HATCH.get().getBlock());
        helper.assertTrue(MetaMachine.getMachine(helper.getLevel(), helper.absolutePos(cvcPos))
                instanceof CVCHatchPartMachine cvc && cvc.getVacuumTier() == 4, "The vacuum hatch gives vacuum tier 4");

        BlockPos cgcPos = new BlockPos(1, 2, 2);
        helper.setBlock(cgcPos, GTOMachines.GRAVITY_CONFIGURATION_HATCH.get().getBlock());
        var cgc = (CGCHatchPartMachine) MetaMachine.getMachine(helper.getLevel(), helper.absolutePos(cgcPos));
        helper.assertTrue(cgc.getCurrentGravity() == 0, "The gravity hatch starts at zero gravity");
        cgc.setCurrentGravity(150);
        helper.assertTrue(cgc.getCurrentGravity() == 100, "The gravity hatch stops at 100");
        helper.succeed();
    }

    private static void checkMaintenanceSync(GameTestHelper helper, ACMHatchPartMachine source, ACMHatchPartMachine copy) {
        var registry = helper.getLevel().registryAccess();
        var packet = new RegistryFriendlyByteBuf(Unpooled.buffer(), registry, ConnectionType.NEOFORGE);
        try {
            source.getSyncDataHolder().writeClientPacket(registry, packet);
            copy.getSyncDataHolder().readClientPacket(registry, packet);
            helper.assertTrue(!packet.isReadable() && copy.getDurationMultiplier() == source.getDurationMultiplier(),
                    "The client must receive the current duration multiplier even with the hatch panel closed");
        } finally {
            packet.release();
        }
    }

    /**
     * GTOCore's catalysts: every catalyst the ported recipes ask for exists, and the catalyst hatch holds only
     * catalysts and meets a recipe's catalyst for one durability point.
     */
    private static void checkCatalysts(GameTestHelper helper) {
        for (MaterialRegistryEntry material : List.of(GTMaterials.Copper, GTMaterials.Bismuth, GTMaterials.Ferrosilite,
                GTMaterials.Hafnium, GTMaterials.Iodine, GTMaterials.Magnesium, GTMaterials.Nickel,
                GTMaterials.OsmiumTetroxide, GTMaterials.Palladium, GTMaterials.PhosphorusPentoxide,
                GTMaterials.Platinum, GTMaterials.Rhenium, GTMaterials.Silver, GTMaterials.Tin, GTMaterials.Zinc,
                GTOMaterials.CoAcAbCatalyst, GTOMaterials.DMAP, GTOMaterials.IronSulfate,
                GTOMaterials.MolybdenumTrioxide, GTOMaterials.PlatinumSDBResin,
                GTOMaterials.RhodiumRheniumNaquadahCatalyst, GTOMaterials.RhodiumTriphenylphosphineChloride,
                GTOMaterials.TiAlChloride, GTOMaterials.ZnFeAlClCatalyst)) {
            helper.assertFalse(ChemicalHelper.get(GTOTagPrefix.CATALYST.get(), material.get()).isEmpty(),
                    "A recipe asks for a " + material.get().getName() + " catalyst, which must exist");
        }
        var recipe = (GTRecipe) helper.getLevel().getServer().getRecipeManager().byKey(ResourceKey.create(
                Registries.RECIPE, GtoceumCore.id("chemical_reactor/propargyl_alcohol"))).orElseThrow().value();
        ItemStack catalyst = ChemicalHelper.get(GTOTagPrefix.CATALYST.get(), GTMaterials.Copper.get());
        var inputs = recipe.getInputContents(ItemRecipeCapability.CAP);
        helper.assertTrue(inputs.stream().anyMatch(c -> ItemRecipeCapability.CAP.of(c.content()).ingredient()
                .test(catalyst)), "The propargyl alcohol recipe takes a copper catalyst");

        BlockPos pos = new BlockPos(1, 2, 1);
        helper.setBlock(pos, GTOMachines.CATALYST_HATCH.get().getBlock());
        var hatch = (CatalystHatchPartMachine) MetaMachine.getMachine(helper.getLevel(), helper.absolutePos(pos));
        var handler = hatch.getTrait(CatalystHatchPartMachine.CatalystHandler.class);
        helper.assertTrue(handler.getSlots() == 4, "The catalyst hatch has GTOCore's 4 slots");
        helper.assertFalse(handler.insertItem(0, new ItemStack(Items.IRON_INGOT), true).isEmpty(),
                "The catalyst hatch takes only catalysts");
        helper.assertTrue(handler.insertItem(0, catalyst.copy(), false).isEmpty(), "The catalyst hatch takes catalysts");
        var left = new ArrayList<>(List.of(SizedIngredient.of(catalyst.getItem(), 16)));
        handler.handleRecipeInner(IO.IN, recipe, left, true);
        helper.assertTrue(left.isEmpty() && handler.getStackInSlot(0).getDamageValue() == 0,
                "Simulating a recipe with 16 parallels leaves the catalyst as it is");
        left = new ArrayList<>(List.of(SizedIngredient.of(catalyst.getItem(), 16)));
        handler.handleRecipeInner(IO.IN, recipe, left, false);
        helper.assertTrue(left.isEmpty() && handler.getStackInSlot(0).getCount() == 1 &&
                handler.getStackInSlot(0).getDamageValue() == 1, "A run costs the catalyst one durability point");
        helper.succeed();
    }

    /**
     * GTOCore's tiered circuit sets are in GregTech's circuit tags, the universal circuits' packing recipes load,
     * and a chanced prefix input keeps its chance.
     */
    private static void checkCircuitsAndChances(GameTestHelper helper) {
        helper.assertTrue(GTOItems.UNIVERSAL_CIRCUIT[GTValues.LV].get().getDefaultInstance().is(CustomTags.LV_CIRCUITS),
                "The LV universal circuit is an LV circuit");
        helper.assertTrue(GTOItems.SUPRACHRONAL_CIRCUIT[GTValues.MAX] != null &&
                GTOItems.MAGNETO_RESONATIC_CIRCUIT[GTValues.UXV] == null,
                "Each circuit set covers GTOCore's tiers");
        var recipes = helper.getLevel().getServer().getRecipeManager();
        helper.assertTrue(recipes.byKey(ResourceKey.create(Registries.RECIPE,
                GtoceumCore.id("packer/universal_circuit_lv"))).isPresent(), "The LV universal circuit packs");
        var recipe = (GTRecipe) recipes.byKey(ResourceKey.create(Registries.RECIPE,
                GtoceumCore.id("transcending_crafting/wyvern_infusion_solvent"))).orElseThrow().value();
        helper.assertTrue(recipe.getInputContents(ItemRecipeCapability.CAP).stream().anyMatch(c -> c.chance() == 1000),
                "The wyvern infusion solvent uses its draconium nanites at a 10% chance");
        ParallelAutoclaveTest.check(helper);
    }

    /**
     * The Neutron Activator forms with its tower of four layers, starts a recipe only inside the recipe's kinetic
     * energy range and spends its per-tick energy, and moderator dust absorbs 10 MeV each. A neutron accelerator gives
     * 10 to 20 eV per EU, and a sensor's signal follows the reading through its range.
     */
    private static void checkNeutronActivator(GameTestHelper helper) {
        var activator = (NeutronActivatorMachine) form(helper, MultiBlockD.NEUTRON_ACTIVATOR.get());
        openWindow(helper, activator);
        helper.assertTrue(activator.isFormed(), "The Neutron Activator must form from its previewed blocks");
        helper.assertTrue(activator.getHeight() == 4, "The previewed tower has 4 layers, read " + activator.getHeight());

        var recipe = (GTRecipe) helper.getLevel().getServer().getRecipeManager().byKey(ResourceKey.create(
                Registries.RECIPE, GtoceumCore.id("neutron_activator/oganesson"))).orElseThrow().value();
        activator.setEV(0);
        helper.assertTrue(activator.getOwnModifier(recipe).apply(recipe) == null, "Without kinetic energy the recipe must not start");
        activator.setEV(750_000_000);
        var modified = activator.getOwnModifier(recipe).apply(recipe);
        helper.assertTrue(modified != null && modified.duration == recipe.duration,
                "At 750 MeV the oganesson recipe (720 to 800 MeV) starts at its own duration with 4 layers, got " +
                        (modified == null ? "no recipe" : modified.duration + " ticks"));
        helper.assertTrue(activator.kineticEnergyPerTick(recipe) == 1_200_000,
                "The oganesson recipe spends 1,200 keV a tick");

        var bus = activator.getParts().stream()
                .filter(ItemBusPartMachine.class::isInstance)
                .map(ItemBusPartMachine.class::cast)
                .filter(part -> part.getInventory().getHandlerIO() == IO.IN)
                .findFirst().orElseThrow();
        activator.setEV(25_000_000);
        ItemStack graphite = ChemicalHelper.get(TagPrefix.dust, GTMaterials.Graphite.get());
        graphite.setCount(4);
        bus.getInventory().storage.insertItem(0, graphite, true);
        helper.assertTrue(activator.getEV() == 25_000_000 && bus.getInventory().storage.getStackInSlot(0).isEmpty(),
                "A simulated moderator insertion cannot absorb energy");
        bus.getInventory().storage.insertItem(0, graphite, false);
        helper.assertTrue(activator.getEV() == 5_000_000 && bus.getInventory().storage.getStackInSlot(0).getCount() == 2,
                "Two graphite dust absorb 20 of 25 MeV, read " + activator.getEV() + " eV");

        bus.getInventory().storage.insertItem(0, graphite.copyWithCount(1), false);
        helper.assertTrue(activator.getEV() == 0 && bus.getInventory().storage.getStackInSlot(0).getCount() == 2,
                "A separate insertion can absorb the remaining 5 MeV");

        BlockPos acceleratorPos = new BlockPos(0, 8, 0);
        helper.setBlock(acceleratorPos, GTOMachines.NEUTRON_ACCELERATOR[GTValues.LV].get().getBlock());
        var accelerator = (NeutronAcceleratorPartMachine) MetaMachine.getMachine(helper.getLevel(),
                helper.absolutePos(acceleratorPos));
        accelerator.energyContainer.setEnergyStored(64);
        long gained = accelerator.consumeEnergy();
        helper.assertTrue(accelerator.getMaxEUConsume() == 26 && gained >= 260 && gained <= 520 &&
                accelerator.energyContainer.getEnergyStored() == 38,
                "An LV accelerator uses 26 EU for 260 to 520 eV, gave " + gained);

        BlockPos sensorPos = new BlockPos(2, 8, 0);
        helper.setBlock(sensorPos, GTOMachines.NEUTRON_SENSOR.get().getBlock());
        var sensor = (SensorPartMachine) MetaMachine.getMachine(helper.getLevel(), helper.absolutePos(sensorPos));
        sensor.setMin(0);
        sensor.setMax(10);
        sensor.update(2.5F);
        helper.assertTrue(sensor.getRedstoneSignalOutput() == 4, "A quarter into the range gives a signal of 4");
        sensor.update(11);
        helper.assertTrue(sensor.getRedstoneSignalOutput() == 0, "Outside the range gives no signal");
        sensor.setInverted(true);
        sensor.update(2.5F);
        helper.assertTrue(sensor.getRedstoneSignalOutput() == 12, "Inverted, a quarter into the range gives 12");
        helper.succeed();
    }

    /**
     * The Incubator forms with the standard cleanroom filter, which is filter tier 1, and a recipe that needs a
     * radiation dose runs only within 5 Sv of it from the radiation hatches. A radiation hatch takes a uranium rod
     * and gives its dose, more with more rods left.
     */
    private static void checkRadiation(GameTestHelper helper) {
        var incubator = (IncubatorMachine) form(helper, MultiBlockD.INCUBATOR.get());
        helper.assertTrue(incubator.isFormed(), "The Incubator must form from its previewed blocks");
        helper.assertTrue(incubator.getCleanroomTier() == 1,
                "The previewed standard filter is filter tier 1, read " + incubator.getCleanroomTier());
        // The variation wood recipe needs a log from Far Orbits. Core alone has the chorus fruit recipe.
        boolean farOrbits = CoreRecipes.hasMods("stellaris_far_orbits");
        String path = farOrbits ? "incubator/variation_wood" : "incubator/chorus_fruit";
        int dose = farOrbits ? 440 : 230;
        var recipe = (GTRecipe) helper.getLevel().getServer().getRecipeManager().byKey(ResourceKey.create(
                Registries.RECIPE, GtoceumCore.id(path))).orElseThrow().value();
        var trait = incubator.getRadioactivityTrait();
        helper.assertTrue(trait.modifyRecipe(recipe) == null, "Without radiation hatches the recipe waits");

        CreativeRadiationHatch hatch = null;
        BlockPos center = incubator.getBlockPos();
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-4, -1, -6), center.offset(4, 8, 6))) {
            if (!helper.getLevel().getBlockState(pos).is(GTBlocks.PLASTCRETE.get())) continue;
            BlockPos at = pos.immutable();
            helper.getLevel().setBlockAndUpdate(at, GTOMachines.CREATIVE_RADIATION_HATCH.get().getBlock()
                    .defaultBlockState());
            incubator.invalidateStructure();
            incubator.checkAndFormStructure();
            if (incubator.isFormed() && MetaMachine.getMachine(helper.getLevel(), at) instanceof
                    CreativeRadiationHatch placed && incubator.getParts().contains(placed)) {
                hatch = placed;
                break;
            }
            helper.getLevel().setBlockAndUpdate(at, GTBlocks.PLASTCRETE.get().defaultBlockState());
            incubator.invalidateStructure();
            incubator.checkAndFormStructure();
        }
        helper.assertTrue(hatch != null, "A creative radiation hatch must fit in the Incubator's casing");
        hatch.setRadioactivity(dose + 3);
        helper.assertTrue(trait.getRadioactivity() == dose + 3, "The Incubator reads its radiation hatch's dose");
        helper.assertTrue(trait.modifyRecipe(recipe) != null, "The recipe runs 3 Sv above its required dose");
        hatch.setRadioactivity(dose + 6);
        helper.assertTrue(trait.modifyRecipe(recipe) == null, "The recipe waits 6 Sv above its required dose");

        BlockPos hatchPos = new BlockPos(0, 9, 0);
        helper.setBlock(hatchPos, GTOMachines.RADIATION_HATCH.get().getBlock());
        var radiation = (RadiationHatchPartMachine) MetaMachine.getMachine(helper.getLevel(),
                helper.absolutePos(hatchPos));
        ItemStack rods = ChemicalHelper.get(TagPrefix.rod, GTMaterials.Uranium238.get());
        rods.setCount(2);
        radiation.inventory.storage.insertItem(0, rods, false);
        // (50 - 0) * (1 + 1 / 64) with one rod left
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(radiation.getRadioactivity() == 50 &&
                radiation.inventory.storage.getStackInSlot(0).getCount() == 1,
                "A uranium rod gives 50 Sv, read " + radiation.getRadioactivity())).thenExecute(() -> {
            var next = hatchPos.above();
            var behind = hatchPos.above(2);
            helper.setBlock(behind, Blocks.REDSTONE_BLOCK);
            helper.setBlock(next, Blocks.GLASS);
            helper.assertTrue(radiation.getRadioactivity() == 50, "A signal behind the block next to the hatch leaves its dose");
            helper.setBlock(behind, Blocks.AIR);
            helper.setBlock(next, Blocks.REDSTONE_BLOCK);
            helper.assertTrue(radiation.getRadioactivity() == 0, "A signal at the hatch clears its dose");
        }).thenSucceed();
    }

    /**
     * The Isa Mill forms with its grind ball hatch, runs a recipe only with the grind ball it names, and wears the
     * ball by one point plus the parallel.
     */
    private static void checkIsaMill(GameTestHelper helper) {
        var mill = (IsaMillMachine) form(helper, MultiBlockD.ISA_MILL.get());
        helper.assertTrue(mill.isFormed(), "The Isa Mill must form from its previewed blocks");
        BallHatchPartMachine hatch = mill.getBallHatch();
        helper.assertTrue(hatch != null, "The formed Isa Mill must have its grind ball hatch");
        helper.assertFalse(hatch.inventory.storage.insertItem(0, new ItemStack(Items.IRON_INGOT), true).isEmpty(),
                "The grind ball hatch takes only grind balls");
        var recipe = (GTRecipe) helper.getLevel().getServer().getRecipeManager().byKey(ResourceKey.create(
                Registries.RECIPE, GtoceumCore.id("isa_mill/milled_grossular_bgs"))).orElseThrow().value();
        helper.assertFalse(mill.hasGrindBall(recipe), "Without a grind ball the recipe waits");
        hatch.setBall(GTOItems.GRINDBALL_ALUMINIUM.get().getDefaultInstance());
        helper.assertFalse(mill.hasGrindBall(recipe), "The soapstone recipe does not run with an aluminium ball");
        hatch.setBall(GTOItems.GRINDBALL_SOAPSTONE.get().getDefaultInstance());
        helper.assertTrue(mill.hasGrindBall(recipe), "The soapstone recipe runs with a soapstone ball");
        mill.wearGrindBall(4);
        helper.assertTrue(hatch.getBall().getDamageValue() == 5,
                "Four parallels wear the ball by 5, read " + hatch.getBall().getDamageValue());
        helper.assertTrue(hatch.beforeWorking(mill) && hatch.isWorking(), "The balls turn when the mill starts");
        mill.invalidateStructure();
        helper.assertFalse(hatch.isWorking(), "The balls stop when the mill breaks");
        mill.checkAndFormStructure();
        helper.assertTrue(mill.isFormed() && hatch.onWorking(mill) && hatch.isWorking(), "The balls turn in a repaired mill");
        helper.succeed();
    }

    /** The Blaze Blast Furnace runs 64 parallels, and waits for blaze, which it burns to start. */
    private static void checkBlazeBlastFurnace(GameTestHelper helper) {
        var furnace = (BlazeBlastFurnaceMachine) form(helper, MultiBlockD.BLAZE_BLAST_FURNACE.get());
        helper.assertTrue(furnace.isFormed(), "The Blaze Blast Furnace must form from its previewed blocks");
        helper.assertTrue(furnace.getParallelLimit() == 64, "The Blaze Blast Furnace runs 64 parallels");
        var recipe = helper.getLevel().recipeAccess().recipeMap()
                .byType(com.gregtechceu.gtceu.common.data.GTRecipeTypes.BLAST_RECIPES.get())
                .iterator().next().value();
        helper.assertTrue(furnace.getOwnModifier(recipe).apply(recipe) == null, "Without blaze the furnace waits");
        var hatch = furnace.getParts().stream()
                .filter(FluidHatchPartMachine.class::isInstance).map(FluidHatchPartMachine.class::cast)
                .filter(part -> part.tank.getHandlerIO() == IO.IN)
                .findFirst().orElseThrow();
        FluidTransfers.fill(hatch.tank, GTMaterials.Blaze.getFluid(1000));
        helper.assertTrue(furnace.burnUpkeep(), "With blaze the furnace burns a second's worth");
        int left = hatch.tank.getFluidInTank(0).getAmount();
        helper.assertTrue(left == 1000 - furnace.getBlazePerSecond(),
                "A second burns " + furnace.getBlazePerSecond() + " mB of blaze, left " + left);
        helper.succeed();
    }

    /**
     * The Cold Ice Freezer runs 64 parallels, waits for ice, which it burns to start, and runs atomization condensation
     * only with its module.
     */
    private static void checkColdIceFreezer(GameTestHelper helper) {
        var freezer = (ColdIceFreezerMachine) form(helper, MultiBlockD.COLD_ICE_FREEZER.get());
        helper.assertTrue(freezer.isFormed(), "The Cold Ice Freezer must form from its previewed blocks");
        helper.assertTrue(freezer.getParallelLimit() == 64, "The Cold Ice Freezer runs 64 parallels");
        helper.assertFalse(freezer.recipeTypeAvailable(GTORecipeTypes.ATOMIZATION_CONDENSATION_RECIPES.get()),
                "Atomization condensation needs the atomization module");
        helper.assertTrue(freezer.recipeTypeAvailable(
                com.gregtechceu.gtceu.common.data.GTRecipeTypes.VACUUM_RECIPES.get()),
                "Vacuum freezing needs no module");
        var recipe = helper.getLevel().recipeAccess().recipeMap()
                .byType(com.gregtechceu.gtceu.common.data.GTRecipeTypes.VACUUM_RECIPES.get())
                .iterator().next().value();
        helper.assertTrue(freezer.getOwnModifier(recipe).apply(recipe) == null, "Without ice the freezer waits");
        var hatch = freezer.getParts().stream()
                .filter(FluidHatchPartMachine.class::isInstance).map(FluidHatchPartMachine.class::cast)
                .filter(part -> part.tank.getHandlerIO() == IO.IN)
                .findFirst().orElseThrow();
        FluidTransfers.fill(hatch.tank, GTMaterials.Ice.getFluid(1000));
        helper.assertTrue(freezer.burnUpkeep(), "With ice the freezer burns a second's worth");
        int left = hatch.tank.getFluidInTank(0).getAmount();
        helper.assertTrue(left == 1000 - freezer.getIcePerSecond(),
                "A second burns " + freezer.getIcePerSecond() + " mB of ice, left " + left);

        helper.succeed();
    }

    /** The Thermal Power Pump turns the steam in its input hatch into as much water, up to its biome's rate. */
    private static void checkThermalPowerPump(GameTestHelper helper) {
        var pump = (ThermalPowerPumpMachine) form(helper, MultiBlockC.THERMAL_POWER_PUMP.get());
        helper.assertTrue(pump.isFormed(), "The Thermal Power Pump must form from its previewed blocks");
        helper.assertTrue(pump.createCustomRecipe() == null, "Without steam the pump has no recipe");
        var hatch = pump.getParts().stream()
                .filter(FluidHatchPartMachine.class::isInstance).map(FluidHatchPartMachine.class::cast)
                .filter(part -> part.tank.getHandlerIO() == IO.IN)
                .findFirst().orElseThrow();
        FluidTransfers.fill(hatch.tank, GTMaterials.Steam.getFluid(100));
        var recipe = pump.createCustomRecipe();
        int production = pump.getFluidProduction();
        helper.assertTrue(production > 0, "The test biome lets the pump work");
        int expected = Math.min(100, production);
        helper.assertTrue(recipe != null && recipe.duration == 20, "With steam the pump runs a second");
        var water = com.gregtechceu.gtceu.api.recipe.RecipeHelper.getOutputFluids(recipe).getFirst();
        helper.assertTrue(water.is(net.minecraft.world.level.material.Fluids.WATER) && water.getAmount() == expected,
                "The pump makes " + expected + " mB of water, made " + water.getAmount());
        helper.succeed();
    }

    private static BlockPos tankCell(DissolvingTankMachine tank, int up, int left, int back) {
        return com.gregtechceu.gtceu.api.multiblock.util.RelativeDirection.offsetPos(tank.getBlockPos(),
                tank.getFrontFacing(), tank.getUpwardsFacing(), tank.isFlipped(), up, left, -back);
    }

    static void fitDigester(net.minecraft.server.level.ServerLevel level, DissolvingTankMachine tank) {
        tank.invalidateStructure();
        for (int corner : new int[] {-2, 2}) {
            for (int end : new int[] {0, 4}) {
                level.setBlockAndUpdate(tankCell(tank, 1, corner, end),
                        GTBlocks.CASING_TUNGSTENSTEEL_ROBUST.get().defaultBlockState());
            }
        }
        for (int left = -1; left <= 1; left++) {
            for (int back = 1; back <= 3; back++) {
                if (left == 0 && back == 2) continue;
                level.setBlockAndUpdate(tankCell(tank, 0, left, back), GTBlocks.COIL_HSSG.get().defaultBlockState());
            }
        }
        level.setBlockAndUpdate(tankCell(tank, 3, 0, 2),
                MultiBlockB.DIGESTION_TANK.get().getBlock().defaultBlockState());
        tank.checkAndFormStructure();
    }

    private static void installManifold(DissolvingTankMachine tank, boolean install) {
        tank.invalidateStructure();
        var block = install ? MultiBlockH.DISSOLUTION_CORE.get().getBlock() : GTBlocks.CASING_TEMPERED_GLASS.get();
        tank.getLevel().setBlockAndUpdate(tankCell(tank, 2, 0, 0), block.defaultBlockState());
        tank.checkAndFormStructure();
    }

    private static void checkProcessingTanks(GameTestHelper helper) {
        var digester = (DissolvingTankMachine) form(helper, MultiBlockD.DISSOLVING_TANK.get(), new BlockPos(5, 2, 2));
        var digest = helper.getLevel().getServer().getRecipeManager().recipeMap()
                .byType(GTORecipeTypes.DIGESTION_TREATMENT_RECIPES.get()).stream().map(holder -> holder.value())
                .filter(r -> r.id.getPath().endsWith("/rare_earth_oxide_dust")).findFirst().orElseThrow();
        helper.assertTrue(digester.rejectRecipe(digest) != null, "The bare tank must not digest");
        fitDigester(helper.getLevel(), digester);
        helper.assertTrue(digester.isFormed() && digester.equipment().lid() && digester.rejectRecipe(digest) == null,
                "The fitted tank must accept digestion " + digester.getDefaultPatternState().getErrors());
        int heat = digester.getTemperature();
        for (int delta = 0; delta <= 1; delta++) {
            var recipe = digest.copy();
            recipe.data = digest.data.copy();
            recipe.data.putInt("ebf_temp", heat + delta);
            helper.assertTrue((digester.rejectRecipe(recipe) == null) == (delta == 0), "Digestion coil limit");
        }
        installManifold(digester, true);
        helper.assertTrue(digester.isFormed() && digester.equipment().distributedHeat() &&
                digester.getTemperature() > heat && digester.getParallelLimit() >= digester.getCoilParallel(),
                "The manifold must unlock coil scaling and the voltage heat bonus");
        var tank = (DissolvingTankMachine) form(helper, MultiBlockD.DISSOLVING_TANK.get(), new BlockPos(15, 2, 3));
        helper.assertTrue(tank.isFormed(), "Dissolving tank " + tank.getDefaultPatternState().getErrors());
        var back = tank.getFrontFacing().getOpposite().getUnitVec3i();
        var pool = tank.getTrait(dev.gtoceum.core.api.machine.multiblock.RecordedFluid.class).getFluidOffsets();
        helper.assertTrue(pool.size() == 18 && pool.contains(new BlockPos(back.multiply(2).above())) &&
                !digester.getTrait(dev.gtoceum.core.api.machine.multiblock.RecordedFluid.class).getFluidOffsets().isEmpty(),
                "The tanks know the cells that show their fluid " + pool);
        helper.assertTrue(tank.getPersistentTrait("recorded_fluid") != null, "Clients only learn of named traits");
        var feed = tank.getParts().stream().filter(FluidHatchPartMachine.class::isInstance)
                .map(FluidHatchPartMachine.class::cast).filter(part -> part.tank.getHandlerIO() == IO.IN)
                .findFirst().orElseThrow().tank;
        var batch = helper.getLevel().getServer().getRecipeManager().recipeMap()
                .byType(GTORecipeTypes.DISSOLUTION_TREATMENT_RECIPES.get()).stream().map(holder -> holder.value())
                .filter(r -> r.id.getPath().endsWith("/rhenium_sulfuric_solution")).findFirst().orElseThrow();
        FluidTransfers.fill(feed, GTOMaterials.MolybdenumFlue.getFluid(30000));
        helper.assertTrue(!com.gregtechceu.gtceu.api.recipe.RecipeHelper.matchRecipe(tank, batch).isSuccess(),
                "Missing solvent must prevent startup");
        FluidTransfers.fill(feed, GTMaterials.Water.getFluid(2500));
        var balanced = tank.doModifyRecipe(batch);
        helper.assertTrue(balanced != null && !balanced.outputs.isEmpty(), "Balanced fluid hatch");
        FluidTransfers.fill(feed, GTMaterials.Water.getFluid(1));
        var excess = tank.doModifyRecipe(batch);
        helper.assertTrue(excess != null && !excess.outputs.isEmpty() && excess.duration == balanced.duration
                && excess.getInputEUt().equals(balanced.getInputEUt()), "Excess solvent must leave the batch unchanged");
        var extended = (DissolvingTankMachine) formExtended(helper, MultiBlockD.DISSOLVING_TANK.get(),
                new BlockPos(45, 2, 3));
        helper.assertTrue(extended.isFormed() &&
                dev.gtoceum.core.api.pattern.StructureModules.has(extended,
                        dev.gtoceum.core.api.pattern.StructureModuleKeys.DISSOLVING_TANK_EXTENSION.nameKey()),
                "The optional tank extension must be present in the formed pattern");
        helper.assertTrue(extended.getParallelLimit() == 2 * extended.getHatchParallel(),
                "The tank extension must double the available parallel limit");
        installManifold(extended, true);
        var extendedFeed = extended.getParts().stream().filter(FluidHatchPartMachine.class::isInstance)
                .map(FluidHatchPartMachine.class::cast).filter(part -> part.tank.getHandlerIO() == IO.IN)
                .findFirst().orElseThrow().tank;
        FluidTransfers.fill(extendedFeed, GTOMaterials.MolybdenumFlue.getFluid(30000));
        FluidTransfers.fill(extendedFeed, GTMaterials.Water.getFluid(2501));
        var extendedBatch = extended.doModifyRecipe(batch);
        helper.assertTrue(extendedBatch != null && !extendedBatch.outputs.isEmpty()
                && tank.rejectRecipe(extendedBatch) != null && tank.rejectRecipe(batch) == null,
                "Paid equipment gates must be private to the modified job");
        var extractor = (BiologicalExtractionMachine) form(helper, MultiBlockC.BIOCHEMICAL_EXTRACTION.get(),
                new BlockPos(27, 2, 17));
        helper.assertTrue(extractor.isFormed(), "Extraction controller " + extractor.getDefaultPatternState().getErrors());
        helper.assertTrue(BiologicalExtractionMachine.stage(99) == null &&
                BiologicalExtractionMachine.stage(100) == cc.aoii.chemistry.material.ChemicalMaterials.CLOUD_SEED_CONCENTRATED.getFluid() &&
                BiologicalExtractionMachine.stage(300) == cc.aoii.chemistry.material.ChemicalMaterials.FIRE_WATER.getFluid() &&
                BiologicalExtractionMachine.stage(400) == dev.gtoceum.core.common.data.GTOFluids.VAPOR_OF_LEVITY.getFluid() &&
                BiologicalExtractionMachine.stage(401) == null, "Extraction startup stages");
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(dev.gtoceum.core.api.pattern.StructureModules.has(extended,
                    dev.gtoceum.core.api.pattern.StructureModuleKeys.DISSOLVING_TANK_EXTENSION.nameKey()),
                    "The extension must remain attached after the other controllers form");
            runLeachingBatch(helper, tank, batch, false);
            runLeachingBatch(helper, extended, batch, true);
            checkExtractionRestart(helper, extractor);
        });
    }

    private static void runLeachingBatch(GameTestHelper helper, DissolvingTankMachine tank, GTRecipe batch,
                                           boolean removeManifold) {
        var feed = tank.getParts().stream().filter(FluidHatchPartMachine.class::isInstance)
                .map(FluidHatchPartMachine.class::cast).filter(part -> part.tank.getHandlerIO() == IO.IN)
                .findFirst().orElseThrow().tank;
        var logic = tank.getRecipeLogic();
        tank.getEnergyContainer().changeEnergy(tank.getEnergyContainer().getEnergyCapacity());
        helper.assertTrue(logic.isWorking() || logic.checkMatchedRecipeAvailable(batch),
                "Start leaching " + logic.getBestFailureReason());
        if (removeManifold) {
            logic.serverTick();
            var progress = logic.getProgress();
            installManifold(tank, false);
            tank.getEnergyContainer().changeEnergy(tank.getEnergyContainer().getEnergyCapacity());
            logic.serverTick();
            helper.assertTrue(tank.isFormed() && logic.isWaiting() && logic.getProgress() == progress,
                    "Removing the manifold must hold the paid job");
            installManifold(tank, true);
        }
        for (int tick = 0; tick < batch.duration && logic.isActive(); tick++) {
            tank.getEnergyContainer().changeEnergy(tank.getEnergyContainer().getEnergyCapacity());
            logic.serverTick();
        }
        int produced = tank.getParts().stream().filter(FluidHatchPartMachine.class::isInstance)
                .map(FluidHatchPartMachine.class::cast).filter(h -> h.tank.getHandlerIO() == IO.OUT)
                .mapToInt(h -> h.tank.drain(GTOMaterials.RheniumSulfuricSolution.getFluid(60000), true).getAmount())
                .sum();
        helper.assertTrue(produced == 30000 &&
                feed.drainInternal(GTMaterials.Water.getFluid(2501), true).getAmount() == 1,
                "Expected 30000 mB and one excess mB, got " + produced + " feed " + feed.getContents() +
                        " status " + logic.getStatus() + " " + logic.getBestFailureReason());
    }

    private static void checkExtractionRestart(GameTestHelper helper, BiologicalExtractionMachine extractor) {
        var feed = extractor.getParts().stream().filter(FluidHatchPartMachine.class::isInstance)
                .map(FluidHatchPartMachine.class::cast).filter(h -> h.tank.getHandlerIO() == IO.IN)
                .findFirst().orElseThrow().tank;
        var buses = extractor.getParts().stream().filter(ItemBusPartMachine.class::isInstance)
                .map(ItemBusPartMachine.class::cast).map(ItemBusPartMachine::getInventory).toList();
        var input = buses.stream().filter(b -> b.getHandlerIO() == IO.IN).findFirst().orElseThrow().storage;
        var output = buses.stream().filter(b -> b.getHandlerIO() == IO.OUT).findFirst().orElseThrow().storage;
        var job = helper.getLevel().recipeAccess().recipeMap().byType(GTORecipeTypes.BIOCHEMICAL_EXTRACTION_RECIPES.get())
                .stream().map(holder -> holder.value()).filter(r -> r.id.getPath().endsWith("/phantom_membrane"))
                .findFirst().orElseThrow();
        input.setStackInSlot(0, new ItemStack(Items.PHANTOM_SPAWN_EGG));
        var logic = extractor.getRecipeLogic();
        var nutrient = cc.aoii.chemistry.material.ChemicalMaterials.NUTRIENT_DISTILLATION.getFluid();
        extractor.getEnergyContainer().changeEnergy(10_000_000);
        helper.assertTrue(logic.checkMatchedRecipeAvailable(job), "Start extraction with a reusable sample");
        logic.serverTick();
        helper.assertTrue(logic.isWaiting() && logic.getProgress() == 0, "Missing nutrient must stall the extractor");
        for (int tick = 0; tick < 650 && output.getStackInSlot(0).isEmpty(); tick++) {
            long time = logic.getTotalContinuousRunningTime();
            if (logic.getProgress() % 20 == 0)
                FluidTransfers.fill(feed, new FluidStack(nutrient, 1000));
            var stage = BiologicalExtractionMachine.stage(time);
            if (stage != null) FluidTransfers.fill(feed, new FluidStack(stage, 1000));
            extractor.getEnergyContainer().changeEnergy(1_000_000);
            logic.serverTick();
            if (time < 400) helper.assertTrue(output.getStackInSlot(0).isEmpty(), "Cold extractor produced a reward");
        }
        helper.assertTrue(output.getStackInSlot(0).is(Items.PHANTOM_MEMBRANE) &&
                output.getStackInSlot(0).getCount() == 2, "First warm extraction must yield exactly two membranes, time " +
                logic.getTotalContinuousRunningTime() + " progress " + logic.getProgress() + " status " + logic.getStatus());
        FluidTransfers.fill(feed, new FluidStack(nutrient, 1000));
        extractor.getEnergyContainer().changeEnergy(1_000_000);
        logic.serverTick();
        var progress = logic.getProgress();
        helper.assertTrue(progress > 0, "Interrupt an active extraction after its nutrient payment");
        extractor.invalidateStructure();
        extractor.checkAndFormStructure();
        helper.assertTrue(extractor.isFormed() && logic.isWorking() && logic.getProgress() == progress,
                "Paid extraction must survive structural repair");
        for (int tick = 0; tick < 220 && output.getStackInSlot(0).getCount() == 2; tick++) {
            if (logic.getProgress() % 20 == 0) FluidTransfers.fill(feed, new FluidStack(nutrient, 1000));
            extractor.getEnergyContainer().changeEnergy(1_000_000);
            logic.serverTick();
        }
        helper.assertTrue(output.getStackInSlot(0).getCount() == 4 && input.getStackInSlot(0).is(Items.PHANTOM_SPAWN_EGG),
                "Repaired extractor must finish the paid batch once and retain its sample");
        helper.succeed();
    }

    private static void checkHarmony(GameTestHelper helper) {
        var eye = (HarmonyMachine) form(helper, MultiBlockD.EYE_OF_HARMONY.get(), new BlockPos(26, 20, 6));
        helper.assertTrue(eye.isFormed(), "Eye of Harmony " + eye.getDefaultPatternState().getErrors());
        var owner = java.util.UUID.randomUUID();
        eye.setOwnerUUID(owner);
        var cost = HarmonyMachine.cost(1, 1);
        var grid = MEGridFixture.power(helper.getLevel(), eye);
        var provider = new WirelessGrid.Provider() {
            private java.math.BigInteger charge = cost.subtract(java.math.BigInteger.ONE);
            private final WirelessGrid.Budget limit = new WirelessGrid.Budget();
            public BlockPos position() { return eye.getBlockPos().above(40); }
            public int tier() { return GTValues.UV; }
            public long throughput() { return Long.MAX_VALUE; }
            public java.math.BigInteger capacity() { return java.math.BigInteger.valueOf(Long.MAX_VALUE); }
            public java.math.BigInteger stored() { return charge; }
            public void store(java.math.BigInteger amount) { charge = amount; }
            public WirelessGrid.Budget budget() { return limit; }
        };
        var buses = eye.getParts().stream().filter(ItemBusPartMachine.class::isInstance)
                .map(ItemBusPartMachine.class::cast).map(ItemBusPartMachine::getInventory).toList();
        var input = buses.stream().filter(b -> b.getHandlerIO() == IO.IN).findFirst().orElseThrow().storage;
        var output = buses.stream().filter(b -> b.getHandlerIO() == IO.OUT).findFirst().orElseThrow().storage;
        input.setStackInSlot(0, com.gregtechceu.gtceu.common.item.behavior.IntCircuitBehaviour.stack(1));
        // Isolate the real startup cost and advancement from bulk gas storage and ore randomness.
        var first = com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder.ofRaw()
                .addData(GTORecipeDataKeys.TIER, 1).inputItems(Items.STONE).outputItems(Items.COBBLESTONE)
                .duration(10).build();
        var second = first.copy();
        second.data = first.data.copy();
        second.data.putInt(GTORecipeDataKeys.TIER, 2);
        var logic = eye.getRecipeLogic();
        int count = HarmonyMachine.runsToAdvance(1);
        var source = appeng.api.networking.GridHelper.createManagedNode(provider, (ownerNode, changed) -> {});
        source.create(helper.getLevel(), provider.position());
        appeng.api.networking.GridHelper.createConnection(grid, source.getNode());
        MEGridFixture.boot(grid);
        try {
            input.setStackInSlot(1, new ItemStack(Items.STONE));
            for (int slot = 0; slot < output.getSlots(); slot++)
                output.setStackInSlot(slot, new ItemStack(Items.DIRT, 64));
            helper.assertTrue(!logic.checkMatchedRecipeAvailable(first) &&
                    provider.stored().equals(cost.subtract(java.math.BigInteger.ONE)) &&
                    input.getStackInSlot(1).is(Items.STONE), "A full output bus must prevent any startup debit");
            for (int slot = 0; slot < output.getSlots(); slot++) output.setStackInSlot(slot, ItemStack.EMPTY);
            helper.assertTrue(!logic.checkMatchedRecipeAvailable(first) && provider.stored().signum() == 0 &&
                    input.getStackInSlot(1).is(Items.STONE), "Partial prepayment must preserve the input");
            provider.store(cost.multiply(java.math.BigInteger.valueOf(count - 1)).add(java.math.BigInteger.ONE));
            for (int run = 1; run <= count; run++) {
                helper.assertTrue(eye.doModifyRecipe(second) == null, "Early tier unlock before run " + run);
                input.setStackInSlot(1, new ItemStack(Items.STONE));
                helper.assertTrue(logic.checkMatchedRecipeAvailable(first), "Paid simulation " + run);
                logic.onRecipeFinish();
                logic.resetRecipeLogic();
            }
            helper.assertTrue(provider.stored().signum() == 0 && eye.doModifyRecipe(second) != null &&
                    output.getStackInSlot(0).getCount() == count, "Incorrect payment, output or tier advancement");
        } finally {
            source.destroy();
        }
        helper.succeed();
    }

    private static void checkPigmentMixer(GameTestHelper helper) {
        var mixer = form(helper, MultiBlockI.PIGMENT_MIXER.get(), new BlockPos(26, 4, 5));
        helper.assertTrue(mixer.isFormed(), "Pigment mixer " + mixer.getDefaultPatternState().getErrors());
        helper.succeed();
    }

    private static void checkGreenhouse(GameTestHelper helper) {
        var greenhouse = (GreenhouseMachine) form(helper, MultiBlockD.GREENHOUSE.get());
        helper.assertTrue(greenhouse.isFormed(), "Greenhouse must form with the installed soil");
        var center = greenhouse.getBlockPos().relative(greenhouse.getFrontFacing().getOpposite(), 2);
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
            helper.assertTrue(helper.getLevel().getBlockState(center.offset(x, 3, z))
                    .is(GTBlocks.CASING_TEMPERED_GLASS.get()), "Skylight check must cover the greenhouse roof");
        }
        helper.assertTrue(GreenhouseMachine.adjustedProgress(30, 0) == 0 &&
                GreenhouseMachine.adjustedProgress(30, 12) == 20 &&
                GreenhouseMachine.adjustedProgress(3, 12) == 0 &&
                GreenhouseMachine.adjustedProgress(30, 13) == 30, "Greenhouse light thresholds");
        helper.succeed();
    }

    /** The Algae Farm grows 1 to 9 algae of a random kind a harvest without an alga in its bus. */
    private static void checkAlgaeFarm(GameTestHelper helper) {
        var farm = (AlgaeFarmMachine) form(helper, MultiBlockG.ALGAE_FARM.get());
        helper.assertTrue(farm.isFormed(), "The Algae Farm must form from its previewed blocks");
        var recipe = farm.createCustomRecipe();
        var output = com.gregtechceu.gtceu.api.recipe.RecipeHelper.getOutputItems(recipe).getFirst();
        helper.assertTrue(AlgaeFarmMachine.algae().contains(output.getItem()), "Without an alga the kind is random");
        helper.assertTrue(output.getCount() >= 1 && output.getCount() <= 9,
                "A harvest grows 1 to 9 algae, grew " + output.getCount());
        helper.assertTrue(recipe.duration == 200, "A harvest takes 10 seconds");
        if (net.neoforged.fml.ModList.get().isLoaded("ae2")) {
            var walls = farm.getDefaultPatternState().getCache().long2ObjectEntrySet().stream()
                    .filter(e -> e.getValue().getBlockState().is(GTBlocks.PLASTCRETE.get()))
                    .map(e -> BlockPos.of(e.getLongKey())).toList();
            var wall = GTBlocks.PLASTCRETE.get().defaultBlockState();
            var hatch = com.gregtechceu.gtceu.common.data.machines.GTAEMachines.FLUID_IMPORT_HATCH_ME.get().getBlock()
                    .defaultBlockState();
            // Only some of the walls take hatches
            BlockPos at = null;
            for (var pos : walls) {
                helper.getLevel().setBlockAndUpdate(pos, hatch);
                farm.checkAndFormStructure();
                if (farm.isFormed()) {
                    at = pos;
                    break;
                }
                helper.getLevel().setBlockAndUpdate(pos, wall);
            }
            var taken = at;
            helper.assertTrue(farm.isFormed() && farm.getParts().stream().anyMatch(part ->
                    part.self().getBlockPos().equals(taken)), "The farm takes an ME fluid input hatch " +
                    farm.getDefaultPatternState().getErrors());
        }
        helper.succeed();
    }

    /**
     * The Water Purification Plant links a purification unit 16 blocks away; the unit prepares as much water as the
     * plant's energy pays for; the flocculation and ozonation chances follow GTOCore's formulas.
     */
    /** Builds a machine's window on the server and syncs it once, which fails for widgets that clash or cannot sync. */
    public static void openWindow(GameTestHelper helper, com.gregtechceu.gtceu.api.machine.MetaMachine machine) {
        helper.assertTrue(machine instanceof com.gregtechceu.gtceu.api.machine.feature.IMuiMachine,
                machine.getDefinition().getId() + " has a window");
        var player = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(helper.getLevel());
        var factory = com.gregtechceu.gtceu.api.mui.factory.MachineUIFactory.INSTANCE;
        var data = new brachy.modularui.factory.PosGuiData(player, machine.getBlockPos());
        var settings = new brachy.modularui.screen.UISettings(
                brachy.modularui.api.RecipeViewerSettings.DUMMY);
        var manager = new brachy.modularui.value.sync.ModularSyncManager(false);
        var sync = new brachy.modularui.value.sync.PanelSyncManager(manager, true);
        var panel = factory.createPanel(data, sync, settings);
        brachy.modularui.widget.WidgetTree.collectSyncValues(sync, panel);
        data.addSyncHandlers(sync);
        factory.createContainer(1).construct(player, manager, settings, panel.getName(), data);
        manager.detectAndSendChanges(true);
    }

    private static List<String> keys(List<net.minecraft.network.chat.Component> lines) {
        return lines.stream().map(line -> ((net.minecraft.network.chat.contents.TranslatableContents) line.getContents())
                .getKey()).toList();
    }

    private static void checkWaterPurification(GameTestHelper helper) {
        var plant = (WaterPurificationPlantMachine) form(helper, MultiBlockB.WATER_PURIFICATION_PLANT.get());
        helper.assertTrue(plant.isFormed(), "The Water Purification Plant must form from its previewed blocks");
        var unit = (FlocculationPurificationUnitMachine) form(helper, MultiBlockB.FLOCCULATION_PURIFICATION_UNIT.get(),
                new BlockPos(19, 2, 1));
        helper.assertTrue(unit.isFormed(), "The Flocculation Purification Unit must form from its previewed blocks");
        // Units of other tests may be in range.
        var owner = UUID.randomUUID();
        plant.setOwnerUUID(owner);
        unit.setOwnerUUID(owner);
        helper.assertTrue(plant.createCustomRecipe() == null, "Without an energy buffer the plant does not run");
        plant.linkUnits();
        helper.assertTrue(plant.getUnits().contains(unit), "The plant links the unit 16 blocks away");

        helper.assertTrue(unit.prepare(128) == 0, "Without grade 2 water the unit does not run");
        var hatch = unit.getParts().stream()
                .filter(FluidHatchPartMachine.class::isInstance).map(FluidHatchPartMachine.class::cast)
                .filter(part -> part.tank.getHandlerIO() == IO.IN)
                .findFirst().orElseThrow();
        FluidTransfers.fill(hatch.tank, new FluidStack(WaterPurificationPlantMachine.grade(2), 10000));
        long eut = unit.prepare(128);
        helper.assertTrue(eut == 128, "128 EU/t pays for 64 mB at 4 EU/t per 2 mB, used " + eut);
        var input = com.gregtechceu.gtceu.api.recipe.RecipeHelper.getInputFluids(unit.getPreparedRecipe());
        helper.assertTrue(input.size() == 1 && input.getFirst().getAmount() == 64,
                "The unit takes 64 mB of grade 2 water, takes " + input);

        unit.setUnitParallel(1);
        eut = unit.prepare(10000);
        helper.assertTrue(eut == 2000, "One parallel is 1,000 mB at 4 EU/t per 2 mB, used " + eut);
        unit.setUnitParallel(0);
        helper.assertTrue(unit.getUnitParallel() == 1, "At least one parallel");
        var mode = com.gregtechceu.gtceu.common.item.behavior.PortableScannerBehavior.DisplayMode.SHOW_MACHINE_INFO;
        helper.assertTrue(keys(plant.getDataInfo(mode)).equals(List.of(
                "gtoceum_core.machine.water_purification_plant.units",
                "gtoceum_core.machine.water_purification_plant.idle")), "The scanner lists the idle unit");
        helper.assertTrue(unit.getDataInfo(mode).isEmpty(), "An idle unit has no chance of success");
        unit.getRecipeLogic().setStatus(com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic.Status.WORKING);
        helper.assertTrue(keys(unit.getDataInfo(mode)).equals(List.of(
                dev.gtoceum.core.common.machine.multiblock.water.WaterPurificationUnitMachine.SUCCESS_CHANCE)), "A running unit shows its chance of success");
        unit.getRecipeLogic().setStatus(com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic.Status.IDLE);
        openWindow(helper, plant);
        openWindow(helper, unit);
        helper.assertFalse(plant.isRangeShown(), "The link range starts hidden");
        plant.setRangeShown(true);
        helper.assertTrue(plant.isRangeShown(), "The link range can be shown");

        unit.setChlorideTaken(300000);
        helper.assertTrue(unit.getSuccessChance() == 30, "300,000 mB of chloride gives 30%");
        unit.setChlorideTaken(250000);
        helper.assertTrue(Math.abs(unit.getSuccessChance() - 0.625) < 1e-9,
                "A half level of extra chloride halves 20% five times, gave " + unit.getSuccessChance());
        helper.assertTrue(OzonationPurificationUnitMachine.ozoneChance(1020000) == 80,
                "1,020,000 mB of ozone gives 80%");
        helper.assertTrue(OzonationPurificationUnitMachine.ozoneChance(0) == 0, "No ozone gives 0%");

        var rivalPos = new BlockPos(10, 2, 4);
        helper.setBlock(rivalPos, MultiBlockB.WATER_PURIFICATION_PLANT.get().getBlock());
        var rival = (WaterPurificationPlantMachine) MetaMachine.getMachine(helper.getLevel(), helper.absolutePos(rivalPos));
        rival.setOwnerUUID(owner);
        rival.linkUnits();
        helper.assertTrue(rival.getUnits().isEmpty(), "A unit belongs to one plant");
        plant.invalidateStructure();
        rival.linkUnits();
        helper.assertTrue(rival.getUnits().contains(unit), "The unit of a broken plant is free for another");
        helper.getLevel().setBlockAndUpdate(plant.getBlockPos().above(), GTMachines.ENERGY_INPUT_HATCH[GTValues.HV].get()
                .getBlock().defaultBlockState());
        plant.checkAndFormStructure();
        helper.assertTrue(plant.isFormed(), "The plant must form with an HV energy hatch");
        plant.linkUnits();
        rival.linkUnits();
        helper.assertTrue(plant.getUnits().contains(unit) && rival.getUnits().isEmpty(),
                "A repaired plant takes its unit back from one that is not formed");

        hatch.tank.setFluidInTank(0, FluidStack.EMPTY);
        var power = plant.getEnergyContainer();
        power.changeEnergy(power.getEnergyCapacity());
        var plantWork = plant.getRecipeLogic();
        var unitWork = unit.getRecipeLogic();
        helper.startSequence().thenIdle(10).thenExecute(() -> {
            helper.assertFalse(plantWork.isWorking(), "Without water the plant waits");
            FluidTransfers.fill(hatch.tank, new FluidStack(WaterPurificationPlantMachine.grade(2), 1000));
        }).thenIdle(10).thenExecute(() -> {
            helper.assertTrue(plantWork.isWorking() && unitWork.isWorking(),
                    "Water that arrives in a unit starts the plant, " + plantWork.getBestFailureReason());
            power.changeEnergy(power.getEnergyCapacity());
            // Drop the live link while preserving the saved plant address on the working unit.
            unit.setOwnerUUID(UUID.randomUUID());
            plant.linkUnits();
            helper.assertTrue(!plant.getUnits().contains(unit), "A foreign unit must leave the active set");
            unit.setOwnerUUID(owner);
        }).thenIdle(25).thenExecute(() -> {
            helper.assertTrue(plantWork.getProgress() > 25 && plantWork.getProgress() == unitWork.getProgress(),
                    "The linked unit follows its plant again at " + unitWork.getProgress() + " of " + plantWork.getProgress());
            var outputs = fluidHatches(unit, IO.OUT);
            helper.assertTrue(outputs.size() == 1 && outputs.getFirst().tank.getTanks() == 1,
                    "The previewed flocculator must support a single outlet");
            var out = outputs.getFirst().tank;
            unit.setChlorideTaken(1000);
            plantWork.interruptRecipe();
            helper.assertTrue(plantWork.isIdle() && unitWork.isIdle() && !unit.hasPendingOutputs()
                            && out.getFluidInTank(0).isEmpty(), "Interrupting the plant must not finish a partial charge");

            var water = WaterPurificationPlantMachine.grade(2);
            hatch.tank.setFluidInTank(0, new FluidStack(water, 200));
            helper.assertTrue(unit.prepare(512) == 400, "Prepare a detached charge");
            unitWork.setupRecipe(unit.getPreparedRecipe());
            unitWork.setProgress(1);
            unit.setChlorideTaken(1000);
            helper.assertTrue(plant.createCustomRecipe() == null && unitWork.isIdle() && !unit.hasPendingOutputs()
                            && out.getFluidInTank(0).isEmpty(), "A new cycle must not settle an abandoned one-tick charge");

            // A small chloride dose gives exactly zero chance of upgrading this 200 mB charge.
            hatch.tank.setFluidInTank(0, new FluidStack(water, 200));
            plantWork.findAndHandleRecipe();
            helper.assertTrue(plantWork.isWorking() && unitWork.isWorking() && hatch.tank.getFluidInTank(0).isEmpty(),
                    "A fresh plant cycle must pay for 200 mB");
            unit.setChlorideTaken(1000);
            plantWork.setProgress(plantWork.getMaxProgress() - 1);
            plantWork.serverTick();
            var waste = GTOMaterials.FlocculationWasteSolution.getFluid();
            helper.assertTrue(plantWork.isIdle() && unitWork.isWaiting() && unit.hasPendingOutputs()
                            && amount(outputs, waste) == 1000, "The single outlet takes waste and retains the water");
            long energy = power.getEnergyStored();
            unitWork.serverTick();
            unitWork.onRecipeFinish();
            helper.assertTrue(amount(outputs, waste) == 1000 && unit.hasPendingOutputs(), "Waste was paid out only once");
            out.setFluidInTank(0, FluidStack.EMPTY);
            unitWork.serverTick();
            unitWork.serverTick();
            helper.assertTrue(amount(outputs, water) == 180 && unitWork.isIdle() && !unit.hasPendingOutputs()
                            && power.getEnergyStored() == energy, "Drain the exact remaining water without another charge");
        }).thenSucceed();
    }

    private static List<FluidHatchPartMachine> fluidHatches(MultiblockControllerMachine machine, IO io) {
        return machine.getParts().stream().filter(FluidHatchPartMachine.class::isInstance)
                .map(FluidHatchPartMachine.class::cast).filter(part -> part.tank.getHandlerIO() == io).toList();
    }

    private static long amount(List<FluidHatchPartMachine> hatches, Fluid fluid) {
        long amount = 0;
        for (var hatch : hatches) {
            for (int i = 0; i < hatch.tank.getTanks(); i++) {
                if (hatch.tank.getFluidInTank(i).is(fluid)) amount += hatch.tank.getFluidInTank(i).getAmount();
            }
        }
        return amount;
    }

    private static void fill(List<FluidHatchPartMachine> hatches, FluidStack stack) {
        for (var hatch : hatches) {
            for (int i = 0; i < hatch.tank.getTanks(); i++) hatch.tank.setFluidInTank(i, stack.copy());
        }
    }

    /** Swaps a casing beside the controller for a hatch. */
    private static FluidHatchPartMachine addHatch(MultiblockControllerMachine machine, Block hatch) {
        var level = machine.getLevel();
        var pos = machine.getBlockPos();
        var place = java.util.stream.Stream.of(pos.east(), pos.west(), pos.east().above(), pos.west().above())
                .filter(at -> level.getBlockEntity(at) == null).findFirst().orElseThrow();
        level.setBlockAndUpdate(place, hatch.defaultBlockState());
        return (FluidHatchPartMachine) MetaMachine.getMachine(level, place);
    }

    /** The first two units take their boosting water only when the cycle starts. */
    private static void checkPurificationBoost(GameTestHelper helper) {
        var clarifier = checkBoost(helper, (ClarifierPurificationUnitMachine) form(helper, MultiBlockB.CLARIFIER_PURIFICATION_UNIT.get(),
                new BlockPos(16, 2, 1)), Fluids.WATER, 4, 900 / 16, 70, 100);
        int ozone = OzonationPurificationUnitMachine.ozoneChance(20000);
        var ozonation = checkBoost(helper, (OzonationPurificationUnitMachine) form(helper, MultiBlockB.OZONATION_PURIFICATION_UNIT.get(),
                new BlockPos(16, 2, 16)), WaterPurificationPlantMachine.grade(1), 3, 900 / 4, ozone, ozone + 20);
        helper.runAfterDelay(6, () -> {
            clarifier.run();
            ozonation.run();
            helper.succeed();
        });
    }

    /** A cycle of 10,000 mB of water, which gives 9,000 mB, with and without water of a higher grade. */
    private static Runnable checkBoost(GameTestHelper helper, WaterPurificationUnitMachine unit, Fluid water, int grade,
                                       int boost, int plain, int boosted) {
        var name = unit.getClass().getSimpleName();
        helper.assertTrue(unit.isFormed(), name + " must form from its previewed blocks");
        var input = addHatch(unit, GTMachines.FLUID_IMPORT_HATCH_4X[GTValues.IV].get().getBlock());
        addHatch(unit, GTMachines.FLUID_EXPORT_HATCH[GTValues.IV].get().getBlock());
        unit.invalidateStructure();
        unit.checkAndFormStructure();
        helper.assertTrue(unit.isFormed(), name + " must form with these hatches");
        var inputs = List.of(input);
        var outputs = fluidHatches(unit, IO.OUT);
        var better = WaterPurificationPlantMachine.grade(grade);
        long eut = 5000 * unit.multiple;

        FluidTransfers.fill(input.tank, new FluidStack(GTOMaterials.Ozone.getFluid(), 20000));
        FluidTransfers.fill(input.tank, new FluidStack(water, 1));
        helper.assertTrue(unit.prepare(eut) == 0, name + " gives nothing for 1 mB of water, so it does not run");
        FluidTransfers.fill(input.tank, new FluidStack(water, 9999));
        helper.assertTrue(unit.prepare(eut) == eut && unit.getSuccessChance() == plain,
                name + " runs without boosting water, at " + unit.getSuccessChance() + "%");
        FluidTransfers.fill(input.tank, new FluidStack(better, 1000));
        fill(outputs, new FluidStack(Fluids.LAVA, 1));
        helper.assertTrue(unit.prepare(eut) == 0 && amount(inputs, better) == 1000,
                name + " leaves its boosting water while the output is full, " + amount(inputs, better));
        fill(outputs, FluidStack.EMPTY);
        helper.assertTrue(unit.prepare(eut) == eut && unit.getSuccessChance() == boosted && amount(inputs, better) == 1000,
                name + " prepares a boosted cycle, at " + unit.getSuccessChance() + "%");
        unit.getRecipeLogic().setupRecipe(unit.getPreparedRecipe());
        helper.assertTrue(unit.getRecipeLogic().isWorking() && amount(inputs, water) == 0 &&
                amount(inputs, better) == 1000 - boost, name + " takes " + boost + " mB of boosting water at the start, left " +
                amount(inputs, better));
        var work = unit.getRecipeLogic();
        var rolled = com.gregtechceu.gtceu.api.recipe.RecipeHelper.getOutputFluids(work.getLastRecipe()).getFirst().copy();
        fill(outputs, new FluidStack(Fluids.LAVA, 1));
        work.setProgress(work.getMaxProgress());
        work.onRecipeFinish();
        work.serverTick();
        helper.assertTrue(work.isWaiting() && unit.hasPendingOutputs() && rolled.getAmount() == 9000
                        && amount(outputs, rolled.getFluid()) == 0, name + " holds the exact pre-rolled water");
        var level = helper.getLevel();
        var pos = unit.getBlockPos();
        var state = unit.getBlockState();
        var tag = unit.saveWithFullMetadata(level.registryAccess());
        level.removeBlockEntity(pos);
        var loaded = (WaterPurificationUnitMachine) net.minecraft.world.level.block.entity.BlockEntity.loadStatic(
                pos, state, tag, level.registryAccess());
        helper.assertTrue(loaded != null && loaded != unit, name + " restores a fresh unit from the paid save");
        level.setBlockEntity(loaded);
        return () -> {
            helper.assertTrue(loaded.isFormed() && loaded.hasPendingOutputs() && loaded.prepare(eut) == 0,
                    name + " keeps a blocked outlet after reload and refuses a second charge");
            var drains = fluidHatches(loaded, IO.OUT);
            var feeds = fluidHatches(loaded, IO.IN);
            fill(drains, FluidStack.EMPTY);
            for (int i = 0; i < 3; i++) loaded.getRecipeLogic().serverTick();
            helper.assertTrue(loaded.getRecipeLogic().isIdle() && !loaded.hasPendingOutputs()
                            && amount(drains, rolled.getFluid()) == 9000 && amount(feeds, better) == 1000 - boost
                            && amount(feeds, water) == 0, name + " releases the original roll exactly once without a refill");
        };
    }

    /**
     * The Extreme Temperature Fluctuation unit cools with liquid helium and gives back helium gas, and its water boils
     * off once; the laser wants the glass lenses in rainbow order; the degasser's signal names its fluid. The signals
     * of both go off with the cycle.
     */
    private static void checkUpperPurificationUnits(GameTestHelper helper) {
        var unit = (ExtremeTemperatureFluctuationPurificationUnitMachine) form(helper,
                MultiBlockB.EXTREME_TEMPERATURE_FLUCTUATION_PURIFICATION_UNIT.get(), new BlockPos(25, 2, 10));
        helper.assertTrue(unit.isFormed(), "The Extreme Temperature Fluctuation unit must form from its previewed blocks");
        var water = fluidHatches(unit, IO.IN).getFirst().tank;
        var coolant = fluidHatches(unit, IO.IN).getLast().tank;
        var outputs = fluidHatches(unit, IO.OUT);
        FluidTransfers.fill(coolant, GTMaterials.Helium.getFluid(FluidStorageKeys.LIQUID, 1000));
        unit.tickHeat();
        helper.assertTrue(coolant.getFluidInTank(0).getAmount() == 1000, "Without water the unit takes no helium");
        FluidTransfers.fill(water, new FluidStack(WaterPurificationPlantMachine.grade(4), 500));
        helper.assertTrue(unit.prepare(4000) == 4000, "500 mB at 16 EU/t per 2 mB take 4,000 EU/t");
        unit.tickHeat();
        helper.assertTrue(unit.getHeat() == 4, "100 mB of liquid helium cools 298 K to the 4 K floor, read " +
                unit.getHeat());
        helper.assertTrue(coolant.getFluidInTank(0).getAmount() == 900, "A second takes 100 mB of liquid helium");
        long helium = amount(outputs, GTMaterials.Helium.getFluid());
        helper.assertTrue(helium == 100, "The helium comes back as 100 mB of gas, gave " + helium);
        coolant.setFluidInTank(0, GTMaterials.Helium.getFluid(FluidStorageKeys.PLASMA, 10));
        unit.setHeat(12400);
        unit.tickHeat();
        long steam = amount(outputs, GTOMaterials.SupercriticalSteam.getFluid());
        helper.assertTrue(steam == 4500 && unit.getHeat() == 298 && unit.getSuccessChance() == 0,
                "Above 12,500 K 500 mB of water boil off as 4,500 mB of steam, gave " + steam);
        fill(outputs, FluidStack.EMPTY);
        unit.setHeat(12600);
        unit.tickHeat();
        unit.afterWorking();
        helper.assertTrue(outputs.stream().allMatch(part -> part.tank.getFluidInTank(0).isEmpty()),
                "Water that boiled off gives no more steam and no purified water");

        var laser = (HighEnergyLaserPurificationUnitMachine) form(helper,
                MultiBlockB.HIGH_ENERGY_LASER_PURIFICATION_UNIT.get(), new BlockPos(25, 2, 30));
        helper.assertTrue(laser.isFormed(), "The High Energy Laser unit must form from its previewed blocks");
        var lens = indicator(laser);
        lens.setRedstoneSignalOutput(15);
        laser.afterWorking();
        helper.assertTrue(lens.getRedstoneSignalOutput() == 0, "The lens signal goes off when the cycle ends");
        lens.setRedstoneSignalOutput(15);
        laser.invalidateStructure();
        helper.assertTrue(lens.getRedstoneSignalOutput() == 0, "The lens signal goes off when the unit breaks");

        var degasser = (ResidualDecontaminantDegasserPurificationUnitMachine) form(helper,
                MultiBlockB.RESIDUAL_DECONTAMINANT_DEGASSER_PURIFICATION_UNIT.get(), new BlockPos(25, 2, 45));
        helper.assertTrue(degasser.isFormed(), "The degasser must form from its previewed blocks");
        var control = indicator(degasser);
        control.setRedstoneSignalOutput(15);
        helper.assertTrue(degasser.beforeWorking(null) && control.getRedstoneSignalOutput() < 15 && FluidStack.matches(
                degasser.getRequested(), ResidualDecontaminantDegasserPurificationUnitMachine.requested(
                        control.getRedstoneSignalOutput())), "The signal names the fluid that the cycle requests");
        control.setRedstoneSignalOutput(13);
        degasser.invalidateStructure();
        helper.assertTrue(control.getRedstoneSignalOutput() == 0, "The request goes off when the unit breaks");

        helper.assertTrue(HighEnergyLaserPurificationUnitMachine.lens(0) ==
                com.gregtechceu.gtceu.common.data.GTItems.GLASS_LENSES.get(net.minecraft.world.item.DyeColor.RED).get(),
                "The laser starts with the red lens");
        helper.assertTrue(ResidualDecontaminantDegasserPurificationUnitMachine.requested(12).isEmpty(),
                "Signal 12 asks for no fluid");
        helper.assertTrue(ResidualDecontaminantDegasserPurificationUnitMachine.requested(13).getAmount() == 2000 &&
                ResidualDecontaminantDegasserPurificationUnitMachine.requested(13).getFluid() ==
                        GTMaterials.Neutronium.getFluid(), "Signal 13 asks for 2,000 mB of neutronium");
        helper.succeed();
    }

    private static IndicatorHatchPartMachine indicator(MultiblockControllerMachine machine) {
        return machine.getParts().stream().filter(IndicatorHatchPartMachine.class::isInstance)
                .map(IndicatorHatchPartMachine.class::cast).findFirst().orElseThrow();
    }

    private static void checkCoilTemperature(GameTestHelper helper) {
        try {
            checkCoilModifiers(helper);
            dev.gtoceum.core.api.pattern.CoilPowerTest.check(helper);
            helper.succeed();
        } catch (RuntimeException failure) {
            // A message-less exception also crashes the GameTest server's final failure summary.
            GtoceumCore.LOGGER.error("gto_coil_temperature failed", failure);
            if (failure.getMessage() != null) throw failure;
            throw new IllegalStateException("gto_coil_temperature failed with " + failure, failure);
        }
    }

    /** Check the discount limits, coil temperature and the dryer's heat and parallel gates. */
    private static void checkCoilModifiers(GameTestHelper helper) {
        for (int voltage : new int[] {1, 30, 47, 120, 480, 1920}) {
            var job = GTRecipeTypes.CRACKING_RECIPES.get().recipeBuilder(GtoceumCore.id("test_cracker"))
                    .duration(100).EUt(voltage).build();
            for (int tier = 0; tier <= 15; tier++) {
                var discounted = GTRecipeModifiers.crackerCoilDiscount(tier).apply(job);
                int expected = Math.max(1, voltage * (10 - Math.min(tier, 8)) / 10);
                helper.assertTrue(GTRecipeModifiers.crackerEnergyPercent(tier) == Math.max(20, 100 - 10 * tier)
                                && discounted != null && discounted.getInputEUt().getTotalEU() == expected
                                && discounted.duration == 100 && job.getInputEUt().getTotalEU() == voltage,
                        "Cracker at coil tier " + tier + " must use " + expected + " EU/t for the " + voltage + " EU/t job");
            }
        }
        var parallel = GTRecipeTypes.CRACKING_RECIPES.get().recipeBuilder(GtoceumCore.id("test_parallel_discount"))
                .duration(100).EUt(120, 4).build();
        var charged = GTRecipeModifiers.crackerCoilDiscount(15).apply(parallel);
        helper.assertTrue(charged != null && charged.getInputEUt().amperage() == 4
                        && charged.getInputEUt().getTotalEU() == 96,
                "Cracker coils reduce voltage and keep the four-amp load");
        var steel = GTRecipeTypes.BLAST_RECIPES.get().recipeBuilder(GtoceumCore.id("test_blast_discount"))
                .duration(100).EUt(120).build();
        for (int[] point : new int[][] {{2428, 120}, {3328, 114}, {96000, 1}}) {
            var discounted = GTRecipeModifiers.blastFurnaceCoilDiscount(2428, point[0]).apply(steel);
            helper.assertTrue(discounted != null && discounted.getInputEUt().getTotalEU() == point[1]
                            && steel.getInputEUt().getTotalEU() == 120,
                    "Blast furnace coils at " + point[0] + " K must charge " + point[1] + " EU/t");
        }
        var furnace = (dev.gtoceum.core.api.machine.multiblock.CoilMultiblockMachine) form(helper,
                MultiBlockA.VACUUM_DRYING_FURNACE.get());
        helper.assertTrue(furnace.isFormed(), "The Vacuum Drying Furnace must form from its previewed blocks");
        int coil = furnace.getCoilType().getCoilTemperature();
        int bonus = 100 * Math.max(0, furnace.getTier() - GTValues.MV);
        helper.assertTrue(furnace.getTemperature() == coil + bonus,
                "The voltage bonus adds 100 K per tier above MV, read " + furnace.getTemperature());
        var tooHot = GTORecipeTypes.VACUUM_DRYING_RECIPES.get().recipeBuilder(GtoceumCore.id("hot_drying"))
                .blastFurnaceTemp(coil + 10000).duration(20).EUt(8).build();
        helper.assertTrue(ProductionModifiers.DRYER.applyModifier(furnace, tooHot) == null,
                "Drying furnace accepted an overheated job");
        var welding = GTORecipeTypes.LASER_WELDER_RECIPES.get().recipeBuilder(GtoceumCore.id("laser_speed"))
                .duration(100).EUt(32).build();
        var precision = GTORecipeTypes.PRECISION_LASER_ENGRAVER_RECIPES.get()
                .recipeBuilder(GtoceumCore.id("precision_speed")).duration(100).EUt(32).build();
        helper.assertTrue(ProductionModifiers.LASER.applyModifier(furnace, welding).duration == 20
                && ProductionModifiers.LASER.applyModifier(furnace, precision).duration == 100,
                "Laser welder bonus leaked to precision engraving");
        helper.assertTrue(ProductionModifiers.SWARM.applyModifier(furnace, precision).duration == 5
                && precision.duration == 100, "Swarm multiplier mutated source recipe");
        helper.assertTrue(ProductionModifiers.depositionDuration(5400) == 0.8
                && Math.abs(ProductionModifiers.depositionDuration(14400) - 0.32) < 1e-8
                && ProductionModifiers.depositionDuration(23400) == 0.2, "CVD heat scaling and floor");
        furnace.checkTemperature(false);
        helper.assertTrue(furnace.getTemperature() == coil, "Without the voltage bonus the temperature is the coils'");
        helper.assertTrue(furnace.getCoilParallel() == 1L << (coil / 900), "The coil parallel doubles every 900 K");
        GTRecipe hot = com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder.ofRaw()
                .blastFurnaceTemp(coil + 1).duration(20).build();
        helper.assertTrue(furnace.rejectRecipe(hot) != null, "A checked machine refuses a recipe hotter than its coils");
        GTRecipe warm = com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder.ofRaw()
                .blastFurnaceTemp(coil).duration(20).build();
        helper.assertTrue(furnace.rejectRecipe(warm) == null, "A checked machine runs a recipe at its temperature");
        furnace.heat(true, false);
        helper.assertTrue(furnace.rejectRecipe(hot) == null, "An unchecked machine runs a recipe of any temperature");
    }

    private static void checkResearch(GameTestHelper helper) {
        var pos = new BlockPos(10, 2, 10);
        helper.setBlock(pos, GTMachines.SCANNER[GTValues.LuV].get().getBlock());
        // WorkableTieredMachine attaches the scanner's recipe handlers during onLoad.
        helper.runAfterDelay(2, () -> checkResearch(helper, pos));
    }

    private static void checkPlantExtensions(GameTestHelper helper) {
        var plant = (dev.gtoceum.core.common.machine.multiblock.electric.processing.ProcessingPlantMachine)
                form(helper, MultiBlockD.PROCESSING_PLANT.get(), new BlockPos(6, 8, 6));
        helper.assertTrue(plant.isFormed() && plant.getTier() > 0 && plant.getParallelLimit() == 8L * plant.getTier(),
                "Extended plant tier=" + plant.getTier() + " parallel=" + plant.getParallelLimit()
                        + " errors=" + plant.getDefaultPatternState().getErrors());
        var cooler = (dev.gtoceum.core.common.machine.multiblock.electric.processing.CompoundExtremeCoolingMachine)
                form(helper, MultiBlockF.COMPOUND_EXTREME_COOLING_UNIT.get(), new BlockPos(42, 14, 37));
        helper.assertTrue(cooler.hasWings() && cooler.getDefinition().getRecipeTypes().length == 3,
                "Cooling wings and three modes required " + cooler.getDefaultPatternState().getErrors());
        helper.succeed();
    }

    private static void checkReactors(GameTestHelper helper) {
        var reactor = (dev.gtoceum.core.common.machine.multiblock.electric.FissionReactorMachine)
                form(helper, MultiBlockD.FISSION_REACTOR.get(), new BlockPos(10, 10, 10));
        var level = helper.getLevel();
        var job = recipe(helper, "fission_reactor/reactor_uranium_dual");
        helper.assertTrue(reactor.isFormed() && reactor.doModifyRecipe(job) == null, "Empty reactor formed="
                + reactor.isFormed() + " limit=" + reactor.getParallelLimit() + " errors="
                + reactor.getDefaultPatternState().getErrors());
        var interior = reactor.getDefaultPatternState().getCache().long2ObjectEntrySet().stream()
                .filter(entry -> entry.getValue().getBlockState().isAir())
                .map(entry -> BlockPos.of(entry.getLongKey())).collect(java.util.stream.Collectors.toSet());
        var fuel = interior.stream().filter(p -> interior.contains(p.east())).findFirst().orElseThrow();
        reactor.invalidateStructure();
        level.setBlockAndUpdate(fuel, GTOBlocks.FISSION_FUEL_COMPONENT.get().defaultBlockState());
        level.setBlockAndUpdate(fuel.east(), GTOBlocks.FISSION_COOLER_COMPONENT.get().defaultBlockState());
        reactor.checkStructurePattern(DEFAULT_STRUCTURE);
        reactor.checkAndFormStructure();
        helper.assertTrue(reactor.getParallelLimit() == 1 && reactor.cooling() == 8, "Count adjacent cooling");
        var feed = reactor.getParts().stream().filter(ItemBusPartMachine.class::isInstance)
                .map(ItemBusPartMachine.class::cast).filter(bus -> bus.getInventory().getHandlerIO() == IO.IN)
                .findFirst().orElseThrow().getInventory().storage;
        feed.setStackInSlot(0, GTOItems.REACTOR_URANIUM_DUAL.asStack());
        var work = reactor.getRecipeLogic();
        work.setupRecipe(job.copy());
        reactor.updateHeat();
        helper.assertTrue(work.isWorking() && reactor.temperature() == 303, "Heat rises without coolant");
        var tanks = reactor.getParts().stream().filter(FluidHatchPartMachine.class::isInstance)
                .map(FluidHatchPartMachine.class::cast).toList();
        var cold = tanks.stream().filter(h -> h.tank.getHandlerIO() == IO.IN).findFirst().orElseThrow().tank;
        var hot = tanks.stream().filter(h -> h.tank.getHandlerIO() == IO.OUT).findFirst().orElseThrow().tank;
        FluidTransfers.fill(cold, GTMaterials.SodiumPotassium.getFluid(160));
        for (int i = 0; i < hot.getTanks(); i++) hot.setFluidInTank(i, GTMaterials.Water.getFluid(1000));
        reactor.updateHeat();
        helper.assertTrue(cold.getFluidInTank(0).getAmount() == 160 && reactor.temperature() == 308,
                "A blocked hatch preserves coolant");
        for (int i = 0; i < hot.getTanks(); i++) hot.setFluidInTank(i, FluidStack.EMPTY);
        reactor.updateHeat();
        helper.assertTrue(cold.getFluidInTank(0).isEmpty() && hot.getFluidInTank(0).getAmount() == 160 &&
                hot.getFluidInTank(0).is(GTOMaterials.HotSodiumPotassium.getFluid()) &&
                work.getProgress() > 0 && reactor.temperature() == 308, "Cooling advances work and returns hot coolant");
        hot.setFluidInTank(0, FluidStack.EMPTY);
        for (int i = 0; i < 104; i++) reactor.updateHeat();
        FluidTransfers.fill(cold, GTMaterials.SodiumPotassium.getFluid(160));
        reactor.updateHeat();
        helper.assertTrue(reactor.temperature() == 828 && cold.getFluidInTank(0).isEmpty() &&
                hot.getFluidInTank(0).is(GTOMaterials.SupercriticalSodiumPotassium.getFluid()) &&
                hot.getFluidInTank(0).getAmount() == 160, "Above 825 K the reactor must return supercritical coolant");
        var breeder = (dev.gtoceum.core.common.machine.multiblock.electric.FastNeutronBreederReactor)
                form(helper, MultiBlockH.FAST_NEUTRON_BREEDER_REACTOR.get(), new BlockPos(46, 16, 34));
        var breed = recipe(helper, "fast_neutron_breeder_reactor/thorium_depleted_breeder_rod");
        helper.assertTrue(breeder.isFormed() && breeder.doModifyRecipe(breed) == null, "No breeder work below flux");
        var source = breeder.getParts().stream().filter(ItemBusPartMachine.class::isInstance)
                .map(ItemBusPartMachine.class::cast).filter(bus -> bus.getInventory().getHandlerIO() == IO.IN)
                .findFirst().orElseThrow().getInventory().storage;
        source.setStackInSlot(0, ChemicalHelper.get(GTOTagPrefix.PARTICLE_SOURCE, GTOMaterials.Californium252Source));
        source.setStackInSlot(1, GTItems.NEUTRON_REFLECTOR.asStack());
        breeder.updateFlux();
        helper.assertTrue(breeder.flux() == 1021 && source.getStackInSlot(0).isEmpty()
                && !source.getStackInSlot(1).isEmpty(), "Source consumed once, reflector stays installed");
        helper.succeed();
    }

    private static void checkExchange(GameTestHelper helper) {
        var exchanger = form(helper, MultiBlockD.HEAT_EXCHANGER.get(), new BlockPos(15, 10, 16));
        helper.assertTrue(exchanger.isFormed(), "Exchanger " + exchanger.getDefaultPatternState().getErrors());
        var cap = com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability.CAP;
        for (var id : java.util.List.of("hot_sodium_potassium", "supercritical_sodium_potassium")) {
            var recipe = recipe(helper, "heat_exchanger/" + id);
            var cold = dev.gtoceum.core.common.machine.multiblock.noenergy.HeatExchangerMachine.cycle(recipe, 600);
            var hot = dev.gtoceum.core.common.machine.multiblock.noenergy.HeatExchangerMachine.cycle(recipe, 800);
            var original = recipe.getOutputContents(cap);
            helper.assertTrue(original.size() == 3 && cold.getOutputContents(cap).size() == 2
                    && hot.getOutputContents(cap).size() == 2 && hot.getInputContents(cap).size() == 2
                    && cold.getOutputContents(cap).getLast() == original.get(1)
                    && hot.getOutputContents(cap).getLast() == original.get(2),
                    "Select one steam grade without changing shared recipes " + id);
        }
        var magnetic = (dev.gtoceum.core.common.machine.multiblock.generator.MagneticFluidGeneratorMachine)
                form(helper, GeneratorMultiblock.MAGNETIC_FLUID_GENERATOR.get(), new BlockPos(48, 14, 38));
        helper.assertTrue(magnetic.isFormed(), "Plasma generator " + magnetic.getDefaultPatternState().getErrors());
        helper.assertTrue(magnetic.getParallelLimit() == 64L * 81,
                "IV accelerator parallel " + magnetic.getParallelLimit());
        var plasma = com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder.ofRaw().duration(40).EUt(-32).build();
        var extended = magnetic.getOwnModifier(plasma).apply(plasma);
        helper.assertTrue(extended != null && extended.duration == 80, "Accelerator doubles fuel duration");
        var pos = new BlockPos(3, 6, 5);
        helper.setBlock(pos, GTOMachines.WIRELESS_ENERGY_INTERFACE_HATCH.get().getBlock());
        var hatch = (dev.gtoceum.core.common.wireless.energy.WirelessEnergyHatch)
                MetaMachine.getMachine(helper.getLevel(), helper.absolutePos(pos));
        long peak = recipe(helper, "annihilate_generator/infinity_antimatter_fuel_rod").getOutputEUt().getTotalEU();
        helper.assertTrue(peak > 0 && hatch.energyContainer.changeEnergy(peak) == peak, "Peak generator buffer");
        hatch.transfer();
        helper.assertTrue(hatch.energyContainer.getEnergyStored() == peak, "Disconnected port preserves charge");
        var owner = java.util.UUID.randomUUID();
        var level = helper.getLevel();
        var tower = buildTower(level, helper.absolutePos(new BlockPos(10, 6, 5)), owner);
        helper.assertTrue(tower.isFormed(), "Generator test tower");
        tower.store(tower.capacity());
        hatch.setOwnerUUID(owner);
        // Exercise the generator output port without building the entire Artificial Star.
        hatch.addedToController(magnetic, DEFAULT_STRUCTURE);
        var node = MEGridFixture.power(level, tower);
        MEGridFixture.join(node, hatch);
        try {
            hatch.transfer();
            helper.assertTrue(hatch.energyContainer.getEnergyStored() == peak && tower.stored().equals(tower.capacity()),
                    "Full tower rejects the peak pulse without loss");
            long released = tower.throughput() / 2;
            helper.assertTrue(WirelessGrid.transfer(node, GTValues.LV, released, false,
                    level.getGameTime()) == released, "Make space in the tower");
            hatch.transfer();
            helper.assertTrue(hatch.energyContainer.getEnergyStored() == peak - released &&
                    tower.stored().equals(tower.capacity()), "Deposit only the freed capacity");
        } finally {
            hatch.removedFromController(magnetic);
        }
        helper.succeed();
    }

    private static void checkDrones(GameTestHelper helper) {
        var center = (dev.gtoceum.core.api.machine.multiblock.DroneControlCenterMachine)
                form(helper, MultiBlockG.DRONE_CONTROL_CENTER.get(), new BlockPos(24, 12, 24));
        var owner = java.util.UUID.randomUUID();
        center.setOwnerUUID(owner);
        helper.assertTrue(center.isFormed(), "Drone center " + center.getDefaultPatternState().getErrors());
        var hangar = (dev.gtoceum.core.common.machine.multiblock.part.DroneHatchPartMachine)
                center.getParts().stream().filter(p -> p instanceof dev.gtoceum.core.common.machine.multiblock.part.DroneHatchPartMachine)
                        .findFirst().orElseThrow();
        var storage = hangar.getInventory().storage;
        storage.setStackInSlot(0, GTOItems.HV_DRONE.asStack());
        var installed = com.gregtechceu.gtceu.api.capability.GTCapabilityHelper.getElectricItem(storage.getStackInSlot(0));
        installed.charge(10000, GTValues.HV, true, false);
        var pos = new BlockPos(9, 12, 9);
        helper.setBlock(pos, GTMachines.MAINTENANCE_HATCH.get().getBlock());
        var hatch = (com.gregtechceu.gtceu.common.machine.multiblock.part.MaintenanceHatchPartMachine)
                MetaMachine.getMachine(helper.getLevel(), helper.absolutePos(pos));
        hatch.setOwnerUUID(java.util.UUID.randomUUID());
        hatch.setMaintenanceProblems((byte) 0);
        for (int i = 0; i < 81; i++) center.dispatch();
        helper.assertTrue(installed.getCharge() == 10000 && hatch.getMaintenanceProblems() == 0, "Skip other teams");
        hatch.setOwnerUUID(owner);
        for (int i = 0; i < 81; i++) center.dispatch();
        var drone = storage.extractItem(0, 1, false);
        var charge = com.gregtechceu.gtceu.api.capability.GTCapabilityHelper.getElectricItem(drone);
        helper.assertTrue(charge.getCharge() == 10000 - GTValues.VA[GTValues.HV] && hatch.getMaintenanceProblems() == 63,
                "One service flight " + charge.getCharge() + " maintenance " + hatch.getMaintenanceProblems());
        var level = helper.getLevel();
        var carrier = net.neoforged.neoforge.common.util.FakePlayerFactory.get(level,
                new com.mojang.authlib.GameProfile(owner, "Drone-Test"));
        carrier.setPos(hatch.getBlockPos().getCenter());
        var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
        carrier.setItemInHand(hand, drone);
        hatch.setMaintenanceProblems((byte) 0);
        drone.getItem().use(level, carrier, hand);
        long before = charge.getCharge();
        // A handheld HV drone covers a 5x5 chunk square in 25 ticks.
        for (int i = 1; i <= 50; i++) {
            int tick = i;
            helper.runAfterDelay(i, () -> {
                drone.getItem().inventoryTick(drone, level, carrier, null);
                if (tick == 25) {
                    helper.assertTrue(hatch.getMaintenanceProblems() == 63 &&
                            charge.getCharge() == before - GTValues.VA[GTValues.HV], "Handheld maintenance");
                    drone.getItem().use(level, carrier, hand);
                    hatch.setMaintenanceProblems((byte) 0);
                } else if (tick == 50) {
                    helper.assertTrue(hatch.getMaintenanceProblems() == 0 &&
                            charge.getCharge() == before - GTValues.VA[GTValues.HV], "Recall stops maintenance");
                    carrier.setItemInHand(hand, ItemStack.EMPTY);
                    helper.succeed();
                }
            });
        }
    }

    private static void checkDrilling(GameTestHelper helper) {
        var miner = (dev.gtoceum.core.common.machine.multiblock.electric.miner.DigitalMiner)
                form(helper, MultiBlockA.DIGITAL_MINER.get(), new BlockPos(10, 12, 10));
        helper.assertTrue(miner.isFormed() && miner.getRecipeLogic().getCurrentRadius() <= 128
                && !miner.drainInput(true), "Digital miner needs energy");
        miner.getRecipeLogic().resetArea(false);
        helper.assertTrue(miner.shownArea() == null, "The mining area is hidden at first");
        miner.setShowRange(true);
        helper.assertTrue(miner.shownArea() == null, "No footprint before planning");
        miner.setShowRange(false);
        var planned = dev.gtoceum.core.api.mining.MiningFixtures.preview(miner.getRecipeLogic(), helper.getLevel());
        miner.setShowRange(true);
        var area = miner.shownArea();
        helper.assertTrue(area != null && area.getXsize() == planned.width() && area.getZsize() == planned.width()
                        && area.getYsize() == planned.depth() && area.minX == planned.x() - planned.radius()
                        && area.minZ == planned.z() - planned.radius()
                        && area.minY == Math.min(planned.y(), planned.yAt(planned.end() - 1)),
                "The overlay must match the approved work envelope " + area);
        var rig = (dev.gtoceum.core.common.machine.multiblock.electric.voidseries.INFFluidDrillMachine)
                form(helper, MultiBlockD.INFINITY_FLUID_DRILLING_RIG.get(), new BlockPos(19, 12, 48));
        helper.assertTrue(rig.isFormed() && rig.getTier() >= GTValues.ZPM, "Rig power tier " + rig.getTier());
        var level = helper.getLevel();
        var data = com.gregtechceu.gtceu.api.data.worldgen.bedrockfluid.BedrockFluidVeinSavedData.getOrCreate(level);
        var key = new net.minecraft.world.level.ChunkPos(rig.getBlockPos().getX() >> 4, rig.getBlockPos().getZ() >> 4);
        var deposit = level.registryAccess().lookupOrThrow(GTRegistries.Keys.BEDROCK_FLUID).listElements()
                .filter(e -> e.value().canGenerate()).findFirst().orElseThrow();
        var entry = new com.gregtechceu.gtceu.api.data.worldgen.bedrockfluid.FluidVeinWorldEntry(deposit, 100, 5000);
        var saved = data.veinFluids.put(key, entry);
        try {
            helper.assertTrue(rig.createCustomRecipe() != null && entry.getOperationsRemaining() == 5000,
                    "Infinite drilling preserves the local vein");
        } finally {
            if (saved == null) data.veinFluids.remove(key);
            else data.veinFluids.put(key, saved);
        }
        var advanced = (dev.gtoceum.core.common.machine.multiblock.electric.voidseries.AdvancedInfiniteDrillMachine)
                form(helper, MultiBlockC.ADVANCED_INFINITE_DRILLER.get(), new BlockPos(48, 12, 32));
        helper.assertTrue(advanced.isFormed() && advanced.createCustomRecipe() == null,
                "Cold drill should idle " + advanced.getDefaultPatternState().getErrors());
        var bus = (com.gregtechceu.gtceu.common.machine.multiblock.part.ItemBusPartMachine)
                advanced.getParts().stream().filter(p -> PartAbility.IMPORT_ITEMS.isApplicable(p.getDefinition().getBlock()))
                        .findFirst().orElseThrow();
        var tank = advanced.getParts().stream().filter(FluidHatchPartMachine.class::isInstance)
                .map(FluidHatchPartMachine.class::cast).filter(h -> h.tank.getHandlerIO() == IO.IN).findFirst().orElseThrow().tank;
        tank.setFluidInTank(0, GTOMaterials.BlazeCube.getFluid(5000));
        advanced.updateHeat();
        helper.assertTrue(advanced.temperature() == 300, "Heat requires a drill head");
        bus.getInventory().storage.setStackInSlot(0, ChemicalHelper.get(TagPrefix.toolHeadDrill, GTMaterials.Steel));
        advanced.updateHeat();
        helper.assertTrue(advanced.temperature() == 1300 && advanced.createCustomRecipe() == null,
                "One heat charge remains below operating temperature " + advanced.temperature());
        helper.succeed();
    }

    private static void checkVoidExtraction(GameTestHelper helper) {
        var owner = java.util.UUID.randomUUID();
        var mine = (dev.gtoceum.core.api.mining.MineController) form(helper, MultiBlockA.VOID_MINER.get(),
                new BlockPos(16, 12, 24));
        mine.setOwnerUUID(owner);
        helper.assertTrue(mine.isFormed(), "Remote mining controller");
        var record = dev.gtoceum.core.api.recipe.DimensionRecords.stack(net.minecraft.world.level.Level.OVERWORLD);
        var recordBus = (com.gregtechceu.gtceu.common.machine.multiblock.part.ItemBusPartMachine)
                mine.getParts().stream().filter(p -> PartAbility.IMPORT_ITEMS.isApplicable(p.getDefinition().getBlock()))
                        .findFirst().orElseThrow();
        recordBus.getInventory().storage.setStackInSlot(0, record);
        mine.getRecipeLogic().serverTick();
        helper.assertTrue(!mine.getRecipeLogic().isWorking() && mine.getRecipeLogic().getLastRecipe() == null,
                "A dimension record alone cannot create ore");
        var rig = (dev.gtoceum.core.common.machine.multiblock.electric.voidseries.VoidFluidDrillingRigMachine)
                form(helper, MultiBlockA.VOID_FLUID_DRILLING_RIG.get(), new BlockPos(48, 12, 24));
        rig.setOwnerUUID(owner);
        helper.assertTrue(rig.isFormed() && rig.createCustomRecipe() == null, "Missing survey record");
        var bus = (com.gregtechceu.gtceu.common.machine.multiblock.part.ItemBusPartMachine)
                rig.getParts().stream().filter(p -> PartAbility.IMPORT_ITEMS.isApplicable(p.getDefinition().getBlock()))
                        .findFirst().orElseThrow();
        var inv = bus.getInventory().storage;
        inv.setStackInSlot(0, GTOItems.DIMENSION_DATA.asStack());
        helper.assertTrue(rig.createCustomRecipe() == null, "Blank dimension record");
        inv.setStackInSlot(0, record.copy());
        helper.assertTrue(rig.createCustomRecipe() == null, "Fluid extraction requires a circuit");
        inv.setStackInSlot(1, com.gregtechceu.gtceu.common.item.behavior.IntCircuitBehaviour.stack(1));
        var job = rig.createCustomRecipe();
        helper.assertTrue(job != null && job.getOutputContents(
                com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability.CAP).size() == 1,
                "The registered fluid deposit should still work at tier " + rig.getTier());
        helper.succeed();
    }

    private static void checkSupercomputing(GameTestHelper helper) {
        var center = (HPCAMachine) form(helper, ExResearchMachines.SUPERCOMPUTING_CENTER.get(), new BlockPos(32, 14, 24));
        helper.assertTrue(center.isFormed() && !center.getComponents().isEmpty(), "Supercomputer formed=" + center.isFormed()
                + " components=" + center.getComponents().size() + " errors=" + center.getDefaultPatternState().getErrors()
                .stream().map(e -> e.pos().subtract(center.getBlockPos()) + " " + center.getLevel().getBlockState(e.pos())
                        + " " + (e instanceof com.gregtechceu.gtceu.api.multiblock.error.PartAbilityError p ?
                        p.getPartAbilityName() : e.getClass().getSimpleName())).toList());
        var pos = new BlockPos(2, 1, 2);
        helper.setBlock(pos, GTOMachines.THERMAL_CONDUCTOR_HATCH.get().getBlock());
        var hatch = (dev.gtoceum.core.common.machine.multiblock.part.ThermalConductorHatchPartMachine)
                MetaMachine.getMachine(helper.getLevel(), helper.absolutePos(pos));
        var inv = hatch.getInventory().storage;
        inv.setStackInSlot(0, ChemicalHelper.get(TagPrefix.ingot, GTOMaterials.BasicMFPC, 4));
        for (int slot = 1; slot < 25; slot++) inv.setStackInSlot(slot, new ItemStack(Items.STONE, 64));
        helper.assertTrue(hatch.consume(400) == 0 && inv.getStackInSlot(0).getCount() == 4, "No voided conductors");
        inv.setStackInSlot(1, ItemStack.EMPTY);
        helper.assertTrue(hatch.consume(400) == 400 && inv.getStackInSlot(0).getCount() == 2 &&
                inv.getStackInSlot(1).is(ChemicalHelper.get(TagPrefix.ingot, GTOMaterials.InvalidationBasicMFPC).getItem())
                && inv.getStackInSlot(1).getCount() == 2, "Spent conductors are recoverable");
        helper.succeed();
    }

    private static void checkAutomatedScanning(GameTestHelper helper) {
        var owner = java.util.UUID.randomUUID();
        var team = TeamResearch.team(owner);
        var history = TeamResearch.get(helper.getLevel());
        var blank = GTOItems.DATA_CRYSTAL_MK1.asStack();
        var loaded = new DataCrystal(team, ResearchPoints.of(ResearchTag.MECHANICS, 1)).write(blank.copy());
        var center = (ScanningStationMachine) form(helper, AnalysisMachines.ANALYSIS_AND_RESEARCH_CENTER.get(),
                new BlockPos(12, 10, 12));
        helper.assertTrue(center.isFormed(), "Analysis center must form with a facing holder");
        center.setOwnerUUID(owner);
        var holder = center.getParts().stream().filter(ResearchHolderMachine.class::isInstance)
                .map(ResearchHolderMachine.class::cast).findFirst().orElseThrow();
        holder.getInventory().setStackInSlot(0, loaded);
        center.getRecipeLogic().setupRecipe(recipe(helper, "crystal_scan/crystal_1"));
        helper.assertTrue(center.getRecipeLogic().isWorking() && history.points(team).values().isEmpty(),
                "The center accepts paid uploads without early credit");
        center.getRecipeLogic().onRecipeFinish();
        helper.assertTrue(history.points(team).get(ResearchTag.MECHANICS) == 1, "The center credits the recorded team");
        var array = (dev.gtoceum.core.common.machine.multiblock.electric.research.IntelligentScanningManagementPlatformMachine)
                form(helper, ExResearchMachines.INTELLIGENT_SCANNING_MANAGEMENT_PLATFORM.get(), new BlockPos(46, 16, 36));
        helper.assertTrue(array.isFormed(), "Automated scanner requires a live proxy part");
        array.setOwnerUUID(owner);
        var copper = ChemicalHelper.get(TagPrefix.ingot, GTMaterials.Copper);
        var sample = DataScanningManager.sample(copper.getItem());
        helper.assertTrue(array.wants(copper) && !array.wants(blank), "Select unlearned materials, never crystals");
        history.recordScan(team, sample.key(), sample.group());
        helper.assertFalse(array.wants(ChemicalHelper.get(TagPrefix.dust, GTMaterials.Copper)),
                "Stop polling all learned forms of copper");
        helper.assertTrue(ResearchTemplate.node(recipe(helper, "assembly_line/intelligent_scanning_me_proxy"))
                == ResearchNode.require("scanner_innovation"), "ME proxy research gate");
        helper.succeed();
    }

    private static void checkResearch(GameTestHelper helper, BlockPos pos) {
        var level = helper.getLevel();
        var history = TeamResearch.get(level);
        var owner = java.util.UUID.randomUUID();
        var team = TeamResearch.team(owner);
        var other = java.util.UUID.randomUUID();
        var scanner = (SimpleTieredMachine) MetaMachine.getMachine(level, helper.absolutePos(pos));
        scanner.setOwnerUUID(owner);
        var blank = GTOItems.DATA_CRYSTAL_MK1.asStack();
        var logic = scanner.getRecipeLogic();
        var gate = recipe(helper, "assembly_line/scan__station");
        var condition = ResearchTemplate.node(gate);
        helper.assertFalse(condition.unlocked(history, team), "A new team cannot export the scanning station");
        var scan = new CrystalScanner();
        scanner.importItems.setStackInSlot(0, blank.copy());
        scanner.importItems.setStackInSlot(1, GTMachines.SCANNER[GTValues.LuV].asStack());
        scanner.energyContainer.changeEnergy(scanner.energyContainer.getEnergyCapacity());
        helper.assertTrue(scan.createCustomRecipe(scanner) != null, "The scanner must recognize its own LuV sample");
        logic.findAndHandleRecipe();
        helper.assertTrue(logic.isWorking(), "The normal GT scanner must find a crystal scan " + logic.getBestFailureReason());
        logic.onRecipeFinish();
        scanner.exportItems.setStackInSlot(0, ItemStack.EMPTY);
        helper.assertFalse(condition.unlocked(history, team), "Scanning the LuV scanner still needs the data access hatch");
        scanner.importItems.setStackInSlot(0, blank.copy());
        scanner.importItems.setStackInSlot(1, GTResearchMachines.DATA_ACCESS_HATCH.asStack());
        helper.assertTrue(scan.createCustomRecipe(scanner) != null && !condition.unlocked(history, team),
                "Looking up a scan must never unlock its discovery");
        logic.findAndHandleRecipe();
        logic.onRecipeFinish();
        helper.assertTrue(condition.unlocked(history, team) && !ResearchNode.require("scan_station").unlocked(history, other),
                "Completing the prerequisite unlocks the earlier discovery only for its owner");
        scanner.exportItems.setStackInSlot(0, ItemStack.EMPTY);
        scanner.importItems.setStackInSlot(0, blank.copy());
        scanner.importItems.setStackInSlot(1, new ItemStack(Items.COMPASS));
        var quote = scan.createCustomRecipe(scanner);
        helper.assertTrue(quote != null && quote.duration == 400 && quote.getInputEUt().getTotalEU() == 8200,
                "A compass costs 400 ticks at 8200 EU/t");
        logic.findAndHandleRecipe();
        logic.onRecipeFinish();
        var filled = scanner.exportItems.getStackInSlot(0).copy();
        var data = DataCrystal.read(filled);
        helper.assertTrue(data != null && data.points().get(ResearchTag.MECHANICS) == 1 &&
                history.points(team).values().isEmpty(), "The scanner writes points to the crystal first");
        scanner.exportItems.setStackInSlot(0, ItemStack.EMPTY);
        scanner.importItems.setStackInSlot(0, blank.copy());
        scanner.importItems.setStackInSlot(1, new ItemStack(Items.COMPASS));
        // A second scanner could have accepted this quote before the first finished.
        logic.setupRecipe(quote);
        logic.onRecipeFinish();
        var repeat = DataCrystal.read(scanner.exportItems.getStackInSlot(0));
        helper.assertTrue(repeat != null && repeat.points().values().isEmpty(),
                "Concurrent compass scans must only award the first discovery once");
        helper.assertFalse(new DataCrystal(team, ResearchPoints.of(ResearchTag.MECHANICS, 5)).fits(blank),
                "Five mechanics points overflow a 4096-byte crystal");
        var ingot = DataScanningManager.sample(ChemicalHelper.get(TagPrefix.ingot, GTMaterials.Copper).getItem());
        var dust = DataScanningManager.sample(ChemicalHelper.get(TagPrefix.dust, GTMaterials.Copper).getItem());
        helper.assertTrue(ingot.group().equals(dust.group()) && dust.reward().repeated().get(ResearchTag.MATERIAL) == 2,
                "Copper forms share their discovery and repeat yield");

        var station = (ScanningStationMachine) form(helper, ExResearchMachines.PRIMORDIAL_SCANNING_STATION.get());
        helper.assertTrue(station.isFormed(), "The scanning station must form with its research holder");
        var holder = station.getParts().stream().filter(ResearchHolderMachine.class::isInstance)
                .map(ResearchHolderMachine.class::cast).findFirst().orElseThrow();
        holder.getInventory().setStackInSlot(0, filled);
        var upload = recipe(helper, "crystal_scan/crystal_1");
        var stationLogic = station.getRecipeLogic();
        station.setOwnerUUID(other);
        stationLogic.setupRecipe(upload);
        helper.assertFalse(holder.getInventory().getStackInSlot(0).isEmpty(), "Other teams cannot consume this crystal");
        station.setOwnerUUID(owner);
        stationLogic.setupRecipe(upload);
        helper.assertTrue(stationLogic.isWorking() && holder.getInventory().getStackInSlot(0).isEmpty() &&
                history.points(team).values().isEmpty(), "Starting the upload consumes a crystal without crediting it");
        stationLogic.onRecipeFinish();
        var ops = com.mojang.serialization.JsonOps.INSTANCE;
        var saved = TeamResearch.CODEC.encodeStart(ops, history).getOrThrow();
        var restored = TeamResearch.CODEC.parse(ops, saved).getOrThrow();
        helper.assertTrue(restored.points(team).get(ResearchTag.MECHANICS) == 1 &&
                ResearchNode.require("scan_station").unlocked(restored, team), "Team points and discoveries survive serialization");
        helper.succeed();
    }

    private static void checkEnergySampling(GameTestHelper helper) {
        var owner = java.util.UUID.randomUUID();
        var team = TeamResearch.team(owner);
        var generator = (ElectricMultiblockMachine) form(helper, GeneratorMultiblock.LARGE_NAQUADAH_REACTOR.get(),
                new BlockPos(16, 13, 16));
        helper.assertTrue(generator.isFormed(), "The large reactor must accept an energy sampling holder " +
                generator.getDefaultPatternState().getErrors().stream().map(error ->
                        error instanceof com.gregtechceu.gtceu.api.multiblock.error.SinglePredicateError count ?
                                count.debugName + " " + count.type + " " + count.actualCount :
                                error.getClass().getSimpleName()).toList());
        generator.setOwnerUUID(owner);
        var sampler = generator.getParts().stream().filter(SimpleResearchTagPartMachine.class::isInstance)
                .map(SimpleResearchTagPartMachine.class::cast).findFirst().orElseThrow();
        sampler.setOwnerUUID(owner);
        var inventory = sampler.getInventory();
        var blank = GTOItems.DATA_CRYSTAL_MK1.asStack();
        inventory.setStackInSlot(0, blank.copy());
        SimpleResearchTagPartMachine.collect(generator, ResearchTag.CATALYSIS, 1);
        helper.assertTrue(DataCrystal.read(inventory.getStackInSlot(0)) == null, "The holder must ignore other domains");
        var logic = generator.getRecipeLogic();
        var recipe = GTORecipeTypes.LARGE_NAQUADAH_REACTOR_RECIPES.recipeBuilder(GtoceumCore.id("sampling_test"))
                .duration(901).EUt(-16_777_216L).build();
        logic.setupRecipe(recipe);
        for (int tick = 0; tick < 901; tick++) logic.handleRecipeWorking();
        helper.assertTrue(logic.getTotalContinuousRunningTime() == 901, "The reactor must generate power through warm-up");
        helper.assertTrue(DataCrystal.read(inventory.getStackInSlot(0)) == null, "Only completed runs give samples");
        logic.onRecipeFinish();
        var data = DataCrystal.read(inventory.getStackInSlot(0));
        helper.assertTrue(data != null && team.equals(data.team()) && data.points().get(ResearchTag.ENERGY) == 4,
                "A warmed reactor producing 4^12 EU/t must yield four energy points");
        var foreign = new DataCrystal(java.util.UUID.randomUUID(), ResearchPoints.EMPTY);
        inventory.setStackInSlot(0, foreign.write(blank));
        SimpleResearchTagPartMachine.collect(generator, ResearchTag.ENERGY, 0.75);
        helper.assertTrue(foreign.equals(DataCrystal.read(inventory.getStackInSlot(0))), "Never relabel a foreign crystal");
        inventory.setStackInSlot(0, blank.copy());
        SimpleResearchTagPartMachine.collect(generator, ResearchTag.ENERGY, 0.25);
        helper.assertTrue(DataCrystal.read(inventory.getStackInSlot(0)).points().get(ResearchTag.ENERGY) == 1,
                "Fractional data carries over between samples");
        helper.succeed();
    }

    private static void checkChemicalGenerator(GameTestHelper helper) {
        var pos = new BlockPos(4, 5, 4);
        helper.setBlock(pos, GTOMachines.INFINITE_INTAKE_HATCH.get().getBlock());
        var intake = (dev.gtoceum.core.common.machine.multiblock.part.InfiniteIntakeHatchPartMachine)
                MetaMachine.getMachine(helper.getLevel(), helper.absolutePos(pos));
        var face = pos.relative(intake.getFrontFacing());
        helper.setBlock(face, Blocks.STONE);
        intake.intake();
        helper.assertTrue(intake.tank.isEmpty(), "Obstructed intake");
        helper.setBlock(face, Blocks.AIR);
        intake.intake();
        helper.assertTrue(intake.tank.getFluidInTank(0).is(GTMaterials.Air.getFluid()) &&
                intake.tank.getFluidInTank(0).getAmount() == 8000, "Dimensional air intake");
        intake.setWorkingEnabled(false);
        intake.intake();
        helper.assertTrue(intake.tank.getFluidInTank(0).getAmount() == 8000, "Disabled intake");
        recipe(helper, "assembler/chemical_energy_devourer");
        recipe(helper, "assembler/fuel_cell_generator");
        var generator = (ChemicalEnergyDevourerMachine) form(helper, GeneratorMultiblock.CHEMICAL_ENERGY_DEVOURER.get(),
                new BlockPos(23, 2, 3));
        helper.assertTrue(generator.isFormed(), "The Chemical Energy Devourer must form with a dynamo and fluid hatches");
        helper.runAfterDelay(25, () -> {
            var tanks = generator.getParts().stream().filter(FluidHatchPartMachine.class::isInstance)
                    .map(FluidHatchPartMachine.class::cast).toList();
            var logic = generator.getRecipeLogic();
            var fuel = tanks.get(0).tank;
            var oil = tanks.get(1).tank;
            fuel.setFluidInTank(0, GTMaterials.Ethanol.getFluid(3));
            logic.findAndHandleRecipe();
            helper.assertTrue(logic.isIdle() && fuel.getFluidInTank(0).getAmount() == 3,
                    "No fuel can be consumed without lubricant");
            oil.setFluidInTank(0, GTMaterials.Lubricant.getFluid(10));
            logic.findAndHandleRecipe();
            helper.assertTrue(logic.isWorking() && fuel.getFluidInTank(0).isEmpty(),
                    "The intake should supply air for ethanol combustion. " + logic.getBestFailureReason());
            var power = generator.getEnergyContainer();
            long before = power.getEnergyStored();
            var oxygen = tanks.get(2).tank;
            var oxidizer = tanks.get(3).tank;
            oxygen.setFluidInTank(0, GTMaterials.Oxygen.getFluid(FluidStorageKeys.LIQUID, 320));
            oxidizer.setFluidInTank(0, GTMaterials.DinitrogenTetroxide.getFluid(480));
            fuel.setFluidInTank(0, GTMaterials.Ethanol.getFluid(3));
            for (int i = 0; i < 18; i++) logic.serverTick();
            helper.assertTrue(oil.getFluidInTank(0).isEmpty() && power.getEnergyStored() - before == 576,
                    "An unboosted ethanol batch must produce 576 EU with one lubricant payment");
            helper.assertTrue(logic.isWorking() && fuel.getFluidInTank(0).isEmpty() &&
                    oxygen.getFluidInTank(0).isEmpty() && oxidizer.getFluidInTank(0).isEmpty(),
                    "Both oxidizers must boost the next batch without another lubricant payment");
            for (int i = 0; i < 18; i++) logic.serverTick();
            helper.assertTrue(logic.isIdle() && power.getEnergyStored() - before == 576 * 5,
                    "Joint boost must quadruple the second batch, total EU " + (power.getEnergyStored() - before));
            helper.succeed();
        });
    }

    private static void checkFlowFuelCell(GameTestHelper helper) {
        var small = ReactionBalance.fuel(-1, 1, false, 5, 12, 100);
        helper.assertTrue(small.millibuckets() == 1 && small.balance().secondMultiplier() == 3 &&
                ReactionBalance.fuel(1, -1, true, Long.MAX_VALUE, Long.MAX_VALUE, 100).millibuckets() == 1,
                "Low energy fuels must scale to whole mB without overflowing");
        var cell = (FlowFuelCellGenerator) form(helper, GeneratorMultiblock.FUEL_CELL_GENERATOR.get(), new BlockPos(16, 2, 2));
        helper.assertTrue(cell.isFormed(), "The flow fuel cell must form from its pattern");
        helper.runAfterDelay(3, () -> {
            var level = helper.getLevel();
            var recipes = level.recipeAccess().recipeMap();
            var charging = recipes.byType(GTORecipeTypes.FUEL_CELL_ENERGY_ABSORPTION_RECIPES.get());
            helper.assertTrue(charging.size() == 45, "Expected 38 fluid fuels, metallic hydrogen and six electrolytes, got " +
                    charging.stream().map(holder -> holder.id().identifier().getPath()).sorted().toList());
            helper.assertTrue(recipes.byType(GTORecipeTypes.FUEL_CELL_ENERGY_RELEASE_RECIPES.get()).size() == 6,
                    "All six electrolytes must have discharge recipes");
            var hatch = cell.getParts().stream().filter(SemipermeableMembraneHatch.class::isInstance)
                    .map(SemipermeableMembraneHatch.class::cast).findFirst().orElseThrow();
            var tanks = cell.getParts().stream().filter(FluidHatchPartMachine.class::isInstance)
                    .map(FluidHatchPartMachine.class::cast)
                    .sorted(java.util.Comparator.comparingInt(part -> part.getBlockPos().getX())).toList();
            helper.assertTrue(tanks.size() == 4, "The flow cell must expose three inputs and one quad output");
            var fuel = tanks.get(0).tank;
            var water = tanks.get(1).tank;
            var output = tanks.get(2).tank;
            var medium = tanks.get(3).tank;
            var material = GTOMaterials.IronChromiumRedoxFlowBatteryElectrolyte;
            var depleted = ChemicalPhases.ENERGY_RELEASE;
            var charged = ChemicalPhases.ENERGY_STORAGE;
            var membrane = ChemicalHelper.get(GTOTagPrefix.ION_MEMBRANE.get(),
                    GTOMaterials.PolysulfonePolyvinylpyrrolidoneBlend.get());
            var logic = cell.getRecipeLogic();
            var power = cell.getEnergyContainer();
            power.changeEnergy(power.getEnergyCapacity());
            // The smallest graphene charge of antimatter electrolyte would produce over six billion mB
            // of water. The unscaled templates match, so the controller must reject the pair during search.
            hatch.getInventory().setStackInSlot(0, ChemicalHelper.get(GTOTagPrefix.ION_MEMBRANE.get(),
                    GTMaterials.Graphene.get()));
            fuel.setFluidInTank(0, GTMaterials.NaturalGas.getFluid(1000));
            water.setFluidInTank(0, GTMaterials.Water.getFluid(2800));
            medium.setFluidInTank(0, GTOMaterials.AntimatterRedoxFlowBatteryElectrolyte.getFluid(depleted, 1));
            long initialEnergy = power.getEnergyStored();
            logic.findAndHandleRecipe();
            helper.assertTrue(logic.isIdle() && power.getEnergyStored() == initialEnergy &&
                    fuel.getFluidInTank(0).getAmount() == 1000 && water.getFluidInTank(0).getAmount() == 2800 &&
                    medium.getFluidInTank(0).getAmount() == 1 && hatch.getInventory().getStackInSlot(0).getDamageValue() == 0,
                    "An oversized charge must leave the cell, membrane and feeds available for a smaller pair");
            hatch.getInventory().setStackInSlot(0, membrane);
            // Ethanol gives 18 * 32 EU per 3 mB at the generator, multiplied by 3 under normal rules.
            long density = GTValues.V[GTValues.UEV] / 50;
            int amount = (int) (576000L * 25 * 343 / 100 / density);
            fuel.setFluidInTank(0, GTMaterials.Ethanol.getFluid(25000));
            water.setFluidInTank(0, GTMaterials.Water.getFluid(75000));
            medium.setFluidInTank(0, material.getFluid(depleted, amount - 1));
            logic.findAndHandleRecipe();
            helper.assertTrue(logic.isIdle() && fuel.getFluidInTank(0).getAmount() == 25000 &&
                    hatch.getInventory().getStackInSlot(0).getDamageValue() == 0, "Insufficient electrolyte must block absorption");
            medium.setFluidInTank(0, material.getFluid(depleted, amount));
            logic.findAndHandleRecipe();
            helper.assertTrue(logic.isWorking() && logic.getMaxProgress() == 5 && fuel.getFluidInTank(0).isEmpty() &&
                    water.getFluidInTank(0).isEmpty() && medium.getFluidInTank(0).isEmpty(),
                    "Charge must use the balanced quantities. " + logic.getStatus() + " " + logic.getBestFailureReason() +
                            " fuel " + fuel.getFluidInTank(0) + " medium " + medium.getFluidInTank(0));
            cell.cycleActiveRecipeType();
            helper.assertFalse(cell.isGenerator(), "Cannot change direction during a charge");
            // One empty tank can accept a fraction of the products. Nothing may escape until all fit.
            for (int i = 1; i < output.getTanks(); i++) output.setFluidInTank(i, GTMaterials.Chlorine.getFluid(1000));
            long before = power.getEnergyStored();
            for (int i = 0; i < 5; i++) logic.serverTick();
            cell.cycleActiveRecipeType();
            for (int i = 0; i < 3; i++) logic.serverTick();
            helper.assertTrue(!cell.isGenerator() && logic.isWaiting() && logic.getProgress() == 5 &&
                    before - power.getEnergyStored() == 5 && output.getFluidInTank(0).isEmpty() &&
                    hatch.getInventory().getStackInSlot(0).getDamageValue() == 1,
                    "Hold every charged product together without changing mode, consuming EU or repeating wear");
            for (int i = 1; i < output.getTanks(); i++) output.setFluidInTank(i, FluidStack.EMPTY);
            logic.serverTick();
            helper.assertTrue(logic.isIdle() && before - power.getEnergyStored() == 5, "Charge must consume five EU");
            int stored = 0;
            int waterOut = 0;
            int carbonOut = 0;
            for (int i = 0; i < output.getTanks(); i++) {
                var stack = output.getFluidInTank(i);
                if (stack.is(material.getFluid(charged))) stored += stack.getAmount();
                if (stack.is(GTMaterials.Water.getFluid())) waterOut += stack.getAmount();
                if (stack.is(GTMaterials.CarbonDioxide.getFluid())) carbonOut += stack.getAmount();
                output.setFluidInTank(i, FluidStack.EMPTY);
            }
            helper.assertTrue(waterOut == 300000 && carbonOut == 50000,
                    "Unexpected ethanol products in mB, water " + waterOut + ", carbon dioxide " + carbonOut);
            helper.assertTrue(stored == amount, "Expected " + amount + " mB charged electrolyte, got " + stored);
            cell.cycleActiveRecipeType();
            helper.assertTrue(cell.isGenerator(), "Discharge uses the output dynamo");
            medium.setFluidInTank(0, material.getFluid(charged, stored));
            var dynamo = cell.getEnergyContainer();
            var usedMembrane = hatch.getInventory().getStackInSlot(0);
            hatch.getInventory().setStackInSlot(0, ItemStack.EMPTY);
            logic.findAndHandleRecipe();
            helper.assertTrue(logic.isIdle() && medium.getFluidInTank(0).getAmount() == stored,
                    "Discharge without a membrane must leave the electrolyte intact");
            hatch.getInventory().setStackInSlot(0, usedMembrane);
            logic.findAndHandleRecipe();
            helper.assertTrue(logic.isWorking() && logic.getMaxProgress() == 200 &&
                    medium.getFluidInTank(0).getAmount() == stored - 200, "Discharge consumes one 200 mB batch");
            for (int i = 0; i < output.getTanks(); i++) output.setFluidInTank(i, GTMaterials.Chlorine.getFluid(1000));
            long generated = 0;
            for (int i = 0; i < 200; i++) {
                if (i == 100) {
                    dynamo.changeEnergy(dynamo.getEnergyCapacity());
                    for (int blocked = 0; blocked < 3; blocked++) logic.serverTick();
                    helper.assertTrue(logic.isWaiting() && logic.getProgress() == i && generated == i * density &&
                            dynamo.getEnergyStored() == dynamo.getEnergyCapacity() &&
                            medium.getFluidInTank(0).getAmount() == stored - 200 &&
                            hatch.getInventory().getStackInSlot(0).getDamageValue() == 2,
                            "A full dynamo must hold the remaining 100 ticks without replaying paid energy");
                    dynamo.changeEnergy(-dynamo.getEnergyStored());
                }
                logic.serverTick();
                generated += dynamo.getEnergyStored();
                dynamo.changeEnergy(-dynamo.getEnergyStored());
            }
            for (int i = 0; i < 3; i++) logic.serverTick();
            helper.assertTrue(logic.isWaiting() && logic.getProgress() == 200 && dynamo.getEnergyStored() == 0 &&
                    medium.getFluidInTank(0).getAmount() == stored - 200 &&
                    hatch.getInventory().getStackInSlot(0).getDamageValue() == 2,
                    "A blocked discharge cannot generate extra EU or consume more electrolyte or membrane");
            for (int i = 0; i < output.getTanks(); i++) output.setFluidInTank(i, FluidStack.EMPTY);
            logic.serverTick();
            helper.assertTrue(generated == 200 * density && dynamo.getEnergyStored() == 0 && logic.isIdle() &&
                    output.getFluidInTank(0).is(material.getFluid(depleted)) && output.getFluidInTank(0).getAmount() == 190 &&
                    hatch.getInventory().getStackInSlot(0).getDamageValue() == 2,
                    "Discharge must return 190 mB and exactly 200 ticks of energy, got " + generated + " EU");
            helper.succeed();
        });
    }

    private static void checkProgrammableInputs(GameTestHelper helper) {
        for (int tier = GTValues.LV; tier <= GTValues.OpV; tier++) {
            recipe(helper, "assembler/programmablec_hatch_" + GTValues.VN[tier].toLowerCase(java.util.Locale.ROOT) + "_4a");
        }
        var station = (ElectrochemicalWorkstation) form(helper, MultiBlockH.GIANT_ELECTROCHEMICAL_WORKSTATION.get(),
                new BlockPos(23, 7, 15), true);
        helper.assertTrue(station.isFormed(), "Workstation must accept programmable dual hatches");
        helper.runAfterDelay(3, () -> {
            var hatches = station.getParts().stream().filter(ProgrammableHatchPartMachine.class::isInstance)
                    .map(ProgrammableHatchPartMachine.class::cast).toList();
            helper.assertTrue(hatches.size() == 2, "Expected two programmable groups");
            var plate = hatches.getFirst();
            var split = hatches.getLast();
            var ordinary = station.getParts().stream().filter(FluidHatchPartMachine.class::isInstance)
                    .map(FluidHatchPartMachine.class::cast)
                    .max(java.util.Comparator.comparingInt(part -> part.getBlockPos().getX())).orElseThrow().tank;
            var membrane = station.getParts().stream().filter(SemipermeableMembraneHatch.class::isInstance)
                    .map(SemipermeableMembraneHatch.class::cast).findFirst().orElseThrow().getInventory();
            membrane.setStackInSlot(0, ChemicalHelper.get(GTOTagPrefix.ION_MEMBRANE.get(),
                    GTOMaterials.PolousPolyolefinSulfonate.get()));
            var power = station.getEnergyContainer();
            power.changeEnergy(power.getEnergyCapacity());
            var logic = station.getRecipeLogic();
            plate.selectProgram(true);
            split.selectProgram(true);
            split.selectProgram(true);
            var lookup = helper.getLevel().registryAccess();
            var saved = split.getSyncDataHolder().serializeNBT(lookup);
            split.selectProgram(true);
            helper.assertTrue(split.effectiveType(station) == station.getRecipeType(), "Third click must follow the controller");
            split.getSyncDataHolder().deserializeNBT(lookup, saved);
            split.selectProgram(false);
            helper.assertTrue(split.effectiveType(station) == GTRecipeTypes.ELECTROLYZER_RECIPES.get(),
                    "Electrolysis override must survive a save and load");
            plate.tank.setFluidInTank(0, GTMaterials.Hydrogen.getFluid(8000));
            split.tank.setFluidInTank(0, GTMaterials.Oxygen.getFluid(4000));
            ordinary.setFluidInTank(0, GTMaterials.Oxygen.getFluid(4000));
            logic.findAndHandleRecipe();
            helper.assertTrue(logic.isIdle() && plate.tank.getFluidInTank(0).getAmount() == 8000 &&
                    membrane.getStackInSlot(0).getDamageValue() == 0, "A pair cannot span input groups");
            station.cycleActiveRecipeType();
            plate.tank.setFluidInTank(0, GTMaterials.Water.getFluid(1000));
            logic.findAndHandleRecipe();
            helper.assertTrue(logic.isIdle() && plate.tank.getFluidInTank(0).getAmount() == 1000,
                    "A pinned plating hatch must not fall back to the controller's electrolysis mode");
            plate.tank.setFluidInTank(0, GTMaterials.Hydrogen.getFluid(8000));
            plate.tank.setFluidInTank(1, GTMaterials.Oxygen.getFluid(1000));
            split.tank.setFluidInTank(0, GTMaterials.Water.getFluid(1000));
            station.cycleActiveRecipeType();
            logic.findAndHandleRecipe();
            logic.serverTick();
            helper.assertTrue(station.runningRecipes() == 2 && plate.tank.getFluidInTank(0).getAmount() == 6000 &&
                    plate.tank.getFluidInTank(1).isEmpty() && split.tank.getFluidInTank(0).isEmpty() &&
                    ordinary.getFluidInTank(0).getAmount() == 4000 && membrane.getStackInSlot(0).getDamageValue() == 1,
                    "Each group must run its own mode and scale only to its own inputs");
            helper.assertTrue(station.getRecipeType() == GTORecipeTypes.ELECTROPLATING_RECIPES.get(),
                    "A hatch override cannot change the controller mode");
            helper.succeed();
        });
    }

    private static void checkWorkstation(GameTestHelper helper) {
        var template = recipe(helper, "assembly_line/giant_electrochemical_workstation");
        helper.assertTrue(ResearchTemplate.node(template) == ResearchNode.require("laser_reaction_adjuster"),
                "The workstation must require Laser Reaction Condition Control");
        var station = (ElectrochemicalWorkstation) form(helper, MultiBlockH.GIANT_ELECTROCHEMICAL_WORKSTATION.get(),
                new BlockPos(23, 7, 15));
        helper.assertTrue(station.isFormed(), "The giant workstation must form from its own pattern");
        helper.runAfterDelay(3, () -> {
            var hatch = station.getParts().stream().filter(SemipermeableMembraneHatch.class::isInstance)
                    .map(SemipermeableMembraneHatch.class::cast).findFirst().orElseThrow();
            var tanks = station.getParts().stream().filter(FluidHatchPartMachine.class::isInstance)
                    .map(FluidHatchPartMachine.class::cast)
                    .sorted(java.util.Comparator.comparingInt(part -> part.getBlockPos().getX())).toList();
            helper.assertTrue(tanks.size() == 4 && station.getParallelLimit() == 4,
                    "Cupronickel coils allow four batches with two imports and two exports");
            var hydrogen = tanks.get(2).tank;
            var oxygen = tanks.get(3).tank;
            var power = station.getEnergyContainer();
            power.changeEnergy(power.getEnergyCapacity());
            var logic = station.getRecipeLogic();
            var inventory = hatch.getInventory();
            var proton = ChemicalHelper.get(GTOTagPrefix.ION_MEMBRANE.get(), GTOMaterials.PolousPolyolefinSulfonate.get());
            hydrogen.setFluidInTank(0, GTMaterials.Hydrogen.getFluid(10000));
            oxygen.setFluidInTank(0, GTMaterials.Oxygen.getFluid(5000));
            logic.findAndHandleRecipe();
            helper.assertTrue(logic.isIdle(), "Plating still needs a membrane");
            inventory.setStackInSlot(0, proton.copy());
            logic.findAndHandleRecipe();
            helper.assertTrue(logic.isWorking() && logic.getLastRecipe().parallels == 4 &&
                    hydrogen.getFluidInTank(0).getAmount() == 2000 && oxygen.getFluidInTank(0).getAmount() == 1000 &&
                    inventory.getStackInSlot(0).getDamageValue() == 2,
                    "Shared inputs must be consumed once per pair with scaled wear. " + logic.getStatus() +
                            " " + logic.getBestFailureReason() + " hydrogen " + hydrogen.getFluidInTank(0));
            int duration = logic.getMaxProgress();
            long spent = 0;
            for (int tick = 0; tick < duration; tick++) {
                long before = power.getEnergyStored();
                logic.serverTick();
                spent += before - power.getEnergyStored();
                power.changeEnergy(power.getEnergyCapacity());
            }
            helper.assertTrue(logic.isIdle() && spent >= 120L * duration, "Parallel reactions must draw power for every batch");
            var outputs = tanks.subList(0, 2);
            helper.assertTrue(outputs.stream().mapToInt(part -> part.tank.getFluidInTank(0).getAmount()).sum() == 4000,
                    "Four balanced batches recover four buckets of water");
            outputs.forEach(part -> part.tank.setFluidInTank(0, FluidStack.EMPTY));
            proton.setDamageValue(proton.getMaxDamage() - 1);
            inventory.setStackInSlot(0, proton);
            hydrogen.setFluidInTank(0, GTMaterials.Hydrogen.getFluid(8000));
            oxygen.setFluidInTank(0, GTMaterials.Oxygen.getFluid(4000));
            logic.findAndHandleRecipe();
            helper.assertTrue(logic.isWorking() && logic.getLastRecipe().parallels == 1 && inventory.getStackInSlot(0).isEmpty()
                    && hydrogen.getFluidInTank(0).getAmount() == 6000, "The last membrane use allows one batch");
            logic.onRecipeFinish();
            outputs.forEach(part -> part.tank.setFluidInTank(0, FluidStack.EMPTY));
            hydrogen.setFluidInTank(0, GTMaterials.Water.getFluid(1000));
            oxygen.setFluidInTank(0, FluidStack.EMPTY);
            station.cycleActiveRecipeType();
            logic.findAndHandleRecipe();
            helper.assertTrue(logic.isWorking() && logic.getLastRecipe().recipeType == GTRecipeTypes.ELECTROLYZER_RECIPES.get(),
                    "Ordinary electrolysis must work without a membrane");
            logic.onRecipeFinish();
            helper.assertTrue(outputs.stream().anyMatch(part -> part.tank.getFluidInTank(0).is(GTMaterials.Hydrogen.getFluid())
                    && part.tank.getFluidInTank(0).getAmount() == 2000) &&
                    outputs.stream().anyMatch(part -> part.tank.getFluidInTank(0).is(GTMaterials.Oxygen.getFluid())
                    && part.tank.getFluidInTank(0).getAmount() == 1000), "Electrolysis must deliver both products");
            outputs.forEach(part -> part.tank.setFluidInTank(0, FluidStack.EMPTY));
            helper.assertTrue(station.threadLimit() == 4, "A UV Thread Hatch provides four recipe threads");
            for (String tier : List.of("uv", "uhv", "uev", "uiv", "uxv", "opv")) {
                helper.assertTrue(helper.getLevel().getServer().getRecipeManager().byKey(ResourceKey.create(
                        Registries.RECIPE, GtoceumCore.id("shaped/" + tier + "_thread_hatch"))).isPresent(),
                        "Missing Thread Hatch recipe for " + tier);
            }
            hydrogen.setFluidInTank(0, GTMaterials.Water.getFluid(1000));
            logic.findAndHandleRecipe();
            helper.assertTrue(logic.isWorking(), "Electrolysis should start first");
            station.cycleActiveRecipeType();
            inventory.setStackInSlot(0, ChemicalHelper.get(GTOTagPrefix.ION_MEMBRANE.get(),
                    GTOMaterials.PolousPolyolefinSulfonate.get()));
            hydrogen.setFluidInTank(0, GTMaterials.Hydrogen.getFluid(10000));
            oxygen.setFluidInTank(0, GTMaterials.Oxygen.getFluid(5000));
            logic.serverTick();
            helper.assertTrue(station.runningRecipes() == 2 && hydrogen.getFluidInTank(0).getAmount() == 2000 &&
                    oxygen.getFluidInTank(0).getAmount() == 1000 && inventory.getStackInSlot(0).getDamageValue() == 2,
                    "Plating must start once alongside electrolysis and leave duplicate inputs alone");
            // Do not feed a new batch after the original plating job finishes.
            hydrogen.setFluidInTank(0, FluidStack.EMPTY);
            oxygen.setFluidInTank(0, FluidStack.EMPTY);
            long before = power.getEnergyStored();
            logic.serverTick();
            long drawn = before - power.getEnergyStored();
            helper.assertTrue(drawn > logic.getLastRecipe().getInputEUt().getTotalEU(),
                    "Both active recipes must draw energy");
            helper.assertTrue(logic.getDisplayEUt().isInput() && logic.getDisplayEUt().getTotalEU() == drawn,
                    "Jade must show the draw of both recipes, " + drawn + " EU/t, not " + logic.getDisplayEUt());
            var lookup = helper.getLevel().registryAccess();
            var saved = logic.getSyncDataHolder().serializeNBT(lookup);
            logic.resetRecipeLogic();
            helper.assertTrue(station.runningRecipes() == 0, "Invalidation must clear every thread");
            logic.getSyncDataHolder().deserializeNBT(lookup, saved);
            helper.assertTrue(station.runningRecipes() == 2, "Both jobs must survive a save and load");
            int maxTicks = logic.getMaxProgress() + duration + 5;
            for (int tick = 0; tick < maxTicks && !logic.isWaiting(); tick++) {
                power.changeEnergy(power.getEnergyCapacity());
                logic.serverTick();
            }
            int firstOutput = outputs.stream().mapToInt(part -> part.tank.getFluidInTank(0).getAmount()).sum();
            helper.assertTrue(logic.isWaiting() && station.runningRecipes() == 1 &&
                    (firstOutput == 3000 || firstOutput == 4000),
                    "The second job must wait for room without overwriting the first job's products, got " +
                            firstOutput + " mB and " + station.runningRecipes() + " jobs");
            long blockedPower = power.getEnergyStored();
            logic.serverTick();
            helper.assertTrue(power.getEnergyStored() == blockedPower, "Waiting for output space must not draw more EU");
            outputs.forEach(part -> part.tank.setFluidInTank(0, FluidStack.EMPTY));
            logic.serverTick();
            helper.assertTrue(logic.isIdle() && inventory.getStackInSlot(0).getDamageValue() == 2 &&
                    firstOutput + outputs.stream().mapToInt(part -> part.tank.getFluidInTank(0).getAmount()).sum() == 7000,
                    "The waiting thread must deliver its products once without consuming inputs again");
            helper.succeed();
        });
    }

    private static PairedReaction rotorPair(GTRecipe plating, GTRecipe hydrogen) {
        var a = new PairedReaction.Electrode(plating, HalfReaction.decode(
                plating.data.getCompound(HalfReaction.KEY).orElseThrow()));
        var b = new PairedReaction.Electrode(hydrogen, HalfReaction.decode(
                hydrogen.data.getCompound(HalfReaction.KEY).orElseThrow()));
        return PairedReaction.pair(a, b, IonMembrane.of(GTMaterials.Graphene.get()),
                GTORecipeTypes.ELECTROPLATING_RECIPES, GTORecipeDataKeys.CONVERTED_ENERGY, false, false);
    }

    private static boolean findRotorCoating(GTRecipe recipe, ItemStack input) {
        var items = com.gregtechceu.gtceu.api.recipe.RecipeHelper.getInputItems(recipe);
        items.set(0, input);
        return recipe.getType().db().find(Map.of(
                ItemRecipeCapability.CAP, List.copyOf(items),
                FluidRecipeCapability.CAP, List.copyOf(com.gregtechceu.gtceu.api.recipe.RecipeHelper.getInputFluids(recipe))),
                match -> match.id.equals(recipe.id)) != null;
    }

    private static void checkRotorBath(GameTestHelper helper, GTRecipe plating, GTRecipe hydrogen) {
        helper.assertTrue(rotorPair(plating, hydrogen) != null, "A spent bath must carry the unused rotor ions");
        var undeclared = plating.copy();
        undeclared.data = plating.data.copy();
        undeclared.data.remove(PairedReaction.SPENT_ROTOR_BATH);
        helper.assertTrue(rotorPair(undeclared, hydrogen) == null, "A workpiece cannot silently lose ions");
        undeclared.data.putString(PairedReaction.SPENT_ROTOR_BATH, "minecraft:water");
        helper.assertTrue(rotorPair(undeclared, hydrogen) == null, "A declaration must name the actual spent bath");
        var missing = plating.copy();
        missing.outputs.remove(FluidRecipeCapability.CAP);
        helper.assertTrue(rotorPair(missing, hydrogen) == null && rotorPair(plating, hydrogen) != null,
                "Removing the spent output invalidates only that copy");
    }

    private static void checkElectrochemistry(GameTestHelper helper) {
        var halves = helper.getLevel().recipeAccess().recipeMap().byType(GTORecipeTypes.ELECTROPLATING_RECIPES.get());
        var coatings = halves.stream().map(holder -> holder.value())
                .filter(recipe -> recipe.id.getPath().endsWith("_turbine_rotor")).toList();
        // Core adds four carbon fiber treatments, a flower solvent and an optional Animium electrode.
        int standard = cc.aoii.chemistry.reaction.Reactions.CATALOG.electrodes().size() + 5;
        if (CoreRecipes.optionalItem("extrabotany:spirit_fragment") != null) standard++;
        helper.assertTrue(!coatings.isEmpty() && halves.stream().filter(holder ->
                        holder.value().data.contains(HalfReaction.KEY)).count() == standard + coatings.size(),
                "Load " + standard + " standard electroplating halves and every generated rotor coating");
        var plating = coatings.stream().filter(recipe ->
                recipe.id.getPath().endsWith("/electroplate_steel_bronze_turbine_rotor")).findFirst().orElseThrow();
        checkRotorBath(helper, plating, halves.stream().map(holder -> holder.value())
                .filter(r -> r.id.getPath().endsWith("/hydrogen_oxidation")).findFirst().orElseThrow());
        var plain = GTItems.TURBINE_ROTOR.asStack();
        var rotor = TurbineRotorBehaviour.getBehaviour(plain);
        var selector = ItemRecipeCapability.CAP.of(plating.getInputContents(ItemRecipeCapability.CAP).getFirst().content());
        rotor.setPartMaterial(plain, GTMaterials.Bronze.get());
        helper.assertTrue(!selector.test(plain) && !findRotorCoating(plating, plain),
                "A different base material cannot substitute for steel");
        rotor.setPartMaterial(plain, GTMaterials.Steel.get());
        helper.assertTrue(selector.test(plain) && findRotorCoating(plating, plain), "Missing plain steel rotor input");
        plain.setDamageValue(1);
        helper.assertTrue(!selector.test(plain) && !findRotorCoating(plating, plain), "Coating must not repair a worn rotor");
        var coated = com.gregtechceu.gtceu.api.recipe.RecipeHelper.getOutputItems(plating).getFirst();
        var behavior = com.gregtechceu.gtceu.common.item.behavior.CoatedTurbineRotorBehaviour.getCoatedBehaviour(coated);
        helper.assertTrue(behavior != null && behavior.getPartMaterial(coated) == GTMaterials.Steel.get() &&
                        com.gregtechceu.gtceu.common.item.behavior.CoatedTurbineRotorBehaviour.getCoatMaterial(coated)
                                == GTMaterials.Bronze.get() && behavior.getCoatMaxDamage(coated) > 0 &&
                        com.gregtechceu.gtceu.api.recipe.RecipeHelper.getOutputFluids(plating).stream().anyMatch(stack ->
                                stack.getFluid() == GTOMaterials.ChromicAcidWaste.getFluid() && stack.getAmount() == 1000),
                "Plating must preserve the base, add the selected coating and return chromic acid waste");
        // All rotor coatings share a transfer. Check each distinct transfer against actual membrane grades once.
        var transfers = new HashMap<IonTransfer, String>();
        for (var holder : halves) {
            if (holder.value().data.get(HalfReaction.KEY) instanceof net.minecraft.nbt.CompoundTag tag) {
                var half = HalfReaction.decode(tag);
                transfers.putIfAbsent(half.transfer(), holder.value().id.toString());
                var lines = half.displayLines();
                helper.assertTrue(lines.size() == tag.keySet().stream().filter(key ->
                        key.startsWith("in_") || key.startsWith("out_")).count() + 1, "Show each ion and electrolyte");
            }
        }
        var materials = com.gregtechceu.gtceu.api.registry.GTRegistries.MATERIALS.stream()
                .filter(material -> IonMembrane.of(material) != null).toList();
        helper.assertTrue(materials.size() == 20, "Expected 20 membrane materials");
        var membranes = materials.stream().map(material -> IonMembrane.of(material).type()).distinct().toList();
        transfers.forEach((half, id) -> helper.assertTrue(transfers.keySet().stream().anyMatch(other ->
                        membranes.stream().anyMatch(membrane -> half.pair(other, membrane) != null)),
                "No compatible counterelectrode and membrane for " + id));
        for (var material : materials) {
            var stack = ChemicalHelper.get(GTOTagPrefix.ION_MEMBRANE.get(), material);
            helper.assertTrue(IonMembrane.of(stack) == IonMembrane.of(material) &&
                    stack.getMaxDamage() == IonMembrane.of(material).durability() && stack.getMaxStackSize() == 1,
                    "Incorrect membrane properties for " + material.getResourceLocation());
        }
        var partPos = new BlockPos(1, 2, 1);
        helper.setBlock(partPos, GTOMachines.ADVANCED_SEMIPERMEABLE_MEMBRANE_HATCH.get().getBlock());
        var advanced = (SemipermeableMembraneHatch) MetaMachine.getMachine(helper.getLevel(), helper.absolutePos(partPos));
        var slots = advanced.getInventory();
        helper.assertTrue(advanced.parallelLimit(2) == 16 && advanced.wear(16) == 2 && advanced.wear(17) == 3 &&
                advanced.parallelLimit(10240000) == Integer.MAX_VALUE, "Advanced wear follows the rounded-up fourth root");
        slots.setStackInSlot(0, ChemicalHelper.get(GTOTagPrefix.ION_MEMBRANE.get(), GTMaterials.Graphene.get()));
        slots.setStackInSlot(8, ChemicalHelper.get(GTOTagPrefix.ION_MEMBRANE.get(), GTMaterials.Polytetrafluoroethylene.get()));
        advanced.consumeUse(advanced.membrane(MembraneType.CATION));
        helper.assertTrue(slots.getSlots() == 9 && slots.getStackInSlot(0).getDamageValue() == 0 &&
                slots.getStackInSlot(8).getDamageValue() == 1 && advanced.membrane(MembraneType.PROTON) == null,
                "The advanced hatch spends only the selected membrane and distinguishes protons from other cations");
        var balance = ReactionBalance.cross(2, -4);
        helper.assertTrue(balance.firstMultiplier() == 2 && balance.secondMultiplier() == 1 &&
                ReactionBalance.cross(2, 3) == null && ReactionBalance.cross(Long.MIN_VALUE, 1) == null,
                "Charge balance must use the smallest positive whole coefficients");
        var hydrogen = HalfReaction.builder(ElectrolyteType.WATER).ions(new IonAmount(Ions.PROTON, 2)).build();
        var needs = HalfReaction.builder(ElectrolyteType.WATER).requiredIons(
                new IonAmount(Ions.PROTON, 2), new IonAmount(Ions.PROTON, 2)).build();
        helper.assertTrue(!hydrogen.canSupply(1, needs, 1) && hydrogen.canSupply(2, needs, 1) &&
                !hydrogen.canSupply(2, HalfReaction.builder(ElectrolyteType.ORGANIC)
                        .requiredIons(new IonAmount(Ions.PROTON, 4)).build(), 1),
                "Duplicate demands add up and different electrolytes cannot mix");
        var bath = (ElectrochemicalMachine) form(helper, MultiBlockH.ELECTROPLATING_BATH.get(), new BlockPos(10, 3, 10));
        helper.assertTrue(bath.isFormed(), "The electroplating bath must form with a membrane hatch");
        helper.runAfterDelay(3, () -> {
            var hatch = bath.getParts().stream().filter(SemipermeableMembraneHatch.class::isInstance)
                    .map(SemipermeableMembraneHatch.class::cast).findFirst().orElseThrow();
            var tanks = bath.getParts().stream().filter(FluidHatchPartMachine.class::isInstance)
                    .map(FluidHatchPartMachine.class::cast)
                    .sorted(java.util.Comparator.comparingInt(p -> p.getBlockPos().getX())).toList();
            helper.assertTrue(tanks.size() == 4, "Expected three isolated inputs and a central output");
            var left = tanks.get(0).tank;
            var output = tanks.get(1).tank;
            var right = tanks.get(2).tank;
            var extra = tanks.get(3).tank;
            var energy = bath.getEnergyContainer();
            energy.changeEnergy(energy.getEnergyCapacity());
            var logic = bath.getRecipeLogic();
            var inventory = hatch.getInventory();
            var proton = ChemicalHelper.get(GTOTagPrefix.ION_MEMBRANE.get(), GTOMaterials.PolousPolyolefinSulfonate.get());
            var anion = ChemicalHelper.get(GTOTagPrefix.ION_MEMBRANE.get(), GTMaterials.Graphene.get());
            helper.assertTrue(proton.getMaxDamage() == 4096 && anion.getMaxDamage() == 4096 &&
                    inventory.insertItem(0, proton.copy(), false).isEmpty(), "Membrane materials must set durability");
            right.setFluidInTank(0, GTMaterials.Hydrogen.getFluid(2000));
            extra.setFluidInTank(0, GTMaterials.Oxygen.getFluid(1000));
            logic.findAndHandleRecipe();
            helper.assertTrue(logic.isIdle(), "One side cannot supply both halves");
            extra.setFluidInTank(0, FluidStack.EMPTY);
            left.setFluidInTank(0, GTMaterials.Oxygen.getFluid(1000));
            right.setFluidInTank(0, GTMaterials.Hydrogen.getFluid(1000));
            logic.findAndHandleRecipe();
            helper.assertTrue(logic.isIdle() && inventory.getStackInSlot(0).getDamageValue() == 0,
                    "The scaled hydrogen input must be present before spending membrane durability");
            right.setFluidInTank(0, GTMaterials.Hydrogen.getFluid(2000));
            inventory.setStackInSlot(0, anion);
            logic.findAndHandleRecipe();
            helper.assertTrue(logic.isIdle() && left.getFluidInTank(0).getAmount() == 1000 &&
                    right.getFluidInTank(0).getAmount() == 2000, "An anion membrane cannot supply required protons");
            inventory.setStackInSlot(0, proton.copy());
            output.setFluidInTank(0, GTMaterials.Chlorine.getFluid(1000));
            logic.findAndHandleRecipe();
            helper.assertTrue(logic.isIdle() && inventory.getStackInSlot(0).getDamageValue() == 0 &&
                    left.getFluidInTank(0).getAmount() == 1000 && right.getFluidInTank(0).getAmount() == 2000,
                    "Blocked outputs cannot spend either input or the membrane");
            output.setFluidInTank(0, FluidStack.EMPTY);
            logic.findAndHandleRecipe();
            helper.assertTrue(logic.isWorking() && left.getFluidInTank(0).isEmpty() && right.getFluidInTank(0).isEmpty() &&
                    inventory.getStackInSlot(0).getDamageValue() == 1, "A balanced pair must consume both sides once. " +
                    logic.getStatus() + " " + logic.getBestFailureReason() + " EU " + energy.getEnergyStored() +
                    " inputs " + left.getFluidInTank(0) + " / " + right.getFluidInTank(0) +
                    " wear " + inventory.getStackInSlot(0).getDamageValue());
            output.setFluidInTank(0, GTMaterials.Chlorine.getFluid(1000));
            int duration = logic.getMaxProgress();
            long spent = 0;
            for (int tick = 0; tick < duration; tick++) {
                long before = energy.getEnergyStored();
                logic.serverTick();
                spent += before - energy.getEnergyStored();
                energy.changeEnergy(energy.getEnergyCapacity());
            }
            long heldEnergy = energy.getEnergyStored();
            for (int tick = 0; tick < 3; tick++) logic.serverTick();
            helper.assertTrue(logic.isWaiting() && logic.getProgress() == duration && energy.getEnergyStored() == heldEnergy &&
                    output.getFluidInTank(0).is(GTMaterials.Chlorine.getFluid()) && output.getFluidInTank(0).getAmount() == 1000 &&
                    inventory.getStackInSlot(0).getDamageValue() == 1, "Hold the paid pair when the outlet fills mid-run");
            output.setFluidInTank(0, FluidStack.EMPTY);
            logic.serverTick();
            logic.serverTick();
            helper.assertTrue(energy.getEnergyStored() == heldEnergy && inventory.getStackInSlot(0).getDamageValue() == 1 &&
                    spent >= 30L * duration && duration > 0 && output.getFluidInTank(0).is(GTMaterials.Water.getFluid()) &&
                    output.getFluidInTank(0).getAmount() == 1000 && logic.isIdle(), "Recombine one bucket of water");
            output.setFluidInTank(0, FluidStack.EMPTY);
            left.setFluidInTank(0, GTMaterials.Oxygen.getFluid(4000));
            right.setFluidInTank(0, GTMaterials.Hydrogen.getFluid(6000));
            logic.findAndHandleRecipe();
            helper.assertTrue(logic.isWorking() && logic.getLastRecipe().parallels == 3 &&
                    left.getFluidInTank(0).getAmount() == 1000 && right.getFluidInTank(0).isEmpty() &&
                    inventory.getStackInSlot(0).getDamageValue() == 3,
                    "The limiting side allows three pairs and two additional points of wear");
            logic.onRecipeFinish();
            helper.assertTrue(output.getFluidInTank(0).getAmount() == 3000, "Three pairs must scale the output once");
            output.setFluidInTank(0, FluidStack.EMPTY);
            left.setFluidInTank(0, GTMaterials.Hydrogen.getFluid(1000));
            right.setFluidInTank(0, GTMaterials.Chlorine.getFluid(1000));
            proton.setDamageValue(proton.getMaxDamage() - 1);
            inventory.setStackInSlot(0, proton);
            logic.findAndHandleRecipe();
            helper.assertTrue(logic.isWorking() && inventory.getStackInSlot(0).isEmpty(), "The last use breaks the membrane");
            logic.onRecipeFinish();
            helper.assertTrue(output.getFluidInTank(0).is(GTMaterials.HydrochloricAcid.getFluid()) &&
                    output.getFluidInTank(0).getAmount() == 1000, "Use one atom of each gas per hydrochloric acid unit");

            var buses = bath.getParts().stream().filter(ItemBusPartMachine.class::isInstance)
                    .map(ItemBusPartMachine.class::cast).map(ItemBusPartMachine::getInventory).toList();
            var input = buses.stream().filter(bus -> bus.getHandlerIO() == IO.IN).findFirst().orElseThrow();
            var result = buses.stream().filter(bus -> bus.getHandlerIO() == IO.OUT).findFirst().orElseThrow();
            output.setFluidInTank(0, FluidStack.EMPTY);
            // Both chlorine reductions have the same feed. Only the molten one can receive sodium.
            left.setFluidInTank(0, GTMaterials.Chlorine.getFluid(1000));
            input.setStackInSlot(0, ChemicalHelper.get(TagPrefix.dust, GTMaterials.Sodium));
            inventory.setStackInSlot(0, anion.copy());
            logic.findAndHandleRecipe();
            helper.assertTrue(logic.isIdle() && !input.getStackInSlot(0).isEmpty()
                            && left.getFluidInTank(0).getAmount() == 1000 && inventory.getStackInSlot(0).getDamageValue() == 0,
                    "The aqueous chloride program must not pair with molten sodium");
            inventory.setStackInSlot(0, ChemicalHelper.get(GTOTagPrefix.ION_MEMBRANE.get(),
                    GTMaterials.Polytetrafluoroethylene.get()));
            logic.findAndHandleRecipe();
            helper.assertTrue(logic.isWorking() && input.getStackInSlot(0).isEmpty() && left.getFluidInTank(0).isEmpty()
                            && inventory.getStackInSlot(0).getDamageValue() == 1, "Expected one molten salt batch");
            logic.onRecipeFinish();
            helper.assertTrue(result.getStackInSlot(0).is(ChemicalHelper.get(TagPrefix.dust, GTMaterials.Salt).getItem())
                            && result.getStackInSlot(0).getCount() == 2 && output.getFluidInTank(0).isEmpty(),
                    "One sodium and one chlorine unit must return two salt dusts");
            result.setStackInSlot(0, ItemStack.EMPTY);

            // Check rotor identity after lookup, balancing and transfer through actual item buses.
            left.setFluidInTank(0, GTMaterials.Hydrogen.getFluid(2000));
            right.setFluidInTank(0, GTMaterials.DistilledWater.getFluid(1000));
            extra.setFluidInTank(0, GTOMaterials.ChromicAcid.getFluid(250));
            plain.setDamageValue(0);
            input.setStackInSlot(0, plain);
            input.setStackInSlot(1, ChemicalHelper.get(TagPrefix.plateDouble, GTMaterials.Bronze, 5));
            inventory.setStackInSlot(0, anion.copy());
            logic.findAndHandleRecipe();
            helper.assertTrue(logic.isWorking() && input.getStackInSlot(0).isEmpty() && input.getStackInSlot(1).isEmpty()
                            && left.getFluidInTank(0).isEmpty() && right.getFluidInTank(0).isEmpty()
                            && extra.getFluidInTank(0).isEmpty(), "Rotor plating failed " + logic.getBestFailureReason());
            logic.onRecipeFinish();
            helper.assertTrue(ItemStack.isSameItemSameComponents(result.getStackInSlot(0), coated) &&
                            output.getFluidInTank(0).is(GTOMaterials.ChromicAcidWaste.getFluid()) &&
                            output.getFluidInTank(0).getAmount() == 1000,
                    "Expected one bronze-coated steel rotor and 1 B chromic acid waste");
            SplitBathTest.check(helper, bath);
            helper.succeed();
        });
    }

    private static void checkResearchBranches(GameTestHelper helper) {
        var history = TeamResearch.get(helper.getLevel());
        var owner = java.util.UUID.randomUUID();
        var team = TeamResearch.team(owner);
        var ops = com.mojang.serialization.JsonOps.INSTANCE;
        helper.assertTrue(ResearchNode.values().size() >= 69, "The component and energy trees must be registered");
        for (var node : ResearchNode.values()) {
            var saved = ResearchNode.CODEC.encodeStart(ops, node).getOrThrow();
            helper.assertTrue(ResearchNode.CODEC.parse(ops, saved).getOrThrow() == node,
                    "Every node must resolve by its saved name");
        }
        helper.assertTrue(ResearchNode.require("ultimate_battery6").requiredWork(history, team) == 4_718_592_000L,
                "High tier work must not overflow 32 bits");
        var motor = recipe(helper, "assembly_line/electric_motor_luv");
        var gate = ResearchTemplate.node(motor);
        helper.assertFalse(gate.unlocked(history, team), "A new team cannot export LuV components");
        var field = DataScanningManager.sample(GTItems.FIELD_GENERATOR_IV.asItem());
        history.recordScan(team, field.key(), field.group());
        helper.assertTrue(gate.unlocked(history, team), "Scanning the IV field generator unlocks LuV components");
        helper.assertTrue(DataScanningManager.sample(GTItems.ELECTRIC_MOTOR_LuV.asItem()).reward()
                .get(ResearchTag.ASSEMBLY) == 4, "Assembly line outputs earn four assembly points");
        var casing = ResearchNode.require("component_casing7");
        history.contribute(team, casing, Long.MAX_VALUE);
        helper.assertTrue(history.work(team, casing) == 0, "Cannot skip the previous casing or component tier");
        var next = DataScanningManager.sample(GTItems.FIELD_GENERATOR_LuV.asItem());
        history.recordScan(team, next.key(), next.group());
        history.contribute(team, ResearchNode.require("component_casing6"), Long.MAX_VALUE);
        history.contribute(team, casing, Long.MAX_VALUE);
        helper.assertFalse(casing.unlocked(history, team), "The ZPM casing needs assembly points after computation");
        history.credit(new DataCrystal(team, ResearchPoints.of(ResearchTag.ASSEMBLY, 64)));
        helper.assertTrue(casing.unlocked(history, team), "64 assembly points unlock the ZPM casing");
        var hatch = recipe(helper, "assembly_line/energy_hatch_luv");
        var hatchGate = ResearchTemplate.node(hatch);
        helper.assertFalse(hatchGate.unlocked(history, team), "Components alone cannot unlock energy hatches");
        var iv = DataScanningManager.sample(GTMachines.ENERGY_INPUT_HATCH[GTValues.IV].asItem());
        history.recordScan(team, iv.key(), iv.group());
        helper.assertTrue(hatchGate.unlocked(history, team), "The IV input hatch unlocks LuV energy IO");
        helper.assertFalse(hatchGate.unlocked(history, java.util.UUID.randomUUID()), "Unlocks must stay with the team");
        helper.succeed();
    }

    private static void checkResearchExport(GameTestHelper helper) {
        var level = helper.getLevel();
        var owner = java.util.UUID.randomUUID();
        var team = TeamResearch.team(owner);
        var other = java.util.UUID.randomUUID();
        var pos = new BlockPos(2, 2, 2);
        helper.setBlock(pos, GTOMachines.DATA_EXPORT_MACHINE.get().getBlock());
        var writer = (DataExportMachine) MetaMachine.getMachine(level, helper.absolutePos(pos));
        writer.setOwnerUUID(owner);
        var line = (AssemblyLineMachine) form(helper, GTMultiMachines.ASSEMBLY_LINE.get(), new BlockPos(12, 5, 12));
        line.setOwnerUUID(other);
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(line.isFormed(), "Assembly line must form with a data hatch");
            var hatch = line.getParts().stream().filter(DataAccessHatchMachine.class::isInstance)
                    .map(DataAccessHatchMachine.class::cast).findFirst().orElseThrow();
            var motor = recipe(helper, "assembly_line/electric_motor_luv");
            var pump = recipe(helper, "assembly_line/electric_pump_luv");
            var gate = motor.conditions.stream().filter(ResearchCondition.class::isInstance).findFirst().orElseThrow();
            var stick = GTItems.TOOL_DATA_STICK.asStack();
            writer.importItems.setStackInSlot(0, stick.copyWithCount(2));
            writer.energyContainer.changeEnergy(writer.energyContainer.getEnergyCapacity());
            helper.assertFalse(writer.export(team, motor), "Locked research cannot be exported");
            var field = DataScanningManager.sample(GTItems.FIELD_GENERATOR_IV.asItem());
            TeamResearch.get(level).recordScan(team, field.key(), field.group());
            helper.assertTrue(!writer.export(other, motor) && writer.importItems.getStackInSlot(0).getCount() == 2 &&
                    ResearchTemplate.write(level, team, motor, GTItems.TOOL_DATA_ORB.asStack()).isEmpty(),
                    "A different team or carrier cannot authorize an export");
            helper.assertTrue(writer.export(team, motor), "An unlocked team can start an IV export");
            var logic = writer.getRecipeLogic();
            helper.assertTrue(logic.getMaxProgress() == 600 && !writer.export(team, pump) &&
                    writer.importItems.getStackInSlot(0).getCount() == 1, "One job consumes one carrier");
            long eu = writer.energyContainer.getEnergyStored();
            logic.serverTick();
            helper.assertTrue(eu - writer.energyContainer.getEnergyStored() == GTValues.VA[GTValues.IV],
                    "Export must consume IV power");
            for (int tick = 1; tick < 600; tick++) {
                writer.energyContainer.changeEnergy(GTValues.VA[GTValues.IV]);
                logic.serverTick();
            }
            logic.serverTick();
            var result = writer.exportItems.getStackInSlot(0);
            helper.assertTrue(logic.isIdle() && result.getCount() == 1 && writer.importItems.getStackInSlot(0).getCount() == 1 &&
                    ResearchTemplate.write(level, team, pump, result).isEmpty(), "Do not repeat or overwrite a template");
            var ops = level.registryAccess().createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE);
            var saved = ItemStack.CODEC.parse(ops, ItemStack.CODEC.encodeStart(ops, result).getOrThrow()).getOrThrow();
            helper.assertTrue(!gate.check(motor, line.getRecipeLogic()) && !hatch.isRecipeAvailable(motor),
                    "A line without the template cannot run");
            helper.assertTrue(hatch.importItems.insertItem(0, saved, false).isEmpty() && hatch.isRecipeAvailable(motor) &&
                    gate.check(motor, line.getRecipeLogic()) && !hatch.isRecipeAvailable(pump),
                    "A transferred template enables only its exact recipe, even on a different team's line");
            hatch.importItems.extractItem(0, 1, false);
            helper.assertFalse(gate.check(motor, line.getRecipeLogic()), "Removing the carrier revokes access");
            OpticalTemplateTest.check(helper, line, hatch, team, saved, motor, pump,
                    recipe(helper, "assembly_line/electric_motor_uhv"));
        });
    }

    private static void checkStoredResearch(GameTestHelper helper, DataCenter center) {
        var hatches = center.getParts().stream().filter(AdvancedDataAccessHatch.class::isInstance)
                .map(AdvancedDataAccessHatch.class::cast).toList();
        helper.assertTrue(hatches.stream().map(h -> h.importItems.getSlots()).sorted().toList()
                .equals(java.util.List.of(25, 36, 49)), "Advanced hatches must provide their full inventories");
        var type = GTRecipeTypes.ASSEMBLY_LINE_RECIPES.get();
        var entries = helper.getLevel().recipeAccess().recipeMap().byType(type).stream()
                .limit(10).map(holder -> holder.value()).toList();
        String id = "gtoceum_core:test_stored_research";
        var stick = GTItems.TOOL_DATA_STICK.asStack();
        stick.set(GTDataComponents.RESEARCH_ITEM, new ResearchManager.ResearchItem(id, type));
        int empty = center.getInputLimit();
        try {
            entries.forEach(recipe -> type.addDataStickEntry(id, recipe));
            var first = hatches.getFirst().importItems;
            var second = hatches.getLast().importItems;
            helper.assertTrue(first.insertItem(0, stick.copy(), false).isEmpty(), "The data bank must accept a data stick");
            int boosted = center.getInputLimit();
            int glassLimit = Integer.highestOneBit(empty);
            helper.assertTrue(entries.size() == 10 && boosted == (int) (glassLimit * (1 + 110 / 10000d) * 1.10),
                    "Ten distinct recipes add 10% after the 110-slot bonus");
            second.insertItem(0, stick.copy(), false);
            helper.assertTrue(center.getInputLimit() == boosted, "The same recipes in two hatches count once");
            first.extractItem(0, 1, false);
            helper.assertTrue(center.getInputLimit() == boosted, "The remaining copy still supplies the bonus");
            second.extractItem(0, 1, false);
            helper.assertTrue(center.getInputLimit() == empty, "Removing the last stick clears the bonus");
        } finally {
            entries.forEach(recipe -> type.removeDataStickEntry(id, recipe));
        }
    }

    private static void checkOverclocking(GameTestHelper helper, DataCenter center, TeamResearch history) {
        var team = java.util.UUID.randomUUID();
        var node = ResearchNode.require("data_center_overclocking");
        int base = center.getInputLimit();
        helper.assertTrue(base > 0 && center.researchRate(history, team, base * 9) == base,
                "Spare capacity alone cannot overclock a data center");
        history.credit(new DataCrystal(team, ResearchPoints.of(ResearchTag.BIOLOGY, 384, ResearchTag.COMPUTATION, 2047)));
        for (String id : java.util.List.of("wetware_tech", "bioware_tech", "bioware_supercomputing")) {
            history.contribute(team, ResearchNode.require(id), Long.MAX_VALUE);
        }
        history.contribute(team, node, Long.MAX_VALUE);
        helper.assertTrue(history.work(team, node) == 0, "Bioware supercomputing requires 2048 computation points");
        history.credit(new DataCrystal(team, ResearchPoints.of(ResearchTag.COMPUTATION, 1)));
        history.contribute(team, node, Long.MAX_VALUE);
        var ops = com.mojang.serialization.JsonOps.INSTANCE;
        var saved = TeamResearch.CODEC.parse(ops, TeamResearch.CODEC.encodeStart(ops, history).getOrThrow()).getOrThrow();
        helper.assertTrue(node.unlocked(saved, team) && center.researchRate(saved, team, base - 1) == base - 1 &&
                center.researchRate(saved, team, base * 3 - 1) == base &&
                center.researchRate(saved, team, base * 3) == base * 2 &&
                center.researchRate(saved, team, base * 9 - 1) == base * 2 &&
                center.researchRate(saved, team, base * 9) == base * 4 &&
                center.researchRate(saved, team, Integer.MAX_VALUE) > base * 4,
                "After reload each complete tripling of available CWU/t must double the request");
        helper.assertTrue(center.researchRate(saved, java.util.UUID.randomUUID(), base * 9) == base,
                "An overclock unlock cannot carry over to a new team");
    }

    private static void checkResearchQueue(GameTestHelper helper) {
        var level = helper.getLevel();
        var owner = java.util.UUID.randomUUID();
        var team = TeamResearch.team(owner);
        var other = java.util.UUID.randomUUID();
        var history = TeamResearch.get(level);
        var queue = ResearchQueue.get(level);
        var controllerPos = new BlockPos(16, 7, 16);
        var center = (DataCenter) form(helper, ExResearchMachines.DATA_CENTER.get(), controllerPos);
        helper.assertTrue(center.isFormed(), "A data center must form from its own pattern");
        center.setOwnerUUID(owner);
        var pos = GlobalPos.of(level.dimension(), center.getBlockPos());
        var remote = GlobalPos.of(net.minecraft.world.level.Level.NETHER, center.getBlockPos());
        var receiver = center.getParts().stream().filter(part -> part.getDefinition() ==
                GTResearchMachines.COMPUTATION_HATCH_RECEIVER.get()).findFirst().orElseThrow();
        var front = center.getFrontFacing();
        var up = receiver.getBlockPos().getY() > center.getBlockPos().getY() ? Direction.UP : Direction.DOWN;
        var array = (HPCAMachine) form(helper, GTResearchMachines.HIGH_PERFORMANCE_COMPUTING_ARRAY.get(),
                controllerPos.relative(front, 2).relative(up, 4));
        helper.assertTrue(array.isFormed(), "The sampling holder must fit a real HPCA");
        array.setOwnerUUID(owner);
        var holder = array.getParts().stream().filter(ComputationalDataHolderMachine.class::isInstance)
                .map(ComputationalDataHolderMachine.class::cast).findFirst().orElseThrow();
        holder.setOwnerUUID(owner);
        holder.getInventory().setStackInSlot(0, GTOItems.DATA_CRYSTAL_MK1.asStack());
        helper.runAfterDelay(2, () -> {
            var power = array.getEnergyContainer();
            helper.assertTrue(power.changeEnergy(power.getEnergyCapacity()) > 0, "The HPCA needs an energy input");
        });
        var transmitter = array.getParts().stream().filter(part -> part.getDefinition() ==
                GTResearchMachines.COMPUTATION_HATCH_TRANSMITTER.get()).findFirst().orElseThrow();
        receiver.setFrontFacing(front);
        transmitter.setFrontFacing(front.getOpposite());
        var pipePos = receiver.getBlockPos().relative(front);
        helper.assertTrue(pipePos.relative(front).equals(transmitter.getBlockPos()),
                "The computation hatches should be aligned");
        helper.assertTrue(level.isEmptyBlock(pipePos), "The optical route must be clear");
        level.setBlockAndUpdate(pipePos, GTBlocks.OPTICAL_PIPES[0].get().defaultBlockState());
        var pipe = (OpticalPipeBlockEntity) level.getBlockEntity(pipePos);
        helper.runAfterDelay(3, () -> {
            pipe.setConnection(front, true, false);
            pipe.setConnection(front.getOpposite(), true, false);
        });
        helper.runAfterDelay(110, () -> {
            helper.assertTrue(array.isFormed() && center.isFormed(), "Both structures must remain formed");
            var sample = DataCrystal.read(holder.getInventory().getStackInSlot(0));
            helper.assertTrue(sample != null && team.equals(sample.team()) && sample.points().get(ResearchTag.COMPUTATION) >= 2,
                    "Missing HPCA sample, CWU/t " + array.getMaxCWUt() + ", energy " +
                            array.getEnergyContainer().getEnergyStored() + ", status " + array.getRecipeLogic().getStatus());
            helper.assertTrue(queue.slots(team).size() == 1 && queue.slots(team).getFirst().position().equals(pos),
                    "A placed data center binds one team slot");
            queue.bind(team, remote);
            var node = ResearchNode.require("scan_station");
            helper.assertFalse(queue.start(team, pos, node, history), "The queue enforces prerequisites");
            var hatch = DataScanningManager.sample(GTResearchMachines.DATA_ACCESS_HATCH.asItem());
            history.recordScan(team, hatch.key(), hatch.group());
            helper.assertFalse(queue.start(other, pos, node, history), "Other teams cannot schedule work");
            helper.assertTrue(queue.start(team, pos, node, history) && !queue.start(team, pos, node, history),
                    "Each center has one slot");
            center.tick();
            helper.assertTrue(history.work(team, node) == 0, "An unpowered center cannot produce work");
            var energy = center.getEnergyContainer();
            energy.changeEnergy(energy.getEnergyCapacity());
            long before = energy.getEnergyStored();
            center.tick();
            helper.assertTrue(history.work(team, node) == 0 && energy.getEnergyStored() == before,
                    "A dry center cannot consume power");
            var tank = center.getParts().stream().filter(FluidHatchPartMachine.class::isInstance)
                    .map(FluidHatchPartMachine.class::cast).findFirst().orElseThrow().tank;
            helper.assertTrue(FluidTransfers.fill(tank, GTMaterials.PCBCoolant.getFluid(200)) == 200,
                    "The data center must accept coolant");
            var input = receiver.getTrait(NotifiableComputationContainer.class);
            helper.assertTrue(input.requestCWUt(16, true) == 4,
                    "The receiver must see the HPCA through the optical network, transmitter " +
                            transmitter.getTrait(NotifiableComputationContainer.class)
                                    .requestCWUt(16, true) + ", pipe " + pipe.getNumConnections() + ", net " +
                            pipe.getOpticalPipeNet() + ", provider " + input.getComputationProvider());
            center.tick();
            helper.assertTrue(history.work(team, node) == 4 && tank.getFluidInTank(0).getAmount() == 100 &&
                    before - energy.getEnergyStored() == 2L * Math.max(GTValues.VA[GTValues.EV], center.getEnergyUsage()),
                    "The center must spend coolant and EU on optical work, got " + history.work(team, node) + " CWU, limit " +
                            center.getInputLimit() + ", energy " + before + ", usage " + center.getEnergyUsage() +
                            ", coolant " + tank.getFluidInTank(0).getAmount() + ", enabled " + center.isWorkingEnabled());
            var ops = com.mojang.serialization.JsonOps.INSTANCE;
            var copy = ResearchQueue.CODEC.parse(ops, ResearchQueue.CODEC.encodeStart(ops, queue).getOrThrow()).getOrThrow();
            var restored = TeamResearch.CODEC.parse(ops, TeamResearch.CODEC.encodeStart(ops, history).getOrThrow()).getOrThrow();
            var overview = dev.gtoceum.core.api.research.ResearchOverview.snapshot(restored, copy, team).focused(node);
            var codec = dev.gtoceum.core.api.research.ResearchOverview.CODEC;
            var screen = codec.parse(ops, codec.encodeStart(ops, overview).getOrThrow()).getOrThrow();
            helper.assertTrue(screen.focus().orElseThrow() == node && screen.nodes().size() == ResearchNode.values().size() && screen.slots().size() == 2 &&
                    screen.nodes().stream().anyMatch(e -> e.node() == node && e.work() == 4),
                    "The research screen receives team assignments and current computation");
            helper.assertTrue(copy.slots(team).size() == 2 && copy.bind(team, pos).target().orElseThrow() == node &&
                    restored.work(team, node) == 4, "Dimensions, assignments and work survive a reload");
            helper.assertFalse(copy.cancel(other, pos), "Only the assigned team can cancel");
            checkStoredResearch(helper, center);
            checkOverclocking(helper, center, restored);
            helper.assertTrue(copy.cancel(team, pos) && copy.start(team, pos, node, restored),
                    "A canceled slot can resume work");
            helper.assertTrue(copy.bind(other, pos).target().isEmpty() && copy.slots(team).size() == 1,
                    "Transferring a center clears its previous team's assignment");
            var bank = DataScanningManager.sample(GTResearchMachines.DATA_BANK.asItem());
            history.recordScan(team, bank.key(), bank.group());
            history.credit(new DataCrystal(team, ResearchPoints.of(ResearchTag.DATA_STORAGE, 14, ResearchTag.COMPUTATION, 119)));
            helper.assertFalse(ResearchNode.require("data_in_research").unlocked(history, team), "Both research thresholds are required");
            history.credit(new DataCrystal(team, ResearchPoints.of(ResearchTag.COMPUTATION, 1)));
            helper.assertTrue(ResearchNode.require("data_in_research").unlocked(history, team), "The last point unlocks the data center");
            // Let normal machine ticks run through both 100 mB batches and stall without a third.
            helper.runAfterDelay(44, () -> {
                helper.assertTrue(history.work(team, node) == 160 && tank.getFluidInTank(0).isEmpty() &&
                        before - energy.getEnergyStored() == 40 * center.getResearchEUt(),
                        "200 mB must pay for exactly 40 working ticks, got " + history.work(team, node) + " CWU");
                history.contribute(team, node, Long.MAX_VALUE);
                center.tick();
                helper.assertTrue(node.unlocked(history, team) && history.work(team, node) == 38400 &&
                        queue.slots(team).getFirst().target().isEmpty(), "Completed work caps and frees the slot");
                var rxPos = receiver.getBlockPos();
                var txPos = transmitter.getBlockPos();
                array.invalidateStructure();
                center.invalidateStructure();
                level.removeBlock(pipePos, false);
                level.setBlockAndUpdate(txPos, GTOMachines.WIRELESS_NETWORK_COMPUTATION_HATCH_TRANSMITTER.get()
                        .getBlock().defaultBlockState());
                level.setBlockAndUpdate(rxPos, GTOMachines.WIRELESS_NETWORK_COMPUTATION_HATCH_RECEIVER.get()
                        .getBlock().defaultBlockState());
                var rx = (dev.gtoceum.core.common.machine.multiblock.part.WirelessNetworkComputationHatchMachine)
                        MetaMachine.getMachine(level, rxPos);
                var tx = MetaMachine.getMachine(level, txPos);
                rx.setOwnerUUID(owner);
                tx.setOwnerUUID(owner);
                array.checkAndFormStructure();
                center.checkAndFormStructure();
                helper.runAfterDelay(12, () -> {
                var wireless = rx.getTrait(NotifiableComputationContainer.class);
                helper.assertTrue(array.isFormed() && center.isFormed() && wireless.requestCWUt(4, true) == 4,
                        "Wireless HPCA simulation");
                rx.setChannel(7);
                helper.assertTrue(wireless.requestCWUt(4, true) == 0, "Isolate wireless computation channels");
                rx.setChannel(0);
                helper.assertTrue(wireless.requestCWUt(4, false) == 4, "Spend wireless HPCA capacity");
                tx.setOwnerUUID(other);
                helper.assertTrue(wireless.getMaxCWUt() == 0, "Team transfer clears the wireless path");
                helper.setBlock(controllerPos, Blocks.AIR);
                helper.assertTrue(queue.slots(team).size() == 1 && queue.slots(team).getFirst().position().equals(remote),
                        "Breaking a controller keeps its counterpart in another dimension");
                queue.remove(remote);
                helper.succeed();
                });
            });
        });
    }

    private static GTRecipe recipe(GameTestHelper helper, String path) {
        return (GTRecipe) helper.getLevel().getServer().getRecipeManager().byKey(
                ResourceKey.create(Registries.RECIPE, GtoceumCore.id(path))).orElseThrow().value();
    }

    public static WirelessEnergySubstationMachine buildTower(net.minecraft.server.level.ServerLevel level,
                                                              BlockPos pos, java.util.UUID owner) {
        return buildTower(level, pos, owner, false);
    }

    static WirelessEnergySubstationMachine buildTower(net.minecraft.server.level.ServerLevel level,
            BlockPos pos, java.util.UUID owner, boolean bulk) {
        level.setBlockAndUpdate(pos, MultiBlockG.WIRELESS_ENERGY_SUBSTATION.get().getBlock().defaultBlockState());
        var tower = (WirelessEnergySubstationMachine) MetaMachine.getMachine(level, pos);
        tower.setOwnerUUID(owner);
        Direction back = tower.getFrontFacing().getOpposite();
        Direction right = back.getCounterClockWise();
        // Three interior cells. MV glass excludes the HV storage unit.
        for (int y = 0; y < 3; y++) {
            for (int z = 0; z < 5; z++) {
                for (int x = -1; x <= 1; x++) {
                    if (x == 0 && y == 0 && z == 0) continue;
                    int faces = (x == 0 ? 0 : 1) + (y == 1 ? 0 : 1) + (z == 0 || z == 4 ? 1 : 0);
                    var block = faces >= 2 ? GTOBlocks.WIRELESS_ENERGY_TOWER_FRAME.get() :
                            faces == 1 ? (bulk ? GTOBlocks.COSMIC_NEUTRONIUM_BOROSILICATE_GLASS.get() :
                                    GTBlocks.CASING_TEMPERED_GLASS.get()) :
                            bulk ? switch (z) {
                                case 1 -> GTOBlocks.MAX_WIRELESS_ENERGY_UNIT.get();
                                case 2 -> GTOBlocks.MAX_WIRELESS_ENERGY_TRANSFER_UNIT.get();
                                default -> GTOBlocks.UIV_SUPER_WIRELESS_ENERGY_TRANSFER_UNIT.get();
                            } :
                            z == 1 ? GTOBlocks.LV_WIRELESS_ENERGY_UNIT.get() :
                            z == 2 ? GTOBlocks.LV_WIRELESS_ENERGY_TRANSFER_UNIT.get() :
                            GTOBlocks.HV_WIRELESS_ENERGY_UNIT.get();
                    level.setBlockAndUpdate(tower.getBlockPos().relative(back, z).relative(right, x).above(y),
                            block.defaultBlockState());
                }
            }
        }
        tower.checkAndFormStructure();
        return tower;
    }

    private static void checkWirelessEnergy(GameTestHelper helper) {
        var totals = new dev.gtoceum.core.common.block.WirelessTowerUnit.Totals();
        totals.add(GTOBlocks.MAX_WIRELESS_ENERGY_UNIT.get(), GTValues.MAX);
        totals.add(GTOBlocks.MAX_SUPER_WIRELESS_ENERGY_UNIT.get(), GTValues.MAX);
        totals.add(GTOBlocks.MAX_WIRELESS_ENERGY_TRANSFER_UNIT.get(), GTValues.MAX);
        for (int i = 0; i < 10; i++) totals.add(GTOBlocks.MAX_SUPER_WIRELESS_ENERGY_TRANSFER_UNIT.get(), GTValues.MAX);
        helper.assertTrue(totals.capacity().bitLength() > 63 && totals.throughput() == Long.MAX_VALUE &&
                totals.tier() == GTValues.MAX, "MAX towers keep exact EU capacity and cap their rate without wrapping");
        var level = helper.getLevel();
        var pos = new BlockPos(5, 2, 5);
        var owner = java.util.UUID.randomUUID();
        var tower = buildTower(level, helper.absolutePos(pos), owner);
        helper.assertTrue(tower.isFormed() && tower.tier() == GTValues.MV, "The 3x3x5 tower supplies MV");
        helper.assertTrue(tower.throughput() == 68 * 32 && tower.capacity().longValueExact() == 4 * 32 * 72000,
                "Only LV storage and LV transfer should contribute");
        var node = MEGridFixture.power(level, tower);
        long tick = level.getGameTime();
        helper.assertTrue(WirelessGrid.transfer(node, GTValues.HV, Long.MAX_VALUE, true, tick) == 2176 &&
                WirelessGrid.transfer(node, GTValues.LV, 1, true, tick) == 0, "Hatches share the tower input budget");
        helper.assertTrue(WirelessGrid.transfer(node, GTValues.HV, 1, false, tick) == 0, "No HV draw coverage");
        helper.assertTrue(WirelessGrid.transfer(null, GTValues.LV, 1, false, tick) == 0,
                "No transfer without an ME node");
        var saved = tower.saveWithFullMetadata(level.registryAccess());
        var restored = (WirelessEnergySubstationMachine) net.minecraft.world.level.block.entity.BlockEntity.loadStatic(
                tower.getBlockPos(), tower.getBlockState(), saved, level.registryAccess());
        helper.assertTrue(restored != null && restored.stored().longValueExact() == 2176,
                "The controller's saved charge must survive a block entity round trip");
        helper.assertTrue(WirelessGrid.transfer(node, GTValues.LV, 2176, false, tick) == 2176,
                "The output budget is independent of input");
        WirelessRoutingTest.check(helper, tower, owner, tick + 1);
        tower.invalidateStructure();
        helper.assertTrue(WirelessGrid.transfer(node, GTValues.LV, 1, true, tick + 1) == 0, "No power without a tower");
        tower.checkAndFormStructure();
        helper.assertTrue(tower.isFormed(), "The tower can reconnect");
        var portPos = new BlockPos(1, 2, 4);
        helper.setBlock(portPos, WirelessReceivers.INTERFACE.get().getBlock());
        var port = (dev.gtoceum.core.common.wireless.energy.WirelessEnergyInterfaceMachine)
                MetaMachine.getMachine(level, helper.absolutePos(portPos));
        port.setOwnerUUID(owner);
        MEGridFixture.join(node, port);
        port.energyContainer.changeEnergy(101);
        port.transfer();
        helper.assertTrue(port.energyContainer.getEnergyStored() == 0 && tower.stored().longValueExact() == 101,
                "ME input delivers exact EU");
        helper.assertTrue(WirelessGrid.transfer(node, GTValues.LV, 101, false, level.getGameTime()) == 101,
                "Withdraw only delivered power");

        // Attach the parts directly so the test exercises their real tick subscriptions without a second factory.
        var a = new BlockPos(1, 2, 1);
        var b = a.east();
        helper.setBlock(a, GTOMachines.WIRELESS_OUTPUT_HATCH_2[GTValues.LV].get().getBlock());
        helper.setBlock(b, GTOMachines.WIRELESS_INPUT_HATCH_2[GTValues.LV].get().getBlock());
        var sender = (WirelessEnergyHatch) MetaMachine.getMachine(level, helper.absolutePos(a));
        var receiver = (WirelessEnergyHatch) MetaMachine.getMachine(level, helper.absolutePos(b));
        for (var hatch : List.of(sender, receiver)) {
            hatch.setOwnerUUID(owner);
            hatch.addedToController(tower, DEFAULT_STRUCTURE);
            MEGridFixture.join(node, hatch);
        }
        var autoclavePos = b.east();
        helper.setBlock(autoclavePos, GTMachines.AUTOCLAVE[GTValues.LV].get().getBlock());
        var machine = (SimpleTieredMachine) MetaMachine.getMachine(level, helper.absolutePos(autoclavePos));
        machine.setOwnerUUID(owner);
        var covers = machine.getCoverContainer();
        var cover = WirelessReceivers.cover(GTValues.LV, 1);
        var stack = WirelessReceivers.item(GTValues.LV, 1).asStack();
        helper.assertTrue(covers.placeCoverOnSide(Direction.UP, stack, cover, null), "LV receiver fits an LV machine");
        helper.assertFalse(covers.placeCoverOnSide(Direction.DOWN, stack, cover, null), "Only one receiver per machine");
        helper.setBlock(autoclavePos.above(), WirelessReceivers.INTERFACE.get().getBlock());
        MEGridFixture.join(node, (dev.gtoceum.core.common.wireless.energy.WirelessEnergyInterfaceMachine)
                MetaMachine.getMachine(level, helper.absolutePos(autoclavePos.above())));
        long capacity = machine.energyContainer.getEnergyCapacity();
        machine.energyContainer.changeEnergy(capacity - 32);
        receiver.setWorkingEnabled(false);
        sender.energyContainer.changeEnergy(225);
        helper.succeedWhen(() -> {
            helper.assertTrue(machine.energyContainer.getEnergyStored() == capacity, "The receiver fills the machine");
            if (!receiver.isWorkingEnabled()) receiver.setWorkingEnabled(true);
            helper.assertTrue(receiver.energyContainer.getEnergyStored() == 193 &&
                    sender.energyContainer.getEnergyStored() == 0 && tower.stored().signum() == 0,
                    "225 EU must split between one cover packet and the other hatch");
        });
    }

    /** The Brick Kiln forms from bricks and runs the brick furnace recipes without energy. */
    private static void checkHighFusion(GameTestHelper helper) {
        var taranium = recipe(helper, "fusion_reactor/taranium_rich_liquid_helium_4_plasma");
        var infinity = recipe(helper, "fusion_reactor/infinity");
        for (int tier : List.of(GTValues.UHV, GTValues.UEV)) {
            var reactor = (com.gregtechceu.gtceu.common.machine.multiblock.electric.FusionReactorMachine)
                    form(helper, MultiBlockD.FUSION_REACTOR[tier].get(),
                            new BlockPos(tier == GTValues.UHV ? 15 : 42, 4, 25));
            helper.assertTrue(reactor.isFormed() && reactor.getTier() == tier,
                    "Fusion ring " + tier + " " + reactor.getDefaultPatternState().getErrors());
            var buffer = reactor.getTrait(com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableEnergyContainer.class);
            long capacity = tier == GTValues.UHV ? 1_280_000_000L : 2_560_000_000L;
            helper.assertTrue(buffer != null && buffer.getEnergyCapacity() == capacity,
                    "16 fusion inputs should store " + capacity + ", got " + (buffer == null ? -1 : buffer.getEnergyCapacity()));
            var sample = tier == GTValues.UHV ? taranium : infinity;
            long startup = sample.data.getLongOr("eu_to_start", 0);
            buffer.changeEnergy(startup - 1);
            helper.assertTrue(reactor.doModifyRecipe(sample.copy()) == null && buffer.getEnergyStored() == startup - 1,
                    "A short startup charge must remain available");
            buffer.changeEnergy(1);
            if (tier == GTValues.UHV)
                helper.assertTrue(reactor.doModifyRecipe(infinity.copy()) == null && buffer.getEnergyStored() == startup,
                        "MK IV cannot run the MK V recipe");
            helper.assertTrue(reactor.doModifyRecipe(sample.copy()) != null && buffer.getEnergyStored() == 0 &&
                    reactor.doModifyRecipe(sample.copy()) != null && buffer.getEnergyStored() == 0,
                    "A hot ring should pay startup once " + sample.id);
        }
        helper.succeed();
    }

    private static void checkPrimitiveHatch(GameTestHelper helper) {
        var furnace = (com.gregtechceu.gtceu.common.machine.multiblock.primitive.PrimitiveBlastFurnaceMachine)
                form(helper, GTMultiMachines.PRIMITIVE_BLAST_FURNACE.get(), new BlockPos(3, 2, 2));
        var level = helper.getLevel();
        var positions = furnace.getDefaultPatternState().getCache().long2ObjectEntrySet().stream()
                .filter(entry -> entry.getValue().getBlockState().is(GTBlocks.CASING_PRIMITIVE_BRICKS.get()))
                .map(e -> BlockPos.of(e.getLongKey())).limit(6).toList();
        helper.assertTrue(furnace.isFormed() && positions.size() == 6, "Original furnace must form");
        furnace.invalidateStructure();
        var block = GTOMachines.PRIMITIVE_BLAST_FURNACE_HATCH.get().getBlock();
        for (var pos : positions) level.setBlockAndUpdate(pos, block.defaultBlockState());
        furnace.checkStructurePattern(DEFAULT_STRUCTURE);
        furnace.checkAndFormStructure();
        helper.assertFalse(furnace.isFormed(), "At most five primitive hatches");
        level.setBlockAndUpdate(positions.getLast(), GTBlocks.CASING_PRIMITIVE_BRICKS.get().defaultBlockState());
        furnace.checkStructurePattern(DEFAULT_STRUCTURE);
        furnace.checkAndFormStructure();
        helper.assertTrue(furnace.isFormed() && furnace.getParts().size() == 5,
                "Five primitive hatches must form " + furnace.getDefaultPatternState().getErrors());
        var access = level.getCapability(Capabilities.Item.BLOCK, positions.getFirst(), null);
        int output = furnace.importItems.getSlots();
        var iron = ItemResource.of(Items.IRON_INGOT);
        var brick = ItemResource.of(Items.BRICK);
        helper.assertTrue(access != null && access.size() == output + furnace.exportItems.getSlots(),
                "Automation must see the controller's inputs and outputs");
        try (var tx = Transaction.openRoot()) {
            helper.assertTrue(access.insert(0, iron, 1, tx) == 1, "Furnace input must accept iron");
            tx.commit();
        }
        try (var tx = Transaction.openRoot()) {
            helper.assertTrue(furnace.importItems.getStackInSlot(0).is(Items.IRON_INGOT) &&
                    access.extract(0, iron, 1, tx) == 0, "Automation must not extract unprocessed inputs");
        }
        furnace.exportItems.storage.setStackInSlot(0, new ItemStack(Items.BRICK, 2));
        try (var tx = Transaction.openRoot()) {
            helper.assertTrue(access.extract(output, brick, 1, tx) == 1, "Furnace output must be accessible");
            tx.commit();
        }
        helper.assertTrue(furnace.exportItems.getStackInSlot(0).getCount() == 1, "Furnace output must be shared");
        furnace.invalidateStructure();
        try (var tx = Transaction.openRoot()) {
            helper.assertTrue(access.extract(output, brick, 1, tx) == 0 &&
                    furnace.exportItems.getStackInSlot(0).getCount() == 1, "Detached proxy retains no access");
        }
        helper.succeed();
    }

    private static void checkBrickKiln(GameTestHelper helper) {
        var manager = helper.getLevel().getServer().getRecipeManager();
        var hatchRecipe = (net.minecraft.world.item.crafting.ShapedRecipe) manager.byKey(ResourceKey.create(
                Registries.RECIPE, GtoceumCore.id("shaped/primitive_blast_furnace_hatch"))).orElseThrow().value();
        var row = net.minecraft.world.item.crafting.CraftingInput.of(3, 1, List.of(new ItemStack(Items.CHEST),
                GTBlocks.CASING_PRIMITIVE_BRICKS.asStack(), new ItemStack(Items.CHEST)));
        helper.assertTrue(hatchRecipe.matches(row, helper.getLevel()), "Two chests around primitive bricks");
        var hatch = hatchRecipe.assemble(row);
        var kilnRecipe = (net.minecraft.world.item.crafting.ShapedRecipe) manager.byKey(ResourceKey.create(
                Registries.RECIPE, GtoceumCore.id("shaped/brick_kiln"))).orElseThrow().value();
        var slots = kilnRecipe.getIngredients().stream().map(slot -> slot.map(ingredient -> {
            if (ingredient.test(hatch)) return hatch;
            return java.util.Arrays.stream(com.gregtechceu.gtceu.api.recipe.ingredient.SizedIngredientExtensions
                    .getItems(ingredient)).filter(ingredient::test).findFirst().orElseThrow();
        }).orElse(ItemStack.EMPTY)).toList();
        var grid = net.minecraft.world.item.crafting.CraftingInput.of(3, 3, slots);
        helper.assertTrue(slots.get(4) == hatch && kilnRecipe.matches(grid, helper.getLevel()) &&
                kilnRecipe.assemble(grid).is(MultiBlockH.BRICK_KILN.asItem()), "Craft a kiln around the furnace hatch");
        var kiln = form(helper, MultiBlockH.BRICK_KILN.get());
        helper.assertTrue(kiln.isFormed(), "The Brick Kiln must form from its previewed blocks");
        helper.assertTrue(kiln instanceof dev.gtoceum.core.api.machine.multiblock.NoEnergyMultiblockMachine,
                "The Brick Kiln is a multiblock without energy");
        var workable = (com.gregtechceu.gtceu.api.machine.multiblock.WorkableMultiblockMachine) kiln;
        helper.assertTrue(workable.getRecipeType() == dev.gtoceum.core.common.data.GTORecipeTypes.BRICK_FURNACE_RECIPES.get(),
                "The Brick Kiln runs the brick furnace recipes");
        helper.succeed();
    }

    /** The Large Coke Oven forms with its hatches and runs 8 parallels; the Large Steam Storage Tank holds steam. */
    private static void checkLargeCokeOvenAndSteamTank(GameTestHelper helper) {
        var oven = (LargeCokeOvenMachine) form(helper, MultiBlockG.LARGE_COKE_OVEN.get());
        helper.assertTrue(oven.isFormed(), "The Large Coke Oven must form from its previewed blocks");
        helper.assertTrue(oven.getParallelLimit() == 8, "The Large Coke Oven runs 8 parallels");

        BlockPos tankPos = new BlockPos(1, 2, 1);
        helper.setBlock(tankPos, MultiBlockC.LARGE_STEAM_STORAGE_TANK.get().getBlock());
        var tank = (LargeSteamStorageTank) MetaMachine.getMachine(helper.getLevel(), helper.absolutePos(tankPos));
        helper.assertTrue(tank.getTank().getTankCapacity(0) == Integer.MAX_VALUE,
                "The steam tank holds as much as a GregTech Modern 8 tank can");
        helper.assertTrue(FluidTransfers.fill(tank.getTank(), new FluidStack(Fluids.WATER, 1000), true)
                == 0, "The steam tank does not take water");
        helper.assertTrue(FluidTransfers.fill(tank.getTank(), GTMaterials.Steam.getFluid(1000), true)
                == 1000, "The steam tank takes steam");
        helper.succeed();
    }

    private static void completeBranch(TeamResearch history, java.util.UUID team, ResearchNode node) {
        if (node.unlocked(history, team)) return;
        for (var parent : node.prerequisites()) completeBranch(history, team, parent);
        history.credit(new DataCrystal(team, node.requirements()));
        history.contribute(team, node, Long.MAX_VALUE);
    }

    private static int itemYield(GTRecipe recipe) {
        return ItemRecipeCapability.CAP.of(recipe.getOutputContents(ItemRecipeCapability.CAP).getFirst().content()).count();
    }

    private static void checkResearchYield(GameTestHelper helper) {
        var pos = new BlockPos(1, 2, 1);
        helper.setBlock(pos, GTMachines.CIRCUIT_ASSEMBLER[GTValues.LV].get().getBlock());
        var machine = (SimpleTieredMachine) MetaMachine.getMachine(helper.getLevel(), helper.absolutePos(pos));
        var base = (GTRecipe) helper.getLevel().getServer().getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE,
                GtoceumCore.id("circuit_assembler/magneto_resonatic_circuit_ulv"))).orElseThrow().value();
        checkMachineRestrictions(helper, machine);
        var owner = java.util.UUID.randomUUID();
        machine.setOwnerUUID(owner);
        int initial = itemYield(base);
        helper.assertTrue(itemYield(machine.fullModifyRecipe(base)) == initial, "Standard circuit yield before research");
        completeBranch(TeamResearch.get(helper.getLevel()), TeamResearch.team(owner),
                ResearchNode.require("magneto_resonatic_circuit_upgrade"));
        helper.assertTrue(itemYield(machine.fullModifyRecipe(base)) == initial + 1 && itemYield(base) == initial,
                "Research adds one circuit per operation without changing the registered recipe");
        machine.setOwnerUUID(java.util.UUID.randomUUID());
        helper.assertTrue(itemYield(machine.fullModifyRecipe(base)) == initial, "Another team keeps its original yield");
        helper.succeed();
    }

    private static void checkMachineRestrictions(GameTestHelper helper, SimpleTieredMachine single) {
        var recipes = helper.getLevel().getServer().getRecipeManager();
        var glass = (GTRecipe) recipes.byKey(ResourceKey.create(Registries.RECIPE,
                GtoceumCore.id("arc_furnace/tempered_glass"))).orElseThrow().value();
        var cosmic = (GTRecipe) recipes.byKey(ResourceKey.create(Registries.RECIPE,
                GtoceumCore.id("arc_furnace/cosmic_singularity"))).orElseThrow().value();
        var glassGate = glass.conditions.stream().filter(c -> c instanceof
                dev.gtoceum.core.common.recipe.condition.RestrictedMachineCondition).findFirst().orElseThrow();
        var cosmicGate = cosmic.conditions.stream().filter(c -> c instanceof
                dev.gtoceum.core.common.recipe.condition.RestrictedMachineCondition).findFirst().orElseThrow();
        var pos = new BlockPos(3, 2, 3);
        helper.setBlock(pos, MultiBlockB.MAGNETIC_ENERGY_REACTION_FURNACE.get().getBlock());
        var furnace = (dev.gtoceum.core.api.machine.multiblock.CoilCrossRecipeMultiblockMachine) MetaMachine.getMachine(helper.getLevel(), helper.absolutePos(pos));
        helper.assertTrue(!glassGate.check(glass, single.getRecipeLogic()) && glassGate.check(glass, furnace.getRecipeLogic()),
                "Tempered glass needs a multiblock");
        helper.assertTrue(!cosmicGate.check(cosmic, single.getRecipeLogic()) && cosmicGate.check(cosmic, furnace.getRecipeLogic()),
                "Cosmic singularity needs the magnetic energy reaction furnace");
    }

    private static void checkDrawingTower(GameTestHelper helper) {
        var tower = (dev.gtoceum.core.common.machine.multiblock.electric.DrawingTowerMachine)
                form(helper, MultiBlockG.DRAWING_TOWER.get(), new BlockPos(12, 4, 12));
        helper.assertTrue(tower.isFormed() && dev.gtoceum.core.api.pattern.Structure.towerLayers(tower) == 16,
                "Form a sixteen-layer drawing tower");
        var spool = tower.getParts().stream().filter(p -> p instanceof
                dev.gtoceum.core.common.machine.multiblock.part.SpoolHatchPartMachine).findFirst().orElseThrow();
        var slot = ((dev.gtoceum.core.common.machine.multiblock.part.SpoolHatchPartMachine) spool).getInventory().storage;
        var manager = helper.getLevel().getServer().getRecipeManager();
        var start = (GTRecipe) manager.byKey(ResourceKey.create(Registries.RECIPE,
                GtoceumCore.id("forming_press/extruder_high_purity_silica_tube"))).orElseThrow().value();
        var first = com.gregtechceu.gtceu.api.recipe.ingredient.SizedIngredientExtensions.getItems(
                ItemRecipeCapability.CAP.of(start.getOutputContents(ItemRecipeCapability.CAP).getFirst().content()))[0];
        var second = dev.gtoceum.core.api.recipe.MultiStepItemHelper.locateStep(first, 2);
        var bath = (GTRecipe) manager.byKey(ResourceKey.create(Registries.RECIPE,
                GtoceumCore.id("chemical_bath/make_high_purity_silica_tube2"))).orElseThrow().value();
        var input = ItemRecipeCapability.CAP.of(bath.getInputContents(ItemRecipeCapability.CAP).getFirst().content());
        var arc = (GTRecipe) manager.byKey(ResourceKey.create(Registries.RECIPE,
                GtoceumCore.id("arc_furnace/make_high_purity_silica_tube1"))).orElseThrow().value();
        var actual = com.gregtechceu.gtceu.api.recipe.ingredient.SizedIngredientExtensions.getItems(
                ItemRecipeCapability.CAP.of(arc.getOutputContents(ItemRecipeCapability.CAP).getFirst().content()))[0];
        helper.assertTrue(ItemRecipeCapability.CAP.of(arc.getInputContents(ItemRecipeCapability.CAP).getFirst().content()).test(first)
                && input.test(actual), "The press, arc furnace and acid bath share compatible stages");
        helper.assertTrue(input.test(second) && !input.test(first) && !input.test(GTOItems.HIGH_PURITY_SILICA_TUBE.asStack()),
                "The acid bath accepts only stage two");
        var types = List.of(GTOItems.SPOOLS_MICRO, GTOItems.SPOOLS_SMALL, GTOItems.SPOOLS_MEDIUM,
                GTOItems.SPOOLS_LARGE, GTOItems.SPOOLS_JUMBO);
        for (int i = 0; i < types.size(); i++) {
            var recipe = (GTRecipe) manager.byKey(ResourceKey.create(Registries.RECIPE,
                    GtoceumCore.id("drawing/drawing_simple_fiber_optic_" + (i + 1)))).orElseThrow().value();
            slot.setStackInSlot(0, types.get((i + 1) % types.size()).asStack(2));
            helper.assertTrue(!tower.beforeWorking(recipe) && slot.getStackInSlot(0).getCount() == 2,
                    "A mismatched spool is preserved");
            slot.setStackInSlot(0, types.get(i).asStack(2));
            helper.assertTrue(tower.beforeWorking(recipe) && slot.getStackInSlot(0).getCount() == 1,
                    "A started job consumes one matching spool");
            tower.afterWorking();
        }
        helper.succeed();
    }

    private static void checkIrradiation(GameTestHelper helper) {
        var chamber = (dev.gtoceum.core.common.machine.multiblock.noenergy.NeutronIrradiationChamber)
                form(helper, MultiBlockH.NEUTRON_IRRADIATION_CHAMBER.get(), new BlockPos(30, 5, 30));
        helper.assertTrue(chamber.isFormed(), "Irradiation chamber " + chamber.getDefaultPatternState().getErrors());
        var hatch = chamber.getParts().stream()
                .filter(dev.gtoceum.core.common.machine.multiblock.part.NeutronIrradiationPartMachine.class::isInstance)
                .map(dev.gtoceum.core.common.machine.multiblock.part.NeutronIrradiationPartMachine.class::cast)
                .findFirst().orElseThrow();
        var source = chamber.getParts().stream().filter(ItemBusPartMachine.class::isInstance)
                .map(ItemBusPartMachine.class::cast).filter(bus -> bus.getInventory().getHandlerIO() == IO.IN)
                .findFirst().orElseThrow().getInventory().storage;
        var slots = hatch.inventory.storage;
        var jobs = helper.getLevel().recipeAccess().recipeMap().byType(GTORecipeTypes.NEUTRON_IRRADIATION_RECIPES.get())
                .stream().map(holder -> holder.value()).toList();
        helper.assertTrue(jobs.size() == 8 && slots.getSlots() == 16, "Eight target recipes and sixteen slots");
        for (int i = 0; i < jobs.size(); i++)
            slots.setStackInSlot(i, com.gregtechceu.gtceu.api.recipe.RecipeHelper.getInputItems(jobs.get(i))
                    .getFirst().copyWithCount(2));
        chamber.process(true);
        helper.assertTrue(hatch.flux() == 0 && hatch.progress(0) == 0, "An empty chamber must wait");
        source.setStackInSlot(0, ChemicalHelper.get(GTOTagPrefix.PARTICLE_SOURCE, GTOMaterials.Californium252Source));
        chamber.process(true);
        helper.assertTrue(source.getStackInSlot(0).isEmpty() && hatch.flux() == 999984 && hatch.progress(0) == 5,
                "Charge all eight pairs once, remaining " + hatch.flux());
        var registry = helper.getLevel().registryAccess();
        var saved = hatch.getSyncDataHolder().serializeNBT(registry);
        slots.setStackInSlot(0, new ItemStack(Items.STONE));
        helper.assertTrue(hatch.progress(0) == 0 && hatch.progress(1) == 5, "Slot replacement resets only its own work");
        hatch.getSyncDataHolder().deserializeNBT(registry, saved);
        helper.assertTrue(hatch.progress(0) == 5 && hatch.flux() == 999984, "Restore partially processed targets");
        for (int tick = 5; tick < 5400; tick += 5) chamber.process(false);
        for (int i = 0; i < jobs.size(); i++) {
            var result = com.gregtechceu.gtceu.api.recipe.RecipeHelper.getOutputItems(jobs.get(i)).getFirst();
            helper.assertTrue(slots.getStackInSlot(i).is(result.getItem()) && slots.getStackInSlot(i).getCount() == 2 &&
                    hatch.progress(i) == 0, "Finish exactly two targets for " + jobs.get(i).id);
        }
        helper.succeed();
    }

    private static void checkFishingGround(GameTestHelper helper) {
        var farm = (dev.gtoceum.core.common.machine.multiblock.electric.FishingGroundMachine)
                form(helper, MultiBlockA.FISHING_GROUND.get(), new BlockPos(30, 5, 30));
        helper.assertTrue(farm.isFormed(), "Fishing ground " + farm.getDefaultPatternState().getErrors());
        var bus = farm.getParts().stream().filter(ItemBusPartMachine.class::isInstance)
                .map(ItemBusPartMachine.class::cast).filter(b -> b.getInventory().getHandlerIO() == IO.IN)
                .findFirst().orElseThrow().getInventory().storage;
        helper.assertTrue(farm.createCustomRecipe() == null, "Fishing requires a circuit or breeding inputs");
        for (int circuit = 1; circuit <= 4; circuit++) {
            bus.setStackInSlot(0, com.gregtechceu.gtceu.common.item.behavior.IntCircuitBehaviour.stack(circuit));
            var catchJob = farm.createCustomRecipe();
            helper.assertTrue(catchJob != null && catchJob.duration == 20 && catchJob.getInputEUt().getTotalEU() == 480,
                    "Fishing circuit " + circuit + " at " + farm.getMaxVoltage());
            var loot = com.gregtechceu.gtceu.api.recipe.RecipeHelper.getOutputItems(catchJob);
            helper.assertTrue(!loot.isEmpty() && (circuit != 2 || loot.stream().allMatch(stack ->
                    stack.is(net.minecraft.tags.ItemTags.FISHES))), "Unexpected fishing loot " + loot);
        }
        bus.setStackInSlot(0, new ItemStack(Items.COD, 64));
        bus.setStackInSlot(1, ChemicalHelper.get(TagPrefix.dustTiny, GTMaterials.Meat, 64));
        for (var part : farm.getParts()) {
            if (part instanceof com.gregtechceu.gtceu.common.machine.multiblock.part.MaintenanceHatchPartMachine hatch)
                hatch.setMaintenanceProblems((byte) 63);
        }
        farm.setOverclockCountLimit(0);
        farm.getEnergyContainer().changeEnergy(10000);
        var logic = farm.getRecipeLogic();
        logic.findAndHandleRecipe();
        helper.assertTrue(logic.isWorking() && bus.getStackInSlot(0).getCount() == 64 &&
                bus.getStackInSlot(1).isEmpty(), "Breeding consumes feed only " + logic.getBestFailureReason());
        logic.onRecipeFinish();
        helper.assertTrue(farm.getParts().stream().filter(ItemBusPartMachine.class::isInstance)
                .map(ItemBusPartMachine.class::cast).filter(b -> b.getInventory().getHandlerIO() == IO.OUT)
                .anyMatch(b -> b.getInventory().storage.getStackInSlot(0).is(Items.COD) &&
                        b.getInventory().storage.getStackInSlot(0).getCount() == 32), "Expected 32 cod");
        helper.succeed();
    }

    private static void checkStellarForge(GameTestHelper helper) {
        var forge = (dev.gtoceum.core.common.machine.multiblock.electric.StellarForgeMachine)
                form(helper, MultiBlockA.STELLAR_FORGE.get(), new BlockPos(35, 5, 35));
        helper.assertTrue(forge.isFormed(), "Stellar forge " + forge.getDefaultPatternState().getErrors());
        var positions = forge.getDefaultPatternState().getCache().long2ObjectEntrySet().stream()
                .filter(e -> dev.gtoceum.core.common.block.BlockMap.SCMAP.values().stream()
                        .anyMatch(b -> e.getValue().getBlockState().getBlock() == b.get()))
                .map(e -> BlockPos.of(e.getLongKey())).toList();
        helper.assertTrue(!positions.isEmpty(), "Missing containment casings");
        // Exercise the containment gate independently of subtick batches on the high-amp laser.
        forge.setOverclockCountLimit(0);
        var recipes = List.of(recipe(helper, "stellar_forge/neutron"),
                recipe(helper, "stellar_forge/contained_exotic_matter"), recipe(helper, "stellar_forge/dense_neutron_plasma"));
        for (int i = 1; i <= 3; i++) {
            forge.invalidateStructure();
            var casing = ((net.minecraft.world.level.block.Block) dev.gtoceum.core.common.block.BlockMap.SCMAP.get(i).get()).defaultBlockState();
            for (var pos : positions) helper.getLevel().getChunkAt(pos).setBlockState(pos, casing, 0);
            forge.checkStructurePattern(DEFAULT_STRUCTURE);
            forge.checkAndFormStructure();
            helper.assertTrue(forge.isFormed() && forge.getTier() == GTValues.UXV + i - 1, "Containment tier " + i);
            for (var part : forge.getParts()) {
                if (part instanceof com.gregtechceu.gtceu.common.machine.multiblock.part.MaintenanceHatchPartMachine hatch)
                    hatch.setMaintenanceProblems((byte) 63);
            }
            for (int j = 0; j < 3; j++)
                helper.assertTrue((forge.doModifyRecipe(recipes.get(j).copy()) != null) == (j < i),
                        "Containment tier " + i + " for " + recipes.get(j).id + " casings=" + forge.getCasingTiers()
                                + " voltage=" + forge.getOverclockVoltage() + " parts=" + forge.getParts().size()
                                + " failure=" + forge.getRecipeLogic().getBestFailureReason());
        }
        var feed = forge.getParts().stream().filter(ItemBusPartMachine.class::isInstance)
                .map(ItemBusPartMachine.class::cast).filter(bus -> bus.getInventory().getHandlerIO() == IO.IN)
                .findFirst().orElseThrow().getInventory().storage;
        var job = recipes.getFirst();
        int slot = 0;
        for (var input : job.getInputContents(ItemRecipeCapability.CAP)) {
            var stack = com.gregtechceu.gtceu.api.recipe.ingredient.SizedIngredientExtensions
                    .getItems(ItemRecipeCapability.CAP.of(input.content()))[0];
            feed.setStackInSlot(slot++, stack.copyWithCount(2 * stack.getCount()));
        }
        var logic = forge.getRecipeLogic();
        var power = forge.getEnergyContainer();
        power.changeEnergy(power.getEnergyCapacity());
        helper.assertTrue(logic.checkMatchedRecipeAvailable(job.copy()), "Start first stellar batch " + logic.getBestFailureReason());
        int first = logic.getMaxProgress();
        logic.onRecipeFinish();
        helper.assertTrue(logic.isWorking() && logic.getConsecutiveRecipes() == 1 &&
                logic.getMaxProgress() == Math.max(1, first / 2) && job.duration == 200,
                "Second batch should receive the consecutive processing discount");
        helper.succeed();
    }

    private static void checkPlasmaForge(GameTestHelper helper) {
        int tier = GTValues.UEV;
        for (var battery : List.of(GTOItems.REALLY_MAX_BATTERY, GTOItems.TRANSCENDENT_MAX_BATTERY,
                GTOItems.EXTREMELY_MAX_BATTERY, GTOItems.INSANELY_MAX_BATTERY, GTOItems.MEGA_MAX_BATTERY)) {
            var cell = com.gregtechceu.gtceu.api.capability.GTCapabilityHelper.getElectricItem(battery.asStack());
            helper.assertTrue(cell != null && cell.getTier() == tier && cell.getMaxCharge() == Long.MAX_VALUE &&
                    cell.charge(1L << 36, tier, true, false) == 1L << 36 &&
                    cell.discharge(1L << 35, tier, true, true, false) == 1L << 35 &&
                    cell.getCharge() == 1L << 35, "Rechargeable MAX series battery at " + tier);
            tier++;
        }
        var forge = (dev.gtoceum.core.common.machine.multiblock.electric.smelter.DimensionallyTranscendentPlasmaForgeMachine)
                form(helper, MultiBlockD.HYPERDIMENSIONAL_PLASMA_FUSION_CORE.get(), new BlockPos(35, 5, 35));
        helper.assertTrue(forge.isFormed(), "Full hyperdimensional forge must form");
        var coils = forge.getDefaultPatternState().getCache().long2ObjectEntrySet().stream()
                .filter(e -> e.getValue().getBlockState().getBlock() instanceof com.gregtechceu.gtceu.common.block.CoilBlock ||
                        e.getValue().getBlockState().is(GTOBlocks.URUIUM_COIL_BLOCK.get()))
                .map(e -> BlockPos.of(e.getLongKey())).toList();
        helper.assertTrue(coils.size() > 1, "Find the matched forge coils");
        var recipes = helper.getLevel().getServer().getRecipeManager();
        var stellar = (GTRecipe) recipes.byKey(ResourceKey.create(Registries.RECIPE,
                GtoceumCore.id("stellar_forge/compressed_stone"))).orElseThrow().value();
        var hot = (GTRecipe) recipes.byKey(ResourceKey.create(Registries.RECIPE,
                GtoceumCore.id("dimensionally_transcendent_plasma_forge/spacetime_continuum"))).orElseThrow().value();
        var catalyst = (GTRecipe) recipes.byKey(ResourceKey.create(Registries.RECIPE,
                GtoceumCore.id("dimensionally_transcendent_plasma_forge/infinity_catalyst"))).orElseThrow().value();
        var autoclave = (GTRecipe) recipes.byKey(ResourceKey.create(Registries.RECIPE,
                GtoceumCore.id("autoclave/spacetime_catalyst"))).orElseThrow().value();
        helper.assertTrue(catalyst.getOutputContents(ItemRecipeCapability.CAP).stream().anyMatch(entry ->
                ItemRecipeCapability.CAP.of(entry.content()).test(GTOItems.INFINITY_CATALYST.asStack()))
                && ItemRecipeCapability.CAP.of(autoclave.getInputContents(ItemRecipeCapability.CAP).getFirst().content())
                        .test(GTOItems.INFINITY_CATALYST.asStack())
                && ItemRecipeCapability.CAP.of(hot.getInputContents(ItemRecipeCapability.CAP).getFirst().content())
                        .test(GTOItems.SPACETIME_CATALYST.asStack()), "Forge and autoclave catalyst chain");
        var families = List.of("blasting", "extended", "special");
        for (int family = 0; family < families.size(); family++) {
            var components = GTOItems.INDUSTRIAL_COMPONENTS[family];
            for (int size = 0; size < components.length; size++) {
                var id = "compressor/" + families.get(family) + "_industrial_components_" + size;
                var recipe = (GTRecipe) recipes.byKey(ResourceKey.create(Registries.RECIPE, GtoceumCore.id(id)))
                        .orElseThrow().value();
                var ingredient = ItemRecipeCapability.CAP.of(recipe.getInputContents(ItemRecipeCapability.CAP).getFirst().content());
                var product = ItemRecipeCapability.CAP.of(recipe.getOutputContents(ItemRecipeCapability.CAP).getFirst().content());
                helper.assertTrue(product.test(components[size].asStack()) && (size == 0 ? ingredient.count() == 64 :
                        ingredient.test(components[size - 1].asStack(5)) && ingredient.count() == 5), id);
            }
        }
        forge.invalidateStructure();
        // Batch the 551 test substitutions. Per-block notifications rescan the entire 47-slice forge.
        for (var pos : coils) helper.getLevel().getChunkAt(pos).setBlockState(pos,
                GTOBlocks.URUIUM_COIL_BLOCK.get().defaultBlockState(), 0);
        forge.checkStructurePattern(DEFAULT_STRUCTURE);
        forge.checkAndFormStructure();
        helper.assertTrue(forge.isFormed() && forge.getTemperature() == 32000 &&
                forge.rejectRecipe(stellar) == null && forge.rejectRecipe(hot) != null, "Uruium stellar mode and heat limit");
        forge.invalidateStructure();
        helper.getLevel().setBlockAndUpdate(coils.getFirst(), GTOBlocks.INFINITY_COIL_BLOCK.get().defaultBlockState());
        forge.checkAndFormStructure();
        helper.assertFalse(forge.isFormed(), "Mixing Uruium and ordinary coils must fail");
        for (var pos : coils) helper.getLevel().getChunkAt(pos).setBlockState(pos,
                GTOBlocks.INFINITY_COIL_BLOCK.get().defaultBlockState(), 0);
        forge.checkStructurePattern(DEFAULT_STRUCTURE);
        forge.checkAndFormStructure();
        helper.assertTrue(forge.isFormed() && forge.rejectRecipe(stellar) != null && forge.rejectRecipe(hot) == null,
                "Infinity coils support 36,000 K plasma processing only");
        helper.succeed();
    }

    private static void checkSwarmTiers(GameTestHelper helper) {
        var line = form(helper, MultiBlockD.ADVANCED_ASSEMBLY_LINE.get(), new BlockPos(130, 5, 9));
        helper.assertTrue(line instanceof com.gregtechceu.gtceu.common.machine.multiblock.electric.AssemblyLineMachine &&
                line.isFormed() && dev.gtoceum.core.api.pattern.Structure.towerLayers(line) == 3,
                "The minimum advanced line uses GregTech ordered inputs and three repeatable layers");
        var components = form(helper, MultiBlockA.COMPONENT_ASSEMBLY_LINE.get(), new BlockPos(120, 8, 30));
        helper.assertTrue(components.isFormed(), "Component assembly line forms with a consistent casing tier");
        var componentLine = (TierCasingCrossRecipeMultiblockMachine) components;
        int casing = componentLine.getCasingTier(GTORecipeDataKeys.COMPONENT_ASSEMBLY_CASING_TIER);
        helper.assertTrue(casing >= GTValues.LV && componentLine.getTierCasings().allows(componentLine,
                ComponentBatchTest.batch(helper, "electric_motor_lv")), "The formed line permits an LV batch");
        helper.assertTrue(componentLine.getTierCasings().allows(componentLine, ComponentBatchTest.batch(helper, "max_electric_motor"))
                == (casing >= GTValues.MAX), "The MAX motor batch requires a MAX casing");
        var pcb = (dev.gtoceum.core.common.machine.multiblock.electric.PCBFactoryMachine)
                form(helper, MultiBlockD.PCB_FACTORY.get(), new BlockPos(32, 6, 7));
        var forge = (dev.gtoceum.core.common.machine.multiblock.electric.nano.NanoForgeMachine)
                form(helper, MultiBlockD.NANO_FORGE.get(), new BlockPos(82, 5, 9));
        helper.assertTrue(pcb.isFormed() && pcb.structureTier() == 3, "Nested extensions form a tier 3 PCB factory");
        helper.assertTrue(forge.isFormed() && forge.structureTier() == 3,
                "Both sides and advanced right section form a tier 3 nano forge");
        var pcbPattern = (dev.gtoceum.core.api.pattern.OptionalPattern) pcb.getDefaultStructurePattern();
        var nanoPattern = (dev.gtoceum.core.api.pattern.OptionalPattern) forge.getDefaultStructurePattern();
        helper.assertTrue(pcbPattern.variantCount() == 2 && nanoPattern.variantCount() == 5,
                "Two nested PCB extensions and five nonempty forge configurations");
        var recipe = com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder.ofRaw().EUt(30720).duration(10).build();
        helper.assertTrue(pcb.doModifyRecipe(recipe) == null, "A bare PCB factory cannot use tier 2 voltage");
        helper.assertTrue(forge.doModifyRecipe(recipe) == null, "The nano forge requires installed nanites");
        helper.succeed();
    }

    private static void checkConversion(GameTestHelper helper) {
        var pos = new BlockPos(1, 2, 1);
        helper.setBlock(pos, GTOMachines.BLOCK_BUS.get().getBlock());
        var bus = (dev.gtoceum.core.common.machine.multiblock.part.BlockBusPartMachine)
                MetaMachine.getMachine(helper.getLevel(), helper.absolutePos(pos));
        var slots = bus.inventory.storage;
        var conversions = dev.gtoceum.core.common.machine.multiblock.electric.BlockConversionRoomMachine.COV_RECIPE;
        for (int i = 0; i < 100; i++) slots.setStackInSlot(i, new ItemStack(Items.STONE, 64));
        slots.setStackInSlot(0, new ItemStack(Items.OAK_LOG, 10));
        helper.assertTrue(bus.convert(conversions, 3) == 3 && slots.getStackInSlot(0).getCount() == 10,
                "A full bus preserves partial inputs");
        slots.setStackInSlot(1, new ItemStack(Items.CRIMSON_STEM, 62));
        helper.assertTrue(bus.convert(conversions, 3) == 1 && slots.getStackInSlot(0).getCount() == 8 &&
                slots.getStackInSlot(1).getCount() == 64, "Only accepted output consumes the budget");
        helper.assertTrue(bus.convert(conversions, 8) == 0 && slots.getStackInSlot(0).is(Items.CRIMSON_STEM),
                "A complete stack converts in place");
        slots.setStackInSlot(2, new ItemStack(Items.GRASS_BLOCK));
        bus.convert(conversions, 64);
        helper.assertTrue(slots.getStackInSlot(2).is(Items.MOSS_BLOCK), "One pass cannot also convert moss to sculk");
        helper.succeed();
    }

    private static void checkOptionalStructure(GameTestHelper helper) {
        var machine = (MoltenCoreMachine) form(helper, MultiBlockA.MOLTEN_CORE.get(), new BlockPos(16, 12, 10));
        helper.assertTrue(machine.isFormed() && machine.recipeTypeAvailable(GTORecipeTypes.DISTILLERY_RECIPES.get()),
                "A complete chamber must unlock distillery recipes");
        var upstreamKey = MoltenCoreMachine.DISTILLERY.nameKey().replace("gtoceum_core.", "gtocore.");
        helper.assertTrue(dev.gtoceum.core.api.pattern.StructureModules.has(machine, upstreamKey),
                "Upstream and ported module names must resolve to the same installed chamber");
        var outer = machine.getBlockPos().relative(machine.getFrontFacing().getOpposite(), 20).below(9);
        helper.assertFalse(helper.getLevel().isEmptyBlock(outer), "The outer chamber wall must be present");
        helper.getLevel().removeBlock(outer, false);
        helper.runAfterDelay(6, () -> {
            machine.checkAndFormStructure();
            helper.assertTrue(machine.isFormed() && !machine.recipeTypeAvailable(GTORecipeTypes.DISTILLERY_RECIPES.get())
                    && machine.recipeTypeAvailable(GTORecipeTypes.FLUID_HEATER_RECIPES.get()),
                    "Breaking the extension must preserve the base machine and revoke its extra mode");
            helper.assertFalse(dev.gtoceum.core.api.pattern.StructureModules.has(machine, upstreamKey),
                    "The removed chamber must also disappear under its upstream name");
            helper.succeed();
        });
    }

    private static MultiblockControllerMachine form(GameTestHelper helper, MultiblockMachineDefinition definition) {
        return form(helper, definition, new BlockPos(3, 2, 1));
    }

    /** Places {@code definition}'s controller at {@code controllerPos} and the blocks its pattern previews. */
    public static MultiblockControllerMachine form(GameTestHelper helper, MultiblockMachineDefinition definition,
                                                    BlockPos controllerPos) {
        return form(helper, definition, controllerPos, false);
    }

    private static MultiblockControllerMachine form(GameTestHelper helper, MultiblockMachineDefinition definition,
                                                    BlockPos controllerPos, boolean programmableInputs) {
        helper.setBlock(controllerPos, definition.getBlock());
        return formPlaced(helper.getLevel(), definition, helper.absolutePos(controllerPos), programmableInputs);
    }

    public static MultiblockControllerMachine formPlaced(net.minecraft.server.level.ServerLevel level,
            MultiblockMachineDefinition definition, BlockPos posController, boolean programmableInputs) {
        return formPlaced(level, definition, posController, programmableInputs, null, false, 0);
    }

    /** As {@link #form}, with the structure's optional pieces. */
    public static MultiblockControllerMachine formExtended(GameTestHelper helper, MultiblockMachineDefinition definition,
                                                           BlockPos controllerPos) {
        helper.setBlock(controllerPos, definition.getBlock());
        return formPlaced(helper.getLevel(), definition, helper.absolutePos(controllerPos), false, null, true, 0);
    }

    public static HPCAMachine formArray(GameTestHelper helper, BlockPos pos, OrbitalComputing.Pair components) {
        return formArray(helper.getLevel(), helper.absolutePos(pos), components);
    }

    public static HPCAMachine formArray(net.minecraft.server.level.ServerLevel level, BlockPos pos,
                                        OrbitalComputing.Pair components) {
        var definition = GTResearchMachines.HIGH_PERFORMANCE_COMPUTING_ARRAY.get();
        level.setBlockAndUpdate(pos, definition.getBlock().defaultBlockState());
        return (HPCAMachine) formPlaced(level, definition, pos, false, components, false, 0);
    }

    public static MultiblockControllerMachine formLayout(net.minecraft.server.level.ServerLevel level,
            MultiblockMachineDefinition definition, BlockPos posController, int layout) {
        return formPlaced(level, definition, posController, false, null, false, layout);
    }

    private static MultiblockControllerMachine formPlaced(net.minecraft.server.level.ServerLevel level,
            MultiblockMachineDefinition definition, BlockPos posController, boolean programmableInputs,
            OrbitalComputing.Pair components, boolean extended, int layout) {
        var controller = (MultiblockControllerMachine) MetaMachine.getMachine(level, posController);
        if (controller == null) throw new IllegalStateException("The controller must place at " + posController);
        if (controller instanceof cc.aoii.chemistry.machine.LargeReactorMachine reactor) {
            // The generic preview cannot select the single coil and all the ports of the lined vessel.
            LargeReactorTest.assemble(reactor, GTValues.HV, true);
            return reactor;
        }
        if (definition == MultiBlockD.NYARLATHOTEPS_TENTACLE.get() ||
                definition == MultiBlockC.NANITES_INTEGRATED_PROCESSING_CENTER.get() ||
                definition == MultiBlockC.POLYMER_TWISTING_MODULE.get()) controller.setFrontFacing(Direction.NORTH);
        if (definition == GTResearchMachines.HIGH_PERFORMANCE_COMPUTING_ARRAY.get()) {
            controller.setFrontFacing(controller.getFrontFacing().getOpposite());
        }

        var schema = new MultiblockSchemaInfo(definition);
        schema.selectLayout(layout);
        var pattern = (BlockPattern) schema.selectedPattern();
        if ((extended || definition == MultiBlockC.NEUTRON_VORTEX.get() || definition == MultiBlockA.MOLTEN_CORE.get() ||
                definition == MultiBlockD.PCB_FACTORY.get() ||
                definition == MultiBlockD.NANO_FORGE.get() || definition == MultiBlockD.PROCESSING_PLANT.get() ||
                definition == MultiBlockF.COMPOUND_EXTREME_COOLING_UNIT.get() ||
                definition == GeneratorMultiblock.MAGNETIC_FLUID_GENERATOR.get() ||
                definition == dev.gtoceum.core.common.data.machines.MagicMultiblocks.MANA_CONDENSER.get()) &&
                pattern instanceof dev.gtoceum.core.api.pattern.OptionalPattern optional)
            pattern = optional.expanded();
        var slices = new Int2IntArrayMap();
        for (int i = 0; i < pattern.getSlices().length; i++) slices.put(i, pattern.getSlices()[i].getMinRepeats());
        Map<BlockPos, BlockInfo> blocks = new HashMap<>();
        AbstractStructureHelper.blockPattern(slices).populate(schema, blocks, pattern,
                null, controller.getFrontFacing(), controller.getUpwardsFacing(), controller.isFlipped());
        BlockPos schemaController = blocks.entrySet().stream()
                .filter(entry -> entry.getValue().getBlockState().is(definition.getBlock()))
                .map(Map.Entry::getKey)
                .findFirst().orElseThrow();
        BlockPos offset = controller.getBlockPos().subtract(schemaController);
        int maxPort = 0;
        int samplePorts = 0;
        for (var entry : blocks.entrySet()) {
            var state = entry.getValue().getBlockState();
            if (state.is(definition.getBlock())) continue;
            var pos = entry.getKey().offset(offset);
            if (definition == dev.gtoceum.core.common.data.machines.WaterMachines.STATION.get()) {
                if (PartAbility.INPUT_ENERGY.isApplicable(state.getBlock()))
                    state = GTMachines.ENERGY_INPUT_HATCH[GTValues.EV].get().getBlock().defaultBlockState();
                if (PartAbility.EXPORT_FLUIDS.isApplicable(state.getBlock()))
                    state = GTMachines.FLUID_EXPORT_HATCH[GTValues.EV].get().getBlock().defaultBlockState();
                if (PartAbility.MAINTENANCE.isApplicable(state.getBlock()))
                    state = GTMachines.AUTO_MAINTENANCE_HATCH.get().getBlock().defaultBlockState();
            }
            if (definition == MultiBlockG.WIRELESS_CHARGER.get() && PartAbility.INPUT_ENERGY.isApplicable(state.getBlock()))
                state = GTMachines.ENERGY_INPUT_HATCH[GTValues.HV].get().getBlock().defaultBlockState();
            if (definition == MultiBlockG.DRAWER_STORAGE.get() && PartAbility.IMPORT_ITEMS.isApplicable(state.getBlock()))
                state = GTMachines.ITEM_IMPORT_BUS[GTValues.HV].get().getBlock().defaultBlockState();
            if (definition == GeneratorMultiblock.MAGNETIC_FLUID_GENERATOR.get()) {
                var block = state.getBlock();
                if (PartAbility.OUTPUT_LASER.isApplicable(block))
                    state = GTOMachines.LASER_OUTPUT_HATCH_16384[GTValues.IV].get().getBlock().defaultBlockState();
                if (dev.gtoceum.core.common.block.BlockMap.GLASSMAP.values().stream().anyMatch(b -> b.get() == block))
                    state = GTOBlocks.TUNGSTEN_BOROSILICATE_GLASS.get().defaultBlockState();
                if (dev.gtoceum.core.common.block.BlockMap.HERMETIC_CASING.values().stream().anyMatch(b -> b.get() == block))
                    state = GTBlocks.HERMETIC_CASING_IV.get().defaultBlockState();
            }
            if (definition == GeneratorMultiblock.ADVANCED_HYPER_REACTOR.get()) {
                if (PartAbility.IMPORT_FLUIDS.isApplicable(state.getBlock()))
                    state = GTMachines.FLUID_IMPORT_HATCH_4X[GTValues.IV].get().getBlock().defaultBlockState();
                if (PartAbility.OUTPUT_LASER.isApplicable(state.getBlock()))
                    state = GTOMachines.LASER_OUTPUT_HATCH_16384[GTValues.UXV].get().getBlock().defaultBlockState();
                if (PartAbility.MAINTENANCE.isApplicable(state.getBlock()))
                    state = GTMachines.AUTO_MAINTENANCE_HATCH.get().getBlock().defaultBlockState();
            }
            if (definition == MultiBlockA.RECYCLER.get()) {
                if (PartAbility.MAINTENANCE.isApplicable(state.getBlock()))
                    state = GTMachines.AUTO_MAINTENANCE_HATCH.get().getBlock().defaultBlockState();
                if (PartAbility.INPUT_ENERGY.isApplicable(state.getBlock()))
                    state = GTMachines.ENERGY_INPUT_HATCH[GTValues.HV].get().getBlock().defaultBlockState();
                if (PartAbility.IMPORT_ITEMS.isApplicable(state.getBlock()))
                    state = GTMachines.ITEM_IMPORT_BUS[GTValues.HV].get().getBlock().defaultBlockState();
                if (PartAbility.EXPORT_ITEMS.isApplicable(state.getBlock()))
                    state = GTMachines.ITEM_EXPORT_BUS[GTValues.UHV].get().getBlock().defaultBlockState();
            }
            if (definition == GeneratorMultiblock.BIO_OSCILLATION_GENERATOR.get()) {
                if (PartAbility.OUTPUT_ENERGY.isApplicable(state.getBlock()))
                    state = GTMachines.ENERGY_OUTPUT_HATCH[GTValues.UHV].get().getBlock().defaultBlockState();
                if (PartAbility.IMPORT_ITEMS.isApplicable(state.getBlock()))
                    state = GTMachines.ITEM_IMPORT_BUS[GTValues.IV].get().getBlock().defaultBlockState();
                if (PartAbility.IMPORT_FLUIDS.isApplicable(state.getBlock()))
                    state = GTMachines.FLUID_IMPORT_HATCH[GTValues.IV].get().getBlock().defaultBlockState();
                if (PartAbility.EXPORT_FLUIDS.isApplicable(state.getBlock()))
                    state = GTMachines.FLUID_EXPORT_HATCH[GTValues.IV].get().getBlock().defaultBlockState();
            }
            if ((definition == GeneratorMultiblock.BIO_OSCILLATION_ELECTRIC_STIMULATOR.get() ||
                    definition == MultiBlockD.SLAUGHTERHOUSE.get()) && PartAbility.MAINTENANCE.isApplicable(state.getBlock()))
                state = GTMachines.AUTO_MAINTENANCE_HATCH.get().getBlock().defaultBlockState();
            if (definition == GeneratorMultiblock.BIO_OSCILLATION_ELECTRIC_STIMULATOR.get() &&
                    PartAbility.INPUT_ENERGY.isApplicable(state.getBlock()))
                state = GTMachines.ENERGY_INPUT_HATCH[GTValues.UV].get().getBlock().defaultBlockState();
            if (definition == MultiBlockD.SLAUGHTERHOUSE.get() &&
                    dev.gtoceum.core.common.block.BlockMap.GLASSMAP.values().stream().anyMatch(b -> b.get() == entry.getValue().getBlockState().getBlock()))
                state = GTOBlocks.TUNGSTEN_BOROSILICATE_GLASS.get().defaultBlockState();
            if (definition == MultiBlockA.FISHING_GROUND.get() || definition == MultiBlockD.SLAUGHTERHOUSE.get() ||
                    definition == MultiBlockG.BOSS_SUMMONER.get()) {
                if (PartAbility.IMPORT_ITEMS.isApplicable(state.getBlock()))
                    state = GTMachines.ITEM_IMPORT_BUS[GTValues.HV].get().getBlock().defaultBlockState();
                if (PartAbility.INPUT_ENERGY.isApplicable(state.getBlock()))
                    state = GTMachines.ENERGY_INPUT_HATCH[GTValues.HV].get().getBlock().defaultBlockState();
            }
            if (definition == MultiBlockA.STELLAR_FORGE.get()) {
                if (PartAbility.IMPORT_ITEMS.isApplicable(state.getBlock()))
                    state = GTMachines.ITEM_IMPORT_BUS[GTValues.IV].get().getBlock().defaultBlockState();
                if (PartAbility.INPUT_LASER.isApplicable(state.getBlock()))
                    state = GTOMachines.LASER_INPUT_HATCH_16384[GTValues.UXV].get().getBlock().defaultBlockState();
            }
            if (definition == MultiBlockD.FISSION_REACTOR.get() &&
                    (state.is(GTOBlocks.FISSION_FUEL_COMPONENT.get()) || state.is(GTOBlocks.FISSION_COOLER_COMPONENT.get())))
                state = Blocks.AIR.defaultBlockState();
            if (definition == MultiBlockD.INFINITY_FLUID_DRILLING_RIG.get() && PartAbility.INPUT_ENERGY.isApplicable(state.getBlock()))
                state = GTMachines.ENERGY_INPUT_HATCH[GTValues.UV].get().getBlock().defaultBlockState();
            if (definition == MultiBlockD.PROCESSING_PLANT.get() && PartAbility.INPUT_ENERGY.isApplicable(state.getBlock()))
                state = GTMachines.ENERGY_INPUT_HATCH[GTValues.EV].get().getBlock().defaultBlockState();
            if (definition == ExResearchMachines.SUPERCOMPUTING_CENTER.get()) {
                var block = state.getBlock();
                if (dev.gtoceum.core.common.block.BlockMap.COMPUTER_CASING_MAP.values().stream().anyMatch(b -> b.get() == block))
                    state = GTBlocks.COMPUTER_CASING.get().defaultBlockState();
                if (dev.gtoceum.core.common.block.BlockMap.COMPUTER_HEAT_MAP.values().stream().anyMatch(b -> b.get() == block))
                    state = GTBlocks.COMPUTER_HEAT_VENT.get().defaultBlockState();
                if (dev.gtoceum.core.common.block.BlockMap.GLASSMAP.values().stream().anyMatch(b -> b.get() == block))
                    state = GTOBlocks.TUNGSTEN_BOROSILICATE_GLASS.get().defaultBlockState();
                if (PartAbility.HPCA_COMPONENT.isApplicable(block))
                    state = GTResearchMachines.HPCA_COMPUTATION_COMPONENT.get().getBlock().defaultBlockState();
            }
            if (definition == MultiBlockD.HYPERDIMENSIONAL_PLASMA_FUSION_CORE.get() && state.isAir()) continue;
            if (definition == MultiBlockD.NYARLATHOTEPS_TENTACLE.get()) {
                if (state.isAir()) continue;
                var d = pos.subtract(posController);
                int x = Math.abs(d.getX());
                int y = Math.abs(d.getY());
                int z = Math.abs(d.getZ());
                if (x <= 2 && ((z == 0 || z == 48) && y <= 2 && x + y <= 3 ||
                        y == 24 && Math.abs(z - 24) <= 2 && x + Math.abs(z - 24) <= 3)) {
                    state = MaxProductionTest.port(maxPort++).defaultBlockState();
                }
            }
            if (controller instanceof com.gregtechceu.gtceu.common.machine.multiblock.electric.FluidDrillMachine rig &&
                    pos.getY() == posController.getY()) {
                var side = controller.getFrontFacing().getClockWise();
                state = com.gregtechceu.gtceu.common.machine.multiblock.electric.FluidDrillMachine
                        .getCasingState(rig.getTier()).defaultBlockState();
                if (pos.equals(posController.relative(side)))
                    state = GTMachines.ENERGY_INPUT_HATCH[rig.getTier()].get().getBlock().defaultBlockState();
                if (pos.equals(posController.relative(side.getOpposite())))
                    state = GTMachines.FLUID_EXPORT_HATCH[GTValues.UV].get().getBlock().defaultBlockState();
            } else if (definition == dev.gtoceum.core.api.space.SpaceInfrastructure.STARCORE.get()) {
                if (PartAbility.EXPORT_ITEMS.isApplicable(state.getBlock()))
                    state = com.gregtechceu.gtceu.common.data.machines.GTAEMachines.ITEM_EXPORT_BUS_ME.get()
                            .getBlock().defaultBlockState();
                if (PartAbility.INPUT_ENERGY.isApplicable(state.getBlock()))
                    state = GTMachines.ENERGY_INPUT_HATCH[GTValues.MAX].get().getBlock().defaultBlockState();
            } else if (definition == MultiBlockC.NANITES_INTEGRATED_PROCESSING_CENTER.get() ||
                    definition == MultiBlockD.DISSOLVING_TANK.get() ||
                    definition == MultiBlockC.BIOCHEMICAL_EXTRACTION.get() ||
                    definition == MultiBlockC.POLYMER_TWISTING_MODULE.get()) {
                if (PartAbility.IMPORT_ITEMS.isApplicable(state.getBlock()))
                    state = GTMachines.ITEM_IMPORT_BUS[GTValues.IV].get().getBlock().defaultBlockState();
                if (PartAbility.EXPORT_ITEMS.isApplicable(state.getBlock()))
                    state = GTMachines.ITEM_EXPORT_BUS[GTValues.IV].get().getBlock().defaultBlockState();
                if (PartAbility.IMPORT_FLUIDS.isApplicable(state.getBlock()))
                    state = GTMachines.FLUID_IMPORT_HATCH_4X[GTValues.IV].get().getBlock().defaultBlockState();
                if (PartAbility.EXPORT_FLUIDS.isApplicable(state.getBlock()))
                    state = GTMachines.FLUID_EXPORT_HATCH_4X[GTValues.IV].get().getBlock().defaultBlockState();
                if (PartAbility.INPUT_ENERGY.isApplicable(state.getBlock()) || PartAbility.INPUT_LASER.isApplicable(state.getBlock()))
                    state = GTMachines.ENERGY_INPUT_HATCH[GTValues.LuV].get().getBlock().defaultBlockState();
                if (PartAbility.MAINTENANCE.isApplicable(state.getBlock()))
                    state = GTMachines.AUTO_MAINTENANCE_HATCH.get().getBlock().defaultBlockState();
            } else if (definition == ExResearchMachines.LASER_COMPUTATION_TESTING_PLATFORM.get()) {
                if (PartAbility.IMPORT_ITEMS.isApplicable(state.getBlock()))
                    state = GTMachines.ITEM_IMPORT_BUS[GTValues.UV].get().getBlock().defaultBlockState();
                if (PartAbility.IMPORT_FLUIDS.isApplicable(state.getBlock()))
                    state = GTMachines.FLUID_IMPORT_HATCH[GTValues.UV].get().getBlock().defaultBlockState();
                if (PartAbility.INPUT_ENERGY.isApplicable(state.getBlock()))
                    state = GTMachines.ENERGY_INPUT_HATCH[GTValues.UHV].get().getBlock().defaultBlockState();
                if (PartAbility.MAINTENANCE.isApplicable(state.getBlock()))
                    state = GTMachines.AUTO_MAINTENANCE_HATCH.get().getBlock().defaultBlockState();
            } else if (definition == MultiBlockD.FISSION_REACTOR.get() ||
                    definition == MultiBlockD.EYE_OF_HARMONY.get() ||
                    definition == MultiBlockH.FAST_NEUTRON_BREEDER_REACTOR.get() ||
                    controller instanceof dev.gtoceum.core.api.mining.MineController ||
                    controller instanceof dev.gtoceum.core.common.machine.multiblock.electric.voidseries.VoidFluidDrillingRigMachine ||
                    controller instanceof dev.gtoceum.core.api.space.SpaceElevatorMachine ||
                    controller instanceof dev.gtoceum.core.api.space.ElevatorModuleMachine ||
                    controller instanceof dev.gtoceum.core.api.space.OrbitalMachine ||
                    controller instanceof dev.gtoceum.core.api.space.ProbeReceiver ||
                    controller instanceof dev.gtoceum.core.api.space.DysonSilo ||
                    controller instanceof dev.gtoceum.core.api.space.DysonReceiver ||
                    definition.getId().getPath().contains("_photovoltaic_") ||
                    definition == dev.gtoceum.core.api.space.SatelliteCenter.CONTROLLER.get()) {
                if (definition == dev.gtoceum.core.api.space.SpaceInfrastructure.BIO.get() &&
                        state.is(GTOBlocks.SPACE_STATION_CONTROL_CASING.get())) {
                    if (samplePorts == 0) state = ExResearchMachines.BIOLOGY_DATA_HOLDER.get().getBlock().defaultBlockState();
                    if (samplePorts == 1) state = GTOMachines.CREATIVE_RADIATION_HATCH.get().getBlock().defaultBlockState();
                    samplePorts++;
                }
                if (PartAbility.IMPORT_ITEMS.isApplicable(state.getBlock()))
                    state = GTMachines.ITEM_IMPORT_BUS[GTValues.UV].get().getBlock().defaultBlockState();
                if (PartAbility.EXPORT_ITEMS.isApplicable(state.getBlock()))
                    state = GTMachines.ITEM_EXPORT_BUS[GTValues.UV].get().getBlock().defaultBlockState();
                if (PartAbility.IMPORT_FLUIDS.isApplicable(state.getBlock()))
                    state = GTMachines.FLUID_IMPORT_HATCH[GTValues.UV].get().getBlock().defaultBlockState();
                if (PartAbility.EXPORT_FLUIDS.isApplicable(state.getBlock()))
                    state = GTMachines.FLUID_EXPORT_HATCH[GTValues.UV].get().getBlock().defaultBlockState();
                if (PartAbility.INPUT_ENERGY.isApplicable(state.getBlock()))
                    state = GTMachines.ENERGY_INPUT_HATCH[controller instanceof dev.gtoceum.core.api.space.DysonSilo ?
                            GTValues.OpV : controller instanceof dev.gtoceum.core.api.space.ProbeReceiver ?
                            GTValues.UIV : GTValues.UV].get().getBlock().defaultBlockState();
                if (controller instanceof dev.gtoceum.core.api.space.DysonReceiver &&
                        (PartAbility.OUTPUT_ENERGY.isApplicable(state.getBlock()) ||
                                PartAbility.OUTPUT_LASER.isApplicable(state.getBlock()) ||
                                PartAbility.SUBSTATION_OUTPUT_ENERGY.isApplicable(state.getBlock())))
                    state = GTOMachines.LASER_OUTPUT_HATCH_1048576[GTValues.OpV].get().getBlock().defaultBlockState();
                else if (PartAbility.OUTPUT_ENERGY.isApplicable(state.getBlock()))
                    state = GTMachines.ENERGY_OUTPUT_HATCH[GTValues.UV].get().getBlock().defaultBlockState();
                if (PartAbility.MAINTENANCE.isApplicable(state.getBlock()))
                    state = GTMachines.AUTO_MAINTENANCE_HATCH.get().getBlock().defaultBlockState();
                if (extended && controller instanceof HarmonyMachine) state = HarmonyBulkTest.port(state);
            } else if (definition == GeneratorMultiblock.CHEMICAL_ENERGY_DEVOURER.get()) {
                if (PartAbility.MAINTENANCE.isApplicable(state.getBlock())) {
                    state = GTMachines.AUTO_MAINTENANCE_HATCH.get().getBlock().defaultBlockState();
                } else if (PartAbility.OUTPUT_ENERGY.isApplicable(state.getBlock())) {
                    state = GTMachines.ENERGY_OUTPUT_HATCH[GTValues.UV].get().getBlock().defaultBlockState();
                } else if (PartAbility.IMPORT_FLUIDS.isApplicable(state.getBlock())) {
                    state = GTMachines.FLUID_IMPORT_HATCH[GTValues.IV].get().getBlock().defaultBlockState();
                }
            } else if (definition == GeneratorMultiblock.FUEL_CELL_GENERATOR.get()) {
                var delta = pos.subtract(controller.getBlockPos());
                if (state.getBlock() instanceof com.gregtechceu.gtceu.api.block.MetaMachineBlock) {
                    state = GTOBlocks.IRIDIUM_CASING.get().defaultBlockState();
                }
                if (delta.getY() == 0 && delta.getZ() == 0) {
                    if (delta.getX() == 1) state = GTMachines.ENERGY_INPUT_HATCH[GTValues.IV].get().getBlock().defaultBlockState();
                    if (delta.getX() == -1) state = GTMachines.ENERGY_OUTPUT_HATCH[GTValues.UHV].get().getBlock().defaultBlockState();
                } else if (delta.getY() == 9 && Math.abs(delta.getZ()) == 14) {
                    state = switch (delta.getX()) {
                        case -2, -1, 1 -> GTMachines.FLUID_IMPORT_HATCH[GTValues.IV].get().getBlock().defaultBlockState();
                        case 0 -> GTMachines.FLUID_EXPORT_HATCH_4X[GTValues.UHV].get().getBlock().defaultBlockState();
                        default -> state;
                    };
                } else if (delta.getY() == 9 && Math.abs(delta.getZ()) == 13 && delta.getX() == 0) {
                    state = GTOMachines.SEMIPERMEABLE_MEMBRANE_HATCH.get().getBlock().defaultBlockState();
                }
            } else if (definition == MultiBlockH.GIANT_ELECTROCHEMICAL_WORKSTATION.get()) {
                var delta = pos.subtract(controller.getBlockPos());
                if (state.getBlock() instanceof com.gregtechceu.gtceu.common.block.CoilBlock) {
                    state = GTBlocks.COIL_CUPRONICKEL.get().defaultBlockState();
                } else if (state.getBlock() instanceof com.gregtechceu.gtceu.api.block.MetaMachineBlock) {
                    state = GTOBlocks.SPACE_ELEVATOR_MECHANICAL_CASING.get().defaultBlockState();
                }
                if (delta.getZ() == 0 && delta.getY() == 0) {
                    state = switch (delta.getX()) {
                        case -3 -> GTMachines.AUTO_MAINTENANCE_HATCH.get().getBlock().defaultBlockState();
                        case -2, -1 -> GTMachines.FLUID_EXPORT_HATCH[GTValues.HV].get().getBlock().defaultBlockState();
                        case 1, 2 -> GTMachines.FLUID_IMPORT_HATCH[GTValues.HV].get().getBlock().defaultBlockState();
                        case 3 -> GTMachines.ENERGY_INPUT_HATCH[GTValues.HV].get().getBlock().defaultBlockState();
                        default -> state;
                    };
                } else if (delta.equals(new BlockPos(0, 1, 0))) {
                    state = GTOMachines.SEMIPERMEABLE_MEMBRANE_HATCH.get().getBlock().defaultBlockState();
                } else if (delta.equals(new BlockPos(1, 1, 0))) {
                    state = GTOMachines.THREAD_HATCH[GTValues.UV].get().getBlock().defaultBlockState();
                } else if (programmableInputs && delta.getY() == 1 && delta.getZ() == 0 &&
                        (delta.getX() == -1 || delta.getX() == -2)) {
                    state = GTOMachines.PROGRAMMABLEC_HATCH[GTValues.HV].get().getBlock().defaultBlockState();
                }
            } else if (definition == MultiBlockH.ELECTROPLATING_BATH.get()) {
                var delta = pos.subtract(controller.getBlockPos());
                if (Math.abs(delta.getY()) == 4) {
                    state = GTBlocks.CASING_PTFE_INERT.get().defaultBlockState();
                    if (delta.getZ() == 0) {
                        if (delta.getX() == 0) state = GTOMachines.SEMIPERMEABLE_MEMBRANE_HATCH.get().getBlock().defaultBlockState();
                        if (delta.getX() == -1 || delta.getX() == 1 || delta.getX() == 2)
                            state = GTMachines.FLUID_IMPORT_HATCH[GTValues.LV].get().getBlock().defaultBlockState();
                    } else if (delta.getX() == 0 && Math.abs(delta.getZ()) == 1) {
                        state = GTMachines.FLUID_EXPORT_HATCH[GTValues.LV].get().getBlock().defaultBlockState();
                    } else if (delta.getX() == 1 && Math.abs(delta.getZ()) == 1) {
                        state = GTMachines.ITEM_IMPORT_BUS[GTValues.LV].get().getBlock().defaultBlockState();
                    } else if (delta.getX() == 0 && Math.abs(delta.getZ()) == 2) {
                        state = GTMachines.ITEM_EXPORT_BUS[GTValues.LV].get().getBlock().defaultBlockState();
                    }
                } else if (delta.getY() == 0 && delta.getZ() == 0 && delta.getX() == 1) {
                    state = GTMachines.ENERGY_INPUT_HATCH[GTValues.HV].get().getBlock().defaultBlockState();
                } else if (delta.getY() == 0 && delta.getZ() == 0 && delta.getX() == -1) {
                    state = com.gregtechceu.gtceu.common.data.machines.GCYMMachines.PARALLEL_HATCH[GTValues.IV]
                            .get().getBlock().defaultBlockState();
                } else if (PartAbility.MAINTENANCE.isApplicable(state.getBlock())) {
                    state = GTMachines.AUTO_MAINTENANCE_HATCH.get().getBlock().defaultBlockState();
                }
            } else if (definition == GTMultiMachines.ASSEMBLY_LINE.get() &&
                    (PartAbility.DATA_ACCESS.isApplicable(state.getBlock()) ||
                            PartAbility.OPTICAL_DATA_RECEPTION.isApplicable(state.getBlock()))) {
                state = GTResearchMachines.DATA_ACCESS_HATCH.get().getBlock().defaultBlockState();
            } else if (definition == MultiBlockA.MEGA_WIREMILL.get()) {
                var delta = pos.subtract(controller.getBlockPos());
                if (Math.abs(delta.getX()) <= 1 && delta.getZ() == 0 && delta.getY() == -1)
                    state = (delta.getX() == 0 ? GTOMachines.THREAD_HATCH[GTValues.UV] :
                            GTOMachines.PROGRAMMABLEC_HATCH[GTValues.HV]).get().getBlock().defaultBlockState();
                else if (PartAbility.INPUT_LASER.isApplicable(state.getBlock()) || delta.equals(new BlockPos(0, 1, 0)))
                    state = GTMachines.ENERGY_INPUT_HATCH[GTValues.HV].get().getBlock().defaultBlockState();
                else if (delta.equals(new BlockPos(-1, 0, 0)))
                    state = GTMachines.AUTO_MAINTENANCE_HATCH.get().getBlock().defaultBlockState();
                else if (delta.equals(new BlockPos(1, 0, 0)))
                    state = GTMachines.ITEM_EXPORT_BUS[GTValues.HV].get().getBlock().defaultBlockState();
                else if (PartAbility.MAINTENANCE.isApplicable(state.getBlock()))
                    state = GTBlocks.CASING_INVAR_HEATPROOF.get().defaultBlockState();
            } else if (definition == ExResearchMachines.THERMODYNAMIC_ANALYSIS_PLATFORM.get()) {
                if (PartAbility.INPUT_ENERGY.isApplicable(state.getBlock()))
                    state = GTMachines.ENERGY_INPUT_HATCH[GTValues.ZPM].get().getBlock().defaultBlockState();
                if (PartAbility.MAINTENANCE.isApplicable(state.getBlock()))
                    state = GTMachines.AUTO_MAINTENANCE_HATCH.get().getBlock().defaultBlockState();
            } else if (definition == ExResearchMachines.DATA_FORM_TESTING_PLANT.get()) {
                if (PartAbility.INPUT_ENERGY.isApplicable(state.getBlock()))
                    state = GTMachines.ENERGY_INPUT_HATCH[GTValues.LuV].get().getBlock().defaultBlockState();
                if (PartAbility.IMPORT_ITEMS.isApplicable(state.getBlock()))
                    state = GTMachines.ITEM_IMPORT_BUS[GTValues.EV].get().getBlock().defaultBlockState();
                if (PartAbility.MAINTENANCE.isApplicable(state.getBlock()))
                    state = GTMachines.AUTO_MAINTENANCE_HATCH.get().getBlock().defaultBlockState();
            } else if (definition == ExResearchMachines.DATA_CENTER.get()) {
                state = dataCenterBlock(pos.subtract(controller.getBlockPos()), state);
            } else if (definition == GeneratorMultiblock.LARGE_NAQUADAH_REACTOR.get()) {
                var side = controller.getFrontFacing().getClockWise();
                if (pos.equals(controller.getBlockPos().relative(side))) {
                    state = ExResearchMachines.ENERGY_DATA_HOLDER.get().getBlock().defaultBlockState();
                } else if (pos.equals(controller.getBlockPos().relative(side.getOpposite()))) {
                    state = GTMachines.ENERGY_OUTPUT_HATCH[GTValues.OpV].get().getBlock().defaultBlockState();
                } else if (PartAbility.OUTPUT_ENERGY.isApplicable(state.getBlock()) ||
                        PartAbility.OUTPUT_LASER.isApplicable(state.getBlock())) {
                    state = GTOBlocks.HYPER_MECHANICAL_CASING.get().defaultBlockState();
                }
            } else if (definition == GTResearchMachines.HIGH_PERFORMANCE_COMPUTING_ARRAY.get()) {
                state = arrayBlock(pos.subtract(controller.getBlockPos()), state, components);
            }
            level.setBlockAndUpdate(pos, state);
            if (controller instanceof ScanningStationMachine &&
                    MetaMachine.getMachine(level, pos) instanceof ResearchHolderMachine part) {
                part.setFrontFacing(controller.getFrontFacing());
            }
        }
        controller.checkAndFormStructure();
        return controller;
    }

    /** Use LuV glass and two input hatches. The preview fills optional positions with expensive data hatches. */
    private static BlockState dataCenterBlock(BlockPos delta, BlockState state) {
        if (delta.getZ() == 0 && Math.abs(delta.getY()) == 5) {
            if (PartAbility.DATA_ACCESS.isApplicable(state.getBlock()) || state.is(GTBlocks.HIGH_POWER_CASING.get())) {
                int offset = Math.abs(delta.getX());
                if (offset == 1) return ExResearchMachines.BIO_DATA_ACCESS_HATCH.get().getBlock().defaultBlockState();
                if (offset == 2) return ExResearchMachines.BLACK_HOLE_DATA_ACCESS_HATCH.get().getBlock().defaultBlockState();
                if (offset == 3) return ExResearchMachines.VIRTUAL_UNIVERSE_DATA_ACCESS_HATCH.get().getBlock().defaultBlockState();
            }
        }
        if (BlockMap.GLASSMAP.values().stream().anyMatch(glass -> glass.get() == state.getBlock())) {
            return GTOBlocks.HSSS_BOROSILICATE_GLASS.get().defaultBlockState();
        }
        if (delta.getX() == 0 && delta.getZ() == 0) {
            if (Math.abs(delta.getY()) == 5) return GTResearchMachines.COMPUTATION_HATCH_RECEIVER.get().getBlock().defaultBlockState();
            if (Math.abs(delta.getY()) == 6) return GTMachines.FLUID_IMPORT_HATCH[GTValues.LuV].get().getBlock().defaultBlockState();
        }
        var block = state.getBlock();
        if (PartAbility.INPUT_ENERGY.isApplicable(block)) {
            return GTMachines.ENERGY_INPUT_HATCH[GTValues.ZPM].get().getBlock().defaultBlockState();
        }
        if (PartAbility.DATA_ACCESS.isApplicable(block) || PartAbility.OPTICAL_DATA_RECEPTION.isApplicable(block) ||
                PartAbility.OPTICAL_DATA_TRANSMISSION.isApplicable(block)) {
            return GTBlocks.HIGH_POWER_CASING.get().defaultBlockState();
        }
        return state;
    }

    /** Place the transmitter opposite the data center, with one 4 CWU/t component and seven heat sinks. */
    private static BlockState arrayBlock(BlockPos delta, BlockState state, OrbitalComputing.Pair components) {
        int height = Math.abs(delta.getY());
        if (PartAbility.HPCA_COMPONENT.isApplicable(state.getBlock())) {
            if (components == OrbitalComputing.STELLAR && height == 3 &&
                    Math.abs(delta.getX()) + Math.abs(delta.getZ()) == 2)
                return GTResearchMachines.HPCA_BRIDGE_COMPONENT.get().getBlock().defaultBlockState();
            if (components != null) return (switch (height) {
                case 1 -> components.processor();
                case 2 -> components.cooler();
                default -> GTResearchMachines.HPCA_HEAT_SINK_COMPONENT;
            }).get().getBlock().defaultBlockState();
            int distance = Math.abs(delta.getX()) + Math.abs(delta.getZ());
            if (height == 1 && distance == 1) return ExResearchMachines.COMPUTATIONAL_DATA_HOLDER.get().getBlock().defaultBlockState();
            if (height == 1 && distance == 2) return GTResearchMachines.HPCA_COMPUTATION_COMPONENT.get().getBlock().defaultBlockState();
            return GTResearchMachines.HPCA_HEAT_SINK_COMPONENT.get().getBlock().defaultBlockState();
        }
        if (height < 1 || height > 3 || state.is(GTBlocks.COMPUTER_HEAT_VENT.get())) return state;
        if (components != null && height == 1 && Math.abs(delta.getX()) + Math.abs(delta.getZ()) == 4)
            return GTMachines.FLUID_IMPORT_HATCH[components == OrbitalComputing.STELLAR ? GTValues.IV : GTValues.UV]
                    .get().getBlock().defaultBlockState();
        if (delta.getX() != 0 || delta.getZ() != 0) return GTBlocks.COMPUTER_CASING.get().defaultBlockState();
        return (switch (height) {
            case 1 -> GTResearchMachines.COMPUTATION_HATCH_TRANSMITTER;
            case 2 -> GTMachines.ENERGY_INPUT_HATCH[components == null ? GTValues.ZPM : GTValues.MAX];
            default -> components == OrbitalComputing.STELLAR ? GTMachines.AUTO_MAINTENANCE_HATCH : GTMachines.MAINTENANCE_HATCH;
        }).get().getBlock().defaultBlockState();
    }
}
