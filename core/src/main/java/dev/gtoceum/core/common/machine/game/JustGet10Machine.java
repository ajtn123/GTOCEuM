// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/common/machine/noenergy/game/justGet10/JustGet10Machine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: The same game for our window and GregTech Modern 8.
package dev.gtoceum.core.common.machine.game;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;

/** Merge a group of equal numbers into the next one. The first click picks the group, the second merges it. */
public final class JustGet10Machine extends GameMachine {
    private static final int BONUS_FROM = 10, BONUS = 1000, BONUS_STEP = 500, FREE_SCORE = 1000, MINIMUM_RECORD = 1000;

    private final JustGet10Rules rules = JustGet10Rules.create();
    @SaveField private int[] board = {};
    @SaveField private int selected;
    @SaveField private int score;
    @SaveField private int peak;
    @SaveField private int status;

    public JustGet10Machine(BlockEntityCreationInfo info) { super(info); }

    @Override protected Board board() { return Board.JUST_GET_10; }

    @Override protected Leaderboard leaderboard() { return Leaderboard.JUST_GET_10; }

    @Override protected void ensureStarted() {
        if (status == IDLE || board.length != JustGet10Rules.CELL_COUNT) start(null);
    }

    void start(ServerPlayer player) {
        cashOut();
        board = rules.createBoard(random());
        selected = 0;
        score = 0;
        peak = JustGet10Rules.maxValue(board);
        status = PLAYING;
        begin(player);
        changed();
    }

    @Override protected void cashOut() {
        if (status != PLAYING) return;
        status = OVER;
        payScore(score, peak, FREE_SCORE, JustGet10Rules.POINTS_PER_COIN, MINIMUM_RECORD);
    }

    @Override protected void side(Sheet sheet, GameWindow.View view) {
        var lines = sheet.section(1);
        lines.text(text("score", number(score)));
        lines.text(text("best_tile", peak));
        lines.text(text("pays_above", number(FREE_SCORE), number(JustGet10Rules.POINTS_PER_COIN)));
        sheet.section(1).button(text("restart"), (player, times) -> start(player));
    }

    @Override public void writeBoard(RegistryFriendlyByteBuf buf, GameWindow.View view) {
        buf.writeVarIntArray(board);
        buf.writeVarInt(selected);
        buf.writeBoolean(status == OVER);
    }

    @Override public void play(GameWindow.View view, int[] move) {
        if (status != PLAYING || move.length != 1 || move[0] < 0 || move[0] >= board.length) return;
        int cell = move[0], row = cell / JustGet10Rules.SIZE, column = cell % JustGet10Rules.SIZE;
        var group = rules.groupAt(board, row, column);
        if (group == null) {
            selected = 0;
        } else if ((selected >> cell & 1) == 0) {
            selected = 0;
            for (int other : group) selected |= 1 << other;
        } else {
            int size = group.size();
            var merge = rules.merge(board, group, row, column, random(), score);
            if (merge == null) return;
            board = merge.board();
            long gained = (long) merge.mergedValue() * size;
            int best = JustGet10Rules.maxValue(board);
            for (int value = Math.max(peak + 1, BONUS_FROM); value <= best; value++) {
                gained += BONUS + (long) (value - BONUS_FROM) * BONUS_STEP;
            }
            peak = Math.max(peak, best);
            score = (int) Math.min(Integer.MAX_VALUE, score + gained);
            selected = 0;
            if (rules.isGameOver(board)) cashOut();
        }
        changed();
    }
}
