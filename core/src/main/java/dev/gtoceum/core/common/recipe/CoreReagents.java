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
        ChemicalReactions.Inputs,
        Electroplating.Inputs,
        MembraneProcessing.Inputs,
        RareEarthProcessing.Inputs,
        VaporDeposition.Inputs {
    INSTANCE;

    @Override public GTRecipeTypeEntry engravingArray() {
        return GTORecipeTypes.DIMENSIONAL_FOCUS_ENGRAVING_ARRAY_RECIPES;
    }

    @Override public TagPrefixEntry nanites() { return GTOTagPrefix.NANITES; }
    @Override public TagPrefixEntry nano() { return GTOTagPrefix.NANO; }
    @Override public TagPrefixEntry particleSource() { return GTOTagPrefix.PARTICLE_SOURCE; }

    @Override public MaterialRegistryEntry aluminumOxynitrideGlassCeramic() {
        return GTOMaterials.AluminumOxynitrideGlassCeramic;
    }
    @Override public MaterialRegistryEntry amberGoldNanoFusilli() { return GTOMaterials.AmberGoldNanoFusilli; }
    @Override public MaterialRegistryEntry amprosium() { return GTOMaterials.Amprosium; }
    @Override public MaterialRegistryEntry animalCells() { return GTOMaterials.AnimalCells; }
    @Override public MaterialRegistryEntry attunedTengam() { return GTOMaterials.AttunedTengam; }
    @Override public MaterialRegistryEntry b27Supplement() { return GTOMaterials.B27Supplement; }
    @Override public MaterialRegistryEntry bacterialGrowthMedium() { return GTOMaterials.BacterialGrowthMedium; }
    @Override public MaterialRegistryEntry basicFibroblastGrowthFactor() {
        return GTOMaterials.BasicFibroblastGrowthFactor;
    }
    @Override public MaterialRegistryEntry basicMFPC() { return GTOMaterials.BasicMFPC; }
    @Override public MaterialRegistryEntry bifidobacteriumBreve() { return GTOMaterials.BifidobacteriumBreve; }
    @Override public MaterialRegistryEntry brevibacteriumFlavium() { return GTOMaterials.BrevibacteriumFlavium; }
    @Override public MaterialRegistryEntry chargedCaesiumCeriumCobaltIndium() {
        return GTOMaterials.ChargedCaesiumCeriumCobaltIndium;
    }
    @Override public MaterialRegistryEntry cosmicComputingMixture() { return GTOMaterials.CosmicComputingMixture; }
    @Override public MaterialRegistryEntry cosmicSuperconductor() { return GTOMaterials.CosmicSuperconductor; }
    @Override public MaterialRegistryEntry cryolite() { return GTOMaterials.Cryolite; }
    @Override public MaterialRegistryEntry cupriavidusNecator() { return GTOMaterials.CupriavidusNecator; }
    @Override public MaterialRegistryEntry epidermalGrowthFactor() { return GTOMaterials.EpidermalGrowthFactor; }
    @Override public MaterialRegistryEntry eschericiaColi() { return GTOMaterials.EschericiaColi; }
    @Override public MaterialRegistryEntry etchedCarbonNanotube() { return GTOMaterials.EtchedCarbonNanotube; }
    @Override public MaterialRegistryEntry etrium() { return GTOMaterials.Etrium; }
    @Override public MaterialRegistryEntry extremeTemperatureInterfaceStabilizedMFPC() {
        return GTOMaterials.ExtremeTemperatureInterfaceStabilizedMFPC;
    }
    @Override public MaterialRegistryEntry freeAlphaGas() { return GTOMaterials.FreeAlphaGas; }
    @Override public MaterialRegistryEntry gluons() { return GTOMaterials.Gluons; }
    @Override public MaterialRegistryEntry heavyLeptonMixture() { return GTOMaterials.HeavyLeptonMixture; }
    @Override public MaterialRegistryEntry heavyQuarks() { return GTOMaterials.HeavyQuarks; }
    @Override public MaterialRegistryEntry highPressureStaticAdsorptionMFPC() {
        return GTOMaterials.HighPressureStaticAdsorptionMFPC;
    }
    @Override public MaterialRegistryEntry impregnatedAlkaneFilledMFPC() {
        return GTOMaterials.ImpregnatedAlkaneFilledMFPC;
    }
    @Override public MaterialRegistryEntry infuscolium() { return GTOMaterials.Infuscolium; }
    @Override public MaterialRegistryEntry interfaceSupramolecularSelfAssemblyMFPC() {
        return GTOMaterials.InterfaceSupramolecularSelfAssemblyMFPC;
    }
    @Override public MaterialRegistryEntry lightQuarks() { return GTOMaterials.LightQuarks; }
    @Override public MaterialRegistryEntry metallochaperoneProtein() { return GTOMaterials.MetallochaperoneProtein; }
    @Override public MaterialRegistryEntry nanoAluminum() { return GTOMaterials.NanoAluminum; }
    @Override public MaterialRegistryEntry nanoGoldDepositedCarbonNanotube() {
        return GTOMaterials.NanoGoldDepositedCarbonNanotube;
    }
    @Override public MaterialRegistryEntry nanoGoldDepositedCarbonNanotubeModifiedNHSLipoicEsterQDot() {
        return GTOMaterials.NanoGoldDepositedCarbonNanotubeModifiedNHSLipoicEsterQDot;
    }
    @Override public MaterialRegistryEntry nanoScaleRhenium() { return GTOMaterials.NanoScaleRhenium; }
    @Override public MaterialRegistryEntry nanoScaleTungsten() { return GTOMaterials.NanoScaleTungsten; }
    @Override public MaterialRegistryEntry nickel64Source() { return GTOMaterials.Nickel64Source; }
    @Override public MaterialRegistryEntry osmoticPumpProtein() { return GTOMaterials.OsmoticPumpProtein; }
    @Override public MaterialRegistryEntry phantomicElectrolyteBuffer() {
        return GTOMaterials.PhantomicElectrolyteBuffer;
    }
    @Override public MaterialRegistryEntry prasiolite() { return GTOMaterials.Prasiolite; }
    @Override public MaterialRegistryEntry protonPumpATPSynthase() { return GTOMaterials.ProtonPumpATPSynthase; }
    @Override public MaterialRegistryEntry quantanium() { return GTOMaterials.Quantanium; }
    @Override public MaterialRegistryEntry recycleBasicMFPC() { return GTOMaterials.RecycleBasicMFPC; }
    @Override public MaterialRegistryEntry solGelQDInterfaceModifiedMFPC() {
        return GTOMaterials.SolGelQDInterfaceModifiedMFPC;
    }
    @Override public MaterialRegistryEntry sunnarium() { return GTOMaterials.Sunnarium; }
    @Override public MaterialRegistryEntry tritiumNanonetLayer() { return GTOMaterials.TritiumNanonetLayer; }
    @Override public MaterialRegistryEntry unknowWater() { return GTOMaterials.UnknowWater; }
    @Override public MaterialRegistryEntry vibranium() { return GTOMaterials.Vibranium; }
    @Override public MaterialRegistryEntry yeast() { return GTOMaterials.Yeast; }

    @Override public Item aerographene() { return GTOItems.AEROGRAPHENE.asItem(); }
    @Override public Item hassiumSeedCrystal() { return GTOItems.HASSIUM_SEED_CRYSTAL.asItem(); }
    @Override public Item highlyReflectiveMirror() { return GTOItems.HIGHLY_REFLECTIVE_MIRROR.asItem(); }
    @Override public Item nafion() { return GTOItems.NAFION.asItem(); }
    @Override public Item opticalWafer() { return GTOItems.OPTICAL_WAFER.asItem(); }
    @Override public Item photonCarryingWafer() { return GTOItems.PHOTON_CARRYING_WAFER.asItem(); }
    @Override public Item sterilizedPetriDish() { return GTOItems.STERILIZED_PETRI_DISH.asItem(); }
}
