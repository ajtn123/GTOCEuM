// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/common/machine/noenergy/game/slidey/SlideyMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: The same game for our window and GregTech Modern 8.
package dev.gtoceum.core.common.machine.game;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;

import java.util.Arrays;

/** Slide bars so that they fall and fill rows. Each move pushes a new row in from below. */
public final class SlideyMachine extends GameMachine {
    private static final int ROW_SCORE = 100, MAX_COMBO = 5, FREE_SCORE = 1000, POINTS_PER_COIN = 100;

    @SaveField private int[] blocks = new int[SlideyRules.MAX_BLOCKS * SlideyRules.STRIDE];
    @SaveField private int count;
    @SaveField private int tide;
    @SaveField private int score;
    @SaveField private int lines;
    @SaveField private int combo = 1;
    @SaveField private int status;
    private boolean cleared;

    public SlideyMachine(BlockEntityCreationInfo info) { super(info); }

    @Override protected Board board() { return Board.SLIDEY; }

    @Override protected Leaderboard leaderboard() { return Leaderboard.SLIDEY; }

    @Override protected void ensureStarted() {
        if (status != PLAYING || blocks.length != SlideyRules.MAX_BLOCKS * SlideyRules.STRIDE) start(null);
    }

    void start(ServerPlayer player) {
        cashOut();
        blocks = new int[SlideyRules.MAX_BLOCKS * SlideyRules.STRIDE];
        int tries = 0;
        do count = SlideyRules.fillStartRows(blocks, random());
        while (!SlideyRules.hasAnyMove(blocks, count) && ++tries < 32);
        tide = score = lines = 0;
        combo = 1;
        status = PLAYING;
        begin(player);
        changed();
    }

    @Override protected void cashOut() {
        if (status != PLAYING) return;
        status = OVER;
        payScore(score, lines, FREE_SCORE, POINTS_PER_COIN, 0);
    }

    private void settle() {
        while (true) {
            while (SlideyRules.stepGravity(blocks, count)) ;
            var result = SlideyRules.clearFullRows(blocks, count);
            if (result[1] == 0) break;
            count = result[0];
            score += result[1] * ROW_SCORE * combo;
            lines += result[1];
            cleared = true;
        }
    }

    /** A board that is nearly empty gets more rows at once. */
    private void refill() {
        for (int i = 0; i < 6 && SlideyRules.occupiedRows(blocks, count) < SlideyRules.MIN_ROWS; i++) {
            int added = SlideyRules.insertGeneratedRow(blocks, count, random(), tide);
            if (added < 0) return;
            count = added;
            settle();
        }
    }

    @Override public void play(GameWindow.View view, int[] move) {
        if (status != PLAYING || move.length != 3 || Math.abs(move[2]) >= SlideyRules.COLS) return;
        int block = SlideyRules.blockAt(blocks, count, move[0], move[1]);
        if (block < 0 || !SlideyRules.canMove(blocks, count, block, move[2])) return;
        SlideyRules.move(blocks, block, move[2]);
        cleared = false;
        settle();
        refill();
        int added = SlideyRules.insertGeneratedRow(blocks, count, random(), tide + 1);
        if (added < 0) {
            cashOut();
        } else {
            count = added;
            tide++;
            settle();
            refill();
            if (!SlideyRules.hasAnyMove(blocks, count)) cashOut();
        }
        combo = cleared ? Math.min(MAX_COMBO, combo + 1) : 1;
        changed();
    }

    @Override protected void side(Sheet sheet, GameWindow.View view) {
        var info = sheet.section(1);
        info.text(text("score", number(score)));
        info.text(text("lines", number(lines)));
        info.text(text("slidey.combo", combo));
        info.text(text("pays_above", number(FREE_SCORE), number(POINTS_PER_COIN)));
        info.text(text("slidey.drag")).tip(text("slidey.rules"), text("slidey.rules.combo"));
        sheet.section(1).button(text("restart"), (player, times) -> start(player));
    }

    @Override public void writeBoard(RegistryFriendlyByteBuf buf, GameWindow.View view) {
        buf.writeVarIntArray(Arrays.copyOf(blocks, count * SlideyRules.STRIDE));
        buf.writeBoolean(status == OVER);
    }
}
