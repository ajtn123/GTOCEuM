// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/data/material/GTMaterialExtend.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core.
// - Split in two. declare() runs at mod construction: it declares GTOCore's four new materials through GTOCEuM Core's
//   registrate and moves GregTech's Neutronium field to Amprosium, so that GregTech's material, recipe and tool code
//   reads Amprosium when it runs later. modify() runs in GregTech Modern's PostMaterialEvent, before GregTech's alloy
//   blast properties are added, and edits GregTech's materials.
// - Materials are MaterialRegistryEntry holders; Material methods are called on their values.
// - setComponents(...) sets the material info's deferred component stacks.
// - setMaterialIconSet(...) sets the material info's icon set.
// - Fluid, dust and ingot properties are added only when the material lacks them, so that GregTech Modern 8's own
//   fluids and properties on those materials stay. GTOCore replaced them; on GregTech 7 they were missing.
// - Plasmas are queued only when the material has none queued.
// - The high-pressure gases are stored without also queueing a GregTech fluid for the same key, which GregTech
//   skipped with a warning.
// - Properties that GregTech Modern 8 refuses to overwrite are removed first, as GTOCore did for Neutron's tool and
//   rotor. Ore properties are added only to materials without one, so GregTech Modern 8's own ores stay.
// - Ore byproducts are replaced with setOreByProducts, which replaces them in GregTech Modern 8.
// - Rhodium-Plated Palladium does not get DISABLE_ALLOY_PROPERTY: GTOCore also removes its blast property, which the
//   flag requires, and without one GregTech adds no alloy blast property anyway.
// - GTToolType.BUZZSAW is GregTech Modern 8's BUZZSAW_LV.
// - The commented-out coins stay out, as in GTOCore.
package dev.gtoceum.core.common.data.material;

import java.util.List;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.data.chemical.material.event.PostMaterialEvent;
import com.gregtechceu.gtceu.api.data.chemical.material.info.MaterialFlag;
import com.gregtechceu.gtceu.api.data.chemical.material.info.MaterialFlags;
import com.gregtechceu.gtceu.api.data.chemical.material.info.MaterialIconSet;
import com.gregtechceu.gtceu.api.data.chemical.material.properties.*;
import com.gregtechceu.gtceu.api.data.chemical.material.stack.DeferredMaterialStack;
import com.gregtechceu.gtceu.api.fluids.FluidBuilder;
import com.gregtechceu.gtceu.api.fluids.FluidState;
import com.gregtechceu.gtceu.api.fluids.store.FluidStorageKey;
import com.gregtechceu.gtceu.api.fluids.store.FluidStorageKeys;
import com.gregtechceu.gtceu.api.item.tool.GTToolType;
import com.gregtechceu.gtceu.api.registry.registrate.entry.MaterialRegistryEntry;
import com.gregtechceu.gtceu.common.data.GTElements;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.GTMedicalConditions;

import dev.gtoceum.core.api.data.material.GTOMaterialFlags;
import dev.gtoceum.core.api.data.material.GTOMaterialIconSet;
import dev.gtoceum.core.common.data.GTOFluidStorageKey;
import dev.gtoceum.core.common.data.GTOMaterials;

import static com.gregtechceu.gtceu.api.data.chemical.material.info.MaterialFlags.*;
import static com.gregtechceu.gtceu.api.data.chemical.material.properties.PropertyKey.*;
import static com.gregtechceu.gtceu.common.data.GTMaterials.*;
import static dev.gtoceum.core.api.data.material.CoreMaterialBuilder.material;
import static dev.gtoceum.core.api.data.material.GTOMaterialFlags.*;
import static dev.gtoceum.core.common.data.GTOMaterials.*;

public final class GTMaterialExtend {

    private GTMaterialExtend() {}

    /** Declares GTOCore's new materials and gives GregTech's Neutronium field to Amprosium. Runs at construction. */
    public static void declare() {
        Neutron = Neutronium;
        Amprosium = material("amprosium", "安普洛", b -> b
                .ingot(6)
                .liquid(new FluidBuilder().temperature(1000))
                .color(16777215)
                .iconSet(GTOMaterialIconSet.AMPROSIUM)
                .appendFlags(GTMaterials.EXT_METAL, MaterialFlags.GENERATE_BOLT_SCREW, MaterialFlags.GENERATE_FRAME,
                        MaterialFlags.GENERATE_GEAR, MaterialFlags.GENERATE_LONG_ROD, GTOMaterialFlags.GENERATE_COIN)
                .element(GTElements.Nq2)
                .toolStats(ToolProperty.Builder.of(160.0F, 80.0F, 65535, 6).attackSpeed(0.5F).enchantability(33)
                        .magnetic().build())
                .rotorStats(400, 250, 12.0F, 655360)
                .fluidPipeProperties(100000, 5000, true, true, true, true)
                .radioactiveHazard(10.0F)
                .formula("Ap", false));
        Neutronium = Amprosium;

        PlatinumMetal = material("platinum_metal", "铂金属", b -> b
                .dust()
                .color(0xfff4ba).secondaryColor(0x8d8d71)
                .iconSet(MaterialIconSet.LIGNITE)
                .components(Platinum, 1)
                .flags(DISABLE_DECOMPOSITION));

        PalladiumMetal = material("palladium_metal", "钯金属", b -> b
                .dust()
                .color(0xbd92b5).secondaryColor(0x535b14)
                .iconSet(MaterialIconSet.LIGNITE)
                .components(Palladium, 1)
                .flags(DISABLE_DECOMPOSITION));

        NaquadahOxideMixture = material("naquadah_oxide_mixture", "氧化硅岩混合物", b -> b
                .dust()
                .color(0x000A1B)
                .iconSet(MaterialIconSet.LIGNITE));
    }

    /** GTOCore's edits to GregTech's materials. Runs in PostMaterialEvent. */
    public static void modify(PostMaterialEvent event) {
        Neutron.value().setMaterialARGB(0x10102);
        replace(Neutron, BLAST, new BlastProperty(17690));
        replace(Neutron, TOOL, ToolProperty.Builder.of(800.0F, 800.0F, 6553500, 6).attackSpeed(10F)
                .enchantability(180).unbreakable().magnetic().build());
        replace(Neutron, ROTOR, new RotorProperty(10000, 50, 24.0F, 10485760));
        flags(Neutron, GENERATE_COIN);
        Neutron.getMaterialInfo().setIconSet(GTOMaterialIconSet.NEUTRONIUM);

        RutheniumTriniumAmericiumNeutronate.value().setFormula("RuKe2AmAp2O8");

        WroughtIron.getMaterialInfo().setIconSet(GTOMaterialIconSet.WROUGHT_IRON);
        components(Cooperite, PlatinumMetal, 3, Nickel, 1, Sulfur, 1, PalladiumMetal, 1);
        components(RutheniumTriniumAmericiumNeutronate, Ruthenium, 1, Trinium, 2, Americium, 1, Amprosium, 2,
                Oxygen, 8);
        flags(Clay, GENERATE_SMALL_DUST);
        flags(Brick, GENERATE_SMALL_DUST);
        flags(SodiumHydroxide, GENERATE_TINY_DUST);
        flags(PotassiumDichromate, GENERATE_TINY_DUST);
        flags(RareEarth, GENERATE_SMALL_DUST);
        flags(AntimonyTrioxide, GENERATE_TINY_DUST);
        flags(Ash, GENERATE_SMALL_DUST, GENERATE_TINY_DUST);
        flags(DarkAsh, GENERATE_TINY_DUST);
        flags(Bone, GENERATE_TINY_DUST);
        flags(NaquadriaSulfate, GENERATE_TINY_DUST);
        flags(InertMetalMixture, GENERATE_TINY_DUST);
        flags(RarestMetalMixture, GENERATE_TINY_DUST);
        flags(Meat, GENERATE_TINY_DUST);
        flags(Obsidian, GENERATE_TINY_DUST);
        flags(Stone, GENERATE_SMALL_DUST);
        flags(Silicon, GENERATE_CRYSTAL_SEED);
        flags(EnderPearl, GENERATE_CRYSTAL_SEED);
        flags(Diamond, GENERATE_ARTIFICIAL_GEM);
        flags(Sapphire, GENERATE_ARTIFICIAL_GEM);
        flags(Ruby, GENERATE_ARTIFICIAL_GEM);
        flags(Emerald, GENERATE_ARTIFICIAL_GEM);
        flags(YttriumBariumCuprate, DISABLE_ALLOY_PROPERTY);
        flags(Polybenzimidazole, GENERATE_ION_MEMBRANE);
        flags(IncoloyMA956, GENERATE_GEAR);
        // Steam bath, ore washer and separator recipes use these rubber forms.
        flags(Rubber, GENERATE_BOLT_SCREW, GENERATE_GEAR);
        Kanthal.getPropertyOrThrow(BLAST).setEUtOverride(GTValues.VA[GTValues.MV]);
        replace(Netherite, BLAST, new BlastProperty(1748, BlastProperty.GasTier.MID, 480, 1340, 120, 120));
        liquid(Strontium);
        liquid(Barium);
        liquid(Cadmium);
        replace(Iron, TOOL, ToolProperty.Builder.of(2.0F, 2.0F, 256, 2, GTToolType.MINING_HAMMER, GTToolType.SPADE,
                GTToolType.SAW, GTToolType.HARD_HAMMER, GTToolType.WRENCH, GTToolType.FILE, GTToolType.CROWBAR,
                GTToolType.SCREWDRIVER, GTToolType.WIRE_CUTTER, GTToolType.SCYTHE, GTToolType.BUTCHERY_KNIFE,
                GTToolType.DRILL_LV, GTToolType.DRILL_MV, GTToolType.DRILL_HV, GTToolType.DRILL_EV,
                GTToolType.DRILL_IV, GTToolType.CHAINSAW_LV, GTToolType.WRENCH_LV, GTToolType.WRENCH_HV,
                GTToolType.WRENCH_IV, GTToolType.BUZZSAW_LV, GTToolType.SCREWDRIVER_LV, GTToolType.WIRE_CUTTER_LV,
                GTToolType.WIRE_CUTTER_HV, GTToolType.WIRE_CUTTER_IV).enchantability(14)
                .addTypes(GTToolType.MORTAR).build());
        replace(Platinum, BLAST, new BlastProperty(1810, BlastProperty.GasTier.MID, 480, 820, 120, 110));
        flags(Graphene, GENERATE_ION_MEMBRANE);
        flags(RedAlloy, GENERATE_SPRING_SMALL);
        flags(Lead, GENERATE_ZIRCONIUM_CARBIDE_TARGET);
        flags(Bismuth, GENERATE_ZIRCONIUM_CARBIDE_TARGET);
        flags(Thorium, GENERATE_BREEDER_ROD);
        flags(Protactinium, GENERATE_BERYLLIUM_TARGET, GENERATE_BREEDER_ROD);
        for (var actinide : List.of(Uranium238, Uranium235, Neptunium, Plutonium239, Plutonium241, Americium, Curium,
                Berkelium)) {
            flags(actinide, GENERATE_STAINLESS_STEEL_TARGET, GENERATE_BERYLLIUM_TARGET,
                    GENERATE_ZIRCONIUM_CARBIDE_TARGET, GENERATE_BREEDER_ROD);
        }
        flags(Californium, GENERATE_BERYLLIUM_TARGET);
        flags(Einsteinium, GENERATE_BERYLLIUM_TARGET);
        for (var catalyst : List.of(PhosphorusPentoxide, Iodine, Magnesium, Hafnium, Bismuth, Tin, Rhenium, Zinc,
                Nickel, Copper, OsmiumTetroxide, Ferrosilite, Silver, Platinum, Palladium)) {
            flags(catalyst, GENERATE_CATALYST);
        }
        RhodiumPlatedPalladium.removeProperty(BLAST);
        flags(Brass, GENERATE_CATALYST);
        flags(HastelloyC276, GENERATE_ROTOR);
        flags(Steel, GENERATE_COMPONENT);
        flags(Aluminium, GENERATE_COMPONENT);
        flags(StainlessSteel, GENERATE_COMPONENT, GENERATE_TARGET_BASE);
        flags(Titanium, GENERATE_COMPONENT);
        flags(TungstenSteel, GENERATE_COMPONENT);
        flags(HSSS, GENERATE_COMPONENT);
        flags(Osmiridium, GENERATE_COMPONENT);
        flags(Tritanium, GENERATE_COMPONENT, GENERATE_ROTOR);
        flags(Monazite, DISABLE_DECOMPOSITION);
        flags(Bastnasite, DISABLE_DECOMPOSITION);
        flags(Beryllium, GENERATE_TARGET_BASE);
        components(PotassiumSulfate, Potassium, 2, Sulfur, 1, Oxygen, 4);
        components(AmmoniumChloride, Nitrogen, 1, Hydrogen, 4, Chlorine, 1);
        flags(Duranium, GENERATE_FRAME);
        flags(Naquadria, GENERATE_FRAME);
        flags(Trinium, GENERATE_FRAME);
        flags(Copper, GENERATE_SMALL_GEAR);
        Europium.getPropertyOrThrow(BLAST).setBlastTemperature(9602);
        // Neutronium is Amprosium from here on, as in GTOCore.
        replace(Neutronium, BLAST, new BlastProperty(11210));
        flags(Neutronium, GENERATE_ROTOR, GENERATE_SPRING, GENERATE_GEAR, GENERATE_SMALL_GEAR, GENERATE_SPRING_SMALL);
        replace(Neutronium, WIRE, new WireProperties((int) GTValues.V[GTValues.UIV], 2, 64));
        replace(Mendelevium, WIRE, new WireProperties((int) GTValues.V[GTValues.UHV], 4, 16));
        liquid(RutheniumTetroxide);
        flags(RutheniumTetroxide, DISABLE_MATERIAL_RECIPES);
        dust(Actinium);
        liquid(Actinium);
        dust(Selenium);
        flags(Aluminium, GENERATE_ROTOR);
        flags(Neutronium, GENERATE_NANITES);
        ingot(Carbon);
        flags(Carbon, GENERATE_FIBER, IS_CARBON_FIBER);
        for (var fiber : List.of(Quartzite, TitaniumCarbide, Titanium, TungstenCarbide, Tantalum, Copper, Tungsten,
                Aluminium, BorosilicateGlass)) {
            flags(fiber, GENERATE_FIBER);
        }
        flags(RadAway, DISABLE_DECOMPOSITION);
        flags(Platinum, GENERATE_SPRING);
        flags(Polytetrafluoroethylene, GENERATE_ION_MEMBRANE);
        flags(Chromium, GENERATE_GEAR);
        flags(Naquadah, GENERATE_NANITES, GENERATE_FRAME);
        flags(NaquadahAlloy, GENERATE_FINE_WIRE);
        flags(RutheniumTriniumAmericiumNeutronate, GENERATE_FINE_WIRE);
        flags(TitaniumTungstenCarbide, GENERATE_GEAR);
        flags(Europium, GENERATE_SPRING_SMALL);
        ingot(Germanium);
        flags(Germanium, GENERATE_PLATE);
        replace(Germanium, BLAST,
                new BlastProperty(3800, BlastProperty.GasTier.MID, GTValues.VA[GTValues.HV], 700, 120, 140));
        liquid(Sodium);
        ingot(Seaborgium);
        liquid(Seaborgium);
        flags(Seaborgium, GENERATE_PLATE);
        ingot(Dubnium);
        liquid(Dubnium);
        flags(Dubnium, GENERATE_FINE_WIRE);
        ingot(Rhenium);
        flags(Rhenium, GENERATE_PLATE);
        replace(Rhenium, BLAST,
                new BlastProperty(7400, BlastProperty.GasTier.MID, GTValues.VA[GTValues.EV], 900, 480, 240));
        liquid(Calcium);
        ingot(Calcium);
        for (var dustAndLiquid : List.of(Praseodymium, Gadolinium, Terbium, Dysprosium, Holmium, Erbium, Thulium,
                Ytterbium, Scandium)) {
            liquid(dustAndLiquid);
            dust(dustAndLiquid);
        }
        flags(NaquadahEnriched, GENERATE_FRAME);
        flags(NickelZincFerrite, GENERATE_FOIL);
        flags(Lead, GENERATE_FOIL);
        liquid(Promethium);
        dust(Promethium);
        ingot(Polonium);
        liquid(Polonium);
        replace(Polonium, BLAST,
                new BlastProperty(3700, BlastProperty.GasTier.MID, GTValues.VA[GTValues.IV], 400, 120, 160));
        ingot(Hafnium);
        liquid(Hafnium);
        replace(Hafnium, BLAST,
                new BlastProperty(6800, BlastProperty.GasTier.MID, GTValues.VA[GTValues.HV], 1100, 480, 180));
        liquid(EnderEye);
        liquid(EnderPearl);
        dust(Protactinium);
        liquid(Protactinium);
        dust(Neptunium);
        liquid(Neptunium);
        for (var ingotAndLiquid : List.of(Curium, Berkelium, Einsteinium, Californium, Fermium, Mendelevium, Oganesson,
                Flerovium, Nobelium, Lawrencium, Hassium)) {
            ingot(ingotAndLiquid);
            liquid(ingotAndLiquid);
        }
        flags(Oganesson, GENERATE_PLATE);
        flags(Hassium, GENERATE_PLATE);
        dust(Rubidium);
        liquid(Rubidium);
        ingot(Technetium);
        replace(Technetium, BLAST,
                new BlastProperty(5600, BlastProperty.GasTier.MID, GTValues.VA[GTValues.HV], 800, 120, 240));
        flags(Technetium, GENERATE_PLATE);
        dust(Francium);
        dust(Strontium);
        dust(Zirconium);
        dust(Radium);
        liquid(Radium);
        dust(Tellurium);
        liquid(Tellurium);
        dust(Rutherfordium);
        ingot(Astatine);
        liquid(Astatine);
        ingot(Bohrium);
        liquid(Bohrium);
        dust(Thallium);
        liquid(Thallium);
        dust(Meitnerium);
        liquid(Meitnerium);
        for (var ingotAndLiquid : List.of(Roentgenium, Copernicium, Nihonium, Moscovium, Livermorium, Tennessine)) {
            ingot(ingotAndLiquid);
            liquid(ingotAndLiquid);
        }
        flags(ReinforcedEpoxyResin, GENERATE_ROD);
        // The molecular branch's hollow casing consumes four apatite rods.
        flags(Apatite, GENERATE_ROD);
        liquid(Phosphorus);
        ore(Tellurium, new OreProperty());
        ore(Rubidium, new OreProperty());
        Rubidium.getPropertyOrThrow(ORE).setOreByProducts(Caesium, Potassium, Sodium);
        ore(Titanium, new OreProperty());
        Titanium.getPropertyOrThrow(ORE).setOreByProducts(Aluminium, Iron);
        ore(Tungsten, new OreProperty());
        Tungsten.getPropertyOrThrow(ORE).setOreByProducts(Lithium, Calcium);
        ore(Indium, new OreProperty());
        Indium.getPropertyOrThrow(ORE).setOreByProducts(Aluminium, Zinc);
        ore(Borax, new OreProperty(2, 1, false));
        Borax.getPropertyOrThrow(ORE).setOreByProducts(Lithium, Boron);
        ore(NaquadahEnriched, new OreProperty());
        NaquadahEnriched.getPropertyOrThrow(ORE).setOreByProducts(Naquadah, Sulfur);
        Naquadah.getPropertyOrThrow(ORE).setOreByProducts(NaquadahOxideMixture);
        Palladium.getPropertyOrThrow(ORE).setOreByProducts(PalladiumMetal);
        Cooperite.getPropertyOrThrow(ORE).setOreByProducts(Nickel, Nickel, Cobalt, PalladiumMetal);
        Nickel.getPropertyOrThrow(ORE).setOreByProducts(Cobalt, Iron, PlatinumMetal);
        liquid(EchoShard);
        ingot(Graphite);
        flags(VanadiumSteel, GENERATE_FRAME);
        ingot(Lutetium);
        flags(Carbon, GENERATE_NANITES);
        flags(Iron, GENERATE_NANITES);
        flags(Glowstone, GENERATE_NANITES);
        flags(Copper, GENERATE_NANITES, GENERATE_COIN); // coin t0 铜币
        flags(Cupronickel, GENERATE_COIN); // coin t1 白铜币
        flags(Silver, GENERATE_NANITES, GENERATE_COIN); // coin t2 银币
        flags(Gold, GENERATE_NANITES, GENERATE_COIN); // coin t3 金币
        flags(Osmium, GENERATE_NANITES, GENERATE_COIN, GENERATE_FRAME); // coin t4锇币
        flags(Naquadah, GENERATE_COIN); // coin t5 硅岩币
        flags(Iridium, GENERATE_NANITES);
        flags(Rhenium, GENERATE_NANITES);
        for (var milled : List.of(Nickel, Platinum, Almandine, Grossular, Pyrope, Spessartine, Chalcopyrite,
                Pentlandite, Sphalerite, Monazite, Redstone)) {
            flags(milled, GENERATE_MILLED);
        }
        flags(NiobiumTitanium, GENERATE_FRAME);
        flags(RhodiumPlatedPalladium, GENERATE_FRAME);
        flags(TitaniumCarbide, GENERATE_FRAME);
        flags(NaquadahEnriched, GENERATE_MILLED);
        flags(Titanium, GENERATE_FINE_WIRE);
        flags(TantalumCarbide, GENERATE_MXene);
        flags(TungstenCarbide, GENERATE_MXene);
        flags(NiobiumNitride, GENERATE_MXene);
        for (var bathed : List.of(BlueSteel, BlackSteel, RedSteel, Silicon, Kanthal)) {
            flags(bathed, CAN_BE_COOLED_DOWN_BY_BATHING);
        }
        for (var nano : List.of(Rhenium, Molybdenum, Tungsten, Niobium, Zirconium, Aluminium)) {
            flags(nano, HAS_NANOSCALE_FORM);
        }
        plasma(Titanium);
        liquid(Boron);
        plasma(Boron);
        liquid(Sulfur);
        plasma(Sulfur);
        for (var plasma : List.of(Calcium, Zinc, Niobium, Lead, Silver, Thorium, Xenon, Neon)) {
            plasma(plasma);
        }

        highPressureGas(Oxygen, HighPressureOxygen);
        highPressureGas(Hydrogen, HighPressureHydrogen);
        highPressureGas(Nitrogen, HighPressureNitrogen);
        highPressureGas(Steam, HighPressureSteam);
        highPressureGas(Helium, HighPressureHelium);
        highPressureGas(Neon, HighPressureNeon);
        highPressureGas(Argon, HighPressureArgon);
        highPressureGas(Krypton, HighPressureKrypton);

        for (var carcinogen : List.of(Americium, Naquadah, Dubnium, Praseodymium, Promethium, Protactinium,
                Neptunium, Curium, Berkelium, Einsteinium, Californium, Fermium, Mendelevium, Rubidium)) {
            carcinogen(carcinogen, HazardProperty.HazardTrigger.ANY, 1);
        }
        for (var carcinogen : List.of(NaquadahEnriched, Seaborgium, Oganesson, Flerovium, Nobelium, Lawrencium,
                Hassium, Meitnerium, Roentgenium, Copernicium, Nihonium, Moscovium, Livermorium, Tennessine)) {
            carcinogen(carcinogen, HazardProperty.HazardTrigger.ANY, 2);
        }
        carcinogen(Polonium, HazardProperty.HazardTrigger.ANY, 4);
        carcinogen(Thallium, HazardProperty.HazardTrigger.INHALATION, 2);
    }

    private static void flags(MaterialRegistryEntry material, MaterialFlag... flags) {
        material.value().addFlags(flags);
    }

    /** Replaces a material's components; the arguments alternate between materials and amounts. */
    private static void components(MaterialRegistryEntry material, Object... components) {
        var stacks = new DeferredMaterialStack[components.length / 2];
        for (int i = 0; i < components.length; i += 2) {
            var component = (MaterialRegistryEntry) components[i];
            stacks[i / 2] = new DeferredMaterialStack(component::value, ((Number) components[i + 1]).longValue());
        }
        material.getMaterialInfo().setComponents(List.of(stacks));
    }

    private static void liquid(MaterialRegistryEntry material) {
        if (!material.hasProperty(FLUID)) {
            material.setProperty(FLUID, new FluidProperty(FluidStorageKeys.LIQUID, new FluidBuilder()));
        }
    }

    private static void dust(MaterialRegistryEntry material) {
        if (!material.hasProperty(DUST)) material.setProperty(DUST, new DustProperty());
    }

    private static void ingot(MaterialRegistryEntry material) {
        if (!material.hasProperty(INGOT)) material.setProperty(INGOT, new IngotProperty());
    }

    private static void plasma(MaterialRegistryEntry material) {
        queue(material, FluidStorageKeys.PLASMA, new FluidBuilder().state(FluidState.PLASMA));
    }

    private static void queue(MaterialRegistryEntry material, FluidStorageKey key, FluidBuilder builder) {
        FluidProperty fluid = material.getPropertyOrThrow(FLUID);
        if (fluid.getQueuedBuilder(key) == null) {
            fluid.enqueueRegistration(key, builder);
        }
    }

    private static void highPressureGas(MaterialRegistryEntry material, MaterialRegistryEntry highPressure) {
        material.getPropertyOrThrow(FLUID).store(GTOFluidStorageKey.HIGH_PRESSURE_GAS, highPressure::getFluid, null);
    }

    /** Sets a property, replacing the material's own. */
    private static <T extends IMaterialProperty> void replace(MaterialRegistryEntry material, PropertyKey<T> key,
                                                              T property) {
        if (material.hasProperty(key)) material.removeProperty(key);
        material.setProperty(key, property);
    }

    /** Gives a material an ore, unless GregTech Modern 8 already gives it one. */
    private static void ore(MaterialRegistryEntry material, OreProperty ore) {
        if (!material.hasProperty(ORE)) material.setProperty(ORE, ore);
    }

    private static void carcinogen(MaterialRegistryEntry material, HazardProperty.HazardTrigger trigger,
                                   float progression) {
        replace(material, HAZARD, new HazardProperty(trigger, GTMedicalConditions.CARCINOGEN, progression, true));
    }
}
