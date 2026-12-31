// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/common/machine/noenergy/game/game24/Game24Machine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: The same game for our window and GregTech Modern 8.
package dev.gtoceum.core.common.machine.game;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.Arrays;
import java.util.List;

/** Make 24 from four numbers. Each ten solved puzzles pay, and ten in a row without help are timed for the records. */
public final class Game24Machine extends GameMachine {
    static final List<Component> RANGES = List.of(text("game_24.range", 10), text("game_24.range", 13));
    private static final int RUN = 10;
    /** Moves after the tokens. */
    public static final int UNDO = Game24Rules.TOKEN_COUNT, CLEAR = UNDO + 1, SUBMIT = CLEAR + 1;
    public static final int WRONG = 1, SOLVED = 2;

    private final Game24Rules rules = Game24Rules.create();
    @SaveField private int[] numbers = {};
    @SaveField private int[] tokens = {};
    @SaveField private int range = 1;
    @SaveField private int result;
    @SaveField private boolean hinted;
    @SaveField private int rewardProgress;
    /** Game time when the timed run began, or 0 when there is none. */
    @SaveField private long runStart;
    @SaveField private int runSolved;

    public Game24Machine(BlockEntityCreationInfo info) { super(info); }

    @Override protected Board board() { return Board.GAME_24; }

    @Override protected Leaderboard leaderboard() { return Leaderboard.GAME_24; }

    private Game24Rules.DrawRange range() { return Game24Rules.DrawRange.ALL[range]; }

    @Override protected void ensureStarted() {
        if (numbers.length != Game24Rules.NUMBER_COUNT) deal();
        if (runStart == 0 && !hinted) startRun(null);
    }

    void deal() {
        numbers = rules.deal(random(), range());
        tokens = new int[0];
        result = 0;
        hinted = false;
        changed();
    }

    private void startRun(ServerPlayer player) {
        runStart = now();
        runSolved = 0;
        begin(player);
        changed();
    }

    private void stopRun() {
        runStart = 0;
        runSolved = 0;
    }

    private void next(ServerPlayer player) {
        if (result != SOLVED) stopRun();
        deal();
        if (runStart == 0) startRun(player);
    }

    private void hint() {
        hinted = true;
        stopRun();
        changed();
    }

    private void setRange(ServerPlayer player, int value) {
        range = value;
        rewardProgress = 0;
        stopRun();
        deal();
        startRun(player);
    }

    @Override protected void side(Sheet sheet, GameWindow.View view) {
        var lines = sheet.section(1);
        if (runStart > 0) lines.clock(text("time"), runStart);
        lines.text(text("game_24.run", runSolved, RUN));
        lines.text(text("game_24.reward", rewardProgress, RUN, number(range().runReward())));
        var buttons = sheet.section(1);
        buttons.button(text("game_24.hint"), this::hint).enabled(!hinted && result != SOLVED).tip(text("game_24.hint.tip"));
        buttons.button(text("game_24.next"), (player, times) -> next(player));
    }

    @Override protected void settings(Sheet sheet, GameWindow.View view) {
        var section = sheet.section(text("game_24.cards"), 2);
        for (int i = 0; i < RANGES.size(); i++) {
            int value = i;
            section.button(RANGES.get(i), (player, times) -> setRange(player, value)).selected(range == i)
                    .enabled(range != i)
                    .tip(text("game_24.pays", number(Game24Rules.DrawRange.ALL[i].runReward()), RUN));
        }
    }

    @Override public void writeBoard(RegistryFriendlyByteBuf buf, GameWindow.View view) {
        buf.writeVarIntArray(numbers);
        buf.writeVarIntArray(tokens);
        buf.writeVarInt(result);
        buf.writeUtf(hinted ? rules.hint(numbers) : "");
    }

    int[] numbers() { return numbers; }

    @Override public void play(GameWindow.View view, int[] move) {
        if (result == SOLVED || move.length != 1) return;
        int token = move[0];
        if (token == SUBMIT) {
            if (tokens.length == 0) return;
            result = rules.isSolution(tokens, numbers) ? SOLVED : WRONG;
            if (result == SOLVED) solved();
        } else {
            if (token == UNDO) {
                if (tokens.length == 0) return;
                tokens = Arrays.copyOf(tokens, tokens.length - 1);
            } else if (token == CLEAR) {
                tokens = new int[0];
            } else {
                if (!Game24Rules.isToken(token) || tokens.length >= Game24Rules.MAX_TOKENS
                        || Game24Rules.isNumberToken(token) && Arrays.stream(tokens).anyMatch(used -> used == token)) return;
                tokens = Arrays.copyOf(tokens, tokens.length + 1);
                tokens[tokens.length - 1] = token;
            }
            result = 0;
        }
        changed();
    }

    private void solved() {
        if (hinted) return;
        if (runStart > 0 && ++runSolved == RUN) {
            var records = records();
            if (records != null && recordHolder() != null) {
                records.time(leaderboard().id() + "/" + range, recordHolder().toString(), now() - runStart, now());
            }
            stopRun();
        }
        if (++rewardProgress == RUN) {
            rewardProgress = 0;
            addBalance(range().runReward());
        }
    }
}
