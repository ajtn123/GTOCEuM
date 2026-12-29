// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.machine.game;

import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.mui.factory.MachineUIFactory;
import com.gregtechceu.gtceu.api.registry.registrate.entry.MachineEntry;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.common.data.ArcadeItems;
import dev.gtoceum.core.common.data.machines.ArcadeMachines;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelFutureListener;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.neoforged.neoforge.registries.RegisterEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/** Plays every game through its window, as a client does. */
@EventBusSubscriber(modid = GtoceumCore.ID)
public final class ArcadeTest {
    @SubscribeEvent
    public static void register(RegisterEvent event) {
        event.register(Registries.TEST_FUNCTION, tests -> {
            test(tests, "puzzles", ArcadeTest::puzzles);
            test(tests, "levels", ArcadeTest::levels);
            test(tests, "scores", ArcadeTest::scores);
            test(tests, "minesweeper", ArcadeTest::minesweeper);
            tests.register(GtoceumCore.id("gto_arcade_live"), ArcadeTest::live);
        });
    }

    private static void test(RegisterEvent.RegisterHelper<Consumer<GameTestHelper>> tests, String name, Consumer<GameTestHelper> test) {
        tests.register(GtoceumCore.id("gto_arcade_" + name), helper -> {
            test.accept(helper);
            helper.succeed();
        });
    }

    // Tools

    @SuppressWarnings("unchecked")
    private static <M extends GameMachine> M place(GameTestHelper helper, MachineEntry<MachineDefinition> entry, BlockPos at) {
        var pos = helper.absolutePos(at);
        helper.getLevel().setBlockAndUpdate(pos, entry.getBlock().defaultBlockState());
        var machine = MetaMachine.getMachine(helper.getLevel(), pos);
        if (!(machine instanceof GameMachine)) throw helper.assertionException("No game machine at " + at);
        return (M) machine;
    }

    private static GameWindow.View open(GameMachine machine, ServerPlayer player) {
        machine.opened(player);
        return new GameWindow.View(player);
    }

    /** A player who is not a fake one, with a connection that sends nothing. */
    private static ServerPlayer player(GameTestHelper helper) { return player(helper, "arcade-player"); }

    static ServerPlayer player(GameTestHelper helper, String name) {
        var level = helper.getLevel();
        var profile = new GameProfile(UUID.randomUUID(), name);
        var player = new ServerPlayer(level.getServer(), level, profile, ClientInformation.createDefault());
        new ServerGamePacketListenerImpl(level.getServer(), new Connection(PacketFlow.SERVERBOUND), player,
                CommonListenerCookie.createInitial(profile, false)) {
            @Override public void send(Packet<?> packet, @Nullable ChannelFutureListener listener) {}
        };
        return player;
    }

    private static boolean named(Sheet.Cell cell, String name) {
        return cell.label.getContents() instanceof TranslatableContents text ? text.getKey().equals("gtoceum_core.game." + name) || text.getKey().equals(name)
                : cell.label.getString().equals(name);
    }

    /** Clicks the button with this text, and returns whether it was there and enabled. */
    static boolean press(Sheet sheet, ServerPlayer player, String name) {
        for (int s = 0; s < sheet.sections.size(); s++) {
            var cells = sheet.sections.get(s).cells;
            for (int c = 0; c < cells.size(); c++) {
                if (cells.get(c).button && named(cells.get(c), name)) return sheet.click(player, s, c, cells.get(c).token, 1);
            }
        }
        return false;
    }

    private static boolean side(GameMachine machine, GameWindow.View view, String name) {
        return press(machine.side(view), view.player, name);
    }

    private static boolean setting(GameMachine machine, GameWindow.View view, String name) {
        view.tab = 1;
        boolean pressed = press(machine.page(view), view.player, name);
        view.tab = 0;
        return pressed;
    }

    private static long[] record(GameTestHelper helper, String board, UUID player) {
        return GameRecords.get(helper.getLevel().getServer()).rows(board).get(player.toString());
    }

    static void equal(GameTestHelper helper, long expected, long actual, String what) {
        helper.assertTrue(expected == actual, what + ": expected " + expected + ", got " + actual);
    }

    // Tests

    private static void puzzles(GameTestHelper helper) {
        var player = player(helper);
        var other = player(helper);
        var random = helper.getLevel().getRandom();

        // Every tab of every machine can be sent and read back.
        for (var entry : ArcadeMachines.ALL) {
            GameMachine machine = place(helper, entry, new BlockPos(1, 2, 1));
            // A player can open one window in a tick.
            var visitor = player(helper);
            MachineUIFactory.INSTANCE.open(visitor, machine);
            helper.assertTrue(visitor.containerMenu != visitor.inventoryMenu, entry.getId() + " opens no window");
            visitor.doCloseContainer();
            var view = open(machine, player);
            for (view.tab = 0; view.tab < machine.tabs().size(); view.tab++) {
                var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess(), ConnectionType.NEOFORGE);
                boolean board = machine.board(view) != GameWindow.Host.NO_BOARD;
                var sent = board ? machine.side(view) : machine.page(view);
                sent.write(buf);
                var read = Sheet.read(buf);
                equal(helper, 0, buf.readableBytes(), entry.getId() + " unread bytes");
                equal(helper, sent.sections.size(), read.sections.size(), entry.getId() + " sections");
                if (board) machine.writeBoard(buf, view);
            }
            helper.getLevel().removeBlock(machine.getBlockPos(), false);
        }

        NumberPuzzleMachine tiles = place(helper, ArcadeMachines.NUMBER_PUZZLE, new BlockPos(1, 2, 1));
        var view = open(tiles, player);
        helper.assertTrue(NumberPuzzleRules.isSolvable(tiles.cells(), 3) && !NumberPuzzleRules.isSolved(tiles.cells(), 3), "Bad start");
        System.arraycopy(new int[] {1, 2, 3, 4, 5, 6, 7, 0, 8}, 0, tiles.cells(), 0, 9);
        tiles.play(view, new int[] {0});
        tiles.play(view, new int[] {99});
        equal(helper, 0, tiles.balance(), "Moves away from the gap");
        tiles.play(view, new int[] {8});
        equal(helper, 1, tiles.balance(), "3×3 reward");
        helper.assertTrue(record(helper, "number_puzzle/0", player.getUUID()) != null, "No time for the number puzzle");
        var rows = Leaderboard.NUMBER_PUZZLE.rows(GameRecords.get(helper.getLevel().getServer()), 0, 0);
        helper.assertTrue(!rows.isEmpty() && rows.getFirst().size() == 2, "The leaderboard does not show the time");
        helper.assertTrue(setting(tiles, view, "8×8") && tiles.cells().length == 64, "Cannot choose 8×8");

        // Coins come out of the balance into the inventory, and others cannot play once the owner forbids it.
        helper.assertTrue(side(tiles, view, "withdraw"), "Cannot take the coins");
        equal(helper, 1, player.getInventory().countItem(ArcadeItems.GAME_COINS[0].get()), "Coins taken");
        helper.assertFalse(side(tiles, view, "withdraw"), "Took coins twice");
        tiles.setOwnerUUID(player.getUUID());
        var guest = open(tiles, other);
        helper.assertFalse(setting(tiles, guest, "allow_others"), "A guest changed who can play");
        helper.assertTrue(setting(tiles, view, "allow_others"), "The owner cannot change who can play");
        helper.assertFalse(tiles.allows(other), "A guest can still play");
        helper.assertTrue(tiles.allows(player), "The owner cannot play");

        Game24Machine cards = place(helper, ArcadeMachines.GAME_24, new BlockPos(3, 2, 1));
        view = open(cards, player);
        for (int i = 0; i < 10; i++) {
            equal(helper, 0, cards.balance(), "Coins before ten puzzles");
            for (int token : answer(cards.numbers())) cards.play(view, new int[] {token});
            cards.play(view, new int[] {Game24Machine.SUBMIT});
            helper.assertTrue(side(cards, view, "game_24.next"), "No next puzzle");
        }
        equal(helper, 15, cards.balance(), "Reward for ten puzzles");
        // All ten were solved in the same tick, so there is no time to keep.
        helper.assertTrue(record(helper, "game_24/1", player.getUUID()) == null, "A run without time was kept");
        cards.play(view, new int[] {0});
        cards.play(view, new int[] {0});
        cards.play(view, new int[] {Game24Machine.SUBMIT});
        helper.assertTrue(side(cards, view, "game_24.hint") && !side(cards, view, "game_24.hint"), "The hint works once");

        SudokuMachine sudoku = place(helper, ArcadeMachines.SUDOKU, new BlockPos(5, 2, 1));
        view = open(sudoku, player);
        long paid = 0, slowest = 0;
        for (var difficulty : SudokuRules.Difficulty.ALL) for (var variant : SudokuVariant.ALL) {
            long before = System.nanoTime();
            sudoku.start(player, difficulty.ordinal(), variant.ordinal());
            slowest = Math.max(slowest, System.nanoTime() - before);
            if (variant == SudokuVariant.KILLER) {
                // These start without digits, so only the maker knows the answer.
                var seed = SudokuRules.createSeed(random, difficulty, variant.mask());
                helper.assertTrue(SudokuSolver.isComplete(seed.constraints(), new int[SudokuRules.CELLS], seed.solution()), "Bad cages");
                var wrong = seed.solution().clone();
                wrong[0] = wrong[0] % 9 + 1;
                helper.assertFalse(SudokuSolver.isComplete(seed.constraints(), new int[SudokuRules.CELLS], wrong), "Accepts a wrong digit");
                continue;
            }
            var board = sudoku.givens().clone();
            helper.assertTrue(complete(board, sudoku.constraints()), "No answer for " + difficulty + " " + variant);
            for (int cell = 0; cell < board.length; cell++) {
                if (sudoku.givens()[cell] != 0) continue;
                sudoku.play(view, new int[] {cell, SudokuMachine.SELECT});
                sudoku.play(view, new int[] {cell, board[cell]});
            }
            paid += SudokuRules.reward(difficulty, variant);
            equal(helper, paid, sudoku.balance(), "Reward for " + difficulty + " " + variant);
        }
        GtoceumCore.LOGGER.info("Slowest Sudoku took {} ms", slowest / 1_000_000);
        for (int i = 0; i < 20; i++) {
            var regions = JigsawLayout.generate(random);
            helper.assertTrue(regions == null || JigsawLayout.isValid(regions), "Bad jigsaw");
        }

        // Breaking a machine drops what it owes.
        var pos = sudoku.getBlockPos();
        helper.getLevel().destroyBlock(pos, false);
        long dropped = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(2)).stream()
                .mapToLong(item -> Coins.GAME.value(item.getItem()) * item.getItem().getCount()).sum();
        equal(helper, paid, dropped, "Coins dropped");
    }

    /** The answer in the game's own notation, turned into moves. */
    private static int[] answer(int[] numbers) {
        var used = new boolean[numbers.length];
        var text = Game24Rules.create().hint(numbers).replace(" ", "");
        var tokens = new int[text.length()];
        int count = 0;
        for (int i = 0; i < text.length(); i++) {
            int token = -1;
            if (Character.isDigit(text.charAt(i))) {
                int end = i;
                while (end < text.length() && Character.isDigit(text.charAt(end))) end++;
                int value = Integer.parseInt(text.substring(i, end));
                for (int n = 0; n < numbers.length && token < 0; n++) if (!used[n] && numbers[n] == value) token = n;
                used[token] = true;
                i = end - 1;
            } else {
                for (int t = Game24Rules.ADD; t < Game24Rules.TOKEN_COUNT; t++) {
                    if (text.substring(i, i + 1).equals(Game24Rules.tokenText(t))) token = t;
                }
            }
            tokens[count++] = token;
        }
        return Arrays.copyOf(tokens, count);
    }

    private static boolean complete(int[] board, SudokuConstraints constraints) {
        var used = new int[constraints.rules().unitCount()];
        for (int cell = 0; cell < board.length; cell++) {
            int digit = board[cell];
            board[cell] = 0;
            if (digit != 0) SudokuSolver.assign(board, constraints, used, cell, digit);
        }
        return search(board, constraints, used);
    }

    private static boolean search(int[] board, SudokuConstraints constraints, int[] used) {
        int best = -1, options = 0;
        for (int cell = 0; cell < board.length; cell++) {
            if (board[cell] != 0) continue;
            int found = SudokuSolver.candidates(constraints, board, used, cell);
            if (best < 0 || Integer.bitCount(found) < Integer.bitCount(options)) {
                best = cell;
                options = found;
            }
        }
        if (best < 0) return true;
        for (int digit = 1; digit <= 9; digit++) {
            // The solver keeps digit 1 in the lowest bit.
            if ((options >> digit - 1 & 1) == 0) continue;
            SudokuSolver.assign(board, constraints, used, best, digit);
            if (search(board, constraints, used)) return true;
            SudokuSolver.unassign(board, constraints, used, best, digit);
        }
        return false;
    }

    private static void levels(GameTestHelper helper) {
        var player = player(helper);
        for (int mode = 0; mode < 2; mode++) for (int i = 0; i < KlotskiRules.LEVEL_COUNT; i++) {
            var level = KlotskiRules.level(mode, i);
            var start = level.initialPositions();
            helper.assertTrue(level.minMoves() > 0 && !KlotskiRules.isSolved(level, start), "Klotski level " + i + " is solved");
            var taken = new boolean[KlotskiRules.BOARD_SIZE * KlotskiRules.BOARD_SIZE];
            for (var block : level.blocks()) for (int x = 0; x < block.width(); x++) for (int y = 0; y < block.height(); y++) {
                int cell = (block.y() + y) * KlotskiRules.BOARD_SIZE + block.x() + x;
                helper.assertFalse(taken[cell], "Blocks overlap in Klotski level " + i);
                taken[cell] = true;
            }
        }
        for (int i : new int[] {0, 100, 400, 999}) {
            equal(helper, KlotskiRules.level(0, i).minMoves(), slides(KlotskiRules.level(0, i)).size(), "Shortest solution of level " + i);
        }
        for (int i = 0; i < SokobanRules.LEVEL_COUNT; i++) {
            var level = SokobanRules.level(i);
            long goals = 0;
            for (char tile : level.tiles()) if (tile == SokobanRules.GOAL) goals++;
            equal(helper, goals, level.boxes().length, "Boxes of Sokoban level " + i);
            helper.assertFalse(SokobanRules.isSolved(level, level.boxes()), "Sokoban level " + i + " is solved");
            helper.assertFalse(SokobanRules.wall(level, level.playerCell()), "The player stands in a wall in level " + i);
        }

        KlotskiMachine klotski = place(helper, ArcadeMachines.KLOTSKI, new BlockPos(1, 2, 1));
        var view = open(klotski, player);
        for (int i = 0; i < 17; i++) {
            helper.assertFalse(side(klotski, view, "next_level"), "The next level is open too early");
            for (var move : slides(klotski.data())) klotski.play(view, move);
            equal(helper, 3 * (i + 1), GameRecords.totalStars(record(helper, "klotski/0", player.getUUID())), "Stars");
            equal(helper, i < 16 ? 0 : KlotskiRules.CAMPAIGN_REWARD, klotski.balance(), "Reward for stars");
            helper.assertTrue(side(klotski, view, "next_level"), "The next level is not open");
        }

        SokobanMachine sokoban = place(helper, ArcadeMachines.SOKOBAN, new BlockPos(3, 2, 1));
        view = open(sokoban, player);
        var path = walk(sokoban.data());
        equal(helper, sokoban.data().bestMoves(), path.size(), "Shortest walk");
        for (int direction : path) sokoban.play(view, new int[] {direction});
        helper.assertTrue(GameRecords.stars(record(helper, "sokoban", player.getUUID()), 0) > 0, "No stars for Sokoban");
        helper.assertTrue(side(sokoban, view, "next_level"), "The second Sokoban level is not open");
    }

    /** The shortest solution, where a slide of any length is one move. */
    private static List<int[]> slides(KlotskiRules.LevelData level) {
        record Step(Step before, int[] positions, int[] move) {}
        var seen = new HashSet<List<Integer>>();
        var queue = new ArrayDeque<Step>();
        queue.add(new Step(null, level.initialPositions(), null));
        while (!queue.isEmpty()) {
            var step = queue.remove();
            if (KlotskiRules.isSolved(level, step.positions)) {
                var moves = new ArrayDeque<int[]>();
                for (; step.move != null; step = step.before) moves.addFirst(step.move);
                return List.copyOf(moves);
            }
            for (int block = 0; block < level.blocks().length; block++) for (int sign = -1; sign <= 1; sign += 2) {
                var shape = level.blocks()[block];
                if (!shape.horizontal() && !shape.vertical()) continue;
                for (int by = sign; ; by += sign) {
                    int x = step.positions[2 * block] + (shape.horizontal() ? by : 0);
                    int y = step.positions[2 * block + 1] + (shape.horizontal() ? 0 : by);
                    if (!KlotskiRules.canSlide(level, step.positions, block, x, y)) break;
                    var next = step.positions.clone();
                    next[2 * block] = x;
                    next[2 * block + 1] = y;
                    if (seen.add(Arrays.stream(next).boxed().toList())) queue.add(new Step(step, next, new int[] {block, x, y}));
                }
            }
        }
        return List.of();
    }

    private static List<Integer> walk(SokobanRules.LevelData level) {
        record Step(Step before, int player, int[] boxes, int direction) {}
        var seen = new HashSet<List<Integer>>();
        var queue = new ArrayDeque<Step>();
        queue.add(new Step(null, level.playerCell(), level.boxes(), -1));
        while (!queue.isEmpty()) {
            var step = queue.remove();
            if (SokobanRules.isSolved(level, step.boxes)) {
                var moves = new ArrayDeque<Integer>();
                for (; step.before != null; step = step.before) moves.addFirst(step.direction);
                return List.copyOf(moves);
            }
            for (int direction = 0; direction < 4; direction++) {
                var boxes = step.boxes.clone();
                int player = SokobanRules.step(level, step.player, boxes, direction);
                if (player < 0) continue;
                var key = new java.util.ArrayList<>(Arrays.stream(boxes).sorted().boxed().toList());
                key.add(player);
                if (seen.add(key)) queue.add(new Step(step, player, boxes, direction));
            }
        }
        return List.of();
    }

    private static void scores(GameTestHelper helper) {
        var player = player(helper);
        var other = player(helper);
        var random = helper.getLevel().getRandom();

        Game2048Machine merge = place(helper, ArcadeMachines.GAME_2048, new BlockPos(1, 2, 1));
        var view = open(merge, player);
        for (int i = 0; i < 40_000 && merge.balance() == 0; i++) {
            merge.play(view, new int[] {i % 50 == 49 ? 3 : i % 5 == 4 ? 2 : i % 2});
            if (i % 2000 == 1999) side(merge, view, "restart");
        }
        var best = record(helper, "game_2048", player.getUUID());
        helper.assertTrue(merge.balance() > 0 && best != null && best[0] > 2000, "2048 never paid");

        JustGet10Machine groups = place(helper, ArcadeMachines.JUST_GET_10, new BlockPos(3, 2, 1));
        view = open(groups, player);
        for (int i = 0; i < 400_000 && groups.balance() == 0; i++) {
            groups.play(view, new int[] {random.nextInt(JustGet10Rules.CELL_COUNT)});
            if (i % 4000 == 3999) side(groups, view, "restart");
        }
        helper.assertTrue(groups.balance() > 0 && record(helper, "just_get_10", player.getUUID()) != null, "Just Get UHV never paid");

        // A round that two players touch pays, but nobody gets the record.
        SlideyMachine bars = place(helper, ArcadeMachines.SLIDEY, new BlockPos(5, 2, 1));
        view = open(bars, player);
        open(bars, other);
        // A single bar above the bottom row drops into its last gap when moved right.
        // Restore just the position. The machine tracks the players, combo, score and payout.
        var position = new CompoundTag();
        position.putInt("count", 3);
        position.putIntArray("blocks", Arrays.copyOf(new int[] {
                9, 0, 4, 0,  9, 4, 4, 1,  8, 7, 1, 2
        }, SlideyRules.MAX_BLOCKS * SlideyRules.STRIDE));
        for (int game = 0; game < 2; game++) {
            long before = bars.balance();
            for (int i = 0; i < 5; i++) {
                bars.getSyncDataHolder().deserializeNBT(helper.getLevel().registryAccess(), position.copy());
                bars.play(view, new int[] {8, 7, 1});
            }
            helper.assertTrue(side(bars, view, "restart") && bars.balance() > before, "Slidey payout for round " + game);
            var result = record(helper, "slidey", player.getUUID());
            helper.assertTrue(game == 0 ? result == null : result != null && result[0] >= 1500 && result[2] >= 5,
                    "Only a solo Slidey round should set a record");
            helper.assertTrue(record(helper, "slidey", other.getUUID()) == null, "Second player got a shared record");
        }

        // Higher levels lean toward fewer empty cells, but all amounts stay possible.
        for (int level = 0; level <= 5; level++) {
            var seen = new HashSet<Integer>();
            for (int i = 0; i < 2000; i++) {
                var row = new int[SlideyRules.MAX_BLOCKS * SlideyRules.STRIDE];
                int count = SlideyRules.appendGeneratedRow(row, 0, 0, random, level * SlideyRules.RAMP_EVERY);
                int empty = SlideyRules.COLS;
                for (int block = 0; block < count; block++) empty -= SlideyRules.blockLength(row, block);
                seen.add(empty);
            }
            helper.assertTrue(seen.equals(Set.of(2, 3, 4, 5)), "Empty cells in the rows of level " + level + ": " + seen);
        }

        // The machines pay back about what the original odds give.
        for (var rules : List.of(SlotMachineRules.CLASSIC, SlotMachineRules.WIDE)) {
            long won = 0;
            int spins = 200_000;
            for (int i = 0; i < spins; i++) won += rules.spin(random, 5).reward();
            double share = won / (5.0 * spins);
            GtoceumCore.LOGGER.info("{} reels return {}", rules.layout().reelCount(), share);
            helper.assertTrue(share > 0.6 && share < 1.3, "Slot machine returns " + share);
        }
        for (var coins : Coins.values()) {
            var seen = new HashMap<Object, Integer>();
            for (int tier = 0; tier < coins.count(); tier++) {
                helper.assertTrue(seen.put(coins.item(tier), tier) == null, "Two coins of " + coins + " are the same item");
                equal(helper, coins.value(tier), coins.value(new ItemStack(coins.item(tier))), "Coin value");
            }
        }
    }

    private static void minesweeper(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = player(helper);
        var friend = player(helper);
        MinesweeperMachine mines = place(helper, ArcadeMachines.MINESWEEPER_CORE, new BlockPos(1, 40, 14));
        var view = open(mines, player);

        level.setBlockAndUpdate(mines.cellAt(4), ArcadeMachines.SUDOKU.getBlock().defaultBlockState());
        mines.unfold(player);
        helper.assertFalse(side(mines, view, "minesweeper.pack_up"), "The board covers another block");
        level.removeBlock(mines.cellAt(4), false);
        helper.assertTrue(side(mines, view, "minesweeper.unfold"), "Cannot lay out the board");

        clearBoard(helper, mines, player, friend);
        equal(helper, 3, mines.balance(), "Beginner reward");
        var both = GameRecords.get(level.getServer()).rows("minesweeper/0");
        // Cleared within one tick, so there is no time to keep.
        helper.assertTrue(both.keySet().stream().noneMatch(key -> key.contains(player.getStringUUID())), "A clear without time was kept");

        // A lost board pays nothing, and shows the mines.
        helper.assertTrue(side(mines, view, "restart"), "Cannot start again");
        mines.click(mines.cellAt(0), player, false);
        int mine = 0;
        while (!mines.mines()[mine]) mine++;
        mines.click(mines.cellAt(mine), player, true);
        mines.click(mines.cellAt(mine), player, false);
        equal(helper, 10, level.getBlockState(mines.cellAt(mine)).getValue(MinesweeperCell.STATE), "Flag");
        mines.click(mines.cellAt(mine), player, true);
        mines.click(mines.cellAt(mine), player, false);
        equal(helper, 12, level.getBlockState(mines.cellAt(mine)).getValue(MinesweeperCell.STATE), "Mine");
        equal(helper, 3, mines.balance(), "Balance after a mine");

        // The campaign pays once for each level, and opens them one after the other.
        helper.assertFalse(setting(mines, view, "2"), "The second level is open");
        for (int i = 0; i < 2; i++) {
            if (i == 0) helper.assertTrue(setting(mines, view, "1"), "Cannot choose the first level");
            mines.unfold(player);
            clearBoard(helper, mines, player, player);
            equal(helper, 18, mines.balance(), "Balance after the first level");
            mines.packUp();
        }
        helper.assertTrue(setting(mines, view, "2"), "The second level is not open");
        mines.unfold(player);
        var corner = mines.cellAt(0);
        level.removeBlock(mines.getBlockPos(), false);
        helper.assertTrue(level.isEmptyBlock(corner), "The board stays after the machine is gone");

        for (var preset : MinesweeperRules.Difficulty.ALL) {
            if (preset.custom()) continue;
            var board = MinesweeperBoardGenerator.generate(level.getRandom(), level.getSeed(), 0, preset.width(), preset.height(),
                    preset.mineCount(), 0);
            helper.assertTrue(Arrays.equals(board.mines(), MinesweeperBoardGenerator.layout(preset.width(), preset.height(),
                    preset.mineCount(), board.seed(), 0)), "The seed does not give the same board");
        }
    }

    private static void clearBoard(GameTestHelper helper, MinesweeperMachine mines, ServerPlayer first, ServerPlayer second) {
        mines.click(mines.cellAt(0), first, false);
        for (int cell = 0; cell < mines.mines().length; cell++) {
            if (!mines.mines()[cell]) mines.click(mines.cellAt(cell), cell % 2 == 0 ? first : second, false);
        }
    }

    /** Games that run with the ticks of the world. */
    private static void live(GameTestHelper helper) {
        var player = player(helper);
        SlotMachine slots = place(helper, ArcadeMachines.WIDE_SLOT_MACHINE, new BlockPos(1, 2, 1));
        var slotView = open(slots, player);
        helper.assertFalse(side(slots, slotView, "slots.spin"), "Spins without coins");
        player.getInventory().add(new ItemStack(Coins.TECH.item(1), 64));
        var insert = slots.side(slotView).sections.stream().flatMap(section -> section.cells.stream())
                .filter(cell -> cell.button && !cell.icon.isEmpty()).toList();
        equal(helper, 1, insert.size(), "Coins to insert");
        press(slots.side(slotView), player, "");
        equal(helper, 512, slots.balance(), "Balance after 64 cupronickel coins");
        helper.assertTrue(side(slots, slotView, "slots.spin"), "Does not spin");
        equal(helper, 507, slots.balance(), "Balance after the bet");
        helper.assertFalse(side(slots, slotView, "withdraw") || side(slots, slotView, "slots.spin"), "Buttons work during a spin");

        TetrisMachine tetris = place(helper, ArcadeMachines.TETRIS, new BlockPos(3, 2, 1));
        var tetrisView = open(tetris, player);
        for (int i = 0; i < 8; i++) tetris.play(tetrisView, new int[] {i % 4 == 0 ? TetrisMachine.DROP : i % 4});
        helper.onEachTick(() -> {
            if (helper.getTick() < 20) tetris.watched(tetrisView);
        });
        helper.runAtTickTime(30, () -> {
            var row = record(helper, Leaderboard.SLOTS, player.getUUID());
            helper.assertTrue(row != null && row[0] == 1 && row[1] == 5, "The spin is not in the records");
            equal(helper, 507 + row[2], slots.balance(), "Balance after the spin");
            player.getInventory().clearContent();
            helper.assertTrue(side(slots, slotView, "withdraw"), "Cannot take the coins");
            long coins = player.getInventory().getNonEquipmentItems().stream().mapToLong(stack -> Coins.TECH.value(stack) * stack.getCount()).sum();
            equal(helper, 507 + row[2], coins, "Coins taken");
        });
        // Nobody watches, so the piece that falls is the last one until the window opens again.
        helper.runAtTickTime(20 + 22 * TetrisRules.ROWS + 10, () -> {
            int waiting = tetris.revision();
            helper.runAfterDelay(30, () -> {
                equal(helper, waiting, tetris.revision(), "The game goes on without a player");
                tetris.opened(player);
                int running = tetris.revision();
                helper.runAfterDelay(30, () -> {
                    helper.assertTrue(tetris.revision() > running, "The game does not go on");
                    tetris.watched(tetrisView);
                    for (int i = 0; i < 40; i++) tetris.play(tetrisView, new int[] {TetrisMachine.DROP});
                    var row = record(helper, "tetris", player.getUUID());
                    helper.assertTrue(row != null && row[0] > 0, "No score for a finished game");
                    helper.succeed();
                });
            });
        });
    }
}
