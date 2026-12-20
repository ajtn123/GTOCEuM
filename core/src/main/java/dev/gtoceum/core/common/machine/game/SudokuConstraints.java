// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/common/machine/noenergy/game/sudoku/SudokuConstraints.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: New package, without GTOCore's comments.
package dev.gtoceum.core.common.machine.game;

import org.jetbrains.annotations.Nullable;

final class SudokuConstraints {

    public static final int DIR_UP = 1;
    public static final int DIR_RIGHT = 1 << 1;
    public static final int DIR_DOWN = 1 << 2;
    public static final int DIR_LEFT = 1 << 3;
    public static final int ALL_DIRECTIONS = DIR_UP | DIR_RIGHT | DIR_DOWN | DIR_LEFT;
    static final int[] ALL_DIRECTIONS_BITS = { DIR_UP, DIR_RIGHT, DIR_DOWN, DIR_LEFT };

    private static final int[][] NO_UNITS = new int[0][];

    private final int variantMask;
    private final SudokuRuleSet rules;
    private final int[] cageOf;
    private final int[] cageTotals;
    private final int[] marks;

    private SudokuConstraints(int variantMask, SudokuRuleSet rules, int[] cageOf, int[] cageTotals,
                              int[] marks) {
        this.variantMask = variantMask;
        this.rules = rules;
        this.cageOf = cageOf;
        this.cageTotals = cageTotals;
        this.marks = marks;
    }

    public static SudokuConstraints of(SudokuVariant variant) {
        return of(variant.mask(), null, null, null, null);
    }

    public static SudokuConstraints of(int variantMask) {
        return of(variantMask, null, null, null, null);
    }

    public static SudokuConstraints of(SudokuVariant variant, @Nullable int[] jigsawMap, @Nullable int[] cageOf,
                                       @Nullable int[] cageTotals, @Nullable int[] marks) {
        return of(variant.mask(), jigsawMap, cageOf, cageTotals, marks);
    }

    public static SudokuConstraints of(int variantMask, @Nullable int[] jigsawMap, @Nullable int[] cageOf,
                                       @Nullable int[] cageTotals, @Nullable int[] marks) {
        int mask = SudokuRuleSet.normalizeMask(variantMask);
        int[] cells = new int[SudokuRules.CELLS];
        int[] totals = new int[0];
        int[] marksMap = new int[SudokuRules.CELLS];
        int[][] cageUnits = NO_UNITS;
        SudokuRuleSet rules = SudokuRuleSet.of(mask);
        if ((mask & SudokuVariant.JIGSAW.mask()) != 0 && jigsawMap != null &&
                jigsawMap.length == SudokuRules.CELLS) {
            rules = rules.withBoxRegions(JigsawLayout.regions(jigsawMap));
        }
        if ((mask & SudokuVariant.KILLER.mask()) != 0 && cageOf != null &&
                cageOf.length == SudokuRules.CELLS && cageTotals != null && cageTotals.length > 0) {
            cells = cageOf;
            totals = cageTotals;
            cageUnits = cageUnits(cageOf, cageTotals);
        }
        if ((mask & SudokuVariant.CONSECUTIVE.mask()) != 0 && marks != null &&
                marks.length == SudokuRules.CELLS) {
            marksMap = marks;
        }
        rules = rules.withExtraUnits(cageUnits);
        return new SudokuConstraints(mask, rules, cells, totals, marksMap);
    }

    private static int[][] cageUnits(int[] cageOf, int[] cageTotals) {
        int length = cageTotals.length;
        int[] magnitudes = new int[length];
        for (int cage : cageOf) {
            if (cage >= 1 && cage <= length) magnitudes[cage - 1]++;
        }
        int multi = 0;
        for (int count : magnitudes) {
            if (count > 1) multi++;
        }
        if (multi == 0) return NO_UNITS;
        int[][] units = new int[multi][];
        int[] filled = new int[length];
        int next = 0;
        for (int cage = 1; cage <= length; cage++) {
            if (magnitudes[cage - 1] > 1) {
                units[next++] = new int[magnitudes[cage - 1]];
            }
        }
        for (int cell = 0; cell < cageOf.length; cell++) {
            int cage = cageOf[cell];
            if (cage >= 1 && cage <= length && magnitudes[cage - 1] > 1) {
                int index = rank(magnitudes, cage);
                units[index][filled[cage - 1]++] = cell;
            }
        }
        return units;
    }

    private static int rank(int[] magnitudes, int cage) {
        int rank = 0;
        for (int index = 1; index < cage; index++) {
            if (magnitudes[index - 1] > 1) rank++;
        }
        return rank;
    }

    public static int neighbor(int cell, int direction) {
        int row = cell / SudokuRules.SIZE;
        int column = cell % SudokuRules.SIZE;
        if ((direction & DIR_UP) != 0) return row > 0 ? cell - SudokuRules.SIZE : -1;
        if ((direction & DIR_RIGHT) != 0) {
            return column < SudokuRules.SIZE - 1 ? cell + 1 : -1;
        }
        if ((direction & DIR_DOWN) != 0) {
            return row < SudokuRules.SIZE - 1 ? cell + SudokuRules.SIZE : -1;
        }
        if ((direction & DIR_LEFT) != 0) return column > 0 ? cell - 1 : -1;
        return -1;
    }

    public int variantMask() {
        return variantMask;
    }

    public SudokuRuleSet rules() {
        return rules;
    }

    public int[] cageOf() {
        return cageOf;
    }

    public int[] cageTotals() {
        return cageTotals;
    }

    public int[] marks() {
        return marks;
    }

    public boolean hasCages() {
        return cageTotals.length > 0;
    }

    public boolean hasMarks() {
        for (int mark : marks) {
            if (mark != 0) return true;
        }
        return false;
    }
}
