// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/common/machine/noenergy/game/sudoku/SudokuVariant.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: New package, without GTOCore's comments.
package dev.gtoceum.core.common.machine.game;

import org.jetbrains.annotations.Nullable;

public enum SudokuVariant {

    STANDARD(100),
    DIAGONAL_X(150),
    CENTER_DOTS(150),
    WINDOW(200),
    COLOR(300),
    JIGSAW(400),
    CONSECUTIVE(200),
    KILLER(600);

    public static final SudokuVariant[] ALL = values();

    private final int rewardPercent;

    SudokuVariant(int rewardPercent) {
        this.rewardPercent = rewardPercent;
    }

    private static final int SIZE = SudokuRules.SIZE;
    private static final int[][] NONE = new int[0][];

    private static final int[][] DIAGONALS = {
            { 0, 10, 20, 30, 40, 50, 60, 70, 80 },
            { 8, 16, 24, 32, 40, 48, 56, 64, 72 } };

    private static final int[][] CENTER_DOTS_UNITS = { { 10, 13, 16, 37, 40, 43, 64, 67, 70 } };

    private static final int[][] WINDOW_UNITS = {
            { 10, 11, 12, 19, 20, 21, 28, 29, 30 },
            { 14, 15, 16, 23, 24, 25, 32, 33, 34 },
            { 46, 47, 48, 55, 56, 57, 64, 65, 66 },
            { 50, 51, 52, 59, 60, 61, 68, 69, 70 } };

    private static final int[] COLOR_MAP = buildColorMap();
    private static final int[][] COLOR_UNITS = regionsFromMap(COLOR_MAP);

    private static int[] buildColorMap() {
        int[] map = new int[SIZE * SIZE];
        for (int boxRow = 0; boxRow < SudokuRules.BOX; boxRow++) {
            for (int boxColumn = 0; boxColumn < SudokuRules.BOX; boxColumn++) {
                for (int rowOffset = 0; rowOffset < SudokuRules.BOX; rowOffset++) {
                    for (int columnOffset = 0; columnOffset < SudokuRules.BOX; columnOffset++) {
                        int row = boxRow * SudokuRules.BOX + rowOffset;
                        int column = boxColumn * SudokuRules.BOX + columnOffset;
                        map[row * SIZE + column] = rowOffset * SudokuRules.BOX + columnOffset;
                    }
                }
            }
        }
        return map;
    }

    private static int[][] regionsFromMap(int[] map) {
        int[] counts = new int[SIZE];
        for (int region : map) {
            counts[region]++;
        }
        int[][] regions = new int[SIZE][];
        int[] filled = new int[SIZE];
        for (int region = 0; region < SIZE; region++) {
            regions[region] = new int[counts[region]];
        }
        for (int cell = 0; cell < map.length; cell++) {
            int region = map[cell];
            regions[region][filled[region]++] = cell;
        }
        return regions;
    }

    public int mask() {
        return this == STANDARD ? 0 : 1 << (ordinal() - 1);
    }

    public int rewardPercent() {
        return rewardPercent;
    }

    public boolean replacesBoxes() {
        return this == JIGSAW;
    }

    public int[][] extraUnits() {
        return switch (this) {
            case DIAGONAL_X -> DIAGONALS;
            case CENTER_DOTS -> CENTER_DOTS_UNITS;
            case WINDOW -> WINDOW_UNITS;
            case COLOR -> COLOR_UNITS;
            case STANDARD, JIGSAW, CONSECUTIVE, KILLER -> NONE;
        };
    }

    public @Nullable int[] regionMap() {
        return this == COLOR ? COLOR_MAP : null;
    }

    public int[][] regions() {
        return NONE;
    }

    public static @Nullable SudokuVariant of(int ordinal) {
        return ordinal >= 0 && ordinal < ALL.length ? ALL[ordinal] : null;
    }
}
