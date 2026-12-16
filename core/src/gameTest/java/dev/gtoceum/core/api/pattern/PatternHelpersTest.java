// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.pattern;

import com.gregtechceu.gtceu.api.multiblock.MultiPredicate;
import com.gregtechceu.gtceu.api.multiblock.PredicateContext;
import com.gregtechceu.gtceu.api.multiblock.Predicates;
import com.gregtechceu.gtceu.api.multiblock.util.RelativeDirection;

import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;

import dev.gtoceum.core.common.data.machines.MultiBlockA;
import dev.gtoceum.core.common.data.machines.MultiBlockB;
import dev.gtoceum.core.config.GTORules;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.Arrays;

import static com.gregtechceu.gtceu.api.multiblock.util.RelativeDirection.BACK;
import static com.gregtechceu.gtceu.api.multiblock.util.RelativeDirection.FRONT;
import static com.gregtechceu.gtceu.api.multiblock.util.RelativeDirection.LEFT;
import static com.gregtechceu.gtceu.api.multiblock.util.RelativeDirection.UP;

/** The stand-ins for GTOLib's piece transformations, which GTOCore's extension pieces use. */
public final class PatternHelpersTest {

    public static void check(GameTestHelper helper) {
        replaced(helper);
        portBehind(helper);
        remapped(helper);
        extensions(helper);
        blockDirection(helper);
        rules(helper);
        helper.succeed();
    }

    /** A piece's characters are replaced one for one, and the cell a port goes behind is left out. */
    private static void replaced(GameTestHelper helper) {
        var builder = Piece.start(LEFT, UP, FRONT).aisle("AB", "BA").aisle("AL", "BB");
        var original = builder.build();
        var piece = MultiBlockFileReader.replace("AL", "a ").apply(builder).build();
        helper.assertTrue(original.aisles.get(0)[0].equals("AB") && original.aisles.get(1)[0].equals("AL"),
                "Reusing the builder must leave both aisles of the original piece intact");
        helper.assertTrue(piece.aisles.get(0)[0].equals("aB") && piece.aisles.get(1)[0].equals("a "),
                "replace must map each character to the one at the same place, got " +
                        Arrays.deepToString(piece.aisles.toArray()));
        helper.assertTrue(refuses(() -> Piece.start(LEFT, UP, FRONT).aisle("AB").replace("AB", "a")),
                "replace must refuse two strings of different lengths");
    }

    /**
     * An extension's marked cell sits where the root's port block is, and its port goes on the cell behind it. A
     * cell of the extension may take the place of a root cell that accepts any block, and of no other.
     */
    private static void portBehind(GameTestHelper helper) {
        var root = Piece.start(LEFT, UP, FRONT)
                .aisle("XXXXX", "F###F", "XXXXX")
                .aisle("XXSXX", "F###F", "XXXXX")
                .port('S', PortKey.OUT, BACK)
                .build();
        var symbols = Symbols.create()
                .where('S', Predicates.any())
                .where('X', Predicates.blocks(Blocks.STONE))
                .where('F', Predicates.blocks(Blocks.IRON_BLOCK))
                .where('#', Predicates.any())
                .where('a', Predicates.blocks(Blocks.GOLD_BLOCK));
        // The marked cell meets the root's S, and the block under it meets a cell that accepts any block.
        var joined = OptionalPattern.join(root, PortKey.OUT,
                Slot.optional(extension("  L  ", "  A  ", "     "), PortKey.IN), symbols);
        helper.assertTrue(joined != null, "The extension must fit behind the root's port");
        if (joined != null) {
            String all = String.join("", joined.aisles.stream().flatMap(Arrays::stream).toList());
            helper.assertTrue(all.chars().filter(c -> c == 'S').count() == 1,
                    "The root's port block must stay where the extension's marked cell was");
            helper.assertTrue(all.chars().filter(c -> c == 'a').count() == 1,
                    "The extension's block must take the place of the root cell that accepts any block");
            helper.assertTrue(all.indexOf('@') < 0, "The port cell must not hold a block");
        }
        // The same extension with a block where the root has stone does not fit.
        helper.assertTrue(OptionalPattern.join(root, PortKey.OUT,
                Slot.optional(extension(" AL  ", "  A  ", "     "), PortKey.IN), symbols) == null,
                "An extension block must not take the place of a root block the structure defines");
        // A piece that declares a port on a symbol it does not hold cannot be joined.
        var unanchored = Piece.start(LEFT, UP, FRONT).aisle("  A  ").port('@', PortKey.IN, FRONT).build();
        helper.assertTrue(OptionalPattern.join(root, PortKey.OUT, Slot.optional(unanchored, PortKey.IN), symbols) == null,
                "A port on a symbol the piece does not hold must not join");
    }

    /** An extension of two aisles: the first empty, the second holding the marked cell and a block. */
    private static Piece extension(String... front) {
        var builder = Piece.start(LEFT, UP, FRONT).aisle("     ", "     ", "     ").aisle(front);
        var piece = MultiBlockFileReader.replace("AL", "a ").apply(MultiBlockFileReader.portBehind('L').apply(builder));
        return piece.port('@', PortKey.IN, FRONT).build();
    }

    /** A remapped piece's characters stand for the keys of its namespace, and its anchor for the remapped anchor. */
    private static void remapped(GameTestHelper helper) {
        var builder = Piece.start(LEFT, UP, FRONT).aisle("AB", "BB");
        builder.remap(2, 'A', new int[][] { { 0, 0, 1 } });
        var piece = builder.port(MultiBlockFileReader.REMAPPED_ANCHOR, PortKey.OUT, BACK).build();
        helper.assertTrue(piece.aisles.get(0)[0].equals("A "), "remap must leave the erased cell out");
        helper.assertTrue(piece.keyOf('A').equals(MultiBlockFileReader.REMAPPED_ANCHOR) &&
                        piece.keyOf('B').equals(MultiBlockFileReader.namespace(2, 'B')),
                "remap must give the anchor and the other characters their keys");
        helper.assertTrue(piece.charOf(MultiBlockFileReader.REMAPPED_ANCHOR) == 'A',
                "A port on the remapped anchor must find the anchor's cell");
        MultiPredicate anchor = Predicates.any();
        MultiPredicate named = Predicates.blocks(Blocks.STONE);
        var pattern = Structure.root(piece).symbols(Symbols.create()
                .where(MultiBlockFileReader.REMAPPED_ANCHOR, anchor)
                .where(MultiBlockFileReader.namespace(2, 'B'), named)).build();
        helper.assertTrue(pattern.getPredicates().get('A') == anchor && pattern.getPredicates().get('B') == named,
                "A remapped piece's cells must use the predicates of their keys");
        helper.assertTrue(refuses(() -> Piece.start(LEFT, UP, FRONT).aisle("BB").remap(2, 'A', new int[0][])),
                "remap must refuse a piece without its anchor");
        helper.assertTrue(refuses(() -> Piece.start(LEFT, UP, FRONT).aisle("AA").remap(2, 'A', new int[0][])),
                "remap must refuse a piece that holds its anchor twice");
    }

    /** The machines whose extension pieces the converter brought back offer them as a variant of their structure. */
    private static void extensions(GameTestHelper helper) {
        for (var definition : java.util.List.of(MultiBlockA.ELECTRIC_IMPLOSION_COMPRESSOR.get(),
                MultiBlockA.PETROCHEMICAL_PLANT.get(), MultiBlockB.WOOD_DISTILLATION.get(),
                MultiBlockB.FUEL_REFINING_COMPLEX.get())) {
            var pattern = definition.getStructurePatterns()
                    .get(MultiblockControllerMachine.DEFAULT_STRUCTURE).get();
            helper.assertTrue(pattern instanceof OptionalPattern optional && optional.variantCount() >= 1,
                    definition.getId() + " must offer its cross recipe extension");
        }
    }

    /** A block facing down in the structure matches; one facing anywhere else does not. */
    private static void blockDirection(GameTestHelper helper) {
        var predicate = GTOPredicates.blockDirection(Blocks.STICKY_PISTON, RelativeDirection.DOWN);
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(2, 3, 2));
        level.setBlock(pos, Blocks.STICKY_PISTON.defaultBlockState()
                .setValue(BlockStateProperties.FACING, Direction.DOWN), 3);
        helper.assertTrue(matches(predicate, level, pos), "A sticky piston facing down must match");
        level.setBlock(pos, Blocks.STICKY_PISTON.defaultBlockState()
                .setValue(BlockStateProperties.FACING, Direction.UP), 3);
        helper.assertTrue(!matches(predicate, level, pos), "A sticky piston facing up must not match");
        level.setBlock(pos, Blocks.PISTON.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.DOWN), 3);
        helper.assertTrue(!matches(predicate, level, pos), "Another block must not match");
        helper.assertTrue(refuses(() -> GTOPredicates.blockDirection(Blocks.STICKY_PISTON, FRONT)),
                "A horizontal direction must be refused until a predicate can read the controller");
    }

    private static boolean matches(MultiPredicate predicate, Level level, BlockPos pos) {
        var context = new PredicateContext(null);
        context.updateLevel(level);
        context.updatePos(pos);
        return predicate.expand().stream().anyMatch(base -> base.test(context));
    }

    /** The rules GTOCore's machines that are left out of the port read, at the normal preset. */
    private static void rules(GameTestHelper helper) {
        helper.assertTrue(GTORules.STEAM_CIRCUIT_PARALLELS.get() == 4 && GTORules.STEAM_CIRCUIT_DURATION.get() == 4 &&
                        GTORules.STEAM_CIRCUIT_STEAM_COST.get() == 4 && GTORules.STEAM_CIRCUIT_OUTPUT.get() == 2 &&
                        GTORules.STEAM_CIRCUIT_ENGRAVING.get() == 16,
                "The Large Steam Circuit Assembler's rules must hold GTOCore's normal preset");
        helper.assertTrue(GTORules.STEAM_SOLAR_RATE.get() == 15 && GTORules.LIGHTNING_ROD_BREAK.get() == 0.3 &&
                        GTORules.WIND_MILL_AMPERAGE.get() == 1 && GTORules.WIRELESS_CHARGER_AMOUNT.get() == 16 &&
                        GTORules.SIMPLE_PATTERN_BUFFER_SLOTS.get() == 0,
                "The solar, lightning, wind, charger and pattern buffer rules must hold the normal preset");
    }

    private static boolean refuses(Runnable action) {
        try {
            action.run();
            return false;
        } catch (IllegalArgumentException expected) {
            return true;
        }
    }
}
