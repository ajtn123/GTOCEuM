// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef:
// src/main/java/com/gtocore/common/data/machines/ExResearchMachines.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core into a class of their own. GTOCore removed these machines, which had no
//   recipes there, in fecb86d6. Here they analyze samples for the research, so they stay.
package dev.gtoceum.core.common.data.machines;

import com.gregtechceu.gtceu.api.registry.registrate.entry.MachineEntry;
import dev.gtoceum.core.common.machine.multiblock.electric.research.*;
import dev.gtoceum.core.common.machine.multiblock.part.research.*;
import dev.gtoceum.core.common.machine.multiblock.part.research.computer.*;
import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.machine.multiblock.PartAbility;
import dev.gtoceum.core.api.pattern.Piece;
import dev.gtoceum.core.api.pattern.Structure;
import dev.gtoceum.core.api.pattern.Symbols;
import dev.gtoceum.core.api.registry.model.OverlayTieredActiveMachineRenderer;
import com.gregtechceu.gtceu.common.data.*;
import static com.gregtechceu.gtceu.api.GTValues.*;
import static com.gregtechceu.gtceu.api.machine.multiblock.PartAbility.*;
import static com.gregtechceu.gtceu.api.multiblock.Predicates.*;
import static com.gregtechceu.gtceu.api.multiblock.util.RelativeDirection.*;
import static com.gregtechceu.gtceu.common.data.GTBlocks.*;
import static dev.gtoceum.core.common.data.GTORecipeTypes.*;
import static dev.gtoceum.core.api.registry.MachineRegisterUtils.machine;
import static dev.gtoceum.core.api.registry.MachineRegisterUtils.multiblock;

public final class AnalysisMachines {
    private AnalysisMachines() {}

    public static final MachineEntry<MachineDefinition> ANALYZE_HOLDER = machine("analyze_holder", "分析支架", AnalyzeHolderMachine::new)
            .tier(IV)
            .allRotation()
            .renderer(() -> new OverlayTieredActiveMachineRenderer(IV, GTCEu.id("block/machine/part/object_holder"),
                    GTCEu.id("block/machine/part/object_holder_active")))
            .notAllowSharedTooltips()
            .register();

    public static final MachineEntry<MachineDefinition> DATA_GENERATE_HOLDER = machine("data_generate_holder", "数据构建支架", DataGenerateHolderMachine::new)
            .tier(IV)
            .allRotation()
            .renderer(() -> new OverlayTieredActiveMachineRenderer(IV, GTCEu.id("block/machine/part/object_holder"),
                    GTCEu.id("block/machine/part/object_holder_active")))
            .notAllowSharedTooltips()
            .register();

    public static final MachineEntry<MultiblockMachineDefinition> ANALYSIS_AND_RESEARCH_CENTER = multiblock("analysis_and_research_center", "分析推演中心", AnalysisAndResearchCenterMachine::new)
            .nonYAxisRotation()
            .recipeTypes(CRYSTAL_SCAN_RECIPES)
            .block(GTBlocks.HIGH_POWER_CASING)
            .structure(definition -> Structure
                    .root(Piece.start(LEFT, UP, FRONT)
                            .aisle("    ABBBA    ", "    AAAAA    ", "             ", "             ", "             ", "             ", "             ", "             ", "             ", "    AAAAA    ", "    AAAAA    ")
                            .aisle("   ACCCCCA   ", "   A D D A   ", "     E E     ", "     E E     ", "     E E     ", "     D D     ", "     D D     ", "     D D     ", "     D D     ", "   A D D A   ", "   ACCCCCA   ")
                            .aisle("  AFCFAFCFA  ", "  A   A   A  ", "     ACA     ", "     ACA     ", "     ACA     ", "      A      ", "      A      ", "      A      ", "      A      ", "  A   A   A  ", "  AFCFAFCFA  ")
                            .aisle(" AFACFAFCAFA ", " A A     A A ", "   A     A   ", "   CA   AC   ", "   CA   AC   ", "   CA   AC   ", "   A     A   ", "   A     A   ", "   A     A   ", " A A     A A ", " AFACFAFCAFA ")
                            .aisle("ACCCCCCCCCCCA", "A           A", "             ", "   A     A   ", "   A     A   ", "   A     A   ", "             ", "             ", "             ", "A           A", "ACCCCCCCCCCCA")
                            .aisle("BCFFCAAACFFCB", "AD         DA", " D         D ", " D         D ", " EA       AE ", " EA       AE ", " EA       AE ", " D         D ", " D         D ", "AD         DA", "ACFFCAAACFFCA")
                            .aisle("BCAACAAACAACB", "A A CEEEC A A", " BA CEGEC AB ", " BA CEEEC AB ", "  C CEHEC C  ", "  C CEEEC C  ", "  C CCCCC C  ", " BA       AB ", " BA       AB ", "A A       A A", "ACAACAAACAACA")
                            .aisle("BCFFCAAACFFCB", "AD         DA", " D         D ", " D         D ", " EA       AE ", " EA       AE ", " EA       AE ", " D         D ", " D         D ", "AD         DA", "ACFFCAAACFFCA")
                            .aisle("ACCCCCCCCCCCA", "A           A", "             ", "             ", "             ", "   A     A   ", "   A     A   ", "   A     A   ", "             ", "A           A", "ACCCCCCCCCCCA")
                            .aisle(" AFACFAFCAFA ", " A A     A A ", "   A     A   ", "   A     A   ", "   A     A   ", "   CA   AC   ", "   CA   AC   ", "   CA   AC   ", "   A     A   ", " A A     A A ", " AFACFAFCAFA ")
                            .aisle("  AFCFAFCFA  ", "  A       A  ", "             ", "             ", "             ", "     AAA     ", "     ACA     ", "     ACA     ", "     ACA     ", "  A   A   A  ", "  AFCFAFCFA  ")
                            .aisle("   ACCCCCA   ", "   A D D A   ", "     D D     ", "     D D     ", "     D D     ", "     D D     ", "     E E     ", "     E E     ", "     E E     ", "   A D D A   ", "   ACCCCCA   ")
                            .aisle("    AAAAA    ", "    A   A    ", "             ", "             ", "             ", "             ", "             ", "             ", "             ", "    AAAAA    ", "    AAAAA    ")
                            .build())
                    .symbols(Symbols.create()
                            .where('A', blocks(GTBlocks.COMPUTER_CASING.get()))
                            .where('B', blocks(GTBlocks.COMPUTER_HEAT_VENT.get()))
                            .where('C', blocks(GTBlocks.ADVANCED_COMPUTER_CASING.get()))
                            .where('D', blocks(GTBlocks.HIGH_POWER_CASING.get()))
                            .wherePart('E', blocks(GTBlocks.HIGH_POWER_CASING.get())
                                    .or(abilities(PartAbility.INPUT_ENERGY).setMaxGlobalLimited(2))
                                    .or(abilities(PartAbility.EXPORT_ITEMS).setExactLimit(1))
                                    .or(abilities(PartAbility.COMPUTATION_DATA_RECEPTION).setExactLimit(1))
                                    .or(abilities(PartAbility.MAINTENANCE).setExactLimit(1)))
                            .where('F', blocks(GCYMBlocks.ELECTROLYTIC_CELL.get()))
                            .where('G', controller(definition))
                            .where('H', machines(ExResearchMachines.RESEARCH_HOLDER)))
                    .build())
            .workableCasingRenderer(GTCEu.id("block/casings/hpca/high_power_casing"), GTCEu.id("block/multiblock/research_station"))
            .register();

    public static void init() {}
}
