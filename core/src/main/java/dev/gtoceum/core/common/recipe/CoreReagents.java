// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.recipe;

import cc.aoii.chemistry.recipe.*;
import com.gregtechceu.gtceu.api.registry.registrate.entry.GTRecipeTypeEntry;
import com.gregtechceu.gtceu.api.registry.registrate.entry.MaterialRegistryEntry;
import com.gregtechceu.gtceu.api.registry.registrate.entry.TagPrefixEntry;
import dev.gtoceum.core.api.data.tag.GTOTagPrefix;
import dev.gtoceum.core.common.data.GTOBlocks;
import dev.gtoceum.core.common.data.GTOItems;
import dev.gtoceum.core.common.data.GTOMaterials;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import net.minecraft.world.item.Item;

/** Resolve on recipe reload, after registration. No registry-name lookup or early access to the pack's holders. */
public enum CoreReagents implements
        Autoclaving.Inputs,
        BiochemicalReactions.Inputs,
        Centrifugation.Inputs,
        ChemicalBaths.Inputs,
        ChemicalReactions.Inputs,
        CrystalGrowth.Inputs,
        Dehydration.Inputs,
        Digestion.Inputs,
        Dissolution.Inputs,
        Electrolysis.Inputs,
        Electroplating.Inputs,
        Fermentation.Inputs,
        Heating.Inputs,
        MembraneProcessing.Inputs,
        MineralSeparation.Inputs,
        Mixing.Inputs,
        RareEarthProcessing.Inputs,
        ReactionFurnace.Inputs,
        VaporDeposition.Inputs {
    INSTANCE;

    @Override public GTRecipeTypeEntry engravingArray() {
        return GTORecipeTypes.DIMENSIONAL_FOCUS_ENGRAVING_ARRAY_RECIPES;
    }

    @Override public TagPrefixEntry artificialGem() { return GTOTagPrefix.ARTIFICIAL_GEM; }
    @Override public TagPrefixEntry crystalSeed() { return GTOTagPrefix.CRYSTAL_SEED; }
    @Override public TagPrefixEntry flakes() { return GTOTagPrefix.FLAKES; }
    @Override public TagPrefixEntry nanites() { return GTOTagPrefix.NANITES; }
    @Override public TagPrefixEntry nano() { return GTOTagPrefix.NANO; }
    @Override public TagPrefixEntry particleSource() { return GTOTagPrefix.PARTICLE_SOURCE; }

    @Override public MaterialRegistryEntry adamantineCompounds() { return GTOMaterials.AdamantineCompounds; }
    @Override public MaterialRegistryEntry aerogelPorousParticles() { return GTOMaterials.AerogelPorousParticles; }
    @Override public MaterialRegistryEntry aluminumOxynitrideGlassCeramic() {
        return GTOMaterials.AluminumOxynitrideGlassCeramic;
    }
    @Override public MaterialRegistryEntry amberGoldNanoFusilli() { return GTOMaterials.AmberGoldNanoFusilli; }
    @Override public MaterialRegistryEntry amprosium() { return GTOMaterials.Amprosium; }
    @Override public MaterialRegistryEntry animalCells() { return GTOMaterials.AnimalCells; }
    @Override public MaterialRegistryEntry asteroidFragment() { return GTOMaterials.AsteroidFragment; }
    @Override public MaterialRegistryEntry attunedTengam() { return GTOMaterials.AttunedTengam; }
    @Override public MaterialRegistryEntry b27Supplement() { return GTOMaterials.B27Supplement; }
    @Override public MaterialRegistryEntry bacterialGrowthMedium() { return GTOMaterials.BacterialGrowthMedium; }
    @Override public MaterialRegistryEntry bariumTitanateCeramic() { return GTOMaterials.BariumTitanateCeramic; }
    @Override public MaterialRegistryEntry basicFibroblastGrowthFactor() {
        return GTOMaterials.BasicFibroblastGrowthFactor;
    }
    @Override public MaterialRegistryEntry basicMFPC() { return GTOMaterials.BasicMFPC; }
    @Override public MaterialRegistryEntry bedrockGas() { return GTOMaterials.BedrockGas; }
    @Override public MaterialRegistryEntry bedrockSmoke() { return GTOMaterials.BedrockSmoke; }
    @Override public MaterialRegistryEntry bedrockSootSolution() { return GTOMaterials.BedrockSootSolution; }
    @Override public MaterialRegistryEntry bifidobacteriumBreve() { return GTOMaterials.BifidobacteriumBreve; }
    @Override public MaterialRegistryEntry blood() { return GTOMaterials.Blood; }
    @Override public MaterialRegistryEntry bloodCells() { return GTOMaterials.BloodCells; }
    @Override public MaterialRegistryEntry bloodPlasma() { return GTOMaterials.BloodPlasma; }
    @Override public MaterialRegistryEntry brevibacteriumFlavium() { return GTOMaterials.BrevibacteriumFlavium; }
    @Override public MaterialRegistryEntry calciumOxideCeramic() { return GTOMaterials.CalciumOxideCeramic; }
    @Override public MaterialRegistryEntry chargedCaesiumCeriumCobaltIndium() {
        return GTOMaterials.ChargedCaesiumCeriumCobaltIndium;
    }
    @Override public MaterialRegistryEntry cleanBedrockSolution() { return GTOMaterials.CleanBedrockSolution; }
    @Override public MaterialRegistryEntry cleanInertResidues() { return GTOMaterials.CleanInertResidues; }
    @Override public MaterialRegistryEntry cobaltOxideCeramic() { return GTOMaterials.CobaltOxideCeramic; }
    @Override public MaterialRegistryEntry cosmicComputingMixture() { return GTOMaterials.CosmicComputingMixture; }
    @Override public MaterialRegistryEntry cosmicCopperIKPBANanotubes() {
        return GTOMaterials.CosmicCopperIKPBANanotubes;
    }
    @Override public MaterialRegistryEntry cosmicDustDispersant() { return GTOMaterials.CosmicDustDispersant; }
    @Override public MaterialRegistryEntry cosmicSuperconductor() { return GTOMaterials.CosmicSuperconductor; }
    @Override public MaterialRegistryEntry cryolite() { return GTOMaterials.Cryolite; }
    @Override public MaterialRegistryEntry cubicZirconia() { return GTOMaterials.CubicZirconia; }
    @Override public MaterialRegistryEntry cupriavidusNecator() { return GTOMaterials.CupriavidusNecator; }
    @Override public MaterialRegistryEntry diamagneticResidues() { return GTOMaterials.DiamagneticResidues; }
    @Override public MaterialRegistryEntry electronicGradeSilicon() { return GTOMaterials.ElectronicGradeSilicon; }
    @Override public MaterialRegistryEntry enderium() { return GTOMaterials.Enderium; }
    @Override public MaterialRegistryEntry epidermalGrowthFactor() { return GTOMaterials.EpidermalGrowthFactor; }
    @Override public MaterialRegistryEntry eschericiaColi() { return GTOMaterials.EschericiaColi; }
    @Override public MaterialRegistryEntry etchedCarbonNanotube() { return GTOMaterials.EtchedCarbonNanotube; }
    @Override public MaterialRegistryEntry etrium() { return GTOMaterials.Etrium; }
    @Override public MaterialRegistryEntry exoticHeavyResidues() { return GTOMaterials.ExoticHeavyResidues; }
    @Override public MaterialRegistryEntry extremeTemperatureInterfaceStabilizedMFPC() {
        return GTOMaterials.ExtremeTemperatureInterfaceStabilizedMFPC;
    }
    @Override public MaterialRegistryEntry ferromagneticResidues() { return GTOMaterials.FerromagneticResidues; }
    @Override public MaterialRegistryEntry fluorite() { return GTOMaterials.Fluorite; }
    @Override public MaterialRegistryEntry freeAlphaGas() { return GTOMaterials.FreeAlphaGas; }
    @Override public MaterialRegistryEntry gluons() { return GTOMaterials.Gluons; }
    @Override public MaterialRegistryEntry heavyDiamagneticResidues() { return GTOMaterials.HeavyDiamagneticResidues; }
    @Override public MaterialRegistryEntry heavyFerromagneticResidues() {
        return GTOMaterials.HeavyFerromagneticResidues;
    }
    @Override public MaterialRegistryEntry heavyLeptonMixture() { return GTOMaterials.HeavyLeptonMixture; }
    @Override public MaterialRegistryEntry heavyMetallicResidues() { return GTOMaterials.HeavyMetallicResidues; }
    @Override public MaterialRegistryEntry heavyOxidizedResidues() { return GTOMaterials.HeavyOxidizedResidues; }
    @Override public MaterialRegistryEntry heavyParamagneticResidues() { return GTOMaterials.HeavyParamagneticResidues; }
    @Override public MaterialRegistryEntry heavyQuarks() { return GTOMaterials.HeavyQuarks; }
    @Override public MaterialRegistryEntry highEnergyMixture() { return GTOMaterials.HighEnergyMixture; }
    @Override public MaterialRegistryEntry highPressureStaticAdsorptionMFPC() {
        return GTOMaterials.HighPressureStaticAdsorptionMFPC;
    }
    @Override public MaterialRegistryEntry hydroxyapatiteCeramic() { return GTOMaterials.HydroxyapatiteCeramic; }
    @Override public MaterialRegistryEntry impregnatedAlkaneFilledMFPC() {
        return GTOMaterials.ImpregnatedAlkaneFilledMFPC;
    }
    @Override public MaterialRegistryEntry inertResidues() { return GTOMaterials.InertResidues; }
    @Override public MaterialRegistryEntry infuscolium() { return GTOMaterials.Infuscolium; }
    @Override public MaterialRegistryEntry interfaceSupramolecularSelfAssemblyMFPC() {
        return GTOMaterials.InterfaceSupramolecularSelfAssemblyMFPC;
    }
    @Override public MaterialRegistryEntry invalidationCascadeMFPC() { return GTOMaterials.InvalidationCascadeMFPC; }
    @Override public MaterialRegistryEntry lightQuarks() { return GTOMaterials.LightQuarks; }
    @Override public MaterialRegistryEntry liquidStarlight() { return GTOMaterials.LiquidStarlight; }
    @Override public MaterialRegistryEntry lithiumOxideCeramics() { return GTOMaterials.LithiumOxideCeramics; }
    @Override public MaterialRegistryEntry metallicResidues() { return GTOMaterials.MetallicResidues; }
    @Override public MaterialRegistryEntry metallochaperoneProtein() { return GTOMaterials.MetallochaperoneProtein; }
    @Override public MaterialRegistryEntry nanoAluminum() { return GTOMaterials.NanoAluminum; }
    @Override public MaterialRegistryEntry nanoGoldDepositedCarbonNanotube() {
        return GTOMaterials.NanoGoldDepositedCarbonNanotube;
    }
    @Override public MaterialRegistryEntry nanoGoldDepositedCarbonNanotubeModifiedNHSLipoicEsterQDot() {
        return GTOMaterials.NanoGoldDepositedCarbonNanotubeModifiedNHSLipoicEsterQDot;
    }
    @Override public MaterialRegistryEntry nanoScaleRhenium() { return GTOMaterials.NanoScaleRhenium; }
    @Override public MaterialRegistryEntry nanoScaleSiliconCarbide() { return GTOMaterials.NanoScaleSiliconCarbide; }
    @Override public MaterialRegistryEntry nanoScaleTungsten() { return GTOMaterials.NanoScaleTungsten; }
    @Override public MaterialRegistryEntry nickel64Source() { return GTOMaterials.Nickel64Source; }
    @Override public MaterialRegistryEntry osmoticPumpProtein() { return GTOMaterials.OsmoticPumpProtein; }
    @Override public MaterialRegistryEntry oxidizedResidues() { return GTOMaterials.OxidizedResidues; }
    @Override public MaterialRegistryEntry paramagneticResidues() { return GTOMaterials.ParamagneticResidues; }
    @Override public MaterialRegistryEntry partiallyOxidizedResidues() { return GTOMaterials.PartiallyOxidizedResidues; }
    @Override public MaterialRegistryEntry phantomicElectrolyteBuffer() {
        return GTOMaterials.PhantomicElectrolyteBuffer;
    }
    @Override public MaterialRegistryEntry prasiolite() { return GTOMaterials.Prasiolite; }
    @Override public MaterialRegistryEntry protonPumpATPSynthase() { return GTOMaterials.ProtonPumpATPSynthase; }
    @Override public MaterialRegistryEntry quantanium() { return GTOMaterials.Quantanium; }
    @Override public MaterialRegistryEntry rareEarthMetal() { return GTOMaterials.RareEarthMetal; }
    @Override public MaterialRegistryEntry recycleBasicMFPC() { return GTOMaterials.RecycleBasicMFPC; }
    @Override public MaterialRegistryEntry resonarium() { return GTOMaterials.Resonarium; }
    @Override public MaterialRegistryEntry silicaCeramic() { return GTOMaterials.SilicaCeramic; }
    @Override public MaterialRegistryEntry siliconNitrideCeramic() { return GTOMaterials.SiliconNitrideCeramic; }
    @Override public MaterialRegistryEntry solGelQDInterfaceModifiedMFPC() {
        return GTOMaterials.SolGelQDInterfaceModifiedMFPC;
    }
    @Override public MaterialRegistryEntry strontiumCarbonateCeramic() { return GTOMaterials.StrontiumCarbonateCeramic; }
    @Override public MaterialRegistryEntry sunnarium() { return GTOMaterials.Sunnarium; }
    @Override public MaterialRegistryEntry taranium() { return GTOMaterials.Taranium; }
    @Override public MaterialRegistryEntry tellurateCeramics() { return GTOMaterials.TellurateCeramics; }
    @Override public MaterialRegistryEntry thuliumHexaborideCeramics() { return GTOMaterials.ThuliumHexaborideCeramics; }
    @Override public MaterialRegistryEntry titanium50() { return GTOMaterials.Titanium50; }
    @Override public MaterialRegistryEntry titanium50Tetrachloride() { return GTOMaterials.Titanium50Tetrachloride; }
    @Override public MaterialRegistryEntry titaniumNitrideCeramic() { return GTOMaterials.TitaniumNitrideCeramic; }
    @Override public MaterialRegistryEntry triniumCompound() { return GTOMaterials.TriniumCompound; }
    @Override public MaterialRegistryEntry triniumCompoundFront() { return GTOMaterials.TriniumCompoundFront; }
    @Override public MaterialRegistryEntry tritiumNanonetLayer() { return GTOMaterials.TritiumNanonetLayer; }
    @Override public MaterialRegistryEntry tungstenBoronMixture() { return GTOMaterials.TungstenBoronMixture; }
    @Override public MaterialRegistryEntry tungstenTetraborideCeramics() {
        return GTOMaterials.TungstenTetraborideCeramics;
    }
    @Override public MaterialRegistryEntry ultraHighPuritySilicon() { return GTOMaterials.UltraHighPuritySilicon; }
    @Override public MaterialRegistryEntry uncommonResidues() { return GTOMaterials.UncommonResidues; }
    @Override public MaterialRegistryEntry unknowWater() { return GTOMaterials.UnknowWater; }
    @Override public MaterialRegistryEntry vibranium() { return GTOMaterials.Vibranium; }
    @Override public MaterialRegistryEntry yeast() { return GTOMaterials.Yeast; }
    @Override public MaterialRegistryEntry zircon() { return GTOMaterials.Zircon; }
    @Override public MaterialRegistryEntry zirconiaCeramic() { return GTOMaterials.ZirconiaCeramic; }

    @Override public Item aerographene() { return GTOItems.AEROGRAPHENE.asItem(); }
    @Override public Item biowareCircuitBoard() { return GTOItems.BIOWARE_CIRCUIT_BOARD.asItem(); }
    @Override public Item biowarePrintedCircuitBoard() { return GTOItems.BIOWARE_PRINTED_CIRCUIT_BOARD.asItem(); }
    @Override public Item blackDyeMasterbatch() { return GTOItems.BLACK_DYE_MASTERBATCH.asItem(); }
    @Override public Item blazeCasing() { return GTOBlocks.BLAZE_CASING.asItem(); }
    @Override public Item contaminatedPetriDish() { return GTOItems.CONTAMINATED_PETRI_DISH.asItem(); }
    @Override public Item cyanDyeMasterbatch() { return GTOItems.CYAN_DYE_MASTERBATCH.asItem(); }
    @Override public Item dustBlizz() { return GTOItems.DUST_BLIZZ.asItem(); }
    @Override public Item dustCryotheum() { return GTOItems.DUST_CRYOTHEUM.asItem(); }
    @Override public Item essence() { return GTOItems.ESSENCE.asItem(); }
    @Override public Item goldAlgae() { return GTOItems.GOLD_ALGAE.asItem(); }
    @Override public Item grapheneIronPlate() { return GTOItems.GRAPHENE_IRON_PLATE.asItem(); }
    @Override public Item hassiumSeedCrystal() { return GTOItems.HASSIUM_SEED_CRYSTAL.asItem(); }
    @Override public Item highPuritySingleCrystalSilicon() {
        return GTOItems.HIGH_PURITY_SINGLE_CRYSTAL_SILICON.asItem();
    }
    @Override public Item highStrengthConcrete() { return GTOBlocks.HIGH_STRENGTH_CONCRETE.asItem(); }
    @Override public Item highlyReflectiveMirror() { return GTOItems.HIGHLY_REFLECTIVE_MIRROR.asItem(); }
    @Override public Item magentaDyeMasterbatch() { return GTOItems.MAGENTA_DYE_MASTERBATCH.asItem(); }
    @Override public Item micaBasedPulp() { return GTOItems.MICA_BASED_PULP.asItem(); }
    @Override public Item microfocusXRayTube() { return GTOItems.MICROFOCUS_X_RAY_TUBE.asItem(); }
    @Override public Item nafion() { return GTOItems.NAFION.asItem(); }
    @Override public Item opticalWafer() { return GTOItems.OPTICAL_WAFER.asItem(); }
    @Override public Item photonCarryingWafer() { return GTOItems.PHOTON_CARRYING_WAFER.asItem(); }
    @Override public Item protonatedFullereneSievingMatrix() {
        return GTOItems.PROTONATED_FULLERENE_SIEVING_MATRIX.asItem();
    }
    @Override public Item rawAluminum() { return GTOItems.RAW_ALUMINUM.asItem(); }
    @Override public Item rawPhotonCarryingWafer() { return GTOItems.RAW_PHOTON_CARRYING_WAFER.asItem(); }
    @Override public Item redAlgae() { return GTOItems.RED_ALGAE.asItem(); }
    @Override public Item resonatingGem() { return GTOItems.RESONATING_GEM.asItem(); }
    @Override public Item saturatedFullereneSievingMatrix() {
        return GTOItems.SATURATED_FULLERENE_SIEVING_MATRIX.asItem();
    }
    @Override public Item saturnRingGrunt() { return GTOBlocks.SATURN_RING_GRUNT.asItem(); }
    @Override public Item scrap() { return GTOItems.SCRAP.asItem(); }
    @Override public Item separationElectromagnet() { return GTOItems.SEPARATION_ELECTROMAGNET.asItem(); }
    @Override public Item sterilizedPetriDish() { return GTOItems.STERILIZED_PETRI_DISH.asItem(); }
    @Override public Item whiteDyeMasterbatch() { return GTOItems.WHITE_DYE_MASTERBATCH.asItem(); }
    @Override public Item wovenKevlar() { return GTOItems.WOVEN_KEVLAR.asItem(); }
    @Override public Item xRayMirrorPlate() { return GTOItems.X_RAY_MIRROR_PLATE.asItem(); }
    @Override public Item xRayWaveguide() { return GTOItems.X_RAY_WAVEGUIDE.asItem(); }
    @Override public Item yellowDyeMasterbatch() { return GTOItems.YELLOW_DYE_MASTERBATCH.asItem(); }
}
