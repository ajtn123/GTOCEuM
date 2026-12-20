// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/common/machine/noenergy/game/justGet10/JustGet10Rules.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: New package, without GTOCore's comments.
package dev.gtoceum.core.common.machine.game;

import net.minecraft.util.RandomSource;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;

public final class JustGet10Rules {

    public static final int VALUE_MIN = 1;
    public static final int VALUE_MAX = 20;
    public static final int EMPTY = -1;

    public static final int SIZE = 5;
    public static final int CELL_COUNT = SIZE * SIZE;
    public static final int MIN_GROUP = 2;
    public static final int POINTS_PER_COIN = 100;

    private static final int DIFFICULTY_START = 500;
    private static final int DIFFICULTY_END = 4000;
    private static final double[] EASY_VALUE_WEIGHTS = { 1, 1, 1, 1 };
    private static final double[] HARD_VALUE_WEIGHTS = { 0.2, 0.6, 1, 2.2 };

    private static final int[] NEIGHBOR_ROW = { -1, 1, 0, 0 };
    private static final int[] NEIGHBOR_COL = { 0, 0, -1, 1 };

    private final int size = SIZE;
    private final int cellCount = CELL_COUNT;

    private final IntArrayList group;
    private final boolean[] visited;
    private final int[] queue;
    private final int[] columnScratch;

    private JustGet10Rules() {
        this.group = new IntArrayList(cellCount);
        this.visited = new boolean[cellCount];
        this.queue = new int[cellCount];
        this.columnScratch = new int[size];
    }

    public static JustGet10Rules create() {
        return new JustGet10Rules();
    }

    public int size() {
        return size;
    }

    public int cellCount() {
        return cellCount;
    }

    public int[] createBoard(RandomSource random) {
        int[] board = new int[cellCount];
        for (int cell = 0; cell < cellCount; cell++) {
            board[cell] = randomValue(random, 0);
        }
        return board;
    }

    public @Nullable IntArrayList groupAt(int[] board, int row, int col) {
        group.clear();
        if (row < 0 || row >= size || col < 0 || col >= size) return null;
        int value = board[row * size + col];
        if (value < VALUE_MIN) return null;
        Arrays.fill(visited, false);
        int head = 0;
        int tail = 0;
        int start = row * size + col;
        queue[tail++] = start;
        visited[start] = true;
        while (head < tail) {
            int cell = queue[head++];
            group.add(cell);
            int cellRow = cell / size;
            int cellCol = cell % size;
            for (int direction = 0; direction < NEIGHBOR_ROW.length; direction++) {
                int nextRow = cellRow + NEIGHBOR_ROW[direction];
                int nextCol = cellCol + NEIGHBOR_COL[direction];
                if (nextRow < 0 || nextRow >= size || nextCol < 0 || nextCol >= size) continue;
                int nextCell = nextRow * size + nextCol;
                if (visited[nextCell] || board[nextCell] != value) continue;
                visited[nextCell] = true;
                queue[tail++] = nextCell;
            }
        }
        return group.size() < MIN_GROUP ? null : group;
    }

    public @Nullable Merge merge(int[] board, IntArrayList group, int row, int col, RandomSource random, int score) {
        if (group.isEmpty()) return null;
        int[] merged = board.clone();
        int cell = row * size + col;
        int mergedValue = Math.min(VALUE_MAX, board[cell] + 1);
        for (int index = 0; index < group.size(); index++) {
            merged[group.getInt(index)] = EMPTY;
        }
        merged[cell] = mergedValue;
        collapse(merged, random, score);
        return new Merge(merged, mergedValue);
    }

    private void collapse(int[] board, RandomSource random, int score) {
        for (int col = 0; col < size; col++) {
            int count = 0;
            for (int row = 0; row < size; row++) {
                int cell = row * size + col;
                if (board[cell] >= VALUE_MIN) columnScratch[count++] = board[cell];
            }
            for (int row = size - 1, index = count - 1; row >= 0; row--, index--) {
                board[row * size + col] = index >= 0 ? columnScratch[index] : randomValue(random, score);
            }
        }
    }

    public record Merge(int[] board, int mergedValue) {}

    public boolean isGameOver(int[] board) {
        for (int row = 0; row < size; row++) {
            for (int col = 0; col < size; col++) {
                int cell = row * size + col;
                int value = board[cell];
                if (value < VALUE_MIN) continue;
                if (col + 1 < size && board[cell + 1] == value) return false;
                if (row + 1 < size && board[cell + size] == value) return false;
            }
        }
        return true;
    }

    public static int maxValue(int[] board) {
        int max = VALUE_MIN;
        for (int value : board) {
            if (value > max) max = value;
        }
        return max;
    }

    private static int randomValue(RandomSource random, int score) {
        double difficulty = difficultyAt(score);
        double total = 0;
        for (int value = 0; value < EASY_VALUE_WEIGHTS.length; value++) {
            total += valueWeight(value, difficulty);
        }
        double roll = random.nextDouble() * total;
        for (int value = 0; value < EASY_VALUE_WEIGHTS.length; value++) {
            roll -= valueWeight(value, difficulty);
            if (roll < 0) return VALUE_MIN + value;
        }
        return VALUE_MIN;
    }

    private static double valueWeight(int value, double difficulty) {
        return EASY_VALUE_WEIGHTS[value] + (HARD_VALUE_WEIGHTS[value] - EASY_VALUE_WEIGHTS[value]) * difficulty;
    }

    private static double difficultyAt(int score) {
        if (score <= DIFFICULTY_START) return 0.0;
        if (score >= DIFFICULTY_END) return 1.0;
        return (score - DIFFICULTY_START) / (double) (DIFFICULTY_END - DIFFICULTY_START);
    }
}
