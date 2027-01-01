// Adapted from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef:
// src/main/java/com/gtocore/common/data/machines/{ManaMultiBlock,ManaMachine,GCYMMachines}.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package dev.gtoceum.core.common.data.machines;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableMultiblockMachine;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.registry.registrate.entry.GTRecipeTypeEntry;
import com.gregtechceu.gtceu.api.registry.registrate.entry.MachineEntry;
import com.gregtechceu.gtceu.common.data.GCYMBlocks;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import dev.gtoceum.core.api.machine.multiblock.GCYMMultiblockMachine;
import dev.gtoceum.core.api.machine.multiblock.NoEnergyMultiblockMachine;
import dev.gtoceum.core.api.machine.multiblock.ProductionModifiers;
import dev.gtoceum.core.api.machine.part.GTOPartAbility;
import dev.gtoceum.core.api.pattern.GTOPredicates;
import dev.gtoceum.core.api.pattern.MultiBlockFileReader;
import dev.gtoceum.core.api.pattern.Piece;
import dev.gtoceum.core.api.pattern.Slot;
import dev.gtoceum.core.api.pattern.Structure;
import dev.gtoceum.core.api.pattern.StructureModuleKeys;
import dev.gtoceum.core.api.pattern.Symbols;
import dev.gtoceum.core.common.data.GTOBlocks;
import dev.gtoceum.core.common.data.GTOMachines;
import dev.gtoceum.core.common.data.GTOMaterials;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import dev.gtoceum.core.common.machine.mana.CelestialSpireMachine;
import dev.gtoceum.core.common.machine.mana.ElfExchangeMachine;
import dev.gtoceum.core.common.machine.mana.LargeAlchemicalDeviceMachine;
import dev.gtoceum.core.common.machine.mana.ManaAlloyBlastSmelterMachine;
import dev.gtoceum.core.common.machine.mana.ManaCondenserMachine;
import dev.gtoceum.core.common.machine.mana.ManaDistributorMachine;
import dev.gtoceum.core.common.machine.mana.ManaGreenhouseMachine;
import dev.gtoceum.core.common.machine.mana.PrimordialReconstructorMachine;
import dev.gtoceum.core.common.machine.mana.ResonanceFlowerMachine;
import dev.gtoceum.core.utils.RegistriesUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.List;
import java.util.function.Supplier;

import static com.gregtechceu.gtceu.api.machine.multiblock.PartAbility.*;
import static com.gregtechceu.gtceu.api.multiblock.Predicates.*;
import static com.gregtechceu.gtceu.api.multiblock.util.RelativeDirection.*;
import static dev.gtoceum.core.api.registry.MachineRegisterUtils.multiblock;

/** Compact structures for the early mana route, using real GT buses and mana/source hatches. */
public final class MagicMultiblocks {
    public static final MachineEntry<MultiblockMachineDefinition> MANA_INFUSER = register(
            "mana_infuser", "Mana Infuser", GTORecipeTypes.MANA_INFUSER_RECIPES,
            GTOBlocks.MANASTEEL_CASING, "manasteel_casing");
    public static final MachineEntry<MultiblockMachineDefinition> LARGE_PERFUSION_DEVICE = register(
            "large_perfusion_device", "Large Perfusion Device", GTORecipeTypes.INFUSER_CORE_RECIPES,
            GTOBlocks.SOURCE_STONE_CASING, "source_stone_casing");

    public static final MachineEntry<MultiblockMachineDefinition> INDUSTRIAL_ALTAR = register(
            "industrial_altar", "Industrial Altar", GTORecipeTypes.INDUSTRIAL_ALTAR_RECIPES,
            GTOBlocks.MANASTEEL_CASING, "manasteel_casing");

    public static final MachineEntry<MultiblockMachineDefinition> ALCHEMY_CAULDRON =
            multiblock("alchemy_cauldron", "Alchemy Cauldron", NoEnergyMultiblockMachine::new)
                    .noRecipeModifier()
                    .regressWhenWaiting(false)
                    .recipeTypes(GTORecipeTypes.ALCHEMY_CAULDRON_RECIPES)
                    .block(GTOBlocks.MANASTEEL_CASING)
                    .structure(def -> Structure.root(Piece.start(LEFT, UP, FRONT)
                                    .aisle("CCC", "PSP", "CCC")
                                    .aisle("CPC", "PAP", "CPC")
                                    .aisle("CCC", "PHP", "CCC").build())
                            .symbols(Symbols.create()
                                    .where('S', controller(def))
                                    .where('C', blocks(GTOBlocks.MANASTEEL_CASING.get()))
                                    .where('A', blocks(Blocks.AIR))
                                    .wherePart('H', machines(GTOMachines.HEAT_HATCH.get(), GTOMachines.ADVANCED_HEAT_HATCH.get()))
                                    .wherePart('P', blocks(GTOBlocks.MANASTEEL_CASING.get())
                                            .or(abilities(GTOPartAbility.INPUT_MANA).setExactLimit(1))
                                            .or(abilities(IMPORT_ITEMS).setMinGlobalLimited(1).setPreviewCount(1))
                                            .or(abilities(IMPORT_FLUIDS).setMinGlobalLimited(1).setPreviewCount(2))
                                            .or(abilities(EXPORT_FLUIDS).setMinGlobalLimited(1).setPreviewCount(2))
                                            // GTOCore's cauldron also makes items: ingots, dusts, eyes and rods.
                                            .or(abilities(EXPORT_ITEMS).setPreviewCount(1))))
                            .build())
                    .workableCasingRenderer(GtoceumCore.id("block/casings/manasteel_casing"),
                            GTCEu.id("block/multiblock/gcym/large_chemical_bath"))
                    .register();

    // GTOCore's full structure: the standard form outside Alfheim and the Alfheim form within it. Mana recipes do not
    // overclock, so the controller takes only a Parallel Hatch.
    public static final MachineEntry<MultiblockMachineDefinition> MANA_CONDENSER =
            multiblock("mana_condenser", "魔力凝聚器", ManaCondenserMachine::new)
                    .langValue("Mana Condenser")
                    .nonYAxisRotation()
                    .parallelizableManaOverclock()
                    .tips(Component.translatable("gtoceum_core.machine.mana_condenser.tooltip.0"),
                            Component.translatable("gtoceum_core.machine.mana_condenser.tooltip.1"),
                            Component.translatable("gtoceum_core.machine.mana_condenser.tooltip.2"))
                    .recipeTypes(GTORecipeTypes.MANA_CONDENSER_RECIPES)
                    .block(GTOBlocks.MANASTEEL_CASING)
                    .structure(ManaCondenserMachine::structure)
                    .workableCasingRenderer(GtoceumCore.id("block/casings/manasteel_casing"),
                            GTCEu.id("block/multiblock/gcym/large_mixer"))
                    .register();

    // GTOCore's structures below. Optional mods' blocks fall back to barriers, so the machines cannot form without them.
    public static final MachineEntry<MultiblockMachineDefinition> MANA_ALLOY_BLAST_SMELTER =
            multiblock("mana_alloy_blast_smelter", "魔力合金炉", ManaAlloyBlastSmelterMachine::new)
                    .langValue("Mana Alloy Blast Smelter")
                    .nonYAxisRotation()
                    .tips(Component.translatable("gtoceum_core.machine.mana_alloy_blast_smelter.tooltip.0"),
                            Component.translatable("gtoceum_core.machine.mana_alloy_blast_smelter.tooltip.1"),
                            Component.translatable("gtoceum_core.machine.mana_alloy_blast_smelter.tooltip.2"),
                            Component.translatable("gtoceum_core.machine.mana_alloy_blast_smelter.tooltip.3"),
                            Component.translatable("gtceu.machine.electric_blast_furnace.tooltip.2"))
                    .recipeModifier(ProductionModifiers.HALF_DURATION)
                    .recipeTypes(GTORecipeTypes.ALLOY_BLAST_RECIPES)
                    .block(GTOBlocks.MANASTEEL_CASING)
                    .structure(definition -> Structure
                            .root(MultiBlockFileReader.piece("mana_alloy_blast_smelter").build())
                            .symbols(Symbols.create()
                                    .where('A', blocks(magic("botania:livingrock")))
                                    .wherePart('B', blocks(GTOBlocks.MANASTEEL_CASING.get())
                                            .or(autoAbilities(definition.getRecipeTypes()))
                                            .or(abilities(GTOPartAbility.INPUT_MANA).setMaxGlobalLimited(8, 1))
                                            .or(abilities(MAINTENANCE).setExactLimit(1)))
                                    .where('C', blocks(GTOBlocks.MANASTEEL_CASING.get()))
                                    .where('D', controller(definition))
                                    .where('E', blocks(magic("botania:elf_glass")))
                                    .where('F', blocks(magic("botania:livingrock_wall")))
                                    .where('G', GTOPredicates.frame(GTOMaterials.Gaiasteel))
                                    .where('H', heatingCoils())
                                    .where('I', abilities(MUFFLER)))
                            .build())
                    .workableCasingRenderer(GtoceumCore.id("block/casings/manasteel_casing"),
                            GTCEu.id("block/multiblock/gcym/blast_alloy_smelter"))
                    .recoveryStacks(MagicMultiblocks::elementalDust)
                    .register();

    public static final MachineEntry<MultiblockMachineDefinition> RUNE_ENGRAVING_CHAMBER =
            multiblock("rune_engraving_chamber", "符文铭刻室", NoEnergyMultiblockMachine::new)
                    .langValue("Rune Engraving Chamber")
                    .nonYAxisRotation()
                    .parallelizableManaOverclock()
                    .recipeTypes(GTORecipeTypes.RUNE_ENGRAVING_RECIPES)
                    .block(GTOBlocks.SPELL_PRISM_CASING)
                    .structure(definition -> Structure
                            .root(MultiBlockFileReader.piece("rune_engraving_chamber").build())
                            .symbols(Symbols.create()
                                    .where('A', blocks(GTOBlocks.ALFSTEEL_CASING.get()))
                                    .where('B', blocks(GTOBlocks.SPELL_PRISM_CASING.get()))
                                    .wherePart('C', blocks(GTOBlocks.SPELL_PRISM_CASING.get())
                                            .or(abilities(EXPORT_ITEMS).setMaxGlobalLimited(4, 1))
                                            .or(abilities(IMPORT_ITEMS).setMaxGlobalLimited(4, 1))
                                            .or(abilities(IMPORT_FLUIDS).setMaxGlobalLimited(4, 1))
                                            .or(abilities(GTOPartAbility.INPUT_MANA).setMaxGlobalLimited(16, 1))
                                            .or(abilities(PARALLEL_HATCH).setMaxGlobalLimited(1))
                                            .or(abilities(MAINTENANCE).setExactLimit(1)))
                                    .where('D', blocks(GTOBlocks.ORIGINAL_BRONZE_CASING.get()))
                                    .where('E', blocks(magic("botania:corporea_block")))
                                    .where('F', blocks(GTOBlocks.SOURCE_FIBER_MECHANICAL_CASING.get()))
                                    .where('G', blocks(GTOBlocks.INFUSED_GOLD_CASING.get()))
                                    .where('H', blocks(ChemicalHelper.getBlock(TagPrefix.block, GTMaterials.Opal)))
                                    .where('I', blocks(magic("botania:mana_glass")))
                                    .where('J', blocks(magic("ars_nouveau:source_gem_block")))
                                    .where('K', blocks(ChemicalHelper.getBlock(TagPrefix.block, GTMaterials.Olivine)))
                                    .where('L', blocks(magic("botania:elf_glass")))
                                    .where('M', blocks(magic("botania:bifrost_perm")))
                                    .where('N', controller(definition)))
                            .build())
                    .workableCasingRenderer(GtoceumCore.id("block/casings/spell_prism_casing"),
                            GTCEu.id("block/multiblock/gcym/large_centrifuge"))
                    .register();

    public static final MachineEntry<MultiblockMachineDefinition> LARGE_ALCHEMICAL_DEVICE =
            multiblock("large_alchemical_device", "大型炼金装置", LargeAlchemicalDeviceMachine::new)
                    .langValue("Large Alchemical Device")
                    .nonYAxisRotation()
                    .parallelizableManaOverclock()
                    .tips(Component.translatable("gtoceum_core.machine.large_alchemical_device.tooltip.0"),
                            Component.translatable("gtoceum_core.machine.large_alchemical_device.tooltip.1"))
                    .recipeModifier(LargeAlchemicalDeviceMachine.SPEED)
                    .recipeTypes(GTORecipeTypes.ALCHEMY_CAULDRON_RECIPES)
                    .block(GCYMBlocks.CASING_CORROSION_PROOF)
                    .structure(definition -> Structure
                            .root(Piece.start(LEFT, UP, FRONT)
                                    .aisle(" AAAAA ", "  BBB  ", "  CCC  ", "  CCC  ", "  CDC  ", "  CDC  ", "  CDC  ", "  CDC  ", "  CDC  ", "  CDC  ", "  CDC  ", "  CCC  ", "  CCC  ", "       ")
                                    .aisle("A  B  A", " BEEEB ", " CEEEC ", " C   C ", " C   C ", " C   C ", " C   C ", " C   C ", " C   C ", " C   C ", " C   C ", " C   C ", " CEEEC ", "  BBB  ")
                                    .aisle("A EEEAA", "BE   EB", "CE   EC", "C     C", "C     C", "C     C", "C     C", "C     C", "C     C", "C     C", "C     C", "C     C", "CE   EC", " BFFFB ")
                                    .aisle("ABEEEBA", "BE G EB", "CE G EC", "C  G  C", "D  G  D", "D  G  D", "D  G  D", "D  G  D", "D  G  D", "D  G  D", "D  G  D", "C  G  C", "CE G EC", " BFIFB ")
                                    .aisle("A EEEAA", "BE   EB", "CE   EC", "C     C", "C     C", "C     C", "C     C", "C     C", "C     C", "C     C", "C     C", "C     C", "CE   EC", " BFFFB ")
                                    .aisle("A  B  A", " BEEEB ", " CEEEC ", " C   C ", " C   C ", " C   C ", " C   C ", " C   C ", " C   C ", " C   C ", " C   C ", " C   C ", " CEEEC ", "  BBB  ")
                                    .aisle(" AAAAA ", "  BBB  ", "  CHC  ", "  CCC  ", "  CDC  ", "  CDC  ", "  CDC  ", "  CDC  ", "  CDC  ", "  CDC  ", "  CDC  ", "  CCC  ", "  CCC  ", "       ")
                                    .port('H', StructureModuleKeys.EXT_OUT, BACK)
                                    .build())
                            .symbols(Symbols.create()
                                    .where('A', blocks(GTOBlocks.PPS_CORROSION_RESISTANT_MECHANICAL_HOUSING.get()))
                                    .where('B', GTOPredicates.frame(GTOMaterials.Herbs))
                                    .wherePart('C', blocks(GCYMBlocks.CASING_CORROSION_PROOF.get())
                                            .or(abilities(EXPORT_ITEMS).setMaxGlobalLimited(4, 1))
                                            .or(abilities(IMPORT_ITEMS).setMaxGlobalLimited(4, 1))
                                            .or(abilities(EXPORT_FLUIDS).setMaxGlobalLimited(4, 1))
                                            .or(abilities(IMPORT_FLUIDS).setMaxGlobalLimited(4, 1))
                                            .or(abilities(PARALLEL_HATCH).setMaxGlobalLimited(1))
                                            .or(abilities(GTOPartAbility.INPUT_MANA).setMaxGlobalLimited(16, 1))
                                            .or(abilities(MAINTENANCE).setExactLimit(1)))
                                    .where('D', blocks(GTOBlocks.CHEMICAL_GRADE_GLASS.get()))
                                    .where('E', blocks(GCYMBlocks.CASING_CORROSION_PROOF.get()))
                                    .where('F', blocks(GTBlocks.FILTER_CASING.get()))
                                    .where('G', blocks(GTBlocks.HERMETIC_CASING_IV.get()))
                                    .where('H', controller(definition))
                                    .where('I', blocks(GTOBlocks.IRIDIUM_PIPE_CASING.get()))
                                    .where('a', blocks(GTOBlocks.PPS_CORROSION_RESISTANT_MECHANICAL_HOUSING.get()))
                                    .where('b', blocks(GTOBlocks.CHEMICAL_CORROSION_RESISTANT_PIPE_CASING.get()))
                                    .where('c', blocks(GTOBlocks.MANASTEEL_CASING.get()))
                                    .where('d', blocks(GTOBlocks.IRIDIUM_PIPE_CASING.get()))
                                    .where('e', blocks(magic("botania:mana_glass")))
                                    .where('f', blocks(GTOBlocks.ELEMENTIUM_CASING.get()))
                                    .where('g', blocks(GTOBlocks.SOURCE_FIBER_MECHANICAL_CASING.get()))
                                    .where('h', blocks(GTOBlocks.TRANSMUTATION_CATALYST.get()))
                                    .where('i', blocks(GTOBlocks.HERETICAL_MECHANICAL_CASING.get()))
                                    .where('j', blocks(GTOBlocks.AMPROSIUM_ACTIVE_CASING.get()))
                                    .where('@', any()))
                            .atPort(StructureModuleKeys.EXT_OUT, Slot.optional(Piece.start(LEFT, UP, FRONT)
                                    .aisle("      aaa    ", "      ccc    ", "      cec    ", "      cec    ", "      ccc    ", "             ", "             ", "             ", "             ", "             ", "      fff    ", "      fef    ", "      fef    ", "      fff    ", "      aaa    ", "             ")
                                    .aisle("     aaaaaaa ", "     ccdcc a ", "     c   c a ", "     c   c a ", "     ccicc a ", "       i   a ", "       i   a ", "       i   a ", "       i   a ", "       i   a ", "     ffiff a ", "     ff ff a ", "     ff ff a ", "     ffdff a ", "aaaaaaaaaaaa ", "             ")
                                    .aisle("     aaaaaaaa", "     cdgddbaa", "     e h ebaa", "     e h ebaa", "     cghgcbaa", "      gjg baa", "      gjg baa", "      gjg baa", "      gjg baa", "      gjg baa", "     fghgfbaa", "     e h ebaa", "     e h ebaa", "     fdgddbaa", "addaaaaaaaaaa", " aaaaaaaaaaa ")
                                    .aisle("     aaaaaaa ", "     ccdcc a ", "     c   c a ", "     c   c a ", "     ccicc a ", "       i   a ", "       i   a ", "       i   a ", "       i   a ", "       i   a ", "     ffiff a ", "     ff ff a ", "     ff ff a ", "     ffdff a ", "aaaaaaaaaaaa ", "             ")
                                    .aisle("      aaa    ", "      ccc    ", " @    cec    ", "      cec    ", "      ccc    ", "             ", "             ", "             ", "             ", "             ", "      fff    ", "      fef    ", "      fef    ", "      fff    ", "      aaa    ", "             ")
                                    .port('@', StructureModuleKeys.EXT_IN, FRONT)
                                    .build(), StructureModuleKeys.EXT_IN).count(LargeAlchemicalDeviceMachine.EXTENSION))
                            .build())
                    .workableCasingRenderer(GTCEu.id("block/casings/gcym/corrosion_proof_casing"),
                            GTCEu.id("block/multiblock/gcym/large_centrifuge"))
                    .register();

    public static final MachineEntry<MultiblockMachineDefinition> MANA_BEAM_ASSEMBLER =
            multiblock("mana_beam_assembler", "魔力流合成台", dev.gtoceum.core.common.machine.mana.ManaBeamAssembler::new)
                    .langValue("Mana Beam Assembler").nonYAxisRotation().noRecipeModifier()
                    .recipeTypes(GTORecipeTypes.MANA_FLOW_ASSEMBLER_RECIPES).block(GTOBlocks.MANASTEEL_CASING)
                    .structure(def -> Structure.root(Piece.start(LEFT, UP, FRONT)
                            .aisle("HBBBI", "H   I", "D   D", "E   E")
                            .aisle("BFFFB", "     ", "     ", "     ")
                            .aisle("BFGFB", "     ", "     ", "     ")
                            .aisle("BFFFB", "     ", "     ", "     ")
                            .aisle("ABBBC", "A   C", "D   D", "E   E").build())
                            .symbols(Symbols.create()
                                    .where('A', blocks(magic("ars_nouveau:blue_archwood_log")))
                                    .where('B', blocks(magic("botania:livingrock_wall")))
                                    .where('C', blocks(magic("ars_nouveau:purple_archwood_log")))
                                    .where('D', blocks(magic("botania:mana_pool"), magic("botania:diluted_pool"),
                                            magic("botania:fabulous_pool"), magic("botania:creative_pool")))
                                    .where('E', blocks(magic("botania:mana_pylon"), magic("botania:natura_pylon"),
                                            magic("masterfulbotany:alfsteel_pylon"), magic("botania:gaia_pylon")))
                                    .wherePart('F', blocks(GTOBlocks.MANASTEEL_CASING.get())
                                            .or(abilities(IMPORT_ITEMS).setExactLimit(1))
                                            .or(abilities(EXPORT_ITEMS).setExactLimit(1))
                                            .or(abilities(IMPORT_FLUIDS).setMaxGlobalLimited(1).setPreviewCount(1)))
                                    .where('G', controller(def))
                                    .where('H', blocks(magic("ars_nouveau:red_archwood_log")))
                                    .where('I', blocks(magic("ars_nouveau:green_archwood_log")))).build())
                    .workableCasingRenderer(GtoceumCore.id("block/casings/manasteel_casing"),
                            GTCEu.id("block/multiblock/gcym/large_mixer")).register();

    public static final MachineEntry<MultiblockMachineDefinition> PULSE_PEDESTAL =
            multiblock("pulse_machine_maintenance_pedestal", "脉冲机械维护基座",
                    dev.gtoceum.core.common.machine.mana.PulsePedestal::new)
                    .langValue("Pulse Machine Maintenance Pedestal")
                    .nonYAxisRotation().noRecipeModifier().recipeTypes(GTRecipeTypes.DUMMY_RECIPES)
                    .block(() -> magic("apothic_enchanting:stoneshelf"))
                    .structure(def -> Structure.root(Piece.start(LEFT, UP, FRONT)
                            .aisle("   BB", "     ", "     ", "     ", "     ", "     ", "     ", "     ")
                            .aisle(" AABA", "     ", "     ", "     ", "     ", "     ", "     ", "     ")
                            .aisle(" ACB ", "  D  ", "  E  ", "     ", "     ", "  F  ", "  G  ", "  F  ")
                            .aisle("BABB ", "     ", "     ", "     ", "     ", "     ", "     ", "     ")
                            .aisle("AA   ", "     ", "     ", "     ", "     ", "     ", "     ", "     ").build())
                            .symbols(Symbols.create()
                                    .where('A', blocks(Blocks.CHISELED_QUARTZ_BLOCK))
                                    .where('B', blocks(magic("ars_nouveau:smooth_sourcestone")))
                                    .where('C', blocks(magic("gtceu:opal_block")))
                                    .where('D', controller(def))
                                    .where('E', blocks(magic("apothic_enchanting:stoneshelf")))
                                    .where('F', blocks(magic("botania:natura_pylon")))
                                    .wherePart('G', machines(MagicPorts.PULSE_CORE.get()))).build())
                    .workableCasingRenderer(Identifier.withDefaultNamespace("block/polished_andesite"),
                            GTCEu.id("block/multiblock/implosion_compressor"))
                    .register();

    public static final MachineEntry<MultiblockMachineDefinition> BASE_MANA_DISTRIBUTOR =
            multiblock("base_mana_distributor", "基础魔力分配器", info -> new ManaDistributorMachine(info, 16, 32))
                    .langValue("Basic Mana Distributor")
                    .nonYAxisRotation()
                    .noRecipeModifier()
                    .tips(Component.translatable("gtoceum_core.machine.mana_distributor.tooltip", 16, 32))
                    .recipeTypes(GTRecipeTypes.DUMMY_RECIPES)
                    .block(() -> magic("botania:livingrock_bricks"))
                    .structure(definition -> Structure
                            .root(MultiBlockFileReader.piece("base_mana_distributor").build())
                            .symbols(Symbols.create()
                                    .where('~', controller(definition))
                                    .where('A', blocks(magic("botania:livingrock_bricks_wall")))
                                    .where('B', blocks(magic("botania:livingrock_bricks")))
                                    .wherePart('b', blocks(magic("botania:livingrock_bricks"))
                                            .or(abilities(GTOPartAbility.INPUT_MANA, GTOPartAbility.EXTRACT_MANA)
                                                    .setMinGlobalLimited(1).setPreviewCount(1)))
                                    .where('C', blocks(Blocks.BIRCH_FENCE_GATE))
                                    .where('D', blocks(magic("botania:livingrock")))
                                    .where('E', blocks(magic("botania:chiseled_livingrock_bricks")))
                                    .where('F', blocks(magic("botania:apothecary_livingrock")))
                                    .where('G', blocks(magic("botania:mana_pool")))
                                    .where('H', blocks(magic("botania:mana_pylon")))
                                    .where('I', blocks(magic("botania:mana_glass"))))
                            .build())
                    .workableCasingRenderer(Identifier.fromNamespaceAndPath("botania", "block/livingrock_bricks"),
                            GTCEu.id("block/multiblock/gcym/large_mixer"))
                    .register();

    public static final MachineEntry<MultiblockMachineDefinition> ADVANCED_MANA_DISTRIBUTOR =
            multiblock("advanced_mana_distributor", "进阶魔力分配器", info -> new ManaDistributorMachine(info, 64, 128))
                    .langValue("Advanced Mana Distributor")
                    .nonYAxisRotation()
                    .noRecipeModifier()
                    .tips(Component.translatable("gtoceum_core.machine.mana_distributor.tooltip", 64, 128))
                    .recipeTypes(GTRecipeTypes.DUMMY_RECIPES)
                    .block(() -> magic("botania:livingrock_bricks"))
                    .structure(definition -> Structure
                            .root(MultiBlockFileReader.piece("advanced_mana_distributor").build())
                            .symbols(Symbols.create()
                                    .where('~', controller(definition))
                                    .where('A', blocks(magic("botania:livingrock")))
                                    .where('B', blocks(magic("botania:livingrock_bricks_wall")))
                                    .where('C', blocks(magic("botania:livingrock_bricks")))
                                    .wherePart('c', blocks(magic("botania:livingrock_bricks"))
                                            .or(abilities(GTOPartAbility.INPUT_MANA, GTOPartAbility.EXTRACT_MANA)
                                                    .setMinGlobalLimited(1).setPreviewCount(1)))
                                    .where('D', blocks(magic("botania:apothecary_livingrock")))
                                    .where('E', blocks(magic("botania:mana_pylon")))
                                    .where('F', blocks(magic("botania:chiseled_livingrock_bricks")))
                                    .where('G', blocks(magic("botania:mana_glass")))
                                    .where('H', blocks(magic("botania:mana_pool")))
                                    .where('I', blocks(magic("botania:natura_pylon"))))
                            .build())
                    .workableCasingRenderer(Identifier.fromNamespaceAndPath("botania", "block/livingrock_bricks"),
                            GTCEu.id("block/multiblock/gcym/large_mixer"))
                    .register();

    public static final MachineEntry<MultiblockMachineDefinition> MANA_GREENHOUSE =
            multiblock("mana_greenhouse", "魔力温室", ManaGreenhouseMachine::new)
                    .langValue("Mana Greenhouse")
                    .nonYAxisRotation()
                    .overclock(ManaGreenhouseMachine.ON_MANA)
                    .tips(Component.translatable("gtoceum_core.machine.mana_greenhouse.tooltip"))
                    .recipeTypes(GTORecipeTypes.GREENHOUSE_RECIPES)
                    .block(GTOBlocks.MANASTEEL_CASING)
                    .structure(definition -> Structure
                            .root(MultiBlockFileReader.piece("mana_greenhouse").build())
                            .symbols(Symbols.create()
                                    .where('A', blocks(magic("botania:livingrock_slab")))
                                    .where('C', blocks(GTOBlocks.MANASTEEL_CASING.get()))
                                    .where('D', blocks(magic("botania:glimmering_livingwood")))
                                    .where('E', blocks(magic("botania:livingrock_bricks")))
                                    .where('F', blocks(magic("botania:mana_glass")))
                                    .where('G', blocks(Blocks.AIR))
                                    .where('H', GTOPredicates.frame(GTOMaterials.Gaiasteel))
                                    .where('I', blocks(magic("botania:livingrock_bricks_wall")))
                                    .where('J', blocks(magic("botania:enchanted_soil")))
                                    .wherePart('K', blocks(GTOBlocks.MANASTEEL_CASING.get())
                                            .or(abilities(GTOPartAbility.INPUT_MANA).setMaxGlobalLimited(16, 1))
                                            .or(abilities(PARALLEL_HATCH).setMaxGlobalLimited(1))
                                            .or(abilities(IMPORT_FLUIDS).setMaxGlobalLimited(4, 1))
                                            .or(abilities(EXPORT_ITEMS).setMaxGlobalLimited(4, 1))
                                            .or(abilities(IMPORT_ITEMS).setMaxGlobalLimited(4, 1)))
                                    .where('L', controller(definition)))
                            .build())
                    .workableCasingRenderer(GtoceumCore.id("block/casings/manasteel_casing"),
                            GTCEu.id("block/multiblock/gcym/large_centrifuge"))
                    .register();

    public static final MachineEntry<MultiblockMachineDefinition> ELF_EXCHANGE =
            multiblock("elf_exchange", "精灵交易所", ElfExchangeMachine::new)
                    .langValue("Elf Exchange")
                    .nonYAxisRotation()
                    .parallelizableManaOverclock()
                    .tips(Component.translatable("gtoceum_core.machine.elf_exchange.tooltip.0"),
                            Component.translatable("gtoceum_core.machine.elf_exchange.tooltip.1"),
                            Component.translatable("gtoceum_core.machine.elf_exchange.tooltip.2"))
                    .recipeTypes(GTORecipeTypes.ELVEN_PORTAL_RECIPES)
                    .block(GTOBlocks.MANASTEEL_CASING)
                    .structure(definition -> Structure
                            .root(MultiBlockFileReader.piece("elf_exchange").build())
                            .symbols(Symbols.create()
                                    .where('A', GTOPredicates.frame(GTOMaterials.Manasteel))
                                    .wherePart('B', blocks(GTOBlocks.MANASTEEL_CASING.get())
                                            .or(abilities(GTOPartAbility.INPUT_MANA).setMaxGlobalLimited(2, 1))
                                            .or(abilities(PARALLEL_HATCH).setMaxGlobalLimited(1))
                                            .or(abilities(EXPORT_ITEMS).setMaxGlobalLimited(4, 1))
                                            .or(abilities(IMPORT_ITEMS).setMaxGlobalLimited(4, 1)))
                                    .where('C', controller(definition))
                                    .where('D', blocks(magic("botania:polished_livingrock")))
                                    .where('E', blocks(GTOBlocks.MANASTEEL_CASING.get()))
                                    .where('F', blocks(magic("botania:bifrost_perm")))
                                    .where('G', GTOPredicates.frame(GTOMaterials.Elementium))
                                    .where('H', blocks(magic("botania:elf_glass")))
                                    .where('I', blocks(magic("botania:alfheim_portal")))
                                    .where('J', blocks(magic("botania:dragonstone_block"))))
                            .build())
                    .workableCasingRenderer(GtoceumCore.id("block/casings/manasteel_casing"),
                            GTCEu.id("block/multiblock/gcym/large_centrifuge"))
                    .register();

    public static final MachineEntry<MultiblockMachineDefinition> MANA_GARDEN =
            multiblock("mana_garden", "魔力花园", ElectricMultiblockMachine::new)
                    .langValue("Mana Garden")
                    .nonYAxisRotation()
                    .regressWhenWaiting(false)
                    .parallelizableManaOverclock()
                    .tips(Component.translatable("gtoceum_core.machine.mana_garden.tooltip.0"),
                            Component.translatable("gtoceum_core.machine.mana_garden.tooltip.1"))
                    .recipeTypes(GTORecipeTypes.MANA_GARDEN_RECIPES, GTORecipeTypes.MANA_GARDEN_FUEL)
                    .block(() -> magic("botania:livingrock"))
                    .structure(definition -> Structure
                            .root(MultiBlockFileReader.piece("mana_garden").build())
                            .symbols(Symbols.create()
                                    .where('E', air())
                                    .wherePart('F', blocks(magic("botania:livingrock"))
                                            .or(abilities(PARALLEL_HATCH).setMaxGlobalLimited(1))
                                            .or(abilities(IMPORT_FLUIDS).setMaxGlobalLimited(4, 1))
                                            .or(abilities(IMPORT_ITEMS).setMaxGlobalLimited(4, 1))
                                            .or(abilities(EXPORT_FLUIDS).setMaxGlobalLimited(4, 1))
                                            .or(abilities(INPUT_ENERGY).setPreviewCount(1))
                                            .or(abilities(GTOPartAbility.OUTPUT_MANA).setPreviewCount(1))
                                            .or(abilities(MAINTENANCE).setExactLimit(1)))
                                    .where('A', blocks(magic("botania:livingrock")))
                                    .where('B', blocks(magic("botania:mana_pylon")))
                                    .where('C', blocks(magic("botania:livingwood")))
                                    .where('D', blocks(magic("botania:glimmering_livingwood")))
                                    .where('G', blocks(magic("botania:livingrock_wall")))
                                    .where('H', blocks(magic("botania:elf_glass")))
                                    .where('I', blocks(magic("botania:mana_spreader")))
                                    .where('J', blocks(magic("botania:enchanted_soil")))
                                    .where('K', blocks(magic("botania:thermalily")))
                                    .where('L', blocks(magic("botania:kekimurus")))
                                    .where('M', blocks(magic("botania:dandelifeon")))
                                    .where('N', blocks(magic("botania:hydroangeas_motif")))
                                    .where('O', blocks(magic("botania:dreamwood")))
                                    .where('R', blocks(magic("botania:endoflame")))
                                    .where('S', blocks(magic("botania:rosa_arcana")))
                                    .where('T', blocks(magic("botania:entropinnyum")))
                                    .where('U', blocks(magic("botania:gourmaryllis")))
                                    .where('V', blocks(magic("botania:spectrolus")))
                                    .where('W', blocks(magic("botania:shulk_me_not")))
                                    .where('X', blocks(magic("botania:natura_pylon")))
                                    .where('Y', blocks(magic("botania:livingwood_log")))
                                    .where('Z', blocks(magic("botania:munchdew")))
                                    .where('[', blocks(magic("botania:narslimmus")))
                                    .where('a', blocks(magic("botania:bellethorn")))
                                    .where('P', blocks(GTOBlocks.MANASTEEL_CASING.get()))
                                    .where('Q', controller(definition)))
                            .build())
                    .workableCasingRenderer(Identifier.fromNamespaceAndPath("botania", "block/livingrock"),
                            GTCEu.id("block/multiblock/gcym/large_centrifuge"))
                    .register();

    public static final MachineEntry<MultiblockMachineDefinition> THE_PRIMORDIAL_RECONSTRUCTOR =
            multiblock("the_primordial_reconstructor", "源初重构仪", PrimordialReconstructorMachine::new)
                    .langValue("The Primordial Reconstructor")
                    .nonYAxisRotation()
                    .noRecipeModifier()
                    .tips(Component.translatable("gtoceum_core.machine.primordial_reconstructor.tooltip.0"),
                            Component.translatable("gtoceum_core.machine.primordial_reconstructor.tooltip.1"),
                            Component.translatable("gtoceum_core.machine.primordial_reconstructor.tooltip.2"),
                            Component.translatable("gtoceum_core.machine.primordial_reconstructor.tooltip.3"),
                            Component.translatable("gtoceum_core.machine.primordial_reconstructor.tooltip.4"))
                    .recipeTypes(GTRecipeTypes.DUMMY_RECIPES)
                    .block(GTOBlocks.SPELL_PRISM_CASING)
                    .structure(definition -> Structure
                            .root(Piece.start(LEFT, UP, FRONT)
                                    .aisle("  A   A  ", "  A   A  ", "   ABA   ", "  A   A  ", "  A   A  ", "         ", "  C   C  ", "         ", "  A   A  ", "  A   A  ", "   ABA   ", "  A   A  ", "  A   A  ")
                                    .aisle("  D   D  ", " EEDDDEE ", "  EAFAE  ", " GGGGGGG ", "         ", "         ", "         ", "         ", "         ", " GGGGGGG ", "  EAFAE  ", " EEDDDEE ", "  D   D  ")
                                    .aisle("ADD   DDA", "AEHAIAHEA", " EFAFAFE ", "AGFAJAFGA", "A FA AF A", "  F   F  ", "C B   B C", "  F   F  ", "A FA AF A", "AGFAJAFGA", " EFAFAFE ", "AEHAIAHEA", "ADD   DDA")
                                    .aisle("   DID   ", " DAAKAAD ", "AAALFLAAA", " GAMJMAG ", "  A   A  ", "         ", "         ", "         ", "  A   A  ", " GAMJMAG ", "AAALFLAAA", " DAAKAAD ", "   DID   ")
                                    .aisle("   III   ", " DIKNKID ", "BFFFOFFFB", " GJJNJJG ", "    C    ", "    C    ", "    C    ", "    C    ", "    C    ", " GJJNJJG ", "BFFFOFFFB", " DIKNKID ", "   III   ")
                                    .aisle("   DID   ", " DAAKAAD ", "AAALFLAAA", " GAMJMAG ", "  A   A  ", "         ", "         ", "         ", "  A   A  ", " GAMJMAG ", "AAALFLAAA", " DAAKAAD ", "   DID   ")
                                    .aisle("ADD   DDA", "AEHAIAHEA", " EFAFAFE ", "AGFAJAFGA", "A FA AF A", "  F   F  ", "C B   B C", "  F   F  ", "A FA AF A", "AGFAJAFGA", " EFAFAFE ", "AEHAIAHEA", "ADD   DDA")
                                    .aisle("  D   D  ", " EEDDDEE ", "  EAFAE  ", " GGGPGGG ", "         ", "         ", "         ", "         ", "         ", " GGGGGGG ", "  EAFAE  ", " EEDDDEE ", "  D   D  ")
                                    .aisle("  A   A  ", "  A   A  ", "   ABA   ", "  A   A  ", "  A   A  ", "         ", "  C   C  ", "         ", "  A   A  ", "  A   A  ", "   ABA   ", "  A   A  ", "  A   A  ")
                                    .build())
                            .symbols(Symbols.create()
                                    .where('A', blocks(GTOBlocks.SOURCE_FIBER_MECHANICAL_CASING.get()))
                                    .where('B', GTOPredicates.frame(GTOMaterials.Thaumium))
                                    .where('C', blocks(magic("botania:bifrost_perm")))
                                    .where('D', blocks(GTOBlocks.SOURCE_STONE_CASING.get()))
                                    .where('E', blocks(GTOBlocks.SPELL_PRISM_CASING.get()))
                                    .where('F', blocks(GTOBlocks.HERETICAL_MECHANICAL_CASING.get()))
                                    // The energy hatches GTOCore also allows here do nothing.
                                    .wherePart('G', blocks(GTOBlocks.SPELL_PRISM_CASING.get())
                                            .or(abilities(GTOPartAbility.INPUT_MANA).setPreviewCount(1))
                                            .or(abilities(IMPORT_ITEMS).setPreviewCount(1))
                                            .or(abilities(EXPORT_ITEMS).setPreviewCount(1)))
                                    .where('H', blocks(ChemicalHelper.getBlock(TagPrefix.block, GTOMaterials.Runerock)))
                                    .where('I', GTOPredicates.frame(GTOMaterials.Laureril))
                                    .where('J', GTOPredicates.frame(GTOMaterials.Gaia))
                                    .where('K', blocks(magic("botania:conjuration_catalyst")))
                                    .where('L', blocks(magic("botania:alchemy_catalyst")))
                                    .where('M', blocks(magic("botania:elf_glass")))
                                    .where('N', blocks(magic("extrabotany:dimension_catalyst")))
                                    .where('O', blocks(GTOBlocks.STAR_STONE[0].get()))
                                    .where('P', controller(definition)))
                            .build())
                    .workableCasingRenderer(GtoceumCore.id("block/casings/spell_prism_casing"),
                            GTCEu.id("block/multiblock/fusion_reactor"))
                    .register();

    public static final MachineEntry<MultiblockMachineDefinition> RESONANCE_FLOWER =
            multiblock("resonance_flower", "共鸣之花", ResonanceFlowerMachine::new)
                    .langValue("Resonance Flower")
                    .regressWhenWaiting(false)
                    .tips(Component.translatable("gtoceum_core.machine.resonance_flower.tooltip.0"),
                            Component.translatable("gtoceum_core.machine.resonance_flower.tooltip.1"),
                            Component.translatable("gtoceum_core.machine.resonance_flower.tooltip.2"),
                            Component.translatable("gtoceum_core.machine.resonance_flower.tooltip.3"),
                            Component.translatable("gtoceum_core.machine.resonance_flower.tooltip.4"))
                    .recipeTypes(GTORecipeTypes.ELEMENTAL_RESONANCE)
                    .block(GTOBlocks.THE_ORIGIN_CASING)
                    .structure(definition -> Structure
                            .root(MultiBlockFileReader.piece("resonance_flower").build())
                            .symbols(Symbols.create()
                                    .where('A', blocks(GTOBlocks.THE_END_CASING.get()))
                                    .where('B', blocks(GTOBlocks.SPELL_PRISM_CASING.get()))
                                    .where('C', blocks(magic("ars_nouveau:spell_prism")))
                                    .where('D', blocks(magic("botania:elf_glass")))
                                    .where('E', blocks(magic("ars_nouveau:source_gem_block")))
                                    .where('F', blocks(GTOBlocks.SOURCE_STONE_CASING.get()))
                                    .where('G', blocks(GTOBlocks.THE_CHAOS_CASING.get()))
                                    .where('H', blocks(magic("botania:mana_diamond_block")))
                                    .where('I', blocks(GTOBlocks.TERRASTEEL_CASING.get()))
                                    .where('J', blocks(GTOBlocks.ORIGINAL_BRONZE_CASING.get()))
                                    .where('K', blocks(GTOBlocks.THE_ORIGIN_CASING.get()))
                                    .where('L', blocks(magic("ars_nouveau:void_prism")))
                                    .wherePart('M', blocks(GTOBlocks.THE_ORIGIN_CASING.get())
                                            .or(autoAbilities(definition.getRecipeTypes()))
                                            .or(abilities(GTOPartAbility.INPUT_MANA).setMaxGlobalLimited(16, 1))
                                            .or(abilities(MAINTENANCE).setExactLimit(1)))
                                    .where('N', blocks(magic("botania:dragonstone_block")))
                                    .where('O', blocks(magic("botania:bifrost_perm")))
                                    .where('P', controller(definition)))
                            .build())
                    .workableCasingRenderer(GtoceumCore.id("block/casings/the_origin_casing"),
                            GTCEu.id("block/multiblock/gcym/large_centrifuge"))
                    .register();

    public static final MachineEntry<MultiblockMachineDefinition> COSMIC_CELESTIAL_SPIRE_OF_CONVERGENCE =
            multiblock("cosmic_celestial_spire_of_convergence", "寰宇星穹天体聚合圣坛", CelestialSpireMachine::new)
                    .langValue("Cosmic Celestial Spire of Convergence")
                    .tips(Component.translatable("gtoceum_core.machine.celestial_spire.tooltip.0"),
                            Component.translatable("gtoceum_core.machine.celestial_spire.tooltip.1"),
                            Component.translatable("gtoceum_core.machine.celestial_spire.tooltip.2"),
                            Component.translatable("gtoceum_core.machine.celestial_spire.tooltip.3"))
                    .recipeTypes(GTORecipeTypes.CELESTIAL_CONDENSER_RECIPES)
                    .block(GTOBlocks.SPELL_PRISM_CASING)
                    .structure(definition -> Structure
                            .root(MultiBlockFileReader.piece("cosmic_celestial_spire_of_convergence").build())
                            .symbols(Symbols.create()
                                    .where('A', blocks(magic("botania:polished_livingrock_wall")))
                                    .where('B', blocks(magic("botania:shimmerrock")))
                                    .where('C', blocks(magic("botania:elf_glass")))
                                    .where('D', blocks(magic("botania:bifrost_perm")))
                                    .where('E', blocks(GTOBlocks.STAR_STONE[11].get()))
                                    .where('F', blocks(magic("botania:corporea_brick_wall")))
                                    .where('G', GTOPredicates.frame(GTOMaterials.Orichalcos))
                                    .where('H', blocks(magic("botania:prism")))
                                    .where('I', blocks(magic("botania:mana_glass")))
                                    .where('J', blocks(GTOBlocks.HERETICAL_MECHANICAL_CASING.get()))
                                    .where('K', blocks(GTOBlocks.INFUSED_GOLD_REINFORCED_WOODEN_CASING.get()))
                                    .where('L', blocks(GTOBlocks.SPELL_PRISM_CASING.get()))
                                    .where('M', blocks(magic("masterfulbotany:alfsteel_pylon")))
                                    .where('N', GTOPredicates.frame(GTOMaterials.Photonium))
                                    .wherePart('O', blocks(GTOBlocks.SPELL_PRISM_CASING.get())
                                            .or(autoAbilities(definition.getRecipeTypes()))
                                            .or(abilities(GTOPartAbility.INPUT_MANA).setMaxGlobalLimited(16, 1))
                                            .or(abilities(MAINTENANCE).setExactLimit(1)))
                                    .where('P', blocks(GTOBlocks.THE_ORIGIN_CASING.get()))
                                    .where('Q', blocks(GTOBlocks.ORICHALCOS_CASING.get()))
                                    .where('R', blocks(GTOBlocks.SOURCE_FIBER_MECHANICAL_CASING.get()))
                                    .where('S', GTOPredicates.frame(GTOMaterials.Shadowium))
                                    .where('T', blocks(magic("botania:mana_pool")))
                                    .where('U', blocks(magic("botania:corporea_index")))
                                    .where('V', blocks(magic("botania:cacophonium_block")))
                                    .where('W', blocks(magic("botania:azulejo_2")))
                                    .where('X', blocks(GTOBlocks.THE_SOLARIS_LENS.get()))
                                    .where('[', blocks(magic("ars_nouveau:sky_block")))
                                    .where('Y', controller(definition))
                                    .where('Z', blocks(magic("botania:alfheim_portal"))))
                            .build())
                    .workableCasingRenderer(GtoceumCore.id("block/casings/spell_prism_casing"),
                            GTCEu.id("block/multiblock/fusion_reactor"))
                    .effect("spire")
                    .register();

    private static Block magic(String id) {
        return RegistriesUtils.optionalBlock(id, Blocks.BARRIER);
    }

    private static ItemStack elementalDust(WorkableMultiblockMachine machine, GTRecipe recipe) {
        var dusts = List.of(GTOMaterials.Salamander, GTOMaterials.Undine, GTOMaterials.Sylph, GTOMaterials.Gnome,
                GTOMaterials.Runerock);
        int picked = machine.getLevel() == null ? 0 : machine.getLevel().getRandom().nextInt(dusts.size());
        return ChemicalHelper.get(TagPrefix.dustTiny, dusts.get(picked));
    }

    private MagicMultiblocks() {}

    /** The electric crusher. The leyline crystals' coarse grinding is above what the steam crushers can run. */
    public static final MachineEntry<MultiblockMachineDefinition> LARGE_CRUSHER =
            multiblock("large_crusher", "大型破碎机", GCYMMultiblockMachine::new)
                    .langValue("Large Crusher")
                    .nonYAxisRotation()
                    .recipeTypes(GTORecipeTypes.CRUSHER_RECIPES)
                    .parallelizableTooltips()
                    .parallelizableOverclock()
                    .block(GCYMBlocks.CASING_SECURE_MACERATION)
                    .structure(definition -> Structure
                            .root(Piece.start(FRONT, UP, RIGHT)
                                    .aisle("AAAAAAAAA", "XXXXXXXXX", "AAAAAAAAA", "AAAAAAAAA", "     AAA ")
                                    .aisle("AAAAAAAAA", "  BCB CCX", "A BCBCBCA", "ADDAABCBA", "    A   A")
                                    .aisle("AAAAAAAAA", "      Ca~", "A    CBCA", "ADDAABCBA", "    A   A")
                                    .aisle("AAAAAAAAA", "  BCB CCX", "A BCBCBCA", "ADDAABCBA", "    A   A")
                                    .aisle("AAAAAAAAA", "XXXXXXXXX", "AAAAAAAAA", "AAAAAAAAA", "     AAA ")
                                    .build())
                            .symbols(Symbols.create()
                                    .where('~', controller(definition))
                                    .where('A', blocks(GCYMBlocks.CASING_SECURE_MACERATION.get()))
                                    .where('B', GTOPredicates.frame(GTMaterials.Ultimet))
                                    .where('C', blocks(GTBlocks.CASING_TUNGSTENSTEEL_GEARBOX.get()))
                                    .where('D', blocks(GTBlocks.CASING_TEMPERED_GLASS.get()))
                                    .wherePart('X', blocks(GCYMBlocks.CASING_SECURE_MACERATION.get())
                                            .or(GTOPredicates.autoGCYMAbilities(definition.getRecipeTypes()))
                                            .or(machines(GTOMachines.MACHINE_ACCESS_LINK).setMaxGlobalLimited(1, 0))
                                            .or(autoAbilities(true, false, true)))
                                    .where('a', GTOPredicates.integralFramework()))
                            .build())
                    .workableCasingRenderer(GTCEu.id("block/casings/gcym/secure_maceration_casing"),
                            GTCEu.id("block/multiblock/gcym/large_maceration_tower"))
                    .register();

    public static void init() {}

    private static MachineEntry<MultiblockMachineDefinition> register(String name, String label,
            GTRecipeTypeEntry type, Supplier<? extends Block> casing, String texture) {
        return multiblock(name, label, NoEnergyMultiblockMachine::new)
                .langValue(label)
                .noRecipeModifier()
                .recipeTypes(type)
                .block(casing)
                .structure(def -> Structure.root(Piece.start(LEFT, UP, FRONT)
                                .aisle("CCC", "PSP", "CCC")
                                .aisle("CPC", "PAP", "CPC")
                                .aisle("CCC", "PPP", "CCC").build())
                        .symbols(Symbols.create()
                                .where('S', controller(def))
                                .where('C', blocks(casing.get()))
                                .where('A', blocks(Blocks.AIR))
                                .wherePart('P', blocks(casing.get())
                                        .or(abilities(GTOPartAbility.INPUT_MANA).setMinGlobalLimited(1).setPreviewCount(1))
                                        .or(abilities(IMPORT_ITEMS).setMinGlobalLimited(1).setPreviewCount(1))
                                        .or(abilities(EXPORT_ITEMS).setMinGlobalLimited(1).setPreviewCount(1))
                                        .or(abilities(IMPORT_FLUIDS).setMaxGlobalLimited(1).setPreviewCount(1))))
                        .build())
                .workableCasingRenderer(GtoceumCore.id("block/casings/" + texture),
                        GTCEu.id("block/multiblock/gcym/large_chemical_bath"))
                .register();
    }
}
