// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 89da3af6:
// src/main/java/com/gtocore/common/data/machines/MultiBlockA.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Keep only the pack-specific flotation extension and supply it to Chemistry's base layout.
package dev.gtoceum.core.common.chemistry;

import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import dev.gtoceum.core.api.pattern.GTOPredicates;
import dev.gtoceum.core.api.pattern.Piece;
import dev.gtoceum.core.api.pattern.Symbols;
import dev.gtoceum.core.common.data.GTOBlocks;
import dev.gtoceum.core.common.data.GTOMaterials;

import static com.gregtechceu.gtceu.api.multiblock.Predicates.*;
import static com.gregtechceu.gtceu.api.multiblock.util.RelativeDirection.*;
import static dev.gtoceum.core.api.machine.part.GTOPartAbility.*;
import static dev.gtoceum.core.api.pattern.GTOPredicates.autoIOAbilities;

final class FlotationModule {
    private FlotationModule() {}

    static Piece.Builder piece(Symbols symbols, MultiblockMachineDefinition definition) {
        symbols
                .where('a', blocks(GTOBlocks.NAQUADAH_ALLOY_CASING.get()))
                .where('b', blocks(GTOBlocks.OPTICAL_DYNAMIC_COATING_INSTRUMENT_PROTECTIVE_SHIELD_GLASS.get()))
                .where('c', blocks(GTOBlocks.STABLE_BASE_CASING.get()))
                .where('d', GTOPredicates.frame(GTOMaterials.CarbonFiberEpoxyComposite))
                .where('e', blocks(GTOBlocks.FLOTATION_CELL.get()))
                .where('f', blocks(GTOBlocks.HASTELLOY_N_75_CASING.get()))
                .where('g', blocks(GTOBlocks.HIGH_PRESSURE_PIPE_CASING.get()))
                .where('h', blocks(GTOBlocks.CHEMICAL_CORROSION_RESISTANT_PIPE_CASING.get()))
                .where('i', blocks(GTOBlocks.HASTELLOY_N_75_PIPE.get()))
                .where('j', blocks(GTOBlocks.HIGH_STRENGTH_SUPPORT_SPINDLE.get()))
                .where('k', blocks(GTOBlocks.HASTELLOY_N_75_GEARBOX.get()))
                .where('m', blocks(GTOBlocks.HIGH_STRENGTH_SUPPORT_MECHANICAL_CASING.get())
                        .or(abilities(INPUT_LASER).setMaxGlobalLimited(2))
                        .or(abilities(ACCELERATE_HATCH).setMaxGlobalLimited(1))
                        .or(autoIOAbilities(definition.getRecipeTypes())))
                .where('@', any());
        return Piece.start(LEFT, UP, FRONT)
                .aisle("aaa         ", " b          ", " b          ", " b          ", " b          ", " b          ", "aaa         ", "            ")
                .aisle("aaa  cc   cc", "beb  d     d", "b b  d     d", "b b  d     d", "b b  d     d", "b b  d     d", "aaa  d     d", " ggggfffffff")
                .aisle("aaa  c     c", "hih         ", " b          ", " b          ", " b          ", "hi          ", "aaa         ", "     f     f")
                .aisle("            ", "hihff       ", " j          ", "            ", " j          ", "hifffff     ", " h          ", "     f     f")
                .aisle(" hhhh       ", "hikkk       ", " jeeee      ", "            ", " jeeee      ", "hikkkk      ", " hhhhh      ", "     f     f")
                .aisle("            ", "hihff       ", " j  g g     ", "            ", " j          ", "hifffff     ", " h          ", "     f     f")
                .aisle("aaa  c     c", "hih     @   ", " b  g g     ", " b          ", " b          ", "hi          ", "aaa         ", "     f     f")
                .aisle("aaa  cc   cc", "beb  d     d", "b b gdg    d", "b b  d     d", "b b  d     d", "b b  d     d", "aaa  d     d", " ggggfffffff")
                .aisle("aaa mmm     ", " b  mmm     ", " b  mmm     ", " b          ", " b          ", " b          ", "aaa         ", "            ");
    }
}
