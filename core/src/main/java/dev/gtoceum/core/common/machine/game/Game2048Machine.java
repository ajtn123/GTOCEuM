// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/common/machine/noenergy/game/game2048/Game2048Machine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: The same game for our window and GregTech Modern 8.
package dev.gtoceum.core.common.machine.game;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;

/** 2048 with voltage tiers for numbers. */
public final class Game2048Machine extends GameMachine {
    private static final int BONUS_FROM = 1024, BONUS = 1000, FREE_SCORE = 2000, MINIMUM_RECORD = 1000;

    private final Game2048Rules rules = Game2048Rules.create();
    @SaveField private int[] board = {};
    @SaveField private int score;
    @SaveField private int peak;
    @SaveField private int status;

    public Game2048Machine(BlockEntityCreationInfo info) { super(info); }

    /** The name of a tile: ULV is 2, LV is 4, and so on. */
    public static String tier(int index) {
        if (index < 0) return "-";
        return index < GTValues.VN.length ? GTValues.VN[index] : "MAX+" + (index - GTValues.VN.length + 1);
    }

    @Override protected Board board() { return Board.GAME_2048; }

    @Override protected Leaderboard leaderboard() { return Leaderboard.GAME_2048; }

    @Override protected void ensureStarted() {
        if (status == IDLE || board.length != Game2048Rules.CELL_COUNT) start(null);
    }

    void start(ServerPlayer player) {
        cashOut();
        board = rules.createBoard(random());
        score = 0;
        peak = Game2048Rules.maxValue(board);
        status = PLAYING;
        begin(player);
        changed();
    }

    @Override protected void cashOut() {
        if (status != PLAYING) return;
        status = OVER;
        payScore(score, peak, FREE_SCORE, Game2048Rules.POINTS_PER_COIN, MINIMUM_RECORD);
    }

    @Override protected void side(Sheet sheet, GameWindow.View view) {
        var lines = sheet.section(1);
        lines.text(text("score", number(score)));
        lines.text(text("pays_above", number(FREE_SCORE), number(Game2048Rules.POINTS_PER_COIN)));
        lines.text(text("keys.move"));
        sheet.section(1).button(text("restart"), (player, times) -> start(player));
    }

    @Override public void writeBoard(RegistryFriendlyByteBuf buf, GameWindow.View view) {
        buf.writeVarIntArray(board);
        buf.writeBoolean(status == OVER);
    }

    @Override public void play(GameWindow.View view, int[] move) {
        if (status != PLAYING || move.length != 1) return;
        var direction = Game2048Rules.Direction.of(move[0]);
        if (direction == null) return;
        int before = Game2048Rules.maxValue(board);
        var result = rules.move(board, direction, random());
        if (result == null) return;
        board = result.board();
        int best = Game2048Rules.maxValue(board);
        peak = Math.max(peak, best);
        long gained = result.gained();
        for (long value = Math.max(before * 2L, BONUS_FROM); value <= best; value *= 2) gained += value / BONUS_FROM * BONUS;
        score = (int) Math.min(Integer.MAX_VALUE, score + gained);
        if (result.gameOver()) cashOut();
        changed();
    }
}
