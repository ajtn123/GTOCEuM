// Adapted from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef:
// src/main/java/com/gtocore/common/data/machines/{ManaMultiBlock,ManaMachine}.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package dev.gtoceum.core.common.data.machines;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.registry.registrate.entry.GTRecipeTypeEntry;
import com.gregtechceu.gtceu.api.registry.registrate.entry.MachineEntry;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.api.machine.multiblock.NoEnergyMultiblockMachine;
import dev.gtoceum.core.api.machine.part.GTOPartAbility;
import dev.gtoceum.core.api.pattern.Piece;
import dev.gtoceum.core.api.pattern.Structure;
import dev.gtoceum.core.api.pattern.Symbols;
import dev.gtoceum.core.common.data.GTOBlocks;
import dev.gtoceum.core.common.data.GTOMachines;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import dev.gtoceum.core.common.machine.mana.ManaCondenserMachine;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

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

    private MagicMultiblocks() {}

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
