// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.recipe;

import cc.aoii.chemistry.reaction.ReactionCatalog;
import cc.aoii.chemistry.reaction.Reactions;
import cc.aoii.chemistry.recipe.ChemicalProcess;
import cc.aoii.chemistry.recipe.FuelCellFuel;
import cc.aoii.chemistry.recipe.FuelOxidation;
import cc.aoii.chemistry.recipe.InstalledCatalysts;
import cc.aoii.chemistry.recipe.ReactionRecipes;
import cc.aoii.chemistry.recipe.RecipeBook;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.api.registry.registrate.entry.GTRecipeTypeEntry;
import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.api.data.tag.GTOTagPrefix;
import dev.gtoceum.core.api.registry.CoreItems;
import dev.gtoceum.core.common.data.GTOBlocks;
import dev.gtoceum.core.common.data.GTOFluids;
import dev.gtoceum.core.common.data.GTOItems;
import dev.gtoceum.core.common.data.GTOMaterials;
import dev.gtoceum.core.common.data.GTORecipeDataKeys;
import dev.gtoceum.core.common.recipe.condition.DryingCondition;
import dev.gtoceum.core.common.recipe.condition.GravityCondition;
import dev.gtoceum.core.common.recipe.condition.HeatCondition;
import dev.gtoceum.core.common.recipe.condition.VacuumCondition;
import dev.gtoceum.core.api.recipe.CoreRecipes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.Nullable;

import static dev.gtoceum.core.common.data.GTORecipeTypes.*;

/** Keep the same reload output, replacement rules and machine layouts as pack-only recipes. */
public final class CoreChemistry {
    private CoreChemistry() {}

    // First used after registration. Only registry keys survive a reload, never the writer or live stacks.
    private static final class Programs {
        private static @Nullable Identifier optional(@Nullable Item item) {
            return item == null ? null : BuiltInRegistries.ITEM.getKey(item);
        }

        static final ReactionCatalog NAMED = Reactions.withPackMaterials(key -> java.util.Objects.toString(switch (key) {
            case DUST_BLIZZ -> GTOItems.DUST_BLIZZ.getId();
            case DUST_CRYOTHEUM -> GTOItems.DUST_CRYOTHEUM.getId();
            case ENDERIUM -> GTOMaterials.Enderium.getId();
            case AMPROSIUM -> GTOMaterials.Amprosium.getId();
            case HOT_OGANESSON -> GTOMaterials.HotOganesson.getId();
            case METASTABLE_OGANESSON -> GTOMaterials.MetastableOganesson.getId();
            case FROZEN_PEARL -> CoreItems.FROZEN_PEARL.getId();
            case COLD_ICE_CASING -> GTOBlocks.COLD_ICE_CASING.getId();
            case SPACE_COOLANT_CELL_10K -> GTOItems.SPACE_COOLANT_CELL_10K.getId();
            case BLAZE_CASING -> GTOBlocks.BLAZE_CASING.getId();
            case AEROGRAPHENE -> GTOItems.AEROGRAPHENE.getId();
            case TITANIUM_50 -> GTOMaterials.Titanium50.getId();
            case TITANIUM_50_TETRACHLORIDE -> GTOMaterials.Titanium50Tetrachloride.getId();
            case EXTREME_STRENGTH_TRITANIUM_CASING -> GTOBlocks.EXTREME_STRENGTH_TRITANIUM_CASING.getId();
            case DRACONIUM_BLOCK_CHARGED -> GTOBlocks.DRACONIUM_BLOCK_CHARGED.getId();
            case DRAGON_STRENGTH_TRITANIUM_CASING -> GTOBlocks.DRAGON_STRENGTH_TRITANIUM_CASING.getId();
            case FISSIONED_URANIUM_235 -> GTOMaterials.FissionedUranium235.getId();
            case ENDER_OBSIDIAN -> GTOBlocks.ENDER_OBSIDIAN.getId();
            case DRACONIUM_DIRT -> GTOItems.DRACONIUM_DIRT.getId();
            case DRAGONSTONE -> GTOMaterials.Dragonstone.getId();
            case INFUSED_OBSIDIAN -> GTOBlocks.INFUSED_OBSIDIAN.getId();
            case SCORCHING_COSMIC_DUST -> GTOMaterials.ScorchingCosmicDust.getId();
            case REARRANGED_COSMIC_DUST -> GTOMaterials.RearrangedCosmicDust.getId();
            case HYPERTHERMOPHILIC_ARCHAEON -> GTOMaterials.HyperthermophilicArchaeon.getId();
            case ASTRIUM -> GTOMaterials.Astrium.getId();
            case CALORITE -> GTOMaterials.Calorite.getId();
            case SANGUINITE -> GTOMaterials.Sanguinite.getId();
            case SALAMANDER -> GTOMaterials.Salamander.getId();
            case HYPER_FUEL_4 -> GTOMaterials.HyperFuel4.getId();
            case DIMENSIONALLY_TRANSCENDENT_CRUDE_CATALYST -> GTOMaterials.DimensionallyTranscendentCrudeCatalyst.getId();
            case LIQUID_SUNSHINE -> GTOFluids.LIQUID_SUNSHINE.getId();
            case SUNNARIUM -> GTOMaterials.Sunnarium.getId();
            case PRASIOLITE -> GTOMaterials.Prasiolite.getId();
            case MAGNETO_RESONATIC -> GTOMaterials.MagnetoResonatic.getId();
            case REDSTONE_ALLOY -> GTOMaterials.RedstoneAlloy.getId();
            case CIRCUIT_COMPOUND -> GTOMaterials.CircuitCompound.getId();
            case RESONATING_GEM -> GTOItems.RESONATING_GEM.getId();
            case RESONARIUM -> GTOMaterials.Resonarium.getId();
            case CRYOLITE -> GTOMaterials.Cryolite.getId();
            case METALLOCHAPERONE_PROTEIN -> GTOMaterials.MetallochaperoneProtein.getId();
            case OSMOTIC_PUMP_PROTEIN -> GTOMaterials.OsmoticPumpProtein.getId();
            case TRITIUM_NANONET_LAYER -> GTOMaterials.TritiumNanonetLayer.getId();
            case LIQUID_STARLIGHT -> GTOMaterials.LiquidStarlight.getId();
            case CONTAMINATED_PETRI_DISH -> GTOItems.CONTAMINATED_PETRI_DISH.getId();
            case STERILIZED_PETRI_DISH -> GTOItems.STERILIZED_PETRI_DISH.getId();
            case HASSIUM_SEED_CRYSTAL -> GTOItems.HASSIUM_SEED_CRYSTAL.getId();
            case ETCHED_CARBON_NANOTUBE -> GTOMaterials.EtchedCarbonNanotube.getId();
            case BASIC_MFPC -> GTOMaterials.BasicMFPC.getId();
            case IMPREGNATED_ALKANE_FILLED_MFPC -> GTOMaterials.ImpregnatedAlkaneFilledMFPC.getId();
            case NANO_GOLD_MODIFIED_QDOT -> GTOMaterials.NanoGoldDepositedCarbonNanotubeModifiedNHSLipoicEsterQDot.getId();
            case HIGH_PRESSURE_STATIC_ADSORPTION_MFPC -> GTOMaterials.HighPressureStaticAdsorptionMFPC.getId();
            case SOL_GEL_QD_INTERFACE_MODIFIED_MFPC -> GTOMaterials.SolGelQDInterfaceModifiedMFPC.getId();
            case INTERFACE_SUPRAMOLECULAR_SELF_ASSEMBLY_MFPC -> GTOMaterials.InterfaceSupramolecularSelfAssemblyMFPC.getId();
            case EXTREME_TEMPERATURE_INTERFACE_STABILIZED_MFPC ->
                    GTOMaterials.ExtremeTemperatureInterfaceStabilizedMFPC.getId();
            case WOVEN_KEVLAR -> GTOItems.WOVEN_KEVLAR.getId();
            case RAW_PHOTON_CARRYING_WAFER -> GTOItems.RAW_PHOTON_CARRYING_WAFER.getId();
            case PHOTON_CARRYING_WAFER -> GTOItems.PHOTON_CARRYING_WAFER.getId();
            case HIGH_STRENGTH_CONCRETE -> GTOBlocks.HIGH_STRENGTH_CONCRETE.getId();
            case X_RAY_WAVEGUIDE -> GTOItems.X_RAY_WAVEGUIDE.getId();
            case X_RAY_MIRROR_PLATE -> GTOItems.X_RAY_MIRROR_PLATE.getId();
            case COSMIC_COPPER_I_KPBA_NANOTUBES -> GTOMaterials.CosmicCopperIKPBANanotubes.getId();
            case YELLOW_DYE_MASTERBATCH -> GTOItems.YELLOW_DYE_MASTERBATCH.getId();
            case CYAN_DYE_MASTERBATCH -> GTOItems.CYAN_DYE_MASTERBATCH.getId();
            case MAGENTA_DYE_MASTERBATCH -> GTOItems.MAGENTA_DYE_MASTERBATCH.getId();
            case BLACK_DYE_MASTERBATCH -> GTOItems.BLACK_DYE_MASTERBATCH.getId();
            case WHITE_DYE_MASTERBATCH -> GTOItems.WHITE_DYE_MASTERBATCH.getId();
            case COPPER_ALLOY -> GTOMaterials.CopperAlloy.getId();
            case ESSENCE -> GTOItems.ESSENCE.getId();
            case ESSENCE_SEED -> GTOItems.ESSENCE_SEED.getId();
            case CONDUCTIVE_ALLOY -> GTOMaterials.ConductiveAlloy.getId();
            case PULSATING_ALLOY -> GTOMaterials.PulsatingAlloy.getId();
            case HASTELLOY_N -> GTOMaterials.HastelloyN.getId();
            case DRAGON_BLOOD -> GTOMaterials.DragonBlood.getId();
            case TURBID_DRAGON_BLOOD -> GTOMaterials.TurbidDragonBlood.getId();
            case HEAVY_QUARKS -> GTOMaterials.HeavyQuarks.getId();
            case LIGHT_QUARKS -> GTOMaterials.LightQuarks.getId();
            case HEAVY_QUARK_ENRICHED_MIXTURE -> GTOMaterials.HeavyQuarkEnrichedMixture.getId();
            case SCANDIUM_TITANIUM_50_MIXTURE -> GTOMaterials.ScandiumTitanium50Mixture.getId();
            case POSITIVE_ELECTRON -> GTOMaterials.PositiveElectron.getId();
            case ANTIPROTON -> GTOMaterials.Antiproton.getId();
            case ANTIHYDROGEN -> GTOMaterials.Antihydrogen.getId();
            case OGANESSON_BREEDING_BASE -> GTOMaterials.OganessonBreedingBase.getId();
            case ALUMINIUM_BRONZE -> GTOMaterials.AluminiumBronze.getId();
            case DARK_STEEL -> GTOMaterials.DarkSteel.getId();
            case END_STEEL -> GTOMaterials.EndSteel.getId();
            case FLUIX -> GTOMaterials.Fluix.getId();
            case COSMIC_COMPUTING_MIXTURE -> GTOMaterials.CosmicComputingMixture.getId();
            case CHARGED_CAESIUM_CERIUM_COBALT_INDIUM -> GTOMaterials.ChargedCaesiumCeriumCobaltIndium.getId();
            case ENERGETIC_ALLOY -> GTOMaterials.EnergeticAlloy.getId();
            case EGLIN_STEEL -> GTOMaterials.EglinSteel.getId();
            case PULSATING_CRYSTAL -> GTOItems.PULSATING_CRYSTAL.getId();
            case GREEN_ALGAE -> GTOItems.GREEN_ALGAE.getId();
            case BROWN_ALGAE -> GTOItems.BROWN_ALGAE.getId();
            case RED_ALGAE -> GTOItems.RED_ALGAE.getId();
            case DEW_OF_THE_VOID -> GTOFluids.DEW_OF_THE_VOID.getId();
            case PLURIPOTENCY_INDUCTION_GENE_PLASMIDS -> GTOMaterials.PluripotencyInductionGenePlasmids.getId();
            case PLURIPOTENCY_INDUCTION_GENE_THERAPY_FLUID -> GTOMaterials.PluripotencyInductionGeneTherapyFluid.getId();
            case NITINOL_A -> GTOMaterials.NitinolA.getId();
            case TITANIUM_TB6 -> GTOMaterials.TitaniumTB6.getId();
            case PHOTONIC_KRISTALLITE -> GTOMaterials.PhotonicKristallite.getId();
            case TRANSCENDING_MATTER -> GTOMaterials.TranscendingMatter.getId();
            case SPACE_ESSENCE -> GTOItems.SPACE_ESSENCE.getId();
            case ESSENCE_MEDIUM_RAW -> GTOMaterials.EssenceMediumRaw.getId();
            case BACTERIAL_GROWTH_MEDIUM -> GTOMaterials.BacterialGrowthMedium.getId();
            case B27_SUPPLEMENT -> GTOMaterials.B27Supplement.getId();
            case BIFIDOBACTERIUM_BREVE -> GTOMaterials.BifidobacteriumBreve.getId();
            case BREVIBACTERIUM_FLAVIUM -> GTOMaterials.BrevibacteriumFlavium.getId();
            case CUPRIAVIDUS_NECATOR -> GTOMaterials.CupriavidusNecator.getId();
            case ESCHERICIA_COLI -> GTOMaterials.EschericiaColi.getId();
            case PROTON_PUMP_ATP_SYNTHASE -> GTOMaterials.ProtonPumpATPSynthase.getId();
            case UNKNOWN_WATER -> GTOMaterials.UnknowWater.getId();
            case YEAST -> GTOMaterials.Yeast.getId();
            case BLOOD -> GTOMaterials.Blood.getId();
            case BLOOD_CELLS -> GTOMaterials.BloodCells.getId();
            case BLOOD_PLASMA -> GTOMaterials.BloodPlasma.getId();
            case BASIC_FIBROBLAST_GROWTH_FACTOR -> GTOMaterials.BasicFibroblastGrowthFactor.getId();
            case EPIDERMAL_GROWTH_FACTOR -> GTOMaterials.EpidermalGrowthFactor.getId();
            case HIGH_ENERGY_MIXTURE -> GTOMaterials.HighEnergyMixture.getId();
            case ANIMAL_CELLS -> GTOMaterials.AnimalCells.getId();
            case SCRAP -> GTOItems.SCRAP.getId();
            case MICA_BASED_PULP -> GTOItems.MICA_BASED_PULP.getId();
            case TRINIUM_COMPOUND -> GTOMaterials.TriniumCompound.getId();
            case RAW_ALUMINUM -> GTOItems.RAW_ALUMINUM.getId();
            case METAL_COMPOUND_PARTICLES -> GTOMaterials.MetalCompoundParticles.getId();
            case RARE_EARTH_METAL -> GTOMaterials.RareEarthMetal.getId();
            case ZIRCON -> GTOMaterials.Zircon.getId();
            case ZIRCONIA_CERAMIC -> GTOMaterials.ZirconiaCeramic.getId();
            case BARIUM_TITANATE_CERAMIC -> GTOMaterials.BariumTitanateCeramic.getId();
            case COBALT_OXIDE_CERAMIC -> GTOMaterials.CobaltOxideCeramic.getId();
            case STRONTIUM_CARBONATE_CERAMIC -> GTOMaterials.StrontiumCarbonateCeramic.getId();
            case SILICA_CERAMIC -> GTOMaterials.SilicaCeramic.getId();
            case TUNGSTEN_BORON_MIXTURE -> GTOMaterials.TungstenBoronMixture.getId();
            case CUBIC_ZIRCONIA -> GTOMaterials.CubicZirconia.getId();
            case TUNGSTEN_TETRABORIDE_CERAMICS -> GTOMaterials.TungstenTetraborideCeramics.getId();
            case TELLURATE_CERAMICS -> GTOMaterials.TellurateCeramics.getId();
            case THULIUM_HEXABORIDE_CERAMICS -> GTOMaterials.ThuliumHexaborideCeramics.getId();
            case SILICON_NITRIDE_CERAMIC -> GTOMaterials.SiliconNitrideCeramic.getId();
            case LITHIUM_OXIDE_CERAMICS -> GTOMaterials.LithiumOxideCeramics.getId();
            case TITANIUM_NITRIDE_CERAMIC -> GTOMaterials.TitaniumNitrideCeramic.getId();
            case HYDROXYAPATITE_CERAMIC -> GTOMaterials.HydroxyapatiteCeramic.getId();
            case CALCIUM_OXIDE_CERAMIC -> GTOMaterials.CalciumOxideCeramic.getId();
            case BIOWARE_CIRCUIT_BOARD -> GTOItems.BIOWARE_CIRCUIT_BOARD.getId();
            case BIOWARE_PRINTED_CIRCUIT_BOARD -> GTOItems.BIOWARE_PRINTED_CIRCUIT_BOARD.getId();
            case GRAPHENE_IRON_PLATE -> GTOItems.GRAPHENE_IRON_PLATE.getId();
            case ELECTRONIC_GRADE_SILICON -> GTOMaterials.ElectronicGradeSilicon.getId();
            case ULTRA_HIGH_PURITY_SILICON -> GTOMaterials.UltraHighPuritySilicon.getId();
            case HIGH_PURITY_SINGLE_CRYSTAL_SILICON -> GTOItems.HIGH_PURITY_SINGLE_CRYSTAL_SILICON.getId();
            case VIBRANT_ALLOY -> GTOMaterials.VibrantAlloy.getId();
            case ENDER_CRYSTAL -> GTOItems.ENDER_CRYSTAL.getId();
            case LEPTON_TRAP_CRYSTAL -> GTOItems.LEPTON_TRAP_CRYSTAL.getId();
            case ELECTRON_SOURCE -> GTOItems.ELECTRON_SOURCE.getId();
            case PERIODICALLY_POLED_LITHIUM_NIOBATE_BOULE -> GTOItems.PERIODICALLY_POLED_LITHIUM_NIOBATE_BOULE.getId();
            case TARANIUM_BOULE -> GTOItems.TARANIUM_BOULE.getId();
            case SIC_WIDE_BANDGAP_SEMICONDUCTOR_SINGLE_CRYSTAL -> GTOItems.SIC_WIDE_BANDGAP_SEMICONDUCTOR_SINGLE_CRYSTAL.getId();
            case GERMANIUM_DOPED_SINGLE_CRYSTAL_SILICON -> GTOItems.GERMANIUM_DOPED_SINGLE_CRYSTAL_SILICON.getId();
            case SOUL_CRYSTAL -> GTOMaterials.SoulCrystal.getId();
            case SOUL_SHELF -> optional(CoreRecipes.soulShelf());
            case ECHO_GRASS -> optional(CoreRecipes.echoGrass());
            case GOLD_ALGAE -> GTOItems.GOLD_ALGAE.getId();
            case STELLAR_ENERGY_ROCKET_FUEL -> GTOMaterials.StellarEnergyRocketFuel.getId();
            case HYPER_FUEL_1 -> GTOMaterials.HyperFuel1.getId();
            case CONCENTRATION_MIXING_HYPER_FUEL_1 -> GTOMaterials.ConcentrationMixingHyperFuel1.getId();
            case CONCENTRATION_MIXING_HYPER_FUEL_2 -> GTOMaterials.ConcentrationMixingHyperFuel2.getId();
            case DIMENSIONALLY_TRANSCENDENT_PROSAIC_CATALYST -> GTOMaterials.DimensionallyTranscendentProsaicCatalyst.getId();
            case STARMETAL -> GTOMaterials.Starmetal.getId();
            case DRACONIUM -> GTOMaterials.Draconium.getId();
            case NAFION -> GTOItems.NAFION.getId();
            case AMBER_GOLD_NANO_FUSILLI -> GTOMaterials.AmberGoldNanoFusilli.getId();
            case NANO_SCALE_RHENIUM -> GTOMaterials.NanoScaleRhenium.getId();
            case NANO_SCALE_TUNGSTEN -> GTOMaterials.NanoScaleTungsten.getId();
            case TRINIUM_COMPOUND_FRONT -> GTOMaterials.TriniumCompoundFront.getId();
            case FLUORITE -> GTOMaterials.Fluorite.getId();
            case ADAMANTINE_COMPOUNDS -> GTOMaterials.AdamantineCompounds.getId();
            case BEDROCK_GAS -> GTOMaterials.BedrockGas.getId();
            case BEDROCK_SMOKE -> GTOMaterials.BedrockSmoke.getId();
            case BEDROCK_SOOT_SOLUTION -> GTOMaterials.BedrockSootSolution.getId();
            case CLEAN_BEDROCK_SOLUTION -> GTOMaterials.CleanBedrockSolution.getId();
            case COSMIC_DUST -> GTOMaterials.CosmicDust.getId();
            case COSMIC_DUST_DISPERSANT -> GTOMaterials.CosmicDustDispersant.getId();
            case NAQUADAH_FUEL -> GTOMaterials.NaquadahFuel.getId();
            case ENRICHED_NAQUADAH_FUEL -> GTOMaterials.EnrichedNaquadahFuel.getId();
            case TARANIUM -> GTOMaterials.Taranium.getId();
            case AEROGEL_POROUS_PARTICLES -> GTOMaterials.AerogelPorousParticles.getId();
            case NANO_SCALE_SILICON_CARBIDE -> GTOMaterials.NanoScaleSiliconCarbide.getId();
            case INVALIDATION_CASCADE_MFPC -> GTOMaterials.InvalidationCascadeMFPC.getId();
            case RECYCLE_BASIC_MFPC -> GTOMaterials.RecycleBasicMFPC.getId();
            case UNCOMMON_RESIDUES -> GTOMaterials.UncommonResidues.getId();
            case PARTIALLY_OXIDIZED_RESIDUES -> GTOMaterials.PartiallyOxidizedResidues.getId();
            case INERT_RESIDUES -> GTOMaterials.InertResidues.getId();
            case CLEAN_INERT_RESIDUES -> GTOMaterials.CleanInertResidues.getId();
            case OXIDIZED_RESIDUES -> GTOMaterials.OxidizedResidues.getId();
            case HEAVY_OXIDIZED_RESIDUES -> GTOMaterials.HeavyOxidizedResidues.getId();
            case METALLIC_RESIDUES -> GTOMaterials.MetallicResidues.getId();
            case HEAVY_METALLIC_RESIDUES -> GTOMaterials.HeavyMetallicResidues.getId();
            case DIAMAGNETIC_RESIDUES -> GTOMaterials.DiamagneticResidues.getId();
            case PARAMAGNETIC_RESIDUES -> GTOMaterials.ParamagneticResidues.getId();
            case FERROMAGNETIC_RESIDUES -> GTOMaterials.FerromagneticResidues.getId();
            case HEAVY_DIAMAGNETIC_RESIDUES -> GTOMaterials.HeavyDiamagneticResidues.getId();
            case HEAVY_PARAMAGNETIC_RESIDUES -> GTOMaterials.HeavyParamagneticResidues.getId();
            case HEAVY_FERROMAGNETIC_RESIDUES -> GTOMaterials.HeavyFerromagneticResidues.getId();
            case EXOTIC_HEAVY_RESIDUES -> GTOMaterials.ExoticHeavyResidues.getId();
            case UELIBRIUM -> GTOMaterials.Uelibrium.getId();
            case ASTEROID_FRAGMENT -> GTOMaterials.AsteroidFragment.getId();
            case SATURN_RING_GRUNT -> optional(CoreRecipes.optionalItem("stellaris_far_orbits:saturn_ring_grunt"));
            case MICROFOCUS_X_RAY_TUBE -> GTOItems.MICROFOCUS_X_RAY_TUBE.getId();
            case SEPARATION_ELECTROMAGNET -> GTOItems.SEPARATION_ELECTROMAGNET.getId();
            case PROTONATED_FULLERENE_SIEVING_MATRIX -> GTOItems.PROTONATED_FULLERENE_SIEVING_MATRIX.getId();
            case SATURATED_FULLERENE_SIEVING_MATRIX -> GTOItems.SATURATED_FULLERENE_SIEVING_MATRIX.getId();
            case NANO_SCALE_ALUMINUM -> GTOMaterials.NanoAluminum.getId();
            case NICKEL_64 -> GTOMaterials.Nickel64Source.getId();
            case ATTUNED_TENGAM -> GTOMaterials.AttunedTengam.getId();
            case INFUSCOLIUM -> GTOMaterials.Infuscolium.getId();
            case HIGHLY_REFLECTIVE_MIRROR -> GTOItems.HIGHLY_REFLECTIVE_MIRROR.getId();
            case VIBRANIUM -> GTOMaterials.Vibranium.getId();
            case GLUONS -> GTOMaterials.Gluons.getId();
            case HEAVY_LEPTON_MIXTURE -> GTOMaterials.HeavyLeptonMixture.getId();
            case FREE_ALPHA_GAS -> GTOMaterials.FreeAlphaGas.getId();
            case COSMIC_SUPERCONDUCTOR -> GTOMaterials.CosmicSuperconductor.getId();
            case NANO_GOLD_DEPOSITED_CARBON_NANOTUBE -> GTOMaterials.NanoGoldDepositedCarbonNanotube.getId();
            case OPTICAL_WAFER -> GTOItems.OPTICAL_WAFER.getId();
            case ALUMINUM_OXYNITRIDE_GLASS_CERAMIC -> GTOMaterials.AluminumOxynitrideGlassCeramic.getId();
            case PHANTOMIC_ELECTROLYTE_BUFFER -> GTOMaterials.PhantomicElectrolyteBuffer.getId();
            case QUANTANIUM -> GTOMaterials.Quantanium.getId();
            case ETRIUM -> GTOMaterials.Etrium.getId();
        }, null), FlotationReagents::register);
        static final ReactionCatalog CATALOG = InstalledCatalysts.pack(NAMED);
    }

    public static ReactionCatalog catalog() {
        return Programs.CATALOG;
    }

    public static RecipeBook book() {
        return new RecipeBook(CoreRecipes.output(), GtoceumCore.ID, CoreChemistry::machine, CoreChemistry::requirements,
                catalog(), form -> switch (form) {
                    case FLAKE -> GTOTagPrefix.FLAKES;
                    case CRYSTAL_SEED -> GTOTagPrefix.CRYSTAL_SEED;
                    case ARTIFICIAL_GEM -> GTOTagPrefix.ARTIFICIAL_GEM;
                    case NANO -> GTOTagPrefix.NANO;
                    case NANITES -> GTOTagPrefix.NANITES;
                    case PARTICLE_SOURCE -> GTOTagPrefix.PARTICLE_SOURCE;
                    case MILLED -> GTOTagPrefix.MILLED;
                    default -> ReactionRecipes.itemPrefix(form);
                });
    }

    public static void fuelOxidation(int multiplier) {
        var stellar = new FuelCellFuel("gtoceum_core:stellar_energy_rocket_fuel", 1000, 229, 362, 110, 65, 2, 0, 0);
        FuelOxidation.register(book(), GTORecipeDataKeys.CONVERTED_ENERGY, CoreRecipes.fuels(), multiplier,
                java.util.Map.of(stellar.fluidId(), stellar));
    }

    public static GTRecipeTypeEntry machine(ChemicalProcess process) {
        return switch (process) {
            case ARC_GENERATOR -> ARC_GENERATOR_RECIPES;
            case PHYSICAL_VAPOR_DEPOSITION -> PHYSICAL_VAPOR_DEPOSITION_RECIPES;
            case BIOCHEMICAL_REACTION -> BIOCHEMICAL_REACTION_RECIPES;
            case BIOCHEMICAL_EXTRACTION -> BIOCHEMICAL_EXTRACTION_RECIPES;
            case CHEMICAL_VAPOR_DEPOSITION -> CHEMICAL_VAPOR_DEPOSITION_RECIPES;
            case CRYSTALLIZATION -> CRYSTALLIZATION_RECIPES;
            case DEHYDRATOR -> DEHYDRATOR_RECIPES;
            case DESULFURIZER -> DESULFURIZER_RECIPES;
            case DIGESTION_TREATMENT -> DIGESTION_TREATMENT_RECIPES;
            case DISSOLUTION_TREATMENT -> DISSOLUTION_TREATMENT_RECIPES;
            case ELECTROPLATING -> ELECTROPLATING_RECIPES;
            case EVAPORATION -> EVAPORATION_RECIPES;
            case FLOTATING_BENEFICIATION -> FLOTATING_BENEFICIATION_RECIPES;
            case FUEL_CELL_ENERGY_ABSORPTION -> FUEL_CELL_ENERGY_ABSORPTION_RECIPES;
            case FUEL_CELL_ENERGY_RELEASE -> FUEL_CELL_ENERGY_RELEASE_RECIPES;
            case FUEL_REFINING -> FUEL_REFINING_RECIPES;
            case GAS_COMPRESSOR -> GAS_COMPRESSOR_RECIPES;
            case HEAT_EXCHANGER -> HEAT_EXCHANGER_RECIPES;
            case LIQUEFACTION_FURNACE -> LIQUEFACTION_FURNACE_RECIPES;
            case PETROCHEMICAL_PLANT -> PETROCHEMICAL_PLANT_RECIPES;
            case POLYMERIZATION_REACTOR -> POLYMERIZATION_REACTOR_RECIPES;
            case RARE_EARTH_CENTRIFUGAL -> RARE_EARTH_CENTRIFUGAL_RECIPES;
            case REACTION_FURNACE -> REACTION_FURNACE_RECIPES;
            case STEAM_CRACKING -> STEAM_CRACKING_RECIPES;
            case VACUUM_DRYING -> VACUUM_DRYING_RECIPES;
            case WATER_PURIFICATION_PLANT -> WATER_PURIFICATION_PLANT_RECIPES;
            case WOOD_DISTILLATION -> WOOD_DISTILLATION_RECIPES;
        };
    }

    private static void requirements(GTRecipeTypeEntry type, String id, GTRecipeBuilder recipe,
                                     ReactionCatalog.Conditions conditions) {
        if (conditions.contactKelvin() > 0) recipe.addCondition(new HeatCondition(false, conditions.contactKelvin()));
        if (conditions.zeroGravity()) recipe.addCondition(new GravityCondition(true));
        if (type == AUTOCLAVE_RECIPES && (id.equals("impregnated_alkane_filled_mfpc_dust")
                || id.equals("impregnated_alkane_filled_recycled_mfpc_dust"))) {
            recipe.addCondition(new VacuumCondition(4));
        } else if (type == VACUUM_DRYING_RECIPES) {
            recipe.addCondition(new DryingCondition(id.equals("trinium_compound")));
        } else if (type == FUEL_CELL_ENERGY_ABSORPTION_RECIPES && id.equals("gtoceum_core_stellar_energy_rocket_fuel")) {
            recipe.outputItems(TagPrefix.dustTiny, GTMaterials.Saltpeter)
                    .outputItems(TagPrefix.dustTiny, GTOMaterials.HmxExplosive, 3)
                    .outputItems(TagPrefix.dustTiny, GTMaterials.Naquadah);
        }
    }
}
