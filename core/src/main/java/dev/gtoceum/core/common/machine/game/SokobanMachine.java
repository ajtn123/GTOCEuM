// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/common/machine/noenergy/game/sokoban/SokobanMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: The same game for our window and GregTech Modern 8. The level handling is in LevelMachine.
package dev.gtoceum.core.common.machine.game;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import net.minecraft.network.RegistryFriendlyByteBuf;

import java.util.UUID;

/** Push every box onto a goal. */
public final class SokobanMachine extends LevelMachine {
    public static final int FLOOR = 0, WALL = 1, GOAL = 2, OUTSIDE = 3;
    @SaveField private int player;
    @SaveField private int[] boxes = {};
    @SaveField private int pushes;

    public SokobanMachine(BlockEntityCreationInfo info) { super(info); }

    @Override protected Board board() { return Board.SOKOBAN; }

    @Override protected Leaderboard leaderboard() { return Leaderboard.SOKOBAN; }

    @Override protected int levels() { return SokobanRules.LEVEL_COUNT; }

    @Override protected int reward() { return SokobanRules.REWARD_COINS; }

    @Override protected boolean unlocked(GameRecords records, UUID player, int mode, int level) {
        var row = records.starRow(stars(mode), player);
        int start = SokobanRules.chapterStart(SokobanRules.chapterOf(level));
        return SokobanRules.levelUnlocked(level, GameRecords.totalStars(row), level == 0 ? 0 : GameRecords.stars(row, level - 1),
                start == 0 ? 0 : GameRecords.stars(row, start - 1));
    }

    SokobanRules.LevelData data() { return SokobanRules.level(level); }

    @Override protected void reset() {
        player = data().playerCell();
        boxes = data().boxes().clone();
        pushes = 0;
    }

    @Override protected boolean resetNeeded() {
        return boxes.length != data().boxes().length || player >= data().tiles().length || SokobanRules.wall(data(), player);
    }

    @Override protected void details(Sheet.Section info) {
        info.text(text("moves_of", number(moves), number(data().bestMoves())));
        info.text(text("sokoban.pushes", number(pushes), number(data().bestPushes())));
        info.text(text("keys.move"));
    }

    @Override public void play(GameWindow.View view, int[] move) {
        if (status != PLAYING || move.length != 1 || move[0] < 0 || move[0] > SokobanRules.DIR_DOWN) return;
        boolean pushing = SokobanRules.pushesBox(data(), player, boxes, move[0]);
        int next = SokobanRules.step(data(), player, boxes, move[0]);
        if (next < 0) return;
        player = next;
        moves++;
        if (pushing) pushes++;
        if (SokobanRules.isSolved(data(), boxes)) {
            solved(SokobanRules.starsFor(moves, pushes, data().bestMoves(), data().bestPushes()));
        }
        changed();
    }

    @Override public void writeBoard(RegistryFriendlyByteBuf buf, GameWindow.View view) {
        var data = data();
        var tiles = new int[data.tiles().length];
        for (int i = 0; i < tiles.length; i++) {
            tiles[i] = data.tiles()[i] == SokobanRules.WALL ? wallBesideFloor(i) ? WALL : OUTSIDE
                    : !data.inside()[i] ? OUTSIDE : data.tiles()[i] == SokobanRules.GOAL ? GOAL : FLOOR;
        }
        buf.writeVarInt(data.width());
        buf.writeVarIntArray(tiles);
        buf.writeVarIntArray(boxes);
        buf.writeVarInt(player);
        buf.writeBoolean(status == OVER);
    }

    private boolean wallBesideFloor(int cell) {
        var data = data();
        int x = cell % data.width(), y = cell / data.width();
        for (int dy = -1; dy <= 1; dy++) for (int dx = -1; dx <= 1; dx++) {
            int cx = x + dx, cy = y + dy;
            if (cx >= 0 && cy >= 0 && cx < data.width() && cy < data.height() && data.inside()[cy * data.width() + cx]) return true;
        }
        return false;
    }
}
