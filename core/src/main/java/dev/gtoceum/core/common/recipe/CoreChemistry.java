// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.recipe;

import cc.aoii.chemistry.reaction.ReactionCatalog;
import cc.aoii.chemistry.reaction.Reactions;
import cc.aoii.chemistry.recipe.ChemicalProcess;
import cc.aoii.chemistry.recipe.FuelCellFuel;
import cc.aoii.chemistry.recipe.FuelOxidation;
import cc.aoii.chemistry.recipe.ReactionRecipes;
import cc.aoii.chemistry.recipe.RecipeBook;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.api.registry.registrate.entry.GTRecipeTypeEntry;
import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.api.data.tag.GTOTagPrefix;
import dev.gtoceum.core.common.data.GTOBlocks;
import dev.gtoceum.core.common.data.GTOCleanroomTypes;
import dev.gtoceum.core.common.data.GTOItems;
import dev.gtoceum.core.common.data.GTOMaterials;
import dev.gtoceum.core.common.data.GTORecipeDataKeys;
import dev.gtoceum.core.common.recipe.condition.DryingCondition;
import dev.gtoceum.core.common.recipe.condition.HeatCondition;
import dev.gtoceum.core.common.recipe.condition.VacuumCondition;
import dev.gtoceum.core.api.recipe.CoreRecipes;

import static dev.gtoceum.core.common.data.GTORecipeTypes.*;

/** Keep the same reload output, replacement rules and machine layouts as pack-only recipes. */
public final class CoreChemistry {
    private CoreChemistry() {}

    // First used after registration. Only registry keys survive a reload, never the writer or live stacks.
    private static final class Programs {
        static final ReactionCatalog CATALOG = Reactions.withPackMaterials(key -> (switch (key) {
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
            case ASTEROID_FRAGMENT -> GTOMaterials.AsteroidFragment.getId();
            case SATURN_RING_GRUNT -> GTOBlocks.SATURN_RING_GRUNT.getId();
            case MICROFOCUS_X_RAY_TUBE -> GTOItems.MICROFOCUS_X_RAY_TUBE.getId();
            case SEPARATION_ELECTROMAGNET -> GTOItems.SEPARATION_ELECTROMAGNET.getId();
            case PROTONATED_FULLERENE_SIEVING_MATRIX -> GTOItems.PROTONATED_FULLERENE_SIEVING_MATRIX.getId();
            case SATURATED_FULLERENE_SIEVING_MATRIX -> GTOItems.SATURATED_FULLERENE_SIEVING_MATRIX.getId();
        }).toString(), FlotationReagents::register);
    }

    public static ReactionCatalog catalog() {
        return Programs.CATALOG;
    }

    public static RecipeBook book() {
        return new RecipeBook(CoreRecipes.output(), GtoceumCore.ID, CoreChemistry::machine, CoreChemistry::requirements,
                catalog(), form -> switch (form) {
                    case FLAKE -> GTOTagPrefix.FLAKES;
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

    private static void requirements(GTRecipeTypeEntry type, String id, GTRecipeBuilder recipe, int contactKelvin) {
        if (contactKelvin > 0) recipe.addCondition(new HeatCondition(false, contactKelvin));
        if (type == AUTOCLAVE_RECIPES && (id.equals("impregnated_alkane_filled_mfpc_dust")
                || id.equals("impregnated_alkane_filled_recycled_mfpc_dust"))) {
            recipe.addCondition(new VacuumCondition(4));
        } else if (type == VACUUM_DRYING_RECIPES) {
            recipe.addCondition(new DryingCondition(id.equals("trinium_compound")));
        } else if (type == LARGE_CHEMICAL_RECIPES && id.equals("cosmic_superconductor")) {
            recipe.cleanroom(GTOCleanroomTypes.LAW_CLEANROOM);
        } else if (type == FUEL_CELL_ENERGY_ABSORPTION_RECIPES && id.equals("gtoceum_core_stellar_energy_rocket_fuel")) {
            recipe.outputItems(TagPrefix.dustTiny, GTMaterials.Saltpeter)
                    .outputItems(TagPrefix.dustTiny, GTOMaterials.HmxExplosive, 3)
                    .outputItems(TagPrefix.dustTiny, GTMaterials.Naquadah);
        }
    }
}
