// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/common/machine/noenergy/game/sudoku/SudokuRules.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: New package, without GTOCore's comments.
package dev.gtoceum.core.common.machine.game;

import net.minecraft.util.RandomSource;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;

public final class SudokuRules {

    public static final int SIZE = 9;
    public static final int BOX = 3;
    public static final int CELLS = SIZE * SIZE;
    public static final int VALUE_MIN = 1;
    public static final int VALUE_MAX = 9;
    static final int ALL_VALUES = (1 << VALUE_MAX) - 1;
    static final int MAX_CAGE_TOTAL = VALUE_MAX * (VALUE_MAX + 1) / 2;
    private static final int MIN_CLUES = 24;
    private static final int MAX_CLUES = 28;
    static final int SINGLES_EASY_LIMIT = 8;

    public enum Difficulty {

        BEGINNER(2, 0, 32, 5),
        EASY(5, 1, 16, 6),
        NORMAL(9, 2, 48, 7),
        HARD(16, 3, 64, 8),
        EXPERT(25, 4, 48, 9),
        MASTER(40, 5, 48, 9);

        public static final Difficulty[] ALL = values();

        private final long reward;
        private final int targetRate;
        private final int attempts;
        private final int cageMaxSize;

        Difficulty(long reward, int targetRate, int attempts, int cageMaxSize) {
            this.reward = reward;
            this.targetRate = targetRate;
            this.attempts = attempts;
            this.cageMaxSize = cageMaxSize;
        }

        public long reward() {
            return reward;
        }

        public int targetRate() {
            return targetRate;
        }

        public int ratingLevel() {
            return targetRate + 1;
        }

        public int attempts() {
            return attempts;
        }

        public int cageMaxSize() {
            return cageMaxSize;
        }

        int rateDistance(int rate) {
            return Math.abs(rate - targetRate);
        }

        public static @Nullable Difficulty of(int ordinal) {
            return ordinal >= 0 && ordinal < ALL.length ? ALL[ordinal] : null;
        }
    }

    private SudokuRules() {}

    static long reward(Difficulty difficulty, SudokuVariant variant) {
        return (difficulty.reward() * variant.rewardPercent() + 50L) / 100L;
    }

    static SudokuPuzzle createPuzzle(RandomSource random, Difficulty difficulty, SudokuVariant variant) {
        return createPuzzle(random, difficulty, variant.mask());
    }

    static SudokuPuzzle createPuzzle(RandomSource random, Difficulty difficulty, int variantMask) {
        int mask = SudokuRuleSet.normalizeMask(variantMask);
        if ((mask & SudokuVariant.KILLER.mask()) != 0) {
            SudokuSeed seed = createSeed(random, difficulty, mask);
            return new SudokuPuzzle(new int[CELLS], seed.jigsawMap(), seed.cageOf(), seed.cageTotals(),
                    seed.marks());
        }
        int targetRate = difficulty.targetRate();
        int clueTarget = MIN_CLUES + random.nextInt(MAX_CLUES - MIN_CLUES + 1);
        SudokuSeed seed = createSeed(random, difficulty, mask);
        SudokuPuzzle best = null;
        int bestDistance = Integer.MAX_VALUE;
        for (int attempt = 0; attempt < difficulty.attempts(); attempt++) {
            if (attempt > 0 && attempt % SEED_REFRESH == 0) {
                seed = createSeed(random, difficulty, mask);
            }
            SudokuPuzzle puzzle = carve(random, seed, clueTarget);
            int rate = SudokuSolver.rate(puzzle.givens(), seed.constraints());
            int distance = Math.abs(rate - targetRate);
            if (distance < bestDistance) {
                best = puzzle;
                bestDistance = distance;
            }
            if (distance == 0) return puzzle;
            if (rate < targetRate && clueTarget > MIN_CLUES) {
                clueTarget--;
            } else if (rate > targetRate && clueTarget < MAX_CLUES) {
                clueTarget++;
            }
        }
        return best == null ? carve(random, seed, clueTarget) : best;
    }

    private static final int SEED_REFRESH = 8;

    record SudokuSeed(int[] jigsawMap, int[] solution, int[] cageOf, int[] cageTotals, int[] marks,
                              SudokuConstraints constraints) {}

    static SudokuSeed createSeed(RandomSource random, Difficulty difficulty, int variantMask) {
        int[] solution = new int[CELLS];
        int[] jigsawMap = new int[CELLS];
        SudokuConstraints geometry;
        if ((variantMask & SudokuVariant.JIGSAW.mask()) != 0) {
            boolean ready = false;
            geometry = null;
            for (int layoutAttempt = 0; layoutAttempt < LAYOUT_ATTEMPTS && !ready; layoutAttempt++) {
                var map = JigsawLayout.generate(random);
                if (map == null) continue;
                SudokuConstraints withMap = SudokuConstraints.of(variantMask, map, null, null, null);
                if (SudokuSolver.fillBoard(solution, withMap, random)) {
                    jigsawMap = map;
                    geometry = withMap;
                    ready = true;
                }
            }
            if (!ready) {
                jigsawMap = JigsawLayout.fallback();
                geometry = SudokuConstraints.of(variantMask, jigsawMap, null, null, null);
                fillBoard(solution, geometry, random);
            }
        } else {
            geometry = SudokuConstraints.of(variantMask, null, null, null, null);
            fillBoard(solution, geometry, random);
        }

        int[] cageOf = new int[CELLS];
        int[] cageTotals = new int[0];
        int[] marks = new int[CELLS];
        if ((variantMask & SudokuVariant.KILLER.mask()) != 0) {
            cageTotals = createCages(solution, cageOf, random, difficulty);
        }
        if ((variantMask & SudokuVariant.CONSECUTIVE.mask()) != 0) {
            createMarks(solution, marks);
        }
        SudokuConstraints constraints = new SudokuPuzzle(new int[CELLS], jigsawMap, cageOf, cageTotals, marks)
                .constraints(variantMask);
        return new SudokuSeed(jigsawMap, solution, cageOf, cageTotals, marks, constraints);
    }

    private static final int LAYOUT_ATTEMPTS = 8;
    private static final int FILL_ATTEMPTS = 8;

    private static boolean fillBoard(int[] solution, SudokuConstraints constraints, RandomSource random) {
        for (int attempt = 0; attempt < FILL_ATTEMPTS; attempt++) {
            if (SudokuSolver.fillBoard(solution, constraints, random)) return true;
        }
        return false;
    }

    private static SudokuPuzzle carve(RandomSource random, SudokuSeed seed, int clueTarget) {
        int[] puzzle = seed.solution().clone();
        int[] order = shuffledCells(random);
        int remaining = CELLS;
        for (int index = 0; index < order.length && remaining > clueTarget; index++) {
            int cell = order[index];
            int value = puzzle[cell];
            puzzle[cell] = 0;
            if (SudokuSolver.countSolutions(puzzle, seed.constraints(), 2) == 1) {
                remaining--;
            } else {
                puzzle[cell] = value;
            }
        }
        return new SudokuPuzzle(puzzle, seed.jigsawMap(), seed.cageOf(), seed.cageTotals(), seed.marks());
    }

    private static void createMarks(int[] solution, int[] marks) {
        for (int cell = 0; cell < CELLS; cell++) {
            int row = cell / SIZE;
            int column = cell % SIZE;
            if (column < SIZE - 1 && Math.abs(solution[cell] - solution[cell + 1]) == 1) {
                marks[cell] |= SudokuConstraints.DIR_RIGHT;
                marks[cell + 1] |= SudokuConstraints.DIR_LEFT;
            }
            if (row < SIZE - 1 && Math.abs(solution[cell] - solution[cell + SIZE]) == 1) {
                marks[cell] |= SudokuConstraints.DIR_DOWN;
                marks[cell + SIZE] |= SudokuConstraints.DIR_UP;
            }
        }
    }

    private static int[] createCages(int[] solution, int[] cageOf, RandomSource random, Difficulty difficulty) {
        int maxSize = Math.max(2, difficulty.cageMaxSize());
        for (int attempt = 0; attempt < CAGE_LAYOUT_ATTEMPTS; attempt++) {
            var cages = new ObjectArrayList<int[]>(CELLS);
            int[] values = new int[CELLS];
            int[] owner = new int[CELLS];
            Arrays.fill(owner, -1);
            randomTiling(owner, cages, random);
            fillCageValues(solution, values, cages);
            boolean[] alive = new boolean[cages.size()];
            Arrays.fill(alive, true);
            eliminateSingletons(cages, alive, values, owner, maxSize, random);
            if (hasSingleton(cages, alive)) continue;
            mergeAdjacent(cages, alive, values, owner, maxSize, random);
            if (hasSingleton(cages, alive)) continue;
            return writeCages(solution, cageOf, cages, alive);
        }
        var cages = new ObjectArrayList<int[]>(CELLS);
        int[] values = new int[CELLS];
        int[] owner = new int[CELLS];
        Arrays.fill(owner, -1);
        fallbackTiling(owner, cages);
        fillCageValues(solution, values, cages);
        boolean[] alive = new boolean[cages.size()];
        Arrays.fill(alive, true);
        mergeAdjacent(cages, alive, values, owner, maxSize, random);
        return writeCages(solution, cageOf, cages, alive);
    }

    private static final int CAGE_LAYOUT_ATTEMPTS = 8;

    private static void randomTiling(int[] owner, ObjectArrayList<int[]> cages, RandomSource random) {
        int[] order = shuffledCells(random);
        int[][] options = new int[12][];
        for (int cell : order) {
            if (owner[cell] != -1) continue;
            int row = cell / SIZE;
            int column = cell % SIZE;
            int count = 0;
            for (int length = 2; length <= 3; length++) {
                for (int start = column - length + 1; start <= column; start++) {
                    if (start < 0 || start + length > SIZE) continue;
                    int[] cells = new int[length];
                    boolean free = true;
                    for (int offset = 0; offset < length; offset++) {
                        cells[offset] = row * SIZE + start + offset;
                        if (owner[cells[offset]] != -1) free = false;
                    }
                    if (free) options[count++] = cells;
                }
                for (int start = row - length + 1; start <= row; start++) {
                    if (start < 0 || start + length > SIZE) continue;
                    int[] cells = new int[length];
                    boolean free = true;
                    for (int offset = 0; offset < length; offset++) {
                        cells[offset] = (start + offset) * SIZE + column;
                        if (owner[cells[offset]] != -1) free = false;
                    }
                    if (free) options[count++] = cells;
                }
            }
            int cageIndex = cages.size();
            int[] chosen = count == 0 ? new int[] { cell } : options[random.nextInt(count)];
            cages.add(chosen);
            for (int member : chosen) {
                owner[member] = cageIndex;
            }
        }
    }

    private static void fillCageValues(int[] solution, int[] values, ObjectArrayList<int[]> cages) {
        for (int index = 0; index < cages.size(); index++) {
            values[index] = cageValueMask(solution, cages.get(index));
        }
    }

    private static void eliminateSingletons(ObjectArrayList<int[]> cages, boolean[] alive, int[] values, int[] owner,
                                            int maxSize, RandomSource random) {
        boolean progress = true;
        while (progress) {
            progress = false;
            for (int index = 0; index < cages.size(); index++) {
                if (!alive[index] || cages.get(index).length != 1) continue;
                int candidate = findMergeCandidate(cages, alive, values, owner, index, maxSize, random);
                if (candidate < 0) continue;
                mergeCages(cages, alive, values, owner, index, candidate);
                progress = true;
            }
        }
    }

    private static void mergeAdjacent(ObjectArrayList<int[]> cages, boolean[] alive, int[] values, int[] owner,
                                      int maxSize, RandomSource random) {
        int failedAttempts = 0;
        while (failedAttempts < 300) {
            int index = random.nextInt(cages.size());
            if (!alive[index]) {
                failedAttempts++;
                continue;
            }
            int candidate = findMergeCandidate(cages, alive, values, owner, index, maxSize, random);
            if (candidate < 0) {
                failedAttempts++;
                continue;
            }
            mergeCages(cages, alive, values, owner, index, candidate);
            failedAttempts = 0;
        }
    }

    private static int findMergeCandidate(ObjectArrayList<int[]> cages, boolean[] alive, int[] values, int[] owner,
                                          int index, int maxSize, RandomSource random) {
        int[] cage = cages.get(index);
        int single = -1;
        int singleCount = 0;
        int any = -1;
        int anyCount = 0;
        for (int cell : cage) {
            for (int direction : DIRECTION_ORDER) {
                int neighbor = SudokuConstraints.neighbor(cell, direction);
                if (neighbor < 0) continue;
                int other = owner[neighbor];
                if (other < 0 || other == index || !alive[other]) continue;
                if (cage.length + cages.get(other).length > maxSize) continue;
                if ((values[index] & values[other]) != 0) continue;
                anyCount++;
                if (random.nextInt(anyCount) == 0) any = other;
                if (cages.get(other).length == 1) {
                    singleCount++;
                    if (random.nextInt(singleCount) == 0) single = other;
                }
            }
        }
        return single >= 0 ? single : any;
    }

    private static void mergeCages(ObjectArrayList<int[]> cages, boolean[] alive, int[] values, int[] owner,
                                   int index, int other) {
        int[] cage = cages.get(index);
        int[] otherCage = cages.get(other);
        int[] merged = Arrays.copyOf(cage, cage.length + otherCage.length);
        System.arraycopy(otherCage, 0, merged, cage.length, otherCage.length);
        for (int cell : otherCage) {
            owner[cell] = index;
        }
        values[index] |= values[other];
        alive[other] = false;
        cages.set(index, merged);
    }

    private static boolean hasSingleton(ObjectArrayList<int[]> cages, boolean[] alive) {
        for (int index = 0; index < cages.size(); index++) {
            if (alive[index] && cages.get(index).length < 2) return true;
        }
        return false;
    }

    private static int[] writeCages(int[] solution, int[] cageOf, ObjectArrayList<int[]> cages, boolean[] alive) {
        int cageCount = 0;
        int[] totals = new int[cages.size()];
        for (int index = 0; index < cages.size(); index++) {
            if (!alive[index]) continue;
            cageCount++;
            int total = 0;
            for (int cell : cages.get(index)) {
                cageOf[cell] = cageCount;
                total += solution[cell];
            }
            totals[cageCount - 1] = total;
        }
        return Arrays.copyOf(totals, cageCount);
    }

    private static void fallbackTiling(int[] owner, ObjectArrayList<int[]> cages) {
        for (int row = 0; row < SIZE; row++) {
            for (int column = 0; column < SIZE; column += 3) {
                int cageIndex = cages.size();
                int[] cells = { row * SIZE + column, row * SIZE + column + 1, row * SIZE + column + 2 };
                cages.add(cells);
                for (int member : cells) {
                    owner[member] = cageIndex;
                }
            }
        }
    }

    private static int cageValueMask(int[] solution, int[] cells) {
        int mask = 0;
        for (int cell : cells) {
            mask |= 1 << (solution[cell] - VALUE_MIN);
        }
        return mask;
    }

    private static final int[] DIRECTION_ORDER = { SudokuConstraints.DIR_UP, SudokuConstraints.DIR_RIGHT,
            SudokuConstraints.DIR_DOWN, SudokuConstraints.DIR_LEFT };

    private static int[] shuffledCells(RandomSource random) {
        int[] order = new int[CELLS];
        for (int cell = 0; cell < CELLS; cell++) {
            order[cell] = cell;
        }
        for (int index = CELLS - 1; index > 0; index--) {
            int swap = random.nextInt(index + 1);
            int value = order[index];
            order[index] = order[swap];
            order[swap] = value;
        }
        return order;
    }

    public static int displayedValue(int[] givens, int[] values, int cell) {
        if (cell < 0 || cell >= CELLS) return 0;
        int given = cell < givens.length ? givens[cell] : 0;
        if (given != 0) return given;
        return cell < values.length ? values[cell] : 0;
    }
}
