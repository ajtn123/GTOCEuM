// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/api/pattern/StructureModuleKeys.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core. Optional modules use named ports.
package dev.gtoceum.core.api.pattern;

public final class StructureModuleKeys {

    public static final PortKey MODULE_OUT = PortKey.of("module_out");
    public static final PortKey MODULE_IN = PortKey.of("module_in");
    public static final PortKey SUB_MODULE_OUT = PortKey.of("sub_module_out");
    public static final PortKey EXT_OUT = PortKey.of("ext_out");
    public static final PortKey EXT_IN = PortKey.of("ext_in");
    private static final String EXTENSION_NAME = "gtocore.multiblock.extension";
    private static final String CROSS_RECIPE_NAME = "gtocore.multiblock.cross_recipe_module";
    private static final String CROSS_RECIPE_DESC = "gtocore.multiblock.cross_recipe_module.desc";
    public static final ParamKey CROSS_RECIPE_MODULE = ParamKey.of(CROSS_RECIPE_NAME, CROSS_RECIPE_DESC);
    private static final String DESULFURIZER_DESC = "gtocore.multiblock.desulfurizer.extension.desc";
    public static final ParamKey DESULFURIZER_EXTENSION = ParamKey.of(EXTENSION_NAME, DESULFURIZER_DESC);
    private static final String LIQUEFACTION_FURNACE_DESC = "gtocore.multiblock.liquefaction_furnace.extension.desc";
    public static final ParamKey LIQUEFACTION_FURNACE_EXTENSION = ParamKey.of(EXTENSION_NAME, LIQUEFACTION_FURNACE_DESC);
    private static final String REACTION_FURNACE_DESC = "gtocore.multiblock.reaction_furnace.extension.desc";
    public static final ParamKey REACTION_FURNACE_EXTENSION = ParamKey.of(EXTENSION_NAME, REACTION_FURNACE_DESC);
    private static final String NANO_PHAGOCYTOSIS_NAME = "gtocore.multiblock.nano_phagocytosis_plant.grinding";
    private static final String NANO_PHAGOCYTOSIS_DESC = "gtocore.multiblock.nano_phagocytosis_plant.grinding.desc";
    public static final ParamKey NANO_PHAGOCYTOSIS_GRINDING = ParamKey.of(NANO_PHAGOCYTOSIS_NAME, NANO_PHAGOCYTOSIS_DESC);
    private static final String MOLECULAR_TRANSFORMER_DESC = "gtocore.multiblock.molecular_transformer.extension.desc";
    public static final ParamKey MOLECULAR_TRANSFORMER_EXTENSION = ParamKey.of(EXTENSION_NAME, MOLECULAR_TRANSFORMER_DESC);
    private static final String COMPONENT_ASSEMBLER_ASSEMBLY_NAME = "gtocore.multiblock.component_assembler.assembly";
    private static final String COMPONENT_ASSEMBLER_ASSEMBLY_DESC = "gtocore.multiblock.component_assembler.assembly.desc";
    public static final ParamKey COMPONENT_ASSEMBLER_ASSEMBLY = ParamKey.of(COMPONENT_ASSEMBLER_ASSEMBLY_NAME, COMPONENT_ASSEMBLER_ASSEMBLY_DESC);
    private static final String COMPONENT_ASSEMBLER_POWER_NAME = "gtocore.multiblock.component_assembler.power";
    private static final String COMPONENT_ASSEMBLER_POWER_DESC = "gtocore.multiblock.component_assembler.power.desc";
    public static final ParamKey COMPONENT_ASSEMBLER_POWER = ParamKey.of(COMPONENT_ASSEMBLER_POWER_NAME, COMPONENT_ASSEMBLER_POWER_DESC);
    private static final String COLD_ICE_FREEZER_NAME = "gtocore.multiblock.cold_ice_freezer.atomization";
    private static final String COLD_ICE_FREEZER_DESC = "gtocore.multiblock.cold_ice_freezer.atomization.desc";
    public static final ParamKey COLD_ICE_FREEZER_ATOMIZATION = ParamKey.of(COLD_ICE_FREEZER_NAME, COLD_ICE_FREEZER_DESC);
    private static final String PROCESSING_PLANT_DESC = "gtocore.multiblock.processing_plant.extension.desc";
    public static final ParamKey PROCESSING_PLANT_EXTENSION = ParamKey.of(EXTENSION_NAME, PROCESSING_PLANT_DESC);
    private static final String DISSOLVING_TANK_NAME = "gtocore.multiblock.dissolving_tank.extension";
    private static final String DISSOLVING_TANK_DESC = "gtocore.multiblock.dissolving_tank.extension.desc";
    public static final ParamKey DISSOLVING_TANK_EXTENSION = ParamKey.of(DISSOLVING_TANK_NAME, DISSOLVING_TANK_DESC);
    private static final String CRYSTALLIZATION_CHAMBER_DESC = "gtocore.multiblock.crystallization_chamber.extension.desc";
    public static final ParamKey CRYSTALLIZATION_CHAMBER_EXTENSION = ParamKey.of(EXTENSION_NAME, CRYSTALLIZATION_CHAMBER_DESC);
    private static final String ME_ENERGY_SUBSTATION_DESC = "gtocore.multiblock.me_energy_substation.extension.desc";
    public static final ParamKey ME_ENERGY_SUBSTATION_EXTENSION = ParamKey.of(EXTENSION_NAME, ME_ENERGY_SUBSTATION_DESC);
    private static final String ELECTRIC_BLAST_FURNACE_NAME = "gtocore.multiblock.electric_blast_furnace.extension";
    private static final String ELECTRIC_BLAST_FURNACE_DESC = "gtocore.multiblock.electric_blast_furnace.extension.desc";
    public static final ParamKey ELECTRIC_BLAST_FURNACE_EXTENSION = ParamKey.of(ELECTRIC_BLAST_FURNACE_NAME, ELECTRIC_BLAST_FURNACE_DESC);
    private static final String EVAPORATION_NAME = "gtocore.multiblock.evaporation_plant.extension";
    private static final String EVAPORATION_DESC = "gtocore.multiblock.evaporation_plant.extension.desc";
    public static final ParamKey EVAPORATION_EXTENSION = ParamKey.of(EVAPORATION_NAME, EVAPORATION_DESC);
    private static final String MATTER_FABRICATOR_NAME = "gtocore.multiblock.matter_fabricator.extension";
    private static final String MATTER_FABRICATOR_DESC = "gtocore.multiblock.matter_fabricator.extension.desc";
    public static final ParamKey MATTER_FABRICATOR_EXTENSION = ParamKey.of(MATTER_FABRICATOR_NAME, MATTER_FABRICATOR_DESC);
    private static final String PETROCHEMICAL_PLANT_NAME = "gtocore.multiblock.petrochemical_plant.extension";
    private static final String PETROCHEMICAL_PLANT_DESC = "gtocore.multiblock.petrochemical_plant.extension.desc";
    public static final ParamKey PETROCHEMICAL_PLANT_EXTENSION = ParamKey.of(PETROCHEMICAL_PLANT_NAME, PETROCHEMICAL_PLANT_DESC);
    private static final String IMPLOSION_NAME = "gtocore.multiblock.electric_implosion_compressor.extension";
    private static final String IMPLOSION_DESC = "gtocore.multiblock.electric_implosion_compressor.extension.desc";
    public static final ParamKey IMPLOSION_EXTENSION = ParamKey.of(IMPLOSION_NAME, IMPLOSION_DESC);
    private static final String DISTILLATION_TOWER_LAYERS_NAME = "gtocore.multiblock.distillation_tower.layers";
    private static final String DISTILLATION_TOWER_LAYERS_DESC = "gtocore.multiblock.distillation_tower.layers.desc";
    public static final ParamKey DISTILLATION_TOWER_LAYERS = ParamKey.of(DISTILLATION_TOWER_LAYERS_NAME, DISTILLATION_TOWER_LAYERS_DESC);
    private static final String LARGE_DISTILLERY_LAYERS_NAME = "gtocore.multiblock.large_distillery.layers";
    private static final String LARGE_DISTILLERY_LAYERS_DESC = "gtocore.multiblock.large_distillery.layers.desc";
    public static final ParamKey LARGE_DISTILLERY_LAYERS = ParamKey.of(LARGE_DISTILLERY_LAYERS_NAME, LARGE_DISTILLERY_LAYERS_DESC);
    private static final String PRIMITIVE_DISTILLATION_TOWER_LAYERS_NAME = "gtocore.multiblock.primitive_distillation_tower.layers";
    private static final String PRIMITIVE_DISTILLATION_TOWER_LAYERS_DESC = "gtocore.multiblock.primitive_distillation_tower.layers.desc";
    public static final ParamKey PRIMITIVE_DISTILLATION_TOWER_LAYERS = ParamKey.of(PRIMITIVE_DISTILLATION_TOWER_LAYERS_NAME, PRIMITIVE_DISTILLATION_TOWER_LAYERS_DESC);
    private static final String ADVANCED_ASSEMBLY_LINE_LAYERS_NAME = "gtocore.multiblock.advanced_assembly_line.layers";
    private static final String ADVANCED_ASSEMBLY_LINE_LAYERS_DESC = "gtocore.multiblock.advanced_assembly_line.layers.desc";
    public static final ParamKey ADVANCED_ASSEMBLY_LINE_LAYERS = ParamKey.of(ADVANCED_ASSEMBLY_LINE_LAYERS_NAME, ADVANCED_ASSEMBLY_LINE_LAYERS_DESC);
    private static final String ME_STORAGE_LAYERS_NAME = "gtocore.multiblock.me_storage.layers";
    private static final String ME_STORAGE_LAYERS_DESC = "gtocore.multiblock.me_storage.layers.desc";
    public static final ParamKey ME_STORAGE_LAYERS = ParamKey.of(ME_STORAGE_LAYERS_NAME, ME_STORAGE_LAYERS_DESC);

    private StructureModuleKeys() {}
}
