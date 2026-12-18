// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/api/data/tag/GTOTagPrefix.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core. Prefixes are registered through GTOCEuM Core's registrate.
// - Item durability (maxDamage) and the MXene/MBorene name are set through the item constructor, which GregTech
//   Modern 8's tag prefix builder offers in their place.
// - Tooltip lines use plain translatable components in place of GTOLib's Tips formatting; their colours are in the
//   language files.
// - Planetary stone prefixes live in PlanetaryOres. Other modded stones are deferred.
// - init() also registers an Overworld layer over stone and deepslate for the elemental crystal dikes.
// - MaterialHalos supplies the radioactive effect for sources, excited targets and active breeder rods.
// - init()'s changes to GregTech's tiny dust, small dust and hot ingot conditions are in modifyGregTechPrefixes(),
//   which runs in GregTech Modern's PostMaterialEvent, once GregTech's prefixes are registered. needSmall() counts
//   GregTech Modern 8's property keys, as MaterialProperties does not expose its map; GTOLib's keys do not exist here.
package dev.gtoceum.core.api.data.tag;

import java.util.regex.Pattern;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.data.chemical.material.Material;
import com.gregtechceu.gtceu.api.data.chemical.material.event.PostMaterialEvent;
import com.gregtechceu.gtceu.api.data.chemical.material.info.MaterialFlag;
import com.gregtechceu.gtceu.api.data.chemical.material.info.MaterialFlags;
import com.gregtechceu.gtceu.api.data.chemical.material.info.MaterialIconType;
import com.gregtechceu.gtceu.api.data.chemical.material.properties.PropertyKey;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.item.TagPrefixItem;
import com.gregtechceu.gtceu.api.registry.registrate.entry.TagPrefixEntry;
import com.gregtechceu.gtceu.api.data.worldgen.SimpleWorldGenLayer;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import dev.gtoceum.core.GtoceumCore;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.templatesystem.TagMatchTest;
import java.util.Set;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.BlockTags;

import dev.gtoceum.core.api.data.material.GTOMaterialFlags;
import dev.gtoceum.core.api.electrochemistry.IonMembrane;
import dev.gtoceum.core.common.machine.multiblock.part.ConnectingRodHatch;
import dev.gtoceum.core.api.space.PlanetaryOres;

import static com.gregtechceu.gtceu.api.data.chemical.material.info.MaterialFlags.NO_SMASHING;
import static dev.gtoceum.core.CoreRegistration.REGISTRATE;

public final class GTOTagPrefix {
    private static final Pattern BORON_FORMULA = Pattern.compile("^[A-Za-z0-9]+B[0-9]*$");

    private static final MaterialIconType NANITES_ICON = new MaterialIconType("nanites");
    private static final MaterialIconType BERYLLIUM_TARGET_ICON = new MaterialIconType("beryllium_target");
    private static final MaterialIconType STAINLESS_STEEL_TARGET_ICON = new MaterialIconType("stainless_steel_target");
    private static final MaterialIconType ZIRCONIUM_CARBIDE_TARGET_ICON = new MaterialIconType("zirconium_carbide_target");
    private static final MaterialIconType BREEDER_ROD_ICON = new MaterialIconType("breeder_rod");
    private static final MaterialIconType ION_MEMBRANE_ICON = new MaterialIconType("membrane_electrode");

    public static final TagPrefixEntry CONNECTING_ROD = REGISTRATE.tagPrefix("connecting_rod")
            .idPattern("%s_connecting_rod").defaultTagPath("connecting_rods/%s").unformattedTagPath("connecting_rods")
            .materialAmount(GTValues.M * 3).materialIconType(MaterialIconType.rodLong)
            .unificationEnabled(true).generateItem(true).enableRecycling()
            .generationCondition(material -> ConnectingRodHatch.grade(material) > 0)
            .itemConstructor((properties, prefix, material) -> new TagPrefixItem(
                    properties.durability(ConnectingRodHatch.durability(material)), prefix, material))
            .register();

    public static final TagPrefixEntry ION_MEMBRANE = REGISTRATE.tagPrefix("ion_membrane")
            .idPattern("%s_ion_membrane").defaultTagPath("ion_membranes/%s").unformattedTagPath("ion_membranes")
            .materialAmount(GTValues.M).materialIconType(ION_MEMBRANE_ICON).unificationEnabled(true).generateItem(true)
            .itemConstructor((properties, prefix, material) -> new TagPrefixItem(properties.durability(
                    IonMembrane.maxDamage(material)), prefix, material) {
                @Override
                public Component getDescription() {
                    String key = switch (IonMembrane.of(material).type()) {
                        case PROTON -> "tag_prefix.gtoceum_core.proton_membrane";
                        case CATION -> "tag_prefix.gtoceum_core.cation_membrane";
                        case ANION -> "tag_prefix.gtoceum_core.anion_membrane";
                    };
                    return Component.translatable(key, material.getLocalizedName());
                }
            })
            .tooltip((mat, list) -> {
                var membrane = IonMembrane.of(mat);
                list.add(Component.translatable("gtoceum_core.membrane.recipe.duration_multiplier", membrane.durationMultiplier()));
                list.add(Component.translatable("gtoceum_core.membrane.recipe.energy_multiplier", membrane.euMultiplier()));
            })
            .generationCondition(mat -> mat.hasFlag(GTOMaterialFlags.GENERATE_ION_MEMBRANE))
            .register();

    public static final TagPrefixEntry CATALYST = REGISTRATE.tagPrefix("catalyst")
            .tooltip((mat, list) -> {
                list.add(Component.translatable("gtoceum_core.tooltip.item.catalyst.1"));
                list.add(Component.translatable("gtoceum_core.tooltip.item.catalyst.2"));
                list.add(Component.translatable("gtoceum_core.tooltip.item.catalyst.3"));
            })
            .idPattern("%s_catalyst").defaultTagPath("catalyst/%s").unformattedTagPath("catalyst")
            .materialAmount(GTValues.M).materialIconType(new MaterialIconType("catalyst")).unificationEnabled(true)
            .generateItem(true).itemConstructor(durability(10000))
            .generationCondition(mat -> mat.hasFlag(GTOMaterialFlags.GENERATE_CATALYST)).register();

    public static final TagPrefixEntry NANITES = REGISTRATE.tagPrefix("nanites")
            .idPattern("%s_nanites").defaultTagPath("nanites/%s").unformattedTagPath("nanites")
            .materialAmount(GTValues.M).materialIconType(NANITES_ICON).unificationEnabled(true).generateItem(true)
            .generationCondition(mat -> mat.hasFlag(GTOMaterialFlags.GENERATE_NANITES)).register();

    public static final TagPrefixEntry CONTAMINABLE_NANITES = REGISTRATE.tagPrefix("contaminable_nanites")
            .idPattern("contaminable_%s_nanites").defaultTagPath("contaminable_nanites/%s")
            .unformattedTagPath("contaminable_nanites").materialAmount(GTValues.M).materialIconType(NANITES_ICON)
            .unificationEnabled(true).generateItem(true)
            .generationCondition(mat -> mat.hasFlag(GTOMaterialFlags.GENERATE_NANITES)).register();

    public static final TagPrefixEntry MILLED = REGISTRATE.tagPrefix("milled")
            .idPattern("milled_%s").defaultTagPath("milleds/%s").unformattedTagPath("milleds")
            .materialAmount(GTValues.M).materialIconType(new MaterialIconType("milled")).unificationEnabled(true)
            .generateItem(true).generationCondition(mat -> mat.hasFlag(GTOMaterialFlags.GENERATE_MILLED)).register();

    public static final TagPrefixEntry CURVED_PLATE = REGISTRATE.tagPrefix("curved_plate")
            .idPattern("curved_%s_plate").defaultTagPath("curved_plates/%s").unformattedTagPath("curved_plates")
            .materialAmount(GTValues.M).materialIconType(new MaterialIconType("curved_plate"))
            .unificationEnabled(true).generateItem(true).enableRecycling()
            .generationCondition(mat -> mat.hasFlag(GTOMaterialFlags.GENERATE_CURVED_PLATE) ||
                    mat.hasFlag(MaterialFlags.GENERATE_ROTOR) ||
                    ((mat.hasProperty(PropertyKey.FLUID_PIPE) || mat.hasProperty(PropertyKey.ITEM_PIPE)) &&
                            !mat.hasFlag(NO_SMASHING) && mat.getMass() < 240 && mat.getBlastTemperature() < 3600))
            .register();

    public static final TagPrefixEntry MOTOR_ENCLOSURE = component("motor_enclosure", "motor_enclosures",
            GTValues.M << 1);
    public static final TagPrefixEntry PUMP_BARREL = component("pump_barrel", "pump_barrels", GTValues.M * 5 / 2);
    public static final TagPrefixEntry PISTON_HOUSING = component("piston_housing", "piston_housings",
            GTValues.M * 3);
    public static final TagPrefixEntry EMITTER_BASES = component("emitter_base", "emitter_bases", GTValues.M << 2);
    public static final TagPrefixEntry SENSOR_CASING = component("sensor_casing", "sensor_casings",
            GTValues.M * 9 / 2);
    public static final TagPrefixEntry FIELD_GENERATOR_CASING = component("field_generator_casing",
            "field_generator_casing", GTValues.M << 3);

    public static final TagPrefixEntry ROUGH_BLANK = REGISTRATE.tagPrefix("rough_blank")
            .idPattern("%s_rough_blank").defaultTagPath("rough_blank/%s").unformattedTagPath("rough_blank")
            .materialAmount(GTValues.M * 9).materialIconType(MaterialIconType.rawOreBlock)
            .miningToolTag(BlockTags.MINEABLE_WITH_PICKAXE).unificationEnabled(true).generateBlock(true)
            .generationCondition(mat -> mat.hasFlag(GTOMaterialFlags.GENERATE_CERAMIC) ||
                    mat.hasFlag(GTOMaterialFlags.COMPOSITE_MATERIAL))
            .register();

    public static final TagPrefixEntry BRICK = REGISTRATE.tagPrefix("brick")
            .idPattern("%s_brick").defaultTagPath("brick/%s").unformattedTagPath("brick").materialAmount(GTValues.M)
            .materialIconType(MaterialIconType.ingot).unificationEnabled(true).generateItem(true).enableRecycling()
            .generationCondition(mat -> mat.hasFlag(GTOMaterialFlags.GENERATE_CERAMIC)).register();

    public static final TagPrefixEntry FLAKES = REGISTRATE.tagPrefix("flake")
            .idPattern("%s_flake").defaultTagPath("flake/%s").unformattedTagPath("flake").materialAmount(GTValues.M / 4)
            .materialIconType(new MaterialIconType("flake")).unificationEnabled(true).generateItem(true)
            .generationCondition(mat -> mat.hasFlag(GTOMaterialFlags.GENERATE_CERAMIC)).register();

    public static final TagPrefixEntry ARTIFICIAL_GEM = REGISTRATE.tagPrefix("artificial_gem")
            .idPattern("artificial_%s_gem").defaultTagPath("artificial_gem/%s").unformattedTagPath("artificial_gem")
            .materialAmount(GTValues.M << 2).materialIconType(new MaterialIconType("artificial_gem"))
            .unificationEnabled(true).generateItem(true).enableRecycling()
            .tooltip((m, l) -> l.add(Component.translatable("gtoceum_core.tooltip.artificial_gem")))
            .generationCondition(mat -> mat.hasFlag(GTOMaterialFlags.GENERATE_ARTIFICIAL_GEM)).register();

    public static final TagPrefixEntry COIN = REGISTRATE.tagPrefix("coin")
            .idPattern("%s_coin").defaultTagPath("coin/%s").unformattedTagPath("coin").materialAmount(GTValues.M * 32)
            .materialIconType(new MaterialIconType("coin")).unificationEnabled(true).generateItem(true)
            .generationCondition(mat -> mat.hasFlag(GTOMaterialFlags.GENERATE_COIN)).register();

    public static final TagPrefixEntry CRYSTAL_SEED = REGISTRATE.tagPrefix("crystal_seed")
            .idPattern("%s_crystal_seed").defaultTagPath("crystal_seed/%s").unformattedTagPath("crystal_seed")
            .materialAmount(GTValues.M / 8).materialIconType(new MaterialIconType("crystal_seed"))
            .unificationEnabled(true).generateItem(true)
            .generationCondition(mat -> mat.hasFlag(GTOMaterialFlags.GENERATE_CRYSTAL_SEED)).register();

    public static final TagPrefixEntry SUPERCONDUCTOR_BASE = REGISTRATE.tagPrefix("superconductor_base")
            .idPattern("%s_superconductor_base").defaultTagPath("superconductor_base/%s")
            .unformattedTagPath("superconductor_base").materialAmount(GTValues.M / 2)
            .materialIconType(new MaterialIconType("superconductor_base")).unificationEnabled(true).generateItem(true)
            .generationCondition(mat -> {
                var property = mat.getProperty(PropertyKey.WIRE);
                return property != null && property.isSuperconductor() &&
                        property.getVoltage() < GTValues.VA[GTValues.MAX];
            })
            .register();

    public static final TagPrefixEntry PARTICLE_SOURCE = REGISTRATE.tagPrefix("particle_source")
            .idPattern("%s_particle_source").defaultTagPath("particle_source/%s").unformattedTagPath("particle_source")
            .materialAmount(GTValues.M * 2).materialIconType(new MaterialIconType("particle_source"))
            .unificationEnabled(true).generateItem(true)
            .generationCondition(mat -> mat.hasFlag(GTOMaterialFlags.GENERATE_PARTICLE_SOURCE)).register();

    public static final TagPrefixEntry TARGET_BASE = REGISTRATE.tagPrefix("target_base")
            .idPattern("%s_target_base").defaultTagPath("target_base/%s").unformattedTagPath("target_base")
            .materialAmount(GTValues.M * 2).materialIconType(new MaterialIconType("target_base"))
            .unificationEnabled(true).generateItem(true)
            .generationCondition(mat -> mat.hasFlag(GTOMaterialFlags.GENERATE_TARGET_BASE)).register();

    public static final TagPrefixEntry BERYLLIUM_TARGET = target("beryllium_target", BERYLLIUM_TARGET_ICON,
            GTOMaterialFlags.GENERATE_BERYLLIUM_TARGET);
    public static final TagPrefixEntry STAINLESS_STEEL_TARGET = target("stainless_steel_target",
            STAINLESS_STEEL_TARGET_ICON, GTOMaterialFlags.GENERATE_STAINLESS_STEEL_TARGET);
    public static final TagPrefixEntry ZIRCONIUM_CARBIDE_TARGET = target("zirconium_carbide_target",
            ZIRCONIUM_CARBIDE_TARGET_ICON, GTOMaterialFlags.GENERATE_ZIRCONIUM_CARBIDE_TARGET);
    public static final TagPrefixEntry EXCITED_BERYLLIUM_TARGET = target("excited_beryllium_target",
            BERYLLIUM_TARGET_ICON, GTOMaterialFlags.GENERATE_BERYLLIUM_TARGET);
    public static final TagPrefixEntry EXCITED_STAINLESS_STEEL_TARGET = target("excited_stainless_steel_target",
            STAINLESS_STEEL_TARGET_ICON, GTOMaterialFlags.GENERATE_STAINLESS_STEEL_TARGET);
    public static final TagPrefixEntry EXCITED_ZIRCONIUM_CARBIDE_TARGET = target("excited_zirconium_carbide_target",
            ZIRCONIUM_CARBIDE_TARGET_ICON, GTOMaterialFlags.GENERATE_ZIRCONIUM_CARBIDE_TARGET);
    public static final TagPrefixEntry BREEDER_ROD = target("breeder_rod", BREEDER_ROD_ICON,
            GTOMaterialFlags.GENERATE_BREEDER_ROD);
    public static final TagPrefixEntry DEPLETED_BREEDER_ROD = target("depleted_breeder_rod", BREEDER_ROD_ICON,
            GTOMaterialFlags.GENERATE_BREEDER_ROD);

    public static final TagPrefixEntry MXENE = REGISTRATE.tagPrefix("mxene")
            .idPattern("%s_mxene").defaultTagPath("mxenes/%s").unformattedTagPath("mxenes").materialAmount(GTValues.M)
            .materialIconType(new MaterialIconType("mxene")).unificationEnabled(true).generateItem(true)
            .itemConstructor((properties, prefix, material) -> new TagPrefixItem(properties, prefix, material) {
                @Override
                public Component getDescription() {
                    return Component.translatable(isBorene(material) ? "tag_prefix.gtoceum_core.mborene" :
                            "tag_prefix.gtoceum_core.mxene", material.getLocalizedName());
                }
            })
            .generationCondition(mat -> mat.hasFlag(GTOMaterialFlags.GENERATE_MXene)).register();

    public static final TagPrefixEntry ALUMINIUM_CONTAINED_MXENE_PRECURSOR = REGISTRATE
            .tagPrefix("aluminium_contained_mxene_precursor")
            .idPattern("aluminium_contained_%s_mxene_precursor")
            .defaultTagPath("aluminium_contained_mxene_precursors/%s")
            .unformattedTagPath("aluminium_contained_mxene_precursors").materialAmount(GTValues.M)
            .materialIconType(new MaterialIconType("mxene_precursor")).unificationEnabled(true).generateItem(true)
            .generationCondition(mat -> mat.hasFlag(GTOMaterialFlags.GENERATE_MXene)).register();

    public static final TagPrefixEntry FIBER = REGISTRATE.tagPrefix("carbon_fiber")
            .idPattern("%s_carbon_fiber").defaultTagPath("carbon_fibers/%s").unformattedTagPath("carbon_fibers")
            .materialAmount(GTValues.M).materialIconType(new MaterialIconType("carbon_fiber"))
            .unificationEnabled(true).generateItem(true)
            .generationCondition(mat -> mat.hasFlag(GTOMaterialFlags.GENERATE_FIBER)).register();

    public static final TagPrefixEntry FIBER_TOW = REGISTRATE.tagPrefix("carbon_fibres")
            .idPattern("%s_carbon_fibres").defaultTagPath("carbon_fibres/%s").unformattedTagPath("carbon_fibres")
            .materialAmount(GTValues.M).materialIconType(new MaterialIconType("carbon_fibres"))
            .unificationEnabled(true).generateItem(true)
            .generationCondition(mat -> mat.hasFlag(GTOMaterialFlags.IS_CARBON_FIBER)).register();

    public static final TagPrefixEntry FIBER_MESH = REGISTRATE.tagPrefix("carbon_fiber_mesh")
            .idPattern("%s_carbon_fiber_mesh").defaultTagPath("carbon_fiber_meshes/%s")
            .unformattedTagPath("carbon_fiber_meshes").materialAmount(GTValues.M * 2)
            .materialIconType(new MaterialIconType("carbon_fiber_mesh")).unificationEnabled(true).generateItem(true)
            .generationCondition(mat -> mat.hasFlag(GTOMaterialFlags.GENERATE_FIBER)).register();

    public static final TagPrefixEntry NANO = REGISTRATE.tagPrefix("nano")
            .idPattern("nano_%s").defaultTagPath("nanos/%s").unformattedTagPath("nanos").materialAmount(GTValues.M / 16)
            .materialIconType(MaterialIconType.dust).unificationEnabled(true).generateItem(true)
            .generationCondition(mat -> mat.hasFlag(GTOMaterialFlags.HAS_NANOSCALE_FORM)).register();

    private GTOTagPrefix() {}

    public static void init() {
        PlanetaryOres.init();
        dev.gtoceum.core.ae.AncientWorld.registerOreLayer();
        // GTOCore's elemental crystal dikes span stone and deepslate, like its all-host Overworld layer.
        REGISTRATE.simple("overworld", GTRegistries.Keys.WORLD_GEN_LAYER,
                () -> new SimpleWorldGenLayer(GtoceumCore.id("overworld"), () -> new TagMatchTest(TagKey.create(
                        Registries.BLOCK, GtoceumCore.id("overworld_ore_replaceables"))), Set.of(Level.OVERWORLD)));
    }

    /**
     * A material gets tiny and small dust only if it has another property besides dust, or GTOCore's flag for it.
     */
    private static boolean needSmall(Material material) {
        int size = 0;
        for (var key : COUNTED_PROPERTIES) {
            if (material.hasProperty(key)) size++;
        }
        return size > 1;
    }

    private static final PropertyKey<?>[] COUNTED_PROPERTIES = { PropertyKey.BLAST, PropertyKey.ALLOY_BLAST,
            PropertyKey.DUST, PropertyKey.FLUID_PIPE, PropertyKey.FLUID, PropertyKey.GEM, PropertyKey.INGOT,
            PropertyKey.POLYMER, PropertyKey.ITEM_PIPE, PropertyKey.ORE, PropertyKey.TOOL, PropertyKey.ARMOR,
            PropertyKey.ROTOR, PropertyKey.WIRE, PropertyKey.WOOD };

    public static void modifyGregTechPrefixes(PostMaterialEvent event) {
        PlanetaryOres.restrictMaterials();
        TagPrefix.dustTiny.value().generationCondition(TagPrefix.Conditions.hasDustProperty
                .and(mat -> needSmall(mat) || mat.hasFlag(GTOMaterialFlags.GENERATE_TINY_DUST)));
        TagPrefix.dustSmall.value().generationCondition(TagPrefix.Conditions.hasDustProperty
                .and(mat -> needSmall(mat) || mat.hasFlag(GTOMaterialFlags.GENERATE_SMALL_DUST)));
        TagPrefix.ingotHot.value().generationCondition(TagPrefix.Conditions.hasBlastProperty
                .and(mat -> mat.getProperty(PropertyKey.BLAST).getBlastTemperature() > 1750)
                .and(mat -> !mat.hasFlag(GTOMaterialFlags.COMPOSITE_MATERIAL)));
    }

    private static TagPrefixEntry component(String name, String tagPath, long amount) {
        return REGISTRATE.tagPrefix(name)
                .idPattern("%s_" + name).defaultTagPath(tagPath + "/%s").unformattedTagPath(tagPath)
                .materialAmount(amount).materialIconType(new MaterialIconType(name)).unificationEnabled(true)
                .generateItem(true).enableRecycling()
                .generationCondition(mat -> mat.hasFlag(GTOMaterialFlags.GENERATE_COMPONENT)).register();
    }

    private static TagPrefixEntry target(String name, MaterialIconType icon,
                                         MaterialFlag flag) {
        return REGISTRATE.tagPrefix(name)
                .idPattern("%s_" + name).defaultTagPath(name + "/%s").unformattedTagPath(name)
                .materialAmount(GTValues.M * 2).materialIconType(icon).unificationEnabled(true).generateItem(true)
                .generationCondition(mat -> mat.hasFlag(flag)).register();
    }

    private static TagPrefix.ItemConstructor durability(int maxDamage) {
        return (properties, prefix, material) -> new TagPrefixItem(properties.durability(maxDamage), prefix, material);
    }

    private static boolean isBorene(Material material) {
        String formula = material.getChemicalFormula();
        return (formula != null && BORON_FORMULA.matcher(formula).matches()) ||
                material.getMaterialComponents().stream().anyMatch(stack -> stack.material() == GTMaterials.Boron.get());
    }
}
