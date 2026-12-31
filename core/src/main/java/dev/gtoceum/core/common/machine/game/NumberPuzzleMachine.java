// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/common/machine/noenergy/game/numberPuzzle/NumberPuzzleMachine.java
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

/** The sliding number puzzle, from 3×3 to 8×8. */
public final class NumberPuzzleMachine extends GameMachine {
    @SaveField private int size = NumberPuzzleRules.MIN_SIZE;
    @SaveField private int[] board = {};
    @SaveField private int moves;
    @SaveField private int status;
    @SaveField private long started;
    @SaveField private long finished;

    public NumberPuzzleMachine(BlockEntityCreationInfo info) { super(info); }

    static Component size(int ordinal) {
        int size = NumberPuzzleRules.sizeOf(ordinal);
        return Component.literal(size + "x" + size);
    }

    @Override protected Board board() { return Board.NUMBER_PUZZLE; }

    @Override protected Leaderboard leaderboard() { return Leaderboard.NUMBER_PUZZLE; }

    @Override protected void ensureStarted() {
        if (status == IDLE || !NumberPuzzleRules.isValid(board, size)) start(null, size);
    }

    void start(ServerPlayer player, int size) {
        this.size = size;
        board = NumberPuzzleRules.createBoard(size, random());
        moves = 0;
        started = now();
        status = PLAYING;
        begin(player);
        changed();
    }

    @Override protected void side(Sheet sheet, GameWindow.View view) {
        var lines = sheet.section(1);
        lines.text(text("moves", number(moves)));
        if (status == PLAYING) lines.clock(text("time"), started);
        else lines.text(FormattingUtil.labeled("gtoceum_core.game.time", duration(finished)));
        sheet.section(1).button(text("restart"), (player, times) -> start(player, size));
    }

    @Override protected void settings(Sheet sheet, GameWindow.View view) {
        var section = sheet.section(text("size"), 3);
        for (var difficulty : NumberPuzzleRules.Difficulty.ALL) {
            section.button(size(difficulty.ordinal()), (player, times) -> start(player, difficulty.size()))
                    .selected(size == difficulty.size()).enabled(size != difficulty.size())
                    .tip(text("pays", number(difficulty.reward())));
        }
    }

    int[] cells() { return board; }

    @Override public void writeBoard(RegistryFriendlyByteBuf buf, GameWindow.View view) {
        buf.writeVarInt(size);
        buf.writeVarIntArray(board);
        buf.writeBoolean(status == OVER);
    }

    @Override public void play(GameWindow.View view, int[] move) {
        if (status != PLAYING || move.length != 1) return;
        if (NumberPuzzleRules.move(board, size, NumberPuzzleRules.findBlank(board, size), move[0]) < 0) return;
        moves++;
        if (NumberPuzzleRules.isSolved(board, size)) {
            status = OVER;
            finished = Math.max(1, now() - started);
            int ordinal = size - NumberPuzzleRules.MIN_SIZE;
            addBalance(NumberPuzzleRules.Difficulty.ALL[ordinal].reward());
            var records = records();
            if (records != null && recordHolder() != null) {
                records.time(leaderboard().id() + "/" + ordinal, recordHolder().toString(), finished, now());
            }
        }
        changed();
    }
}
