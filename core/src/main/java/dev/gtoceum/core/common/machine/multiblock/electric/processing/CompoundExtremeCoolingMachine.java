// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 66e57625.
// Source: src/main/java/com/gtocore/common/machine/multiblock/electric/processing/CompoundExtremeCoolingMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Retain the upstream wing geometry with native parallel, threading and optional structure matching.
package dev.gtoceum.core.common.machine.multiblock.electric.processing;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.multiblock.pattern.IBlockPattern;
import com.gregtechceu.gtceu.api.multiblock.util.RelativeDirection;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.common.data.GCYMBlocks;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import dev.gtoceum.core.api.machine.multiblock.CrossRecipeMultiblockMachine;
import dev.gtoceum.core.api.pattern.*;
import dev.gtoceum.core.common.data.GTOBlocks;
import dev.gtoceum.core.common.data.GTORecipeTypes;

import static com.gregtechceu.gtceu.api.machine.multiblock.PartAbility.MAINTENANCE;
import static com.gregtechceu.gtceu.api.machine.multiblock.PartAbility.PARALLEL_HATCH;
import static com.gregtechceu.gtceu.api.multiblock.Predicates.*;

public final class CompoundExtremeCoolingMachine extends CrossRecipeMultiblockMachine {
    private static final String WINGS = "gtoceum_core.multiblock.compound_extreme_cooling_unit.wings";
    public static final ParamKey PLASMA_WINGS = ParamKey.of(WINGS, WINGS + ".desc");
    private static final PortKey WING_OUT = PortKey.of("wing_out");
    private static final PortKey WING_IN = PortKey.of("wing_in");

    public CompoundExtremeCoolingMachine(BlockEntityCreationInfo info) {
        super(info, machine -> machine.getHatchParallel());
    }

    public boolean hasWings() { return StructureModules.has(this, WINGS); }

    @Override public GTRecipe doModifyRecipe(GTRecipe recipe) {
        if (recipe.recipeType == GTORecipeTypes.PLASMA_CONDENSER_RECIPES.get() &&
                (getRecipeType() != recipe.recipeType || !hasWings())) {
            StructureModules.recordMissing(this, recipe, WINGS);
            return null;
        }
        return super.doModifyRecipe(recipe);
    }

    public static IBlockPattern structure(MultiblockMachineDefinition definition) {
        return Structure.root(mainPiece())
                .symbols(Symbols.create()
                        .where('@', any())
                        .where('A', blocks(GTBlocks.CASING_ALUMINIUM_FROSTPROOF.get()))
                        .where('B', GTOPredicates.frame(GTMaterials.WatertightSteel))
                        .where('C', blocks(GTBlocks.HIGH_POWER_CASING.get()))
                        .where('D', blocks(GTOBlocks.LASER_COOLING_CASING.get()))
                        .where('E', blocks(GTOBlocks.LASER_CASING.get()))
                        .where('F', blocks(GTBlocks.CASING_TUNGSTENSTEEL_PIPE.get()))
                        .where('G', blocks(GTOBlocks.ANTIFREEZE_HEATPROOF_MACHINE_CASING.get()))
                        .where('H', blocks(GTOBlocks.HOLLOW_CASING.get()))
                        .where('I', GTOPredicates.frame(GTMaterials.Neutronium))
                        .where('J', blocks(GTOBlocks.AMPROSIUM_PIPE_CASING.get()))
                        .where('K', blocks(GTBlocks.FILTER_CASING.get()))
                        .wherePart('L', blocks(GTBlocks.CASING_ALUMINIUM_FROSTPROOF.get())
                                .or(GTOPredicates.autoThreadLaserAbilities(definition.getRecipeTypes()))
                                .or(abilities(PARALLEL_HATCH).setMaxGlobalLimited(1))
                                .or(abilities(MAINTENANCE).setExactLimit(1)))
                        .where('M', blocks(GTBlocks.CASING_TEMPERED_GLASS.get()))
                        .where('N', blocks(GTBlocks.FUSION_GLASS.get()))
                        .where('O', controller(definition))
                        .where('P', blocks(GCYMBlocks.CASING_LASER_SAFE_ENGRAVING.get()))
                        .where('Q', blocks(GTBlocks.SUPERCONDUCTING_COIL.get()))
                        .where('R', blocks(GTOBlocks.OPTICAL_RESONANCE_CHAMBER.get()))
                        .where('S', blocks(GTBlocks.BATTERY_ULTIMATE_UHV.get())))
                .atPort(WING_OUT, Slot.optional(wingPiece(), WING_IN).count(PLASMA_WINGS))
                .build();
    }

    private static Piece mainPiece() {
        return Piece.start(RelativeDirection.RIGHT, RelativeDirection.UP, RelativeDirection.BACK)
                .aisle("   GG     GG       GG     GG   ", "   GGIIIIIGG       GGIIIIIGG   ", "   GGJJJJJGG       GGJJJJJGG   ", "   GGIIIIIGG LLLLL GGIIIIIGG   ", "   GGKKKKKGG LLOLL GGKKKKKGG   ", "   GGIIIIIGG LLLLL GGIIIIIGG   ", "   GGJJJJJGG       GGJJJJJGG   ", "   GGIIIIIGG       GGIIIIIGG   ", "   GG     GG       GG     GG   ")
                .aisle(" AAGGAAAAAGGLLLLLLLGGAAAAAGGAA ", " AAAAAAAAAAAAMMMMMAAAAAAAAAAAA ", " AAAAAAAAAAAAAAAAAAAAAAAAAAAAA ", " AAAAAAAAAAAAAAAAAAAAAAAAAAAAA ", " AAAAAAAAAAAAAAAAAAAAAAAAAAAAA ", " AAAAAAAAAAAAAAAAAAAAAAAAAAAAA ", " AAAAAAAAAAAAAAAAAAAAAAAAAAAAA ", " AAAAAAAAAAAAMMMMMAAAAAAAAAAAA ", " AAGGAAAAAGGLLLLLLLGGAAAAAGGAA ")
                .aisle(" AAAAAAAAAAAAAAAAAAAAAAAAAAAAA ", " A FF     FF       FF     FF A ", " A FF     FF       FF     FF A ", " A FF     FF       FF     FF A ", " A FF     FF       FF     FF A ", " A FF     FF       FF     FF A ", " A FF     FF       FF     FF A ", " A FF     FF       FF     FF A ", " AAAAAAAAAAAAAAAAAAAAAAAAAAAAA ")
                .aisle(" AAAAAAAAAAAAAAAAAAAAAAAAAAAAA ", "AA                           AA", "AA                           AA", "AA                           AA", "AA HH     HH       HH     HH AA", "AA                           AA", "AA                           AA", "AA                           AA", " AAAAAAAAAAAAAAAAAAAAAAAAAAAAA ")
                .aisle(" AAAAAAAAAAAAAAAAAAAAAAAAAAAAA ", "AAAAAA   AAAAI   IAAAA   AAAAAA", "BC           GGGGG           CB", "BC           GNNNG           CB", "BC HH     HH GNNNG HH     HH CB", "BC           GNNNG           CB", "BC           GGGGG           CB", "AAAAAA   AAAAI   IAAAA   AAAAAA", " AAAAAAAAAAAAAAAAAAAAAAAAAAAAA ")
                .aisle(" AACCAAAAACCAAAAAAACCAAAAACCAA ", "AAAAAA   AAAA     AAAA   AAAAAA", "BC           GNNNG           CB", " DFFFFFFFFFFFF   FFFFFFFFFFFFD ", " E HH     HH G   G HH     HH E ", " DFFFFFFFFFFFF   FFFFFFFFFFFFD ", "BC           GNNNG           CB", "AAAAAA   AAAA     AAAA   AAAAAA", " AACCAAAAACCAAAAAAACCAAAAACCAA ")
                .aisle(" AACCAAAAACCAAAAAAACCAAAAACCAA ", "AAAAAA   AAAA     AAAA   AAAAAA", "BC           GNNNG           CB", " E           G   G           E ", " E HH     HH G   G HH     HH E ", " E           G   G           E ", "BC           GNNNG           CB", "AAAAAA   AAAA     AAAA   AAAAAA", " AACCAAAAACCAAAAAAACCAAAAACCAA ")
                .aisle(" AACCAAAAACCAAAAAAACCAAAAACCAA ", "AAAAAA   AAAA     AAAA   AAAAAA", "BC           GNNNG           CB", " DFFFFFFFFFFFF   FFFFFFFFFFFFD ", " E HH     HH G   G HH     HH E ", " DFFFFFFFFFFFF   FFFFFFFFFFFFD ", "BC           GNNNG           CB", "AAAAAA   AAAA     AAAA   AAAAAA", " AACCAAAAACCAAAAAAACCAAAAACCAA ")
                .aisle(" AAAAAAAAAAAAAAAAAAAAAAAAAAAAA ", "AAAAAA   AAAAI   IAAAA   AAAAAA", "BC           GGGGG           CB", "BC           GNNNG           CB", "BC HH     HH GNNNG HH     HH CB", "BC           GNNNG           CB", "BC           GGGGG           CB", "AAAAAA   AAAAI   IAAAA   AAAAAA", " AAAAAAAAAAAAAAAAAAAAAAAAAAAAA ")
                .aisle(" AAAAAAAAAAAAAAAAAAAAAAAAAAAAA ", "AA                           AA", "AA                           AA", "AA                           AA", "AA HH     HH       HH     HH AA", "AA                           AA", "AA                           AA", "AA                           AA", " AAAAAAAAAAAAAAAAAAAAAAAAAAAAA ")
                .aisle(" AAAAAAAAAAAAAAAAAAAAAAAAAAAAA ", " A FF     FF       FF     FF A ", " A FF     FF       FF     FF A ", " A FF     FF       FF     FF A ", " A FF     FF       FF     FF A ", " A FF     FF       FF     FF A ", " A FF     FF       FF     FF A ", " A FF     FF       FF     FF A ", " AAAAAAAAAAAAAAAAAAAAAAAAAAAAA ")
                .aisle(" AAGGAAAAAGGLLLLLLLGGAAAAAGGAA ", " AAAAAAAAAAAAMMMMMAAAAAAAAAAAA ", " AAAAAAAAAAAAAAAAAAAAAAAAAAAAA ", " AAAAAAAAAAAAAAAAAAAAAAAAAAAAA ", " AAAAAAAAAAAAAAAAAAAAAAAAAAAAA ", " AAAAAAAAAAAAAAAAAAAAAAAAAAAAA ", " AAAAAAAAAAAAAAAAAAAAAAAAAAAAA ", " AAAAAAAAAAAAMMMMMAAAAAAAAAAAA ", " AAGGAAAAAGGLLLLLLLGGAAAAAGGAA ")
                .aisle("   GG     GG       GG     GG   ", "   GGIIIIIGG       GGIIIIIGG   ", "   GGJJJJJGG       GGJJJJJGG   ", "   GGIIIIIGG       GGIIIIIGG   ", "   GGKKKKKGG       GGKKKKKGG   ", "   GGIIIIIGG       GGIIIIIGG   ", "   GGJJJJJGG       GGJJJJJGG   ", "   GGIIIIIGG       GGIIIIIGG   ", "   GG     GG       GG     GG   ")
                .port('O', WING_OUT, RelativeDirection.BACK)
                .build();
    }

    private static Piece wingPiece() {
        return Piece.start(RelativeDirection.RIGHT, RelativeDirection.UP, RelativeDirection.BACK)
                .aisle("                                                               ", "                                                               ", "                                                               ", "                                                               ", "                               @                               ", "                                                               ", "                                                               ", "                                                               ", "                                                               ")
                .aisle("                                                               ", "                                                               ", "  Q    Q    Q                                     Q    Q    Q  ", "  Q    Q    Q                                     Q    Q    Q  ", "  Q    Q    Q                                     Q    Q    Q  ", "  Q    Q    Q                                     Q    Q    Q  ", "  Q    Q    Q                                     Q    Q    Q  ", "                                                               ", "                                                               ")
                .aisle("                                                               ", "  Q    Q    Q                                     Q    Q    Q  ", " PPPPPPPPPPPPP                                   PPPPPPPPPPPPP ", " PPPPPPPPPPPPP                                   PPPPPPPPPPPPP ", " PPPPPPPPPPPPP                                   PPPPPPPPPPPPP ", " PPPPPPPPPPPPP                                   PPPPPPPPPPPPP ", " PPPPPPPPPPPPP                                   PPPPPPPPPPPPP ", "  Q    Q    Q                                     Q    Q    Q  ", "                                                               ")
                .aisle("  Q    Q    Q                                     Q    Q    Q  ", " PPPPPPPPPPPPP                                   PPPPPPPPPPPPP ", "BCE          CB                                 BC          ECB", "BCERRRRRRRRRRCB                                 BCRRRRRRRRRRECB", "BCE          CB                                 BC          ECB", "BCERRRRRRRRRRCB                                 BCRRRRRRRRRRECB", "BCE          CB                                 BC          ECB", " PPPPPPPPPPPPP                                   PPPPPPPPPPPPP ", "  Q    Q    Q                                     Q    Q    Q  ")
                .aisle("  Q    Q    Q                                     Q    Q    Q  ", " PPPPPPPPPPPPP                                   PPPPPPPPPPPPP ", "BCERRRRRRRRRRCB                                 BCRRRRRRRRRRECB", " EEDDDDDDDDDDDNNN                             NNNDDDDDDDDDDDEE ", " EEIIIIIIIIIIE                                   EIIIIIIIIIIEE ", " EEDDDDDDDDDDDNNN                             NNNDDDDDDDDDDDEE ", "BCERRRRRRRRRRCB                                 BCRRRRRRRRRRECB", " PPPPPPPPPPPPP                                   PPPPPPPPPPPPP ", "  Q    Q    Q                                     Q    Q    Q  ")
                .aisle("  Q    Q    Q                                     Q    Q    Q  ", " PPPPPPPPPPPPP                                   PPPPPPPPPPPPP ", "BCE          CB                                 BC          ECB", " EEIIIIIIIIIIE                                   EIIIIIIIIIIEE ", " EES         E                                   E         SEE ", " EEIIIIIIIIIIE                                   EIIIIIIIIIIEE ", "BCE          CB                                 BC          ECB", " PPPPPPPPPPPPP                                   PPPPPPPPPPPPP ", "  Q    Q    Q                                     Q    Q    Q  ")
                .aisle("  Q    Q    Q                                     Q    Q    Q  ", " PPPPPPPPPPPPP                                   PPPPPPPPPPPPP ", "BCERRRRRRRRRRCB                                 BCRRRRRRRRRRECB", " EEDDDDDDDDDDDNNN                             NNNDDDDDDDDDDDEE ", " EEIIIIIIIIIIE                                   EIIIIIIIIIIEE ", " EEDDDDDDDDDDDNNN                             NNNDDDDDDDDDDDEE ", "BCERRRRRRRRRRCB                                 BCRRRRRRRRRRECB", " PPPPPPPPPPPPP                                   PPPPPPPPPPPPP ", "  Q    Q    Q                                     Q    Q    Q  ")
                .aisle("  Q    Q    Q                                     Q    Q    Q  ", " PPPPPPPPPPPPP                                   PPPPPPPPPPPPP ", "BCE          CB                                 BC          ECB", "BCERRRRRRRRRRCB                                 BCRRRRRRRRRRECB", "BCE          CB                                 BC          ECB", "BCERRRRRRRRRRCB                                 BCRRRRRRRRRRECB", "BCE          CB                                 BC          ECB", " PPPPPPPPPPPPP                                   PPPPPPPPPPPPP ", "  Q    Q    Q                                     Q    Q    Q  ")
                .aisle("                                                               ", "  Q    Q    Q                                     Q    Q    Q  ", " PPPPPPPPPPPPP                                   PPPPPPPPPPPPP ", " PPPPPPPPPPPPP                                   PPPPPPPPPPPPP ", " PPPPPPPPPPPPP                                   PPPPPPPPPPPPP ", " PPPPPPPPPPPPP                                   PPPPPPPPPPPPP ", " PPPPPPPPPPPPP                                   PPPPPPPPPPPPP ", "  Q    Q    Q                                     Q    Q    Q  ", "                                                               ")
                .aisle("                                                               ", "                                                               ", "  Q    Q    Q                                     Q    Q    Q  ", "  Q    Q    Q                                     Q    Q    Q  ", "  Q    Q    Q                                     Q    Q    Q  ", "  Q    Q    Q                                     Q    Q    Q  ", "  Q    Q    Q                                     Q    Q    Q  ", "                                                               ", "                                                               ")
                .port('@', WING_IN, RelativeDirection.FRONT)
                .build();
    }
}
