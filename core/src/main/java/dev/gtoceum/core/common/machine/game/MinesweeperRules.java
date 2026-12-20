// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/common/machine/noenergy/game/minesweeper/MinesweeperRules.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: New package, without GTOCore's comments.
package dev.gtoceum.core.common.machine.game;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import org.jetbrains.annotations.Nullable;

public final class MinesweeperRules {

    public static final int UNOPENED = 0;
    public static final int OPEN_EMPTY = -1;
    public static final int FLAGGED = -2;
    public static final int BOMB = -3;
    public static final int DEATH_BOMB = -4;
    public static final int NUMBER_MIN = 1;

    public static final int DIRECTIONS = 8;

    public static final int CUSTOM_MIN_SIDE = 5;
    public static final int CUSTOM_MAX_SIDE = 64;

    private static final int[] NEIGHBOR_COL = { -1, 0, 1, -1, 1, -1, 0, 1 };
    private static final int[] NEIGHBOR_ROW = { -1, -1, -1, 0, 0, 1, 1, 1 };

    public enum Mode {

        PRESET,
        CAMPAIGN,
        CUSTOM;

        public static final Mode[] ALL = values();

        public static @Nullable Mode of(int ordinal) {
            return ordinal >= 0 && ordinal < ALL.length ? ALL[ordinal] : null;
        }
    }

    public enum Difficulty {

        EASY(9, 9, 10, 3),
        NORMAL(16, 16, 40, 8),
        HARD(16, 30, 99, 20),
        EXPERT(24, 30, 179, 33),
        HELL(30, 30, 249, 45),
        CUSTOM(0, 0, 0, 0);

        public static final Difficulty[] ALL = values();

        private final int width;
        private final int height;
        private final int mineCount;
        private final long maxReward;

        Difficulty(int width, int height, int mineCount, long maxReward) {
            this.width = width;
            this.height = height;
            this.mineCount = mineCount;
            this.maxReward = maxReward;
        }

        public int width() {
            return width;
        }

        public int height() {
            return height;
        }

        public int cellCount() {
            return width * height;
        }

        public int mineCount() {
            return mineCount;
        }

        public long maxReward() {
            return maxReward;
        }

        public boolean custom() {
            return this == CUSTOM;
        }

        public static @Nullable Difficulty of(int ordinal) {
            return ordinal >= 0 && ordinal < ALL.length ? ALL[ordinal] : null;
        }
    }

    private final Mode mode;
    @Nullable
    private final Difficulty difficulty;
    @Nullable
    private final MinesweeperCampaign.Level campaignLevel;
    private final int width;
    private final int height;
    private final int cellCount;
    private final int mineCount;
    private final long maxReward;

    private final int[] queue;

    private MinesweeperRules(Mode mode, @Nullable Difficulty difficulty,
                             @Nullable MinesweeperCampaign.Level campaignLevel,
                             int width, int height, int mineCount, long maxReward) {
        this.mode = mode;
        this.difficulty = difficulty;
        this.campaignLevel = campaignLevel;
        this.width = width;
        this.height = height;
        this.cellCount = width * height;
        this.mineCount = mineCount;
        this.maxReward = maxReward;
        this.queue = new int[cellCount];
    }

    public static MinesweeperRules create(Difficulty preset) {
        return new MinesweeperRules(Mode.PRESET, preset, null,
                preset.width(), preset.height(), preset.mineCount(), preset.maxReward());
    }

    public static MinesweeperRules createCampaign(MinesweeperCampaign.Level level) {
        return new MinesweeperRules(Mode.CAMPAIGN, null, level,
                level.width(), level.height(), level.minesCount(), 0L);
    }

    public static MinesweeperRules createCustom(int width, int height, int mineCount) {
        int clampedWidth = Math.clamp(width, CUSTOM_MIN_SIDE, CUSTOM_MAX_SIDE);
        int clampedHeight = Math.clamp(height, CUSTOM_MIN_SIDE, CUSTOM_MAX_SIDE);
        return new MinesweeperRules(Mode.CUSTOM, null, null, clampedWidth, clampedHeight,
                clampMines(clampedWidth, clampedHeight, mineCount), 0);
    }

    public static int clampMines(int width, int height, int mineCount) {
        int max = Math.max(1, width * height - 9);
        return Math.clamp(mineCount, 1, max);
    }

    public Mode mode() {
        return mode;
    }

    public @Nullable Difficulty difficulty() {
        return difficulty;
    }

    public @Nullable MinesweeperCampaign.Level campaignLevel() {
        return campaignLevel;
    }

    public boolean campaign() {
        return mode == Mode.CAMPAIGN;
    }

    public boolean custom() {
        return mode == Mode.CUSTOM;
    }

    public int width() {
        return width;
    }

    public int height() {
        return height;
    }

    public int cellCount() {
        return cellCount;
    }

    public int mineCount() {
        return mineCount;
    }

    public long maxReward() {
        return maxReward;
    }

    public boolean open(boolean[] mines, int[] cells, int cell, IntArrayList touched) {
        if (cell < 0 || cell >= cellCount) return false;
        if (cells[cell] != UNOPENED) return false;
        if (!isPlaced(mines)) return false;
        if (mines[cell]) {
            revealMines(mines, cells, cell, touched);
            return true;
        }
        floodOpen(mines, cells, cell, touched);
        if (isWon(mines, cells)) flagAllMines(mines, cells, touched);
        return true;
    }

    public boolean toggleFlag(int[] cells, int cell, IntArrayList touched) {
        if (cell < 0 || cell >= cellCount) return false;
        if (cells[cell] == FLAGGED) {
            cells[cell] = UNOPENED;
            touched.add(cell);
            return true;
        }
        if (cells[cell] != UNOPENED || flags(cells) >= mineCount) return false;
        cells[cell] = FLAGGED;
        touched.add(cell);
        return true;
    }

    public boolean isPlaced(boolean[] mines) {
        for (boolean mine : mines) {
            if (mine) return true;
        }
        return false;
    }

    public int flags(int[] cells) {
        int count = 0;
        for (int state : cells) {
            if (state == FLAGGED) count++;
        }
        return count;
    }

    public int foundMines(boolean[] mines, int[] cells) {
        int count = 0;
        for (int cell = 0; cell < cellCount; cell++) {
            if (mines[cell] && cells[cell] == FLAGGED) count++;
        }
        return count;
    }

    public boolean isLost(int[] cells) {
        for (int state : cells) {
            if (state == DEATH_BOMB) return true;
        }
        return false;
    }

    public boolean isWon(boolean[] mines, int[] cells) {
        for (int cell = 0; cell < cellCount; cell++) {
            if (mines[cell]) continue;
            int state = cells[cell];
            if (state != OPEN_EMPTY && state < NUMBER_MIN) return false;
        }
        return true;
    }

    public boolean isOver(boolean[] mines, int[] cells) {
        return isLost(cells) || isWon(mines, cells);
    }

    public long payout(int foundMines, boolean won) {
        if (maxReward <= 0 || mineCount <= 0) return 0;
        return won || foundMines >= mineCount ? maxReward : 0;
    }

    private void floodOpen(boolean[] mines, int[] cells, int start, IntArrayList touched) {
        int head = 0;
        int tail = 0;
        cells[start] = OPEN_EMPTY;
        touched.add(start);
        queue[tail++] = start;
        while (head < tail) {
            int cell = queue[head++];
            int adjacent = adjacentMines(mines, cell);
            if (adjacent > 0) {
                cells[cell] = adjacent;
                touched.add(cell);
                continue;
            }
            for (int direction = 0; direction < DIRECTIONS; direction++) {
                int next = neighbour(cell, direction);
                if (next < 0 || mines[next] || cells[next] != UNOPENED) continue;
                cells[next] = OPEN_EMPTY;
                touched.add(next);
                queue[tail++] = next;
            }
        }
    }

    private void revealMines(boolean[] mines, int[] cells, int deathCell, IntArrayList touched) {
        for (int cell = 0; cell < cellCount; cell++) {
            if (mines[cell]) {
                cells[cell] = cell == deathCell ? DEATH_BOMB : BOMB;
                touched.add(cell);
            } else if (cells[cell] == FLAGGED) {
                int adjacent = adjacentMines(mines, cell);
                cells[cell] = adjacent > 0 ? adjacent : OPEN_EMPTY;
                touched.add(cell);
            }
        }
    }

    private void flagAllMines(boolean[] mines, int[] cells, IntArrayList touched) {
        for (int cell = 0; cell < cellCount; cell++) {
            if (mines[cell] && cells[cell] == UNOPENED) {
                cells[cell] = FLAGGED;
                touched.add(cell);
            }
        }
    }

    private int adjacentMines(boolean[] mines, int cell) {
        int count = 0;
        for (int direction = 0; direction < DIRECTIONS; direction++) {
            int next = neighbour(cell, direction);
            if (next >= 0 && mines[next]) count++;
        }
        return count;
    }

    public int neighbour(int cell, int direction) {
        int col = cell % width + NEIGHBOR_COL[direction];
        int row = cell / width + NEIGHBOR_ROW[direction];
        if (col < 0 || col >= width || row < 0 || row >= height) return -1;
        return row * width + col;
    }
}
