// SPDX-License-Identifier: MIT
package dev.gtoceum.core.client.game;

import dev.gtoceum.core.common.machine.game.GameMachine;
import dev.gtoceum.core.common.machine.game.SudokuMachine;
import dev.gtoceum.core.common.machine.game.SudokuRules;
import dev.gtoceum.core.common.machine.game.SudokuVariant;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.Arrays;

/** Draws the numbers, notes and the lines of each variant. */
final class SudokuView extends BoardView {
    private static final int CELL = 18, MARGIN = 3;
    private static final int THIN = 0xFFB4B4BE, THICK = 0xFF2B2B33, CAGE = 0xFF7A5CC0;
    private static final int[] TINTS = {0xFFFFDCDC, 0xFFFFEBCF, 0xFFFFFACD, 0xFFDFF5D8, 0xFFD4F3F0, 0xFFD6E6FF, 0xFFE4DBFF, 0xFFFADCF3, 0xFFE6E6E6};

    private SudokuVariant variant = SudokuVariant.STANDARD;
    private int[] givens = new int[SudokuRules.CELLS], values = givens, notes = givens, regions = {}, cages = {}, totals = {}, marks = {};
    private int selected = -1;
    private boolean solved;

    @Override void read(RegistryFriendlyByteBuf buf) {
        variant = SudokuVariant.ALL[buf.readVarInt()];
        givens = buf.readVarIntArray();
        values = buf.readVarIntArray();
        notes = buf.readVarIntArray();
        regions = buf.readVarIntArray();
        cages = buf.readVarIntArray();
        totals = buf.readVarIntArray();
        marks = buf.readVarIntArray();
        selected = buf.readVarInt() - 1;
        solved = buf.readBoolean();
    }

    private int value(int cell) { return SudokuRules.displayedValue(givens, values, cell); }

    private int region(int cell) { return regions.length > 0 ? regions[cell] : cell / 27 * 3 + cell % 9 / 3; }

    @Override void draw(Canvas canvas) {
        canvas.well(0, 0, SIZE, SIZE, THICK);
        canvas.move(MARGIN, MARGIN);
        var tint = new int[SudokuRules.CELLS];
        Arrays.fill(tint, 0xFFFFFFFF);
        for (var unit : variant.extraUnits()) for (int cell : unit) tint[cell] = 0xFFDCEBD3;
        var colors = variant.regionMap();
        if (colors != null) for (int cell = 0; cell < tint.length; cell++) tint[cell] = TINTS[colors[cell]];
        int chosen = selected < 0 ? 0 : value(selected);
        for (int cell = 0; cell < tint.length; cell++) {
            int x = cell % 9 * CELL, y = cell / 9 * CELL, value = value(cell);
            canvas.rect(x, y, CELL, CELL, cell == selected ? 0xFFFFE08A : chosen != 0 && value == chosen ? 0xFFFFF0BF : tint[cell]);
            canvas.rect(x + CELL - 1, y, 1, CELL, THIN);
            canvas.rect(x, y + CELL - 1, CELL, 1, THIN);
            if (!solved && canvas.clicked(x, y, CELL, CELL)) window.play(cell, SudokuMachine.SELECT);
            if (value != 0) {
                canvas.centered(Component.literal(String.valueOf(value)), x, y, CELL, CELL, 1.4F,
                        givens[cell] != 0 ? THICK : conflicts(cell) ? 0xFFD0342C : 0xFF2B62C8);
                continue;
            }
            for (int digit = 0; digit < 9; digit++) {
                if ((notes[cell] >> digit & 1) != 0) {
                    canvas.centered(Component.literal(String.valueOf(digit + 1)), x + 1 + digit % 3 * 5.2F, y + 1 + digit / 3 * 5.2F,
                            6, 6, 0.6F, 0xFF75757F);
                }
            }
        }
        lines(canvas);
        if (cages.length > 0) cages(canvas);
        marks(canvas);
        canvas.move(-MARGIN, -MARGIN);
        if (solved) canvas.banner(GameMachine.text("solved"), SIZE, SIZE);
    }

    private void lines(Canvas canvas) {
        for (int cell = 0; cell < SudokuRules.CELLS; cell++) {
            int column = cell % 9, row = cell / 9, x = column * CELL, y = row * CELL;
            if (column < 8 && region(cell) != region(cell + 1)) canvas.rect(x + CELL - 1.5F, y, 2, CELL, THICK);
            if (row < 8 && region(cell) != region(cell + 9)) canvas.rect(x, y + CELL - 1.5F, CELL, 2, THICK);
        }
    }

    private void cages(Canvas canvas) {
        var named = new boolean[totals.length + 1];
        for (int cell = 0; cell < cages.length; cell++) {
            int cage = cages[cell], column = cell % 9, row = cell / 9, x = column * CELL, y = row * CELL;
            if (column == 0 || cages[cell - 1] != cage) canvas.rect(x + 1, y + 1, 0.7F, CELL - 3, CAGE);
            if (column == 8 || cages[cell + 1] != cage) canvas.rect(x + CELL - 3, y + 1, 0.7F, CELL - 3, CAGE);
            if (row == 0 || cages[cell - 9] != cage) canvas.rect(x + 1, y + 1, CELL - 3, 0.7F, CAGE);
            if (row == 8 || cages[cell + 9] != cage) canvas.rect(x + 1, y + CELL - 3, CELL - 3, 0.7F, CAGE);
            if (cage >= 1 && cage < named.length && !named[cage]) {
                named[cage] = true;
                canvas.rect(x + 1, y + 1, 8, 5, 0xFFEDE7FA);
                canvas.centered(Component.literal(String.valueOf(totals[cage - 1])), x + 1, y + 1, 8, 5, 0.55F, CAGE);
            }
        }
    }

    /** A bar lies between two cells whose digits differ by one. The bits are up, right, down and left. */
    private void marks(Canvas canvas) {
        for (int cell = 0; cell < marks.length; cell++) {
            int x = cell % 9 * CELL, y = cell / 9 * CELL;
            if ((marks[cell] & 2) != 0) canvas.rect(x + CELL - 2.5F, y + 4, 4, CELL - 8, 0xFFE08A3C);
            if ((marks[cell] & 4) != 0) canvas.rect(x + 4, y + CELL - 2.5F, CELL - 8, 4, 0xFFE08A3C);
        }
    }

    /** Only looks at rows, columns and boxes, so that the rules of a variant stay for the player to check. */
    private boolean conflicts(int cell) {
        int value = value(cell);
        for (int other = 0; other < SudokuRules.CELLS; other++) {
            if (other != cell && value(other) == value
                    && (other / 9 == cell / 9 || other % 9 == cell % 9 || region(other) == region(cell))) return true;
        }
        return false;
    }

    @Override boolean key(int key) {
        if (key >= GLFW.GLFW_KEY_1 && key <= GLFW.GLFW_KEY_9) {
            window.play(selected, key - GLFW.GLFW_KEY_0);
        } else if (key >= GLFW.GLFW_KEY_KP_1 && key <= GLFW.GLFW_KEY_KP_9) {
            window.play(selected, key - GLFW.GLFW_KEY_KP_0);
        } else if (key == GLFW.GLFW_KEY_N) {
            window.play(selected, SudokuMachine.NOTES);
        } else if (key == GLFW.GLFW_KEY_BACKSPACE || key == GLFW.GLFW_KEY_DELETE) {
            // Entering the same digit again takes it out.
            if (selected >= 0 && values[selected] != 0) window.play(selected, values[selected]);
        } else {
            int dx = key == GLFW.GLFW_KEY_RIGHT ? 1 : key == GLFW.GLFW_KEY_LEFT ? -1 : 0;
            int dy = key == GLFW.GLFW_KEY_DOWN ? 1 : key == GLFW.GLFW_KEY_UP ? -1 : 0;
            if (dx == 0 && dy == 0) return false;
            window.play(selected < 0 ? SudokuRules.CELLS / 2 : Math.floorMod(selected / 9 + dy, 9) * 9 + Math.floorMod(selected % 9 + dx, 9),
                    SudokuMachine.SELECT);
        }
        return true;
    }
}
