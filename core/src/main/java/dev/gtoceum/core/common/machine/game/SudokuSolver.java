// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/common/machine/noenergy/game/sudoku/SudokuSolver.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: New package, without GTOCore's comments.
package dev.gtoceum.core.common.machine.game;

import net.minecraft.util.RandomSource;

final class SudokuSolver {

    private SudokuSolver() {}

    static int candidates(SudokuConstraints constraints, int[] board, int[] unitUsed, int cell) {
        int used = 0;
        for (int unit : constraints.rules().unitsOf(cell)) {
            used |= unitUsed[unit];
        }
        int mask = SudokuRules.ALL_VALUES & ~used;
        int marks = constraints.marks()[cell];
        if (marks != 0) {
            mask = applyMarks(board, cell, marks, mask);
        }
        return mask;
    }

    private static int applyMarks(int[] board, int cell, int marks, int mask) {
        int allowed = SudokuRules.ALL_VALUES;
        if ((marks & SudokuConstraints.DIR_UP) != 0) {
            allowed &= neighborAllowed(board, cell, SudokuConstraints.DIR_UP);
        }
        if ((marks & SudokuConstraints.DIR_RIGHT) != 0) {
            allowed &= neighborAllowed(board, cell, SudokuConstraints.DIR_RIGHT);
        }
        if ((marks & SudokuConstraints.DIR_DOWN) != 0) {
            allowed &= neighborAllowed(board, cell, SudokuConstraints.DIR_DOWN);
        }
        if ((marks & SudokuConstraints.DIR_LEFT) != 0) {
            allowed &= neighborAllowed(board, cell, SudokuConstraints.DIR_LEFT);
        }
        return mask & allowed;
    }

    private static int neighborAllowed(int[] board, int cell, int direction) {
        int neighbor = SudokuConstraints.neighbor(cell, direction);
        if (neighbor < 0) return SudokuRules.ALL_VALUES;
        int value = board[neighbor];
        if (value == 0) return SudokuRules.ALL_VALUES;
        int allowed = 0;
        if (value > SudokuRules.VALUE_MIN) {
            allowed |= 1 << (value - 1 - SudokuRules.VALUE_MIN);
        }
        if (value < SudokuRules.VALUE_MAX) {
            allowed |= 1 << (value + 1 - SudokuRules.VALUE_MIN);
        }
        return allowed;
    }

    static void assign(int[] board, SudokuConstraints constraints, int[] unitUsed, int cell, int digit) {
        int bit = 1 << (digit - SudokuRules.VALUE_MIN);
        for (int unit : constraints.rules().unitsOf(cell)) {
            unitUsed[unit] |= bit;
        }
        board[cell] = digit;
    }

    static void unassign(int[] board, SudokuConstraints constraints, int[] unitUsed, int cell, int digit) {
        int bit = 1 << (digit - SudokuRules.VALUE_MIN);
        board[cell] = 0;
        for (int unit : constraints.rules().unitsOf(cell)) {
            unitUsed[unit] &= ~bit;
        }
    }

    private static boolean placementKeepsCage(SudokuConstraints constraints, int[] board, int[] unitUsed, int cell) {
        int cage = constraints.cageOf()[cell];
        return cage == 0 || cageFeasible(constraints, board, unitUsed, cage);
    }

    private static boolean cageFeasible(SudokuConstraints constraints, int[] board, int[] unitUsed, int cage) {
        int[] totals = constraints.cageTotals();
        if (cage < 1 || cage > totals.length) return true;
        int total = totals[cage - 1];
        int sum = 0;
        int min = 0;
        int max = 0;
        int remaining = 0;
        int[] cageOf = constraints.cageOf();
        for (int cell = 0; cell < SudokuRules.CELLS; cell++) {
            if (cageOf[cell] != cage) continue;
            int value = board[cell];
            if (value != 0) {
                sum += value;
                continue;
            }
            remaining++;
            int candidates = candidates(constraints, board, unitUsed, cell);
            if (candidates == 0) return false;
            min += Integer.numberOfTrailingZeros(candidates) + SudokuRules.VALUE_MIN;
            max += 31 - Integer.numberOfLeadingZeros(candidates) + SudokuRules.VALUE_MIN;
        }
        if (remaining == 0) return sum == total;
        return sum + min <= total && total <= sum + max;
    }

    private static boolean allCagesFeasible(SudokuConstraints constraints, int[] board, int[] unitUsed) {
        int[] totals = constraints.cageTotals();
        for (int cage = 1; cage <= totals.length; cage++) {
            if (!cageFeasible(constraints, board, unitUsed, cage)) return false;
        }
        return true;
    }

    static boolean fillBoard(int[] board, SudokuConstraints constraints, RandomSource random) {
        var state = new FillState(constraints, random);
        if (!state.search()) return false;
        System.arraycopy(state.board, 0, board, 0, SudokuRules.CELLS);
        return true;
    }

    private static final int FILL_NODE_BUDGET = 20_000;

    private static final class FillState {

        private final SudokuConstraints constraints;
        private final RandomSource random;
        private final int[] board = new int[SudokuRules.CELLS];
        private final int[] unitUsed;
        private final int[] candidates = new int[SudokuRules.CELLS];
        private final int[] trailCell = new int[SudokuRules.CELLS];
        private final int[] trailDigit = new int[SudokuRules.CELLS];
        private int trailSize;
        private int nodes;
        private boolean aborted;

        private FillState(SudokuConstraints constraints, RandomSource random) {
            this.constraints = constraints;
            this.random = random;
            this.unitUsed = new int[constraints.rules().unitCount()];
            refreshCandidates();
        }

        private int candidatesAt(int cell) {
            int used = 0;
            for (int unit : constraints.rules().unitsOf(cell)) {
                used |= unitUsed[unit];
            }
            return SudokuRules.ALL_VALUES & ~used;
        }

        private void refreshCandidates() {
            for (int cell = 0; cell < SudokuRules.CELLS; cell++) {
                candidates[cell] = board[cell] == 0 ? candidatesAt(cell) : 0;
            }
        }

        private void assignWithTrail(int cell, int digit) {
            assign(board, constraints, unitUsed, cell, digit);
            trailCell[trailSize] = cell;
            trailDigit[trailSize] = digit;
            trailSize++;
            refreshCandidates();
        }

        private void undoTo(int mark) {
            while (trailSize > mark) {
                trailSize--;
                unassign(board, constraints, unitUsed, trailCell[trailSize], trailDigit[trailSize]);
            }
            refreshCandidates();
        }

        private boolean propagate() {
            while (true) {
                if (++nodes > FILL_NODE_BUDGET) {
                    aborted = true;
                    return false;
                }
                boolean progress = false;
                for (int cell = 0; cell < SudokuRules.CELLS; cell++) {
                    if (board[cell] != 0) continue;
                    int mask = candidates[cell];
                    if (mask == 0) return false;
                    if (Integer.bitCount(mask) != 1) continue;
                    int digit = Integer.numberOfTrailingZeros(mask) + SudokuRules.VALUE_MIN;
                    assignWithTrail(cell, digit);
                    progress = true;
                }
                if (progress) continue;
                outer:
                for (int unitIndex = 0; unitIndex < constraints.rules().unitCount(); unitIndex++) {
                    int[] unit = constraints.rules().units()[unitIndex];
                    for (int digit = SudokuRules.VALUE_MIN; digit <= SudokuRules.VALUE_MAX; digit++) {
                        int bit = 1 << (digit - SudokuRules.VALUE_MIN);
                        int only = -1;
                        int count = 0;
                        for (int index = 0; index < unit.length; index++) {
                            int cell = unit[index];
                            if (board[cell] == 0 && (candidates[cell] & bit) != 0) {
                                count++;
                                only = cell;
                                if (count > 1) break;
                            }
                        }
                        if (count != 1) continue;
                        assignWithTrail(only, digit);
                        progress = true;
                        continue outer;
                    }
                }
                if (!progress) return true;
            }
        }

        private boolean search() {
            if (aborted) return false;
            if (++nodes > FILL_NODE_BUDGET) {
                aborted = true;
                return false;
            }
            if (!propagate()) return false;
            int bestCell = -1;
            int bestCandidates = 0;
            int bestCount = SudokuRules.VALUE_MAX + 1;
            for (int cell = 0; cell < SudokuRules.CELLS; cell++) {
                if (board[cell] != 0) continue;
                int mask = candidates[cell];
                if (mask == 0) return false;
                int count = Integer.bitCount(mask);
                if (count < bestCount) {
                    bestCell = cell;
                    bestCandidates = mask;
                    bestCount = count;
                    if (count == 1) break;
                }
            }
            if (bestCell < 0) return true;
            int mark = trailSize;
            int start = random.nextInt(SudokuRules.VALUE_MAX);
            for (int offset = 0; offset < SudokuRules.VALUE_MAX; offset++) {
                int digit = (start + offset) % SudokuRules.VALUE_MAX + SudokuRules.VALUE_MIN;
                int bit = 1 << (digit - SudokuRules.VALUE_MIN);
                if ((bestCandidates & bit) == 0) continue;
                assignWithTrail(bestCell, digit);
                if (search()) return true;
                undoTo(mark);
                if (aborted) return false;
            }
            return false;
        }
    }

    static int countSolutions(int[] puzzle, SudokuConstraints constraints, int limit) {
        int[] board = puzzle.clone();
        int[] unitUsed = new int[constraints.rules().unitCount()];
        for (int cell = 0; cell < SudokuRules.CELLS; cell++) {
            int digit = board[cell];
            if (digit != 0) assign(board, constraints, unitUsed, cell, digit);
        }
        if (!allCagesFeasible(constraints, board, unitUsed)) return 0;
        return count(board, constraints, unitUsed, limit, 0);
    }

    private static int count(int[] board, SudokuConstraints constraints, int[] unitUsed, int limit, int found) {
        int bestCell = -1;
        int bestCandidates = 0;
        int bestCount = SudokuRules.VALUE_MAX + 1;
        for (int cell = 0; cell < SudokuRules.CELLS; cell++) {
            if (board[cell] != 0) continue;
            int candidates = candidates(constraints, board, unitUsed, cell);
            int count = Integer.bitCount(candidates);
            if (count == 0) return found;
            if (count < bestCount) {
                bestCell = cell;
                bestCandidates = candidates;
                bestCount = count;
                if (count == 1) break;
            }
        }
        if (bestCell < 0) return found + 1;
        for (int digit = SudokuRules.VALUE_MIN; digit <= SudokuRules.VALUE_MAX && found < limit; digit++) {
            int bit = 1 << (digit - SudokuRules.VALUE_MIN);
            if ((bestCandidates & bit) == 0) continue;
            assign(board, constraints, unitUsed, bestCell, digit);
            if (placementKeepsCage(constraints, board, unitUsed, bestCell)) {
                found = count(board, constraints, unitUsed, limit, found);
            }
            unassign(board, constraints, unitUsed, bestCell, digit);
        }
        return found;
    }

    public static int rate(int[] puzzle, SudokuConstraints constraints) {
        SinglesResult singles = solveSingles(puzzle, constraints);
        if (singles.filled() == SudokuRules.CELLS) {
            return singles.hiddenSingles() <= SudokuRules.SINGLES_EASY_LIMIT ? 0 : 1;
        }
        GuessStats stats = solveByGuessing(singles.board(), constraints);
        if (stats.attempts() <= 3 && stats.depth() <= 2) return 2;
        if (stats.attempts() <= 7 && stats.depth() <= 4) return 3;
        if (stats.attempts() <= 20 && stats.depth() <= 7) return 4;
        return 5;
    }

    private record SinglesResult(int filled, int hiddenSingles, int[] board) {}

    private record GuessStats(int attempts, int depth) {}

    private static SinglesResult solveSingles(int[] puzzle, SudokuConstraints constraints) {
        int[] board = puzzle.clone();
        int[] unitUsed = new int[constraints.rules().unitCount()];
        int[] candidates = new int[SudokuRules.CELLS];
        int filled = 0;
        for (int cell = 0; cell < SudokuRules.CELLS; cell++) {
            int digit = board[cell];
            if (digit == 0) continue;
            assign(board, constraints, unitUsed, cell, digit);
            filled++;
        }
        refreshCandidates(constraints, board, unitUsed, candidates);
        int hiddenSingles = 0;
        boolean progress = true;
        while (progress) {
            progress = false;
            for (int cell = 0; cell < SudokuRules.CELLS; cell++) {
                if (board[cell] != 0) continue;
                int candidatesHere = candidates[cell];
                if (candidatesHere == 0) return new SinglesResult(filled, hiddenSingles, board);
                if (Integer.bitCount(candidatesHere) != 1) continue;
                int digit = Integer.numberOfTrailingZeros(candidatesHere) + SudokuRules.VALUE_MIN;
                assign(board, constraints, unitUsed, cell, digit);
                if (!placementKeepsCage(constraints, board, unitUsed, cell)) {
                    unassign(board, constraints, unitUsed, cell, digit);
                    return new SinglesResult(filled, hiddenSingles, board);
                }
                filled++;
                progress = true;
                refreshCandidates(constraints, board, unitUsed, candidates);
            }
            if (progress) continue;
            outer:
            for (int unitIndex = 0; unitIndex < constraints.rules().unitCount(); unitIndex++) {
                int[] unit = constraints.rules().units()[unitIndex];
                for (int digit = SudokuRules.VALUE_MIN; digit <= SudokuRules.VALUE_MAX; digit++) {
                    int bit = 1 << (digit - SudokuRules.VALUE_MIN);
                    int only = -1;
                    int count = 0;
                    for (int index = 0; index < unit.length; index++) {
                        int cell = unit[index];
                        if (board[cell] == 0 && (candidates[cell] & bit) != 0) {
                            count++;
                            only = cell;
                            if (count > 1) break;
                        }
                    }
                    if (count != 1) continue;
                    assign(board, constraints, unitUsed, only, digit);
                    if (!placementKeepsCage(constraints, board, unitUsed, only)) {
                        unassign(board, constraints, unitUsed, only, digit);
                        return new SinglesResult(filled, hiddenSingles, board);
                    }
                    hiddenSingles++;
                    filled++;
                    progress = true;
                    refreshCandidates(constraints, board, unitUsed, candidates);
                    continue outer;
                }
            }
        }
        return new SinglesResult(filled, hiddenSingles, board);
    }

    private static void refreshCandidates(SudokuConstraints constraints, int[] board, int[] unitUsed,
                                          int[] candidates) {
        for (int cell = 0; cell < SudokuRules.CELLS; cell++) {
            candidates[cell] = board[cell] == 0 ? candidates(constraints, board, unitUsed, cell) : 0;
        }
    }

    private static GuessStats solveByGuessing(int[] board, SudokuConstraints constraints) {
        int[] work = board.clone();
        int[] unitUsed = new int[constraints.rules().unitCount()];
        for (int cell = 0; cell < SudokuRules.CELLS; cell++) {
            int digit = work[cell];
            if (digit != 0) assign(work, constraints, unitUsed, cell, digit);
        }
        int[] counters = new int[2];
        guess(work, constraints, unitUsed, 0, counters);
        return new GuessStats(counters[0], counters[1]);
    }

    private static boolean guess(int[] board, SudokuConstraints constraints, int[] unitUsed, int depth,
                                 int[] counters) {
        int bestCell = -1;
        int bestCandidates = 0;
        int bestCount = SudokuRules.VALUE_MAX + 1;
        for (int cell = 0; cell < SudokuRules.CELLS; cell++) {
            if (board[cell] != 0) continue;
            int candidates = candidates(constraints, board, unitUsed, cell);
            int count = Integer.bitCount(candidates);
            if (count == 0) return false;
            if (count < bestCount) {
                bestCell = cell;
                bestCandidates = candidates;
                bestCount = count;
                if (count == 1) break;
            }
        }
        if (bestCell < 0) return true;
        int nextDepth = bestCount > 1 ? depth + 1 : depth;
        if (bestCount > 1 && nextDepth > counters[1]) counters[1] = nextDepth;
        for (int digit = SudokuRules.VALUE_MIN; digit <= SudokuRules.VALUE_MAX; digit++) {
            int bit = 1 << (digit - SudokuRules.VALUE_MIN);
            if ((bestCandidates & bit) == 0) continue;
            if (bestCount > 1) counters[0]++;
            assign(board, constraints, unitUsed, bestCell, digit);
            if (placementKeepsCage(constraints, board, unitUsed, bestCell) &&
                    guess(board, constraints, unitUsed, nextDepth, counters)) {
                return true;
            }
            unassign(board, constraints, unitUsed, bestCell, digit);
        }
        return false;
    }

    public static boolean isComplete(SudokuConstraints constraints, int[] givens, int[] values) {
        if (givens.length != SudokuRules.CELLS || values.length != SudokuRules.CELLS) return false;
        int[] digits = new int[SudokuRules.CELLS];
        for (int cell = 0; cell < SudokuRules.CELLS; cell++) {
            int digit = givens[cell] != 0 ? givens[cell] : values[cell];
            if (digit < SudokuRules.VALUE_MIN || digit > SudokuRules.VALUE_MAX) return false;
            digits[cell] = digit;
        }
        int[] unitUsed = new int[constraints.rules().unitCount()];
        for (int cell = 0; cell < SudokuRules.CELLS; cell++) {
            int bit = 1 << (digits[cell] - SudokuRules.VALUE_MIN);
            for (int unit : constraints.rules().unitsOf(cell)) {
                if ((unitUsed[unit] & bit) != 0) return false;
                unitUsed[unit] |= bit;
            }
        }
        int[] marks = constraints.marks();
        for (int cell = 0; cell < SudokuRules.CELLS; cell++) {
            int mark = marks[cell];
            if (mark == 0) continue;
            for (int direction : SudokuConstraints.ALL_DIRECTIONS_BITS) {
                if ((mark & direction) == 0) continue;
                int neighbor = SudokuConstraints.neighbor(cell, direction);
                if (neighbor < 0) continue;
                if (Math.abs(digits[cell] - digits[neighbor]) != 1) return false;
            }
        }
        int[] cageOf = constraints.cageOf();
        int[] totals = constraints.cageTotals();
        if (totals.length > 0) {
            int[] sums = new int[totals.length + 1];
            for (int cell = 0; cell < SudokuRules.CELLS; cell++) {
                int cage = cageOf[cell];
                if (cage < 1 || cage > totals.length) return false;
                sums[cage] += digits[cell];
            }
            for (int cage = 1; cage <= totals.length; cage++) {
                if (sums[cage] != totals[cage - 1]) return false;
            }
        }
        return true;
    }
}
