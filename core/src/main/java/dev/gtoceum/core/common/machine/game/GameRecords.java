// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/common/machine/noenergy/game/milestone/GameMilestones.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: One store for all games, with boards by name. Includes MinesweeperMilestones and SudokuMilestones.
package dev.gtoceum.core.common.machine.game;

import com.mojang.serialization.Codec;
import dev.gtoceum.core.GtoceumCore;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.LongStream;

/**
 * The best results of every player. A board has one row of numbers for each player, or for each group of players that
 * cleared a Minesweeper board together. What the numbers mean depends on the board.
 */
public final class GameRecords extends SavedData {
    private static final long[] NONE = {};
    private static final long LOW_BITS = 0x5555555555555555L;
    private static final Codec<Map<String, long[]>> ROWS = Codec.unboundedMap(Codec.STRING,
            Codec.LONG_STREAM.xmap(LongStream::toArray, LongStream::of));
    private static final Codec<GameRecords> CODEC = Codec.unboundedMap(Codec.STRING, ROWS).xmap(saved -> {
        var records = new GameRecords();
        saved.forEach((board, rows) -> records.boards.put(board, new HashMap<>(rows)));
        return records;
    }, records -> records.boards);
    private static final SavedDataType<GameRecords> TYPE = new SavedDataType<>(
            GtoceumCore.id("game_records"), level -> new GameRecords(), level -> CODEC);

    private final Map<String, Map<String, long[]>> boards = new HashMap<>();
    private int revision;

    public static GameRecords get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public int revision() { return revision; }

    Map<String, long[]> rows(String board) { return boards.getOrDefault(board, Map.of()); }

    private long[] row(String board, String players) { return rows(board).getOrDefault(players, NONE); }

    private void put(String board, String players, long... values) {
        boards.computeIfAbsent(board, key -> new HashMap<>()).put(players, values);
        revision++;
        setDirty();
    }

    /** The one who started comes first; the order of the others does not matter. */
    static String players(UUID starter, List<UUID> others) {
        var key = new StringBuilder(starter.toString());
        others.stream().sorted().forEach(other -> key.append(',').append(other));
        return key.toString();
    }

    /** Spins, coins bet and coins won. */
    public void spin(UUID player, long bet, long won) {
        var old = row(Leaderboard.SLOTS, player.toString());
        if (old.length == 0) old = new long[3];
        put(Leaderboard.SLOTS, player.toString(), old[0] + 1, old[1] + bet, old[2] + won);
    }

    /** The best score and its time, and the best tile or number of lines and its time. */
    public void score(String board, UUID player, int minimum, long score, long peak, long now) {
        if (score <= minimum) return;
        var old = row(board, player.toString());
        if (old.length == 0) old = new long[4];
        if (score <= old[0] && peak <= old[2]) return;
        put(board, player.toString(), Math.max(score, old[0]), score > old[0] ? now : old[1],
                Math.max(peak, old[2]), peak > old[2] ? now : old[3]);
    }

    long best(String board, UUID player) {
        var row = row(board, player.toString());
        return row.length == 0 ? 0 : row[0];
    }

    /** The shortest time and when it was set. */
    public void time(String board, String players, long ticks, long now) {
        var old = row(board, players);
        if (ticks > 0 && (old.length == 0 || ticks < old[0])) put(board, players, ticks, now);
    }

    /** Sets one bit and returns whether it was clear. */
    boolean clear(String board, UUID player, int level) {
        long old = best(board, player), bit = 1L << level;
        if ((old & bit) != 0) return false;
        put(board, player.toString(), old | bit);
        return true;
    }

    // Stars take two bits for each level.

    static int stars(long[] row, int level) {
        int word = level >> 5;
        return word >= row.length ? 0 : (int) (row[word] >> (level & 31) * 2) & 3;
    }

    static int totalStars(long[] row) {
        int total = 0;
        for (long word : row) total += Long.bitCount(word & LOW_BITS) + 2 * Long.bitCount(word >>> 1 & LOW_BITS);
        return total;
    }

    long[] starRow(String board, UUID player) { return row(board, player.toString()); }

    /** Saves a better rating and returns how many times the total passed a multiple of {@code step}. */
    public int addStars(String board, UUID player, int level, int stars, int step) {
        var old = starRow(board, player);
        if (stars <= stars(old, level)) return 0;
        var row = Arrays.copyOf(old, Math.max(old.length, (level >> 5) + 1));
        int shift = (level & 31) * 2;
        row[level >> 5] = row[level >> 5] & ~(3L << shift) | (long) stars << shift;
        put(board, player.toString(), row);
        return totalStars(row) / step - totalStars(old) / step;
    }
}
