// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/common/machine/noenergy/game/tetris/TetrisMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: The same game for our window and GregTech Modern 8.
package dev.gtoceum.core.common.machine.game;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.TickableSubscription;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

/** Falling blocks. The game waits for the next window when nobody watches the current piece land. */
public final class TetrisMachine extends GameMachine {
    private static final int WAITING = 3;
    private static final int SPAWN_COLUMN = 3, MAX_LEVEL = 99, FREE_SCORE = 1000;
    public static final int LEFT = 0, RIGHT = 1, DOWN = 2, ROTATE = 3, ROTATE_BACK = 4, DROP = 5;

    @SaveField private int[] board = new int[TetrisRules.CELLS];
    @SaveField private int[] bag = {};
    @SaveField private int next;
    @SaveField private int piece = TetrisRules.NONE;
    @SaveField private int rotation;
    @SaveField private int column;
    @SaveField private int row;
    @SaveField private int score;
    @SaveField private int lines;
    @SaveField private int status;
    private int fallTicks;
    private @Nullable TickableSubscription falling;

    public TetrisMachine(BlockEntityCreationInfo info) { super(info); }

    @Override protected Board board() { return Board.TETRIS; }

    @Override protected Leaderboard leaderboard() { return Leaderboard.TETRIS; }

    @Override public void onLoad() {
        super.onLoad();
        if (board.length != TetrisRules.CELLS) {
            board = new int[TetrisRules.CELLS];
            status = IDLE;
        }
        follow();
    }

    private int level() { return Math.min(MAX_LEVEL, 1 + lines / 10); }

    @Override protected void ensureStarted() {
        if (status == WAITING) {
            status = PLAYING;
            spawn();
            changed();
        } else if (status != PLAYING) {
            start(null);
        }
        follow();
    }

    void start(ServerPlayer player) {
        cashOut();
        board = new int[TetrisRules.CELLS];
        bag = new int[0];
        score = lines = 0;
        next = draw();
        status = PLAYING;
        begin(player);
        spawn();
        changed();
        follow();
    }

    @Override protected void cashOut() {
        if (status != PLAYING && status != WAITING) return;
        status = OVER;
        piece = TetrisRules.NONE;
        payScore(score, lines, FREE_SCORE, TetrisRules.POINTS_PER_COIN, 0);
    }

    /** Every seven pieces are all different. */
    private int draw() {
        if (bag.length == 0) {
            bag = new int[TetrisRules.PIECE_COUNT];
            for (int i = 0; i < bag.length; i++) {
                int other = random().nextInt(i + 1);
                bag[i] = bag[other];
                bag[other] = i;
            }
        }
        int piece = bag[bag.length - 1];
        bag = java.util.Arrays.copyOf(bag, bag.length - 1);
        return piece;
    }

    private void spawn() {
        piece = next;
        next = draw();
        rotation = 0;
        column = SPAWN_COLUMN;
        row = 0;
        fallTicks = 0;
        if (!fits(0, 0)) cashOut();
    }

    private boolean fits(int right, int down) { return TetrisRules.fits(board, piece, rotation, column + right, row + down); }

    private void follow() {
        if (getLevel() == null || isRemote()) return;
        if (status == PLAYING && falling == null) {
            falling = subscribeServerTick(this::fall);
        } else if (status != PLAYING && falling != null) {
            falling.unsubscribe();
            falling = null;
        }
    }

    @Override public void onUnload() {
        super.onUnload();
        falling = null;
    }

    private void fall() {
        if (status == PLAYING && ++fallTicks >= Math.max(2, 22 - (level() - 1) * 2)) {
            fallTicks = 0;
            if (fits(0, 1)) row++;
            else lock();
            changed();
        }
        follow();
    }

    private void lock() {
        TetrisRules.place(board, piece, rotation, column, row, piece + 1);
        int cleared = TetrisRules.clearLines(board);
        score += TetrisRules.LINE_SCORES[cleared] * level();
        lines += cleared;
        if (isWatched()) {
            spawn();
        } else {
            piece = TetrisRules.NONE;
            status = WAITING;
        }
    }

    private boolean rotate(int turn) {
        int to = rotation + turn & 3;
        var kicks = TetrisRules.kicks(piece, rotation, to);
        for (int i = 0; i < kicks.length; i += 2) {
            if (!TetrisRules.fits(board, piece, to, column + kicks[i], row + kicks[i + 1])) continue;
            rotation = to;
            column += kicks[i];
            row += kicks[i + 1];
            return true;
        }
        return false;
    }

    @Override public void play(GameWindow.View view, int[] move) {
        if (status != PLAYING || move.length != 1) return;
        switch (move[0]) {
            case LEFT -> { if (fits(-1, 0)) column--; }
            case RIGHT -> { if (fits(1, 0)) column++; }
            case DOWN -> {
                if (fits(0, 1)) {
                    row++;
                    score++;
                    fallTicks = 0;
                } else {
                    lock();
                }
            }
            case ROTATE -> rotate(1);
            case ROTATE_BACK -> rotate(-1);
            case DROP -> {
                int distance = TetrisRules.dropDistance(board, piece, rotation, column, row);
                row += distance;
                score += 2 * distance;
                lock();
            }
            default -> { return; }
        }
        changed();
        follow();
    }

    @Override protected void side(Sheet sheet, GameWindow.View view) {
        var info = sheet.section(1);
        info.text(text("score", number(score)));
        info.text(text("lines", number(lines)));
        info.text(text("level", level()));
        info.text(text("pays_above", number(FREE_SCORE), number(TetrisRules.POINTS_PER_COIN)));
        info.text(text("tetris.keys.move"));
        info.text(text("tetris.keys.turn"));
        info.text(text("tetris.keys.drop"));
        sheet.section(1).button(text("restart"), (player, times) -> start(player));
    }

    @Override public void writeBoard(RegistryFriendlyByteBuf buf, GameWindow.View view) {
        buf.writeVarIntArray(board);
        buf.writeVarInt(piece + 1);
        buf.writeVarInt(rotation);
        buf.writeVarInt(column + 4);
        buf.writeVarInt(row + 4);
        buf.writeVarInt(next);
        buf.writeBoolean(status == OVER);
    }
}
