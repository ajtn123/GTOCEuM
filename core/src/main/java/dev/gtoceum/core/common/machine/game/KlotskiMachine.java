// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/common/machine/noenergy/game/klotski/KlotskiMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: The same game for our window and GregTech Modern 8. The level handling is in LevelMachine.
package dev.gtoceum.core.common.machine.game;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.UUID;

/** Slide the blocks out of the way until the long car reaches the exit. */
public final class KlotskiMachine extends LevelMachine {
    static final List<Component> MODES = List.of(text("klotski.campaign"), text("klotski.challenge"));
    @SaveField private int[] positions = {};

    public KlotskiMachine(BlockEntityCreationInfo info) { super(info); }

    @Override protected Board board() { return Board.KLOTSKI; }

    @Override protected Leaderboard leaderboard() { return Leaderboard.KLOTSKI; }

    @Override protected int levels() { return KlotskiRules.LEVEL_COUNT; }

    @Override protected List<Component> modes() { return MODES; }

    @Override protected int reward() {
        return mode == KlotskiRules.MODE_CHALLENGE ? KlotskiRules.CHALLENGE_REWARD : KlotskiRules.CAMPAIGN_REWARD;
    }

    @Override protected boolean unlocked(GameRecords records, UUID player, int mode, int level) {
        boolean previous = level > 0 && GameRecords.stars(records.starRow(stars(mode), player), level - 1) > 0;
        if (mode == KlotskiRules.MODE_CHALLENGE) return level == 0 || previous;
        int total = GameRecords.totalStars(records.starRow(stars(KlotskiRules.MODE_CAMPAIGN), player));
        return KlotskiRules.chapterUnlocked(total, level / CHAPTER) && (level % CHAPTER == 0 || previous);
    }

    KlotskiRules.LevelData data() { return KlotskiRules.level(mode, level); }

    @Override protected void reset() { positions = data().initialPositions(); }

    @Override protected boolean resetNeeded() { return positions.length != data().blocks().length * 2; }

    @Override protected void details(Sheet.Section info) {
        info.text(text("moves_of", number(moves), data().minMoves()));
    }

    @Override public void play(GameWindow.View view, int[] move) {
        if (status != PLAYING || move.length != 3) return;
        int block = move[0];
        if (!KlotskiRules.canSlide(data(), positions, block, move[1], move[2])
                || positions[block * 2] == move[1] && positions[block * 2 + 1] == move[2]) return;
        positions[block * 2] = move[1];
        positions[block * 2 + 1] = move[2];
        moves++;
        if (KlotskiRules.isSolved(data(), positions)) solved(KlotskiRules.starsFor(moves, data().minMoves()));
        changed();
    }

    @Override public void writeBoard(RegistryFriendlyByteBuf buf, GameWindow.View view) {
        var blocks = data().blocks();
        var types = new int[blocks.length];
        for (int i = 0; i < types.length; i++) types[i] = blocks[i].type();
        buf.writeVarIntArray(types);
        buf.writeVarIntArray(positions);
        buf.writeBoolean(status == OVER);
    }
}
