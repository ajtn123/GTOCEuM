// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/common/machine/noenergy/game/sudoku/SudokuPuzzle.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: New package, without GTOCore's comments.
package dev.gtoceum.core.common.machine.game;

record SudokuPuzzle(int[] givens, int[] jigsawMap, int[] cageOf, int[] cageTotals, int[] marks) {

    public SudokuConstraints constraints(SudokuVariant variant) {
        return constraints(variant.mask());
    }

    public SudokuConstraints constraints(int variantMask) {
        return SudokuConstraints.of(variantMask, jigsawMap, cageOf, cageTotals, marks);
    }
}
