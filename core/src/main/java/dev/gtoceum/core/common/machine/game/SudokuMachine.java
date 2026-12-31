// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/common/machine/noenergy/game/sudoku/SudokuMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: The same game for our window and GregTech Modern 8.
package dev.gtoceum.core.common.machine.game;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.utils.FormattingUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Sudoku with six difficulties and eight sets of rules. Harder rules pay more. */
public final class SudokuMachine extends GameMachine {
    static final List<Component> DIFFICULTIES = Arrays.stream(SudokuRules.Difficulty.ALL)
            .<Component>map(value -> text("difficulty." + value.name().toLowerCase(Locale.ROOT))).toList();
    static final List<Component> VARIANTS = Arrays.stream(SudokuVariant.ALL)
            .<Component>map(value -> text("sudoku." + value.name().toLowerCase(Locale.ROOT))).toList();
    /** The second number of a move; the first is the cell. 1 to 9 enter a digit. */
    public static final int SELECT = 0, NOTES = 10;

    @SaveField private int difficulty;
    @SaveField private int variant;
    @SaveField private int[] givens = {};
    @SaveField private int[] values = {};
    @SaveField private int[] notes = {};
    @SaveField private int[] regions = {};
    @SaveField private int[] cages = {};
    @SaveField private int[] totals = {};
    @SaveField private int[] marks = {};
    @SaveField private int selected = -1;
    @SaveField private boolean writesNotes;
    @SaveField private int status;
    @SaveField private long started;
    @SaveField private long finished;

    public SudokuMachine(BlockEntityCreationInfo info) { super(info); }

    @Override protected Board board() { return Board.SUDOKU; }

    @Override protected Leaderboard leaderboard() { return Leaderboard.SUDOKU; }

    private SudokuRules.Difficulty difficulty() { return SudokuRules.Difficulty.ALL[difficulty]; }

    private SudokuVariant variant() { return SudokuVariant.ALL[variant]; }

    SudokuConstraints constraints() { return SudokuConstraints.of(variant(), regions, cages, totals, marks); }

    int[] givens() { return givens; }

    @Override protected void ensureStarted() {
        if (status == IDLE || givens.length != SudokuRules.CELLS) start(null, difficulty, variant);
    }

    void start(ServerPlayer player, int difficulty, int variant) {
        this.difficulty = difficulty;
        this.variant = variant;
        var puzzle = SudokuRules.createPuzzle(random(), difficulty(), variant());
        givens = puzzle.givens();
        // Boards without irregular regions or cages keep no map of them.
        regions = variant().replacesBoxes() ? puzzle.jigsawMap() : new int[0];
        totals = puzzle.cageTotals();
        cages = totals.length > 0 ? puzzle.cageOf() : new int[0];
        marks = puzzle.marks();
        values = new int[SudokuRules.CELLS];
        notes = new int[SudokuRules.CELLS];
        selected = -1;
        writesNotes = false;
        started = now();
        status = PLAYING;
        begin(player);
        changed();
    }

    private void enter(int digit) {
        if (status != PLAYING || selected < 0 || givens[selected] != 0) return;
        if (writesNotes) {
            if (values[selected] == 0) notes[selected] ^= 1 << digit - 1;
        } else {
            values[selected] = values[selected] == digit ? 0 : digit;
            notes[selected] = 0;
            if (SudokuSolver.isComplete(constraints(), givens, values)) solved();
        }
        changed();
    }

    private void solved() {
        status = OVER;
        finished = Math.max(1, now() - started);
        addBalance(SudokuRules.reward(difficulty(), variant()));
        var records = records();
        if (records != null && recordHolder() != null) {
            records.time(leaderboard().id() + "/" + difficulty + "/" + variant, recordHolder().toString(), finished, now());
        }
    }

    private void toggleNotes() {
        writesNotes = !writesNotes;
        changed();
    }

    @Override public void play(GameWindow.View view, int[] move) {
        if (move.length != 2) return;
        if (move[1] == NOTES) {
            toggleNotes();
        } else if (move[1] >= 1 && move[1] <= 9) {
            enter(move[1]);
        } else if (move[1] == SELECT && move[0] >= 0 && move[0] < SudokuRules.CELLS) {
            selected = move[0];
            changed();
        }
    }

    @Override protected void side(Sheet sheet, GameWindow.View view) {
        var info = sheet.section(1);
        info.text(DIFFICULTIES.get(difficulty));
        info.text(VARIANTS.get(variant)).tip(text("sudoku.rule." + variant().name().toLowerCase(Locale.ROOT)));
        info.text(text("pays", number(SudokuRules.reward(difficulty(), variant()))));
        if (status == PLAYING) info.clock(text("time"), started);
        else info.text(FormattingUtil.labeled("gtoceum_core.game.time", duration(finished)));
        var keys = sheet.section(3);
        for (int i = 1; i <= 9; i++) {
            int digit = i;
            long used = java.util.stream.IntStream.range(0, SudokuRules.CELLS)
                    .filter(cell -> SudokuRules.displayedValue(givens, values, cell) == digit).count();
            keys.button(Component.literal(String.valueOf(i)), () -> enter(digit)).enabled(status == PLAYING)
                    .selected(used == 9).tip(text("sudoku.used", used));
        }
        var buttons = sheet.section(1);
        buttons.button(text("sudoku.notes"), this::toggleNotes).selected(writesNotes).enabled(status == PLAYING);
        buttons.button(text("restart"), (player, times) -> start(player, difficulty, variant));
    }

    @Override protected void settings(Sheet sheet, GameWindow.View view) {
        var levels = sheet.section(text("difficulty"), 3);
        for (int i = 0; i < DIFFICULTIES.size(); i++) {
            int value = i;
            levels.button(DIFFICULTIES.get(i), (player, times) -> start(player, value, variant)).selected(i == difficulty)
                    .enabled(i != difficulty)
                    .tip(text("pays", number(SudokuRules.reward(SudokuRules.Difficulty.ALL[i], variant()))));
        }
        var rules = sheet.section(text("sudoku.variant"), 2);
        for (int i = 0; i < VARIANTS.size(); i++) {
            int value = i;
            var rule = SudokuVariant.ALL[i];
            rules.button(VARIANTS.get(i), (player, times) -> start(player, difficulty, value)).selected(i == variant)
                    .enabled(i != variant).tip(text("sudoku.rule." + rule.name().toLowerCase(Locale.ROOT)),
                            text("pays", number(SudokuRules.reward(difficulty(), rule))));
        }
    }

    @Override public void writeBoard(RegistryFriendlyByteBuf buf, GameWindow.View view) {
        buf.writeVarInt(variant);
        for (var cells : List.of(givens, values, notes, regions, cages, totals, marks)) buf.writeVarIntArray(cells);
        buf.writeVarInt(selected + 1);
        buf.writeBoolean(status == OVER);
    }
}
