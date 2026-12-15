// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70.
// Source: src/main/java/com/gtocore/common/machine/multiblock/electric/nano/NanoForgeMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Keep the original layout, use GT8 pattern alternatives, and exchange nanites on use.
package dev.gtoceum.core.common.machine.multiblock.electric.nano;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.multiblock.pattern.IBlockPattern;
import com.gregtechceu.gtceu.api.multiblock.util.RelativeDirection;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import dev.gtoceum.core.api.machine.multiblock.SwarmMachine;
import dev.gtoceum.core.api.pattern.*;
import dev.gtoceum.core.common.data.GTOBlocks;
import dev.gtoceum.core.common.data.GTOMaterials;
import com.gregtechceu.gtceu.api.recipe.modifier.ModifierFunction;
import com.gregtechceu.gtceu.common.data.GTRecipeModifiers;
import dev.gtoceum.core.api.machine.multiblock.IOwnRecipeModifier;
import dev.gtoceum.core.api.machine.multiblock.IParallelMachine;
import dev.gtoceum.core.common.data.GTORecipeDataKeys;

import static com.gregtechceu.gtceu.api.multiblock.Predicates.*;
import static com.gregtechceu.gtceu.api.machine.multiblock.PartAbility.*;

public final class NanoForgeMachine extends SwarmMachine implements IOwnRecipeModifier {
    public static final ParamKey RIGHT_MODULE = module("right_module");
    public static final ParamKey BASIC_RIGHT_MODULE = module("basic_right_module");
    public static final ParamKey ADVANCED_RIGHT_MODULE = module("advanced_right_module");
    public static final ParamKey LEFT_MODULE = module("left_module");
    private static final PortKey RIGHT_OUT = PortKey.of("right_out");
    private static final PortKey LEFT_OUT = PortKey.of("left_out");

    public NanoForgeMachine(BlockEntityCreationInfo info) {
        super(info, GTMaterials.Carbon.get(), GTOMaterials.Amprosium.get(), GTOMaterials.Draconium.get());
    }

    public int structureTier() {
        if (installed(ADVANCED_RIGHT_MODULE) && installed(LEFT_MODULE)) return 3;
        return installed(RIGHT_MODULE) ? 2 : 1;
    }

    @Override
    public ModifierFunction getOwnModifier(GTRecipe recipe) {
        int tier = Math.min(swarmTier(), structureTier());
        int required = recipe.data.getIntOr(GTORecipeDataKeys.NANO_FORGE_TIER, 1);
        if (tier < required || required < 1) return ModifierFunction.NULL;
        long parallel = (long) swarmSize() << (tier - required);
        return r -> {
            var applied = IParallelMachine.accurateParallel(parallel).getModifier(this, r).apply(r);
            if (applied == null) return null;
            var oc = tier > required ? GTRecipeModifiers.OC_PERFECT_SUBTICK : GTRecipeModifiers.OC_NON_PERFECT_SUBTICK;
            return oc.getModifier(this, applied).apply(applied);
        };
    }

    public static IBlockPattern structure(MultiblockMachineDefinition definition) {
        return Structure.root(mainPiece())
                .symbols(Symbols.create()
                        .where('@', any())
                        .where('~', controller(definition))
                        .wherePart('A', blocks(GTOBlocks.NAQUADAH_ALLOY_CASING.get())
                                .or(abilities(IMPORT_ITEMS))
                                .or(abilities(EXPORT_ITEMS))
                                .or(abilities(IMPORT_FLUIDS))
                                .or(abilities(INPUT_LASER)))
                        .where('B', blocks(GTOBlocks.NAQUADAH_ALLOY_CASING.get()))
                        .where('C', GTOPredicates.frame(GTMaterials.Ruridit))
                        .where('D', blocks(GTBlocks.CASING_ASSEMBLY_LINE.get()))
                        .where('E', blocks(GTOBlocks.ADVANCED_ASSEMBLY_LINE_UNIT.get())))
                .atPort(RIGHT_OUT, Slot.choice(
                        Slot.optional(advancedRightPiece(), StructureModuleKeys.MODULE_IN).count(ADVANCED_RIGHT_MODULE),
                        Slot.optional(rightPiece(), StructureModuleKeys.MODULE_IN).count(BASIC_RIGHT_MODULE))
                        .count(RIGHT_MODULE))
                .atPort(LEFT_OUT, Slot.optional(leftPiece(), StructureModuleKeys.MODULE_IN).count(LEFT_MODULE))
                .build();
    }

    private static Piece mainPiece() {
        return Piece.start(RelativeDirection.LEFT, RelativeDirection.UP, RelativeDirection.FRONT)
                .aisle("         ", "         ", "         ", "         ", "         ", "         ", "         ", "         ", "         ", "         ", "         ", "         ", "    B    ", "    B    ", "    B    ", "    B    ", "    B    ", "    B    ", "    B    ", "    B    ", "         ", "         ", "         ", "         ", "         ", "         ", "         ", "         ", "         ", "         ", "         ", "         ", "         ", "         ", "         ", "         ", "         ", "         ")
                .aisle("  AAAAA  ", "         ", "         ", "         ", "         ", "         ", "         ", "         ", "   CBC   ", "   CBC   ", "   CBC   ", "   CBC   ", "   CBC   ", "   CBC   ", "   CBC   ", "   CBC   ", "   CBC   ", "   CBC   ", "   CBC   ", "   CBC   ", "   CBC   ", "   CBC   ", "   CBC   ", "   CBC   ", "         ", "         ", "         ", "         ", "         ", "         ", "         ", "         ", "         ", "         ", "         ", "         ", "         ", "         ")
                .aisle(" ABBBBBA ", "   CBC   ", "   CBC   ", "   CBC   ", "   CBC   ", "   CBC   ", "   CBC   ", "   CBC   ", "  CB BC  ", "  CB BC  ", "  CB BC  ", "  CB BC  ", "  BB BB  ", "  BB BB  ", "  BB BB  ", "  BB BB  ", "  BB BB  ", "  BB BB  ", "  BB BB  ", "  BB BB  ", "  CB BC  ", "  CB BC  ", "  CB BC  ", "  CB BC  ", "   CBC   ", "   CBC   ", "   CBC   ", "   CBC   ", "   CBC   ", "   CBC   ", "   CBC   ", "   CBC   ", "   CBC   ", "    C    ", "    C    ", "    C    ", "    C    ", "    C    ")
                .aisle("ABBBBBBBA", "   B B   ", "   B B   ", "   B B   ", "   B B   ", "   B B   ", "   B B   ", "   B B   ", "   B B   ", "   B B   ", "  B   B  ", "  B   B  ", "  B   B  ", "  B   B  ", "  B   B  ", " BB   BB ", " BB   BB ", "  B   B  ", "  B   B  ", "  B   B  ", "  B   B  ", "  B   B  ", "   B B   ", "   B B   ", "   B B   ", "   B B   ", "   B B   ", "   B B   ", "   B B   ", "   B B   ", "   B B   ", "   B B   ", "   B B   ", "    B    ", "    B    ", "    B    ", "    B    ", "    B    ")
                .aisle("ABBBBBBBA", "   B B   ", "   B B   ", "   B B   ", "   B B   ", "   B B   ", "   B B   ", "   B B   ", "   B B   ", "   B B   ", "  B   B  ", "  B   B  ", "  B   B  ", "  B   B  ", "  B   B  ", " BB   BB ", " BB   BB ", "  B   B  ", "  B   B  ", "  B   B  ", "  B   B  ", "  B   B  ", "   B B   ", "   B B   ", "   B B   ", "   B B   ", "   B B   ", "   B B   ", "   B B   ", "   B B   ", "   B B   ", "   B B   ", "   B B   ", "    B    ", "    B    ", "    B    ", "    B    ", "    B    ")
                .aisle("ABBBBBBBA", "   B B   ", "   B B   ", "   B B   ", "   B B   ", "   B B   ", "   B B   ", "   B B   ", "   B B   ", "   B B   ", "  B   B  ", "  B   B  ", "  B   B  ", "  B   B  ", "  B   B  ", " BB   BB ", " BB   BB ", "  B   B  ", "  B   B  ", "  B   B  ", "  B   B  ", "  B   B  ", "   B B   ", "   B B   ", "   B B   ", "   B B   ", "   B B   ", "   B B   ", "   B B   ", "   B B   ", "   B B   ", "   B B   ", "   B B   ", "    B    ", "    B    ", "    B    ", "    B    ", "    B    ")
                .aisle("ABBBBBBBA", "   B B   ", "   B B   ", "   B B   ", "   B B   ", "   B B   ", "   B B   ", "   B B   ", "   B B   ", "   B B   ", "  B   B  ", "  B   B  ", "  B   B  ", "  B   B  ", "  B   B  ", " BB   BB ", " BB   BB ", "  B   B  ", "  B   B  ", "  B   B  ", "  B   B  ", "  B   B  ", "   B B   ", "   B B   ", "   B B   ", "   B B   ", "   B B   ", "   B B   ", "   B B   ", "   B B   ", "   B B   ", "   B B   ", "   B B   ", "    B    ", "    B    ", "    B    ", "    B    ", "    B    ")
                .aisle(" ABBBBBA ", "   CBC   ", "   CBC   ", "   CBC   ", "   CBC   ", "   CBC   ", "   CBC   ", "   CBC   ", "  CB BC  ", "  CB BC  ", "  CB BC  ", "  CB BC  ", "  BB BB  ", "  BB BB  ", "  BB BB  ", "  BB BB  ", "  BB BB  ", "  BB BB  ", "  BB BB  ", "  BB BB  ", "  CB BC  ", "  CB BC  ", "  CB BC  ", "  CB BC  ", "   CBC   ", "   CBC   ", "   CBC   ", "   CBC   ", "   CBC   ", "   CBC   ", "   CBC   ", "   CBC   ", "   CBC   ", "    C    ", "    C    ", "    C    ", "    C    ", "    C    ")
                .aisle("  AA~AA  ", "         ", "         ", "         ", "         ", "         ", "         ", "         ", "   CBC   ", "   CBC   ", "   CBC   ", "   CBC   ", "   CBC   ", "   CBC   ", "   CBC   ", "   CBC   ", "   CBC   ", "   CBC   ", "   CBC   ", "   CBC   ", "   CBC   ", "   CBC   ", "   CBC   ", "   CBC   ", "         ", "         ", "         ", "         ", "         ", "         ", "         ", "         ", "         ", "         ", "         ", "         ", "         ", "         ")
                .port('~', RIGHT_OUT, RelativeDirection.BACK)
                .port('~', LEFT_OUT, RelativeDirection.BACK)
                .build();
    }

    private static Piece rightPiece() {
        return Piece.start(RelativeDirection.LEFT, RelativeDirection.UP, RelativeDirection.FRONT)
                .aisle("        BBBBBB ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ")
                .aisle("       BBBBBBBB", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ")
                .aisle("@      BBBBBBBB", "               ", "               ", "               ", "               ", "          BB   ", "          DD   ", "          BB   ", "               ", "               ", "               ", "               ", "          BB   ", "          DD   ", "          BB   ", "               ", "               ", "               ", "               ", "               ")
                .aisle("       BBBBBBBB", "          BB   ", "          BB   ", "          BB   ", "          BB   ", "         BBBB  ", "         DBBD  ", "         BBBB  ", "          BB   ", "          BB   ", "          BB   ", "          BB   ", "         BBBB  ", "         DBBD  ", "         BBBB  ", "               ", "               ", "               ", "               ", "               ")
                .aisle("       BBBBBBBB", "          BB   ", "          BB   ", "          BB   ", "          BB   ", "         BBBB  ", "         DBBD  ", "         BBBB  ", "          BB   ", "          BB   ", "          BB   ", "          BB   ", "B        BBBB  ", "B        DBBD  ", "B        BBBB  ", "B              ", "B              ", "B              ", "B              ", "B              ")
                .aisle("       BBBBBBBB", "               ", "               ", "               ", "               ", "          BB   ", "          DD   ", "          BB   ", "               ", "               ", "               ", "               ", "          BB   ", "          DD   ", "          BB   ", "               ", "               ", "               ", "               ", "               ")
                .aisle("       BBBBBBBB", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ")
                .aisle("        BBBBBB ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ")
                .port('@', StructureModuleKeys.MODULE_IN, RelativeDirection.FRONT)
                .build();
    }

    private static Piece advancedRightPiece() {
        return Piece.start(RelativeDirection.LEFT, RelativeDirection.UP, RelativeDirection.FRONT)
                .aisle("        BBBBBB ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ")
                .aisle("       BBBBBBBB", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ")
                .aisle("@      BBBBBBBB", "               ", "               ", "               ", "               ", "          BB   ", "          EE   ", "          BB   ", "               ", "               ", "               ", "               ", "          BB   ", "          EE   ", "          BB   ", "               ", "               ", "               ", "               ", "               ")
                .aisle("       BBBBBBBB", "          BB   ", "          BB   ", "          BB   ", "          BB   ", "         BBBB  ", "         EBBE  ", "         BBBB  ", "          BB   ", "          BB   ", "          BB   ", "          BB   ", "         BBBB  ", "         EBBE  ", "         BBBB  ", "               ", "               ", "               ", "               ", "               ")
                .aisle("       BBBBBBBB", "          BB   ", "          BB   ", "          BB   ", "          BB   ", "         BBBB  ", "         EBBE  ", "         BBBB  ", "          BB   ", "          BB   ", "          BB   ", "          BB   ", "B        BBBB  ", "B        EBBE  ", "B        BBBB  ", "B              ", "B              ", "B              ", "B              ", "B              ")
                .aisle("       BBBBBBBB", "               ", "               ", "               ", "               ", "          BB   ", "          EE   ", "          BB   ", "               ", "               ", "               ", "               ", "          BB   ", "          EE   ", "          BB   ", "               ", "               ", "               ", "               ", "               ")
                .aisle("       BBBBBBBB", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ")
                .aisle("        BBBBBB ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ", "               ")
                .port('@', StructureModuleKeys.MODULE_IN, RelativeDirection.FRONT)
                .build();
    }

    private static Piece leftPiece() {
        return Piece.start(RelativeDirection.LEFT, RelativeDirection.UP, RelativeDirection.FRONT)
                .aisle(" BBBBBB        ", "               ", "    CC         ", "  CC           ", "               ", "               ", "               ", "               ", "    CC         ", "  CC           ", "               ", "               ", "               ", "               ", "    CC         ", "  CC           ", "               ", "               ", "               ", "               ", "    CC         ", "  CC           ", "               ", "               ", "               ", "               ", "               ")
                .aisle("BBBBBBBB       ", "      C        ", "               ", "               ", " C             ", "               ", "               ", "      C        ", "               ", "               ", " C             ", "               ", "               ", "      C        ", "               ", "               ", " C             ", "               ", "               ", "      C        ", "               ", "               ", " C             ", "               ", "               ", "               ", "               ")
                .aisle("BBBBBBBB      @", "               ", "               ", "               ", "   BB          ", "C  EE          ", "   BB  C       ", "               ", "               ", "               ", "               ", "C              ", "       C       ", "               ", "   BB          ", "   BB          ", "   BB          ", "C  BB          ", "       C       ", "               ", "               ", "               ", "               ", "C              ", "   BB  C       ", "   EECC        ", "   BB          ")
                .aisle("BBBBBBBB       ", "   BB          ", "   BB          ", "   BB          ", "  BBBB         ", "C EBBE         ", "  BBBB C       ", "   BB          ", "   BB          ", "   BB          ", "   BB          ", "C  BB          ", "   BB  C       ", "   BB          ", "  BBBB         ", "  BBBB         ", "  BBBB         ", "C BBBB         ", "   BB  C       ", "   BB          ", "   BB          ", "   BB          ", "   BB          ", "C  BB          ", "  BBBB C       ", "  EBBE         ", "  BBBB         ")
                .aisle("BBBBBBBB       ", "   BB          ", "   BB          ", "   BB          ", "  BBBB         ", "  EBBE C       ", "C BBBB         ", "   BB          ", "   BB          ", "   BB          ", "   BB          ", "   BB  C       ", "C  BB          ", "   BB          ", "  BBBB         ", "  BBBB         ", "  BBBB         ", "  BBBB C       ", "C  BB          ", "   BB          ", "   BB          ", "   BB          ", "   BB          ", "   BB  C       ", "C BBBB         ", "  EBBE         ", "  BBBB         ")
                .aisle("BBBBBBBB       ", "               ", "               ", "               ", "   BB          ", "   EE  C       ", "C  BB          ", "               ", "               ", "               ", "               ", "       C       ", "C              ", "               ", "   BB          ", "   BB          ", "   BB          ", "   BB  C       ", "C              ", "               ", "               ", "               ", "               ", "       C       ", "C  BB          ", " CCEE          ", "   BB          ")
                .aisle("BBBBBBBB       ", " C             ", "               ", "               ", "      C        ", "               ", "               ", " C             ", "               ", "               ", "      C        ", "               ", "               ", " C             ", "               ", "               ", "      C        ", "               ", "               ", " C             ", "               ", "               ", "      C        ", "               ", "               ", "               ", "               ")
                .aisle(" BBBBBB        ", "               ", "  CC           ", "    CC         ", "               ", "               ", "               ", "               ", "  CC           ", "    CC         ", "               ", "               ", "               ", "               ", "  CC           ", "    CC         ", "               ", "               ", "               ", "               ", "  CC           ", "    CC         ", "               ", "               ", "               ", "               ", "               ")
                .port('@', StructureModuleKeys.MODULE_IN, RelativeDirection.FRONT)
                .build();
    }
}
