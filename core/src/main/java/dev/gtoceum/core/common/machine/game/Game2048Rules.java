// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/common/machine/noenergy/game/game2048/Game2048Rules.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: New package, without GTOCore's comments.
package dev.gtoceum.core.common.machine.game;

import net.minecraft.util.RandomSource;

import org.jetbrains.annotations.Nullable;

public final class Game2048Rules {

    public static final int EMPTY = 0;
    public static final int VALUE_MIN = 2;
    public static final int VALUE_MAX = 65536;

    public static final int SIZE = 4;
    public static final int CELL_COUNT = SIZE * SIZE;
    public static final int POINTS_PER_COIN = 200;

    private static final double SPAWN_DOUBLE_CHANCE = 0.1;

    public enum Direction {

        LEFT,
        UP,
        RIGHT,
        DOWN;

        private static final Direction[] ALL = values();
        private static final int ROTATIONS = 4;

        int rotations() {
            return ordinal();
        }

        public static @Nullable Direction of(int ordinal) {
            return ordinal >= 0 && ordinal < ALL.length ? ALL[ordinal] : null;
        }
    }

    public record Move(int[] board, int gained, boolean gameOver) {}

    private final int[] working = new int[CELL_COUNT];
    private final int[] rotated = new int[CELL_COUNT];
    private final int[] filtered = new int[SIZE];
    private final int[] line = new int[SIZE];

    private Game2048Rules() {}

    public static Game2048Rules create() {
        return new Game2048Rules();
    }

    public int size() {
        return SIZE;
    }

    public int cellCount() {
        return CELL_COUNT;
    }

    public int[] createBoard(RandomSource random) {
        int[] board = new int[CELL_COUNT];
        spawn(board, random);
        spawn(board, random);
        return board;
    }

    public int[] normalizeBoard(int @Nullable [] board) {
        if (board == null || board.length != CELL_COUNT) return new int[CELL_COUNT];
        for (int cell = 0; cell < CELL_COUNT; cell++) {
            if (!isTileValue(board[cell])) board[cell] = EMPTY;
        }
        return board;
    }

    public static boolean isTileValue(int value) {
        return value == EMPTY || value >= VALUE_MIN && value <= VALUE_MAX && (value & (value - 1)) == 0;
    }

    public static boolean isEmpty(int[] board) {
        for (int value : board) {
            if (value != EMPTY) return false;
        }
        return true;
    }

    public @Nullable Move move(int[] board, Direction direction, RandomSource random) {
        rotateInto(board, direction.rotations());
        boolean moved = false;
        int gained = 0;
        for (int row = 0; row < SIZE; row++) {
            int base = row * SIZE;
            int count = 0;
            for (int col = 0; col < SIZE; col++) {
                int value = working[base + col];
                if (value != EMPTY) filtered[count++] = value;
            }
            int index = 0;
            for (int i = 0; i < count; i++) {
                if (i + 1 < count && filtered[i] == filtered[i + 1]) {
                    int value = Math.min(VALUE_MAX, filtered[i] * 2);
                    line[index++] = value;
                    gained += value;
                    i++;
                } else {
                    line[index++] = filtered[i];
                }
            }
            while (index < SIZE) line[index++] = EMPTY;
            for (int col = 0; col < SIZE; col++) {
                if (working[base + col] != line[col]) moved = true;
                working[base + col] = line[col];
            }
        }
        if (!moved) return null;
        rotateInto(working, (Direction.ROTATIONS - direction.rotations()) % Direction.ROTATIONS);
        int[] result = working.clone();
        spawn(result, random);
        return new Move(result, gained, isGameOver(result));
    }

    private void rotateInto(int[] board, int times) {
        if (board != working) System.arraycopy(board, 0, working, 0, CELL_COUNT);
        for (int pass = 0; pass < times; pass++) {
            for (int row = 0; row < SIZE; row++) {
                for (int col = 0; col < SIZE; col++) {
                    rotated[(SIZE - 1 - col) * SIZE + row] = working[row * SIZE + col];
                }
            }
            System.arraycopy(rotated, 0, working, 0, CELL_COUNT);
        }
    }

    public static void spawn(int[] board, RandomSource random) {
        int emptyCount = 0;
        for (int value : board) {
            if (value == EMPTY) emptyCount++;
        }
        if (emptyCount == 0) return;
        int target = random.nextInt(emptyCount);
        for (int cell = 0; cell < board.length; cell++) {
            if (board[cell] != EMPTY) continue;
            if (target == 0) {
                board[cell] = random.nextDouble() < SPAWN_DOUBLE_CHANCE ? VALUE_MIN * 2 : VALUE_MIN;
                return;
            }
            target--;
        }
    }

    public boolean isGameOver(int[] board) {
        for (int row = 0; row < SIZE; row++) {
            for (int col = 0; col < SIZE; col++) {
                int cell = row * SIZE + col;
                int value = board[cell];
                if (value == EMPTY) return false;
                if (col + 1 < SIZE && board[cell + 1] == value) return false;
                if (row + 1 < SIZE && board[cell + SIZE] == value) return false;
            }
        }
        return true;
    }

    public static int maxValue(int[] board) {
        int max = EMPTY;
        for (int value : board) {
            if (value > max) max = value;
        }
        return max;
    }
}
