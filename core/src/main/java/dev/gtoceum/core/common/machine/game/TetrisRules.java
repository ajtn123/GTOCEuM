// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/common/machine/noenergy/game/tetris/TetrisRules.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: New package, without GTOCore's comments.
package dev.gtoceum.core.common.machine.game;

import java.util.Arrays;

public final class TetrisRules {

    public static final int COLS = 10;
    public static final int ROWS = 20;
    public static final int CELLS = COLS * ROWS;

    public static final int NONE = -1;
    public static final int PIECE_COUNT = 7;
    public static final int ROTATION_COUNT = 4;

    public static final int PIECE_I = 0;
    public static final int PIECE_O = 1;
    public static final int PIECE_T = 2;
    public static final int PIECE_S = 3;
    public static final int PIECE_Z = 4;
    public static final int PIECE_J = 5;
    public static final int PIECE_L = 6;

    public static final int[] LINE_SCORES = { 0, 100, 300, 500, 800 };
    public static final int POINTS_PER_COIN = 200;

    private static final int[][] MASKS = {
            { 0x00F0, 0x4444, 0x0F00, 0x2222 },
            { 0x0066, 0x0066, 0x0066, 0x0066 },
            { 0x0072, 0x0262, 0x0270, 0x0232 },
            { 0x0036, 0x0462, 0x0360, 0x0231 },
            { 0x0063, 0x0264, 0x0630, 0x0132 },
            { 0x0071, 0x0226, 0x0470, 0x0322 },
            { 0x0074, 0x0622, 0x0170, 0x0223 } };

    private static final int[] NO_KICK = { 0, 0 };
    private static final int[][] JLSTZ_KICKS = new int[16][];
    private static final int[][] I_KICKS = new int[16][];

    static {
        JLSTZ_KICKS[0 * 4 + 1] = new int[] { 0, 0, -1, 0, -1, -1, 0, 2, -1, 2 };
        JLSTZ_KICKS[1 * 4 + 0] = new int[] { 0, 0, 1, 0, 1, 1, 0, -2, 1, -2 };
        JLSTZ_KICKS[1 * 4 + 2] = new int[] { 0, 0, 1, 0, 1, 1, 0, -2, 1, -2 };
        JLSTZ_KICKS[2 * 4 + 1] = new int[] { 0, 0, -1, 0, -1, -1, 0, 2, -1, 2 };
        JLSTZ_KICKS[2 * 4 + 3] = new int[] { 0, 0, 1, 0, 1, -1, 0, 2, 1, 2 };
        JLSTZ_KICKS[3 * 4 + 2] = new int[] { 0, 0, -1, 0, -1, 1, 0, -2, -1, -2 };
        JLSTZ_KICKS[3 * 4 + 0] = new int[] { 0, 0, -1, 0, -1, 1, 0, -2, -1, -2 };
        JLSTZ_KICKS[0 * 4 + 3] = new int[] { 0, 0, 1, 0, 1, -1, 0, 2, 1, 2 };

        I_KICKS[0 * 4 + 1] = new int[] { 0, 0, -2, 0, 1, 0, -2, 1, 1, -2 };
        I_KICKS[1 * 4 + 0] = new int[] { 0, 0, 2, 0, -1, 0, 2, -1, -1, 2 };
        I_KICKS[1 * 4 + 2] = new int[] { 0, 0, -1, 0, 2, 0, -1, -2, 2, 1 };
        I_KICKS[2 * 4 + 1] = new int[] { 0, 0, 1, 0, -2, 0, 1, 2, -2, -1 };
        I_KICKS[2 * 4 + 3] = new int[] { 0, 0, 2, 0, -1, 0, 2, -1, -1, 2 };
        I_KICKS[3 * 4 + 2] = new int[] { 0, 0, -2, 0, 1, 0, -2, 1, 1, -2 };
        I_KICKS[3 * 4 + 0] = new int[] { 0, 0, 1, 0, -2, 0, 1, 2, -2, -1 };
        I_KICKS[0 * 4 + 3] = new int[] { 0, 0, -1, 0, 2, 0, -1, -2, 2, 1 };
    }

    private TetrisRules() {}

    public static int mask(int piece, int rotation) {
        return MASKS[Math.clamp(piece, 0, PIECE_COUNT - 1)][rotation & 3];
    }

    public static boolean fits(int[] board, int piece, int rotation, int x, int y) {
        int mask = mask(piece, rotation);
        for (int bit = 0; bit < 16; bit++) {
            if ((mask & (1 << bit)) == 0) continue;
            int column = x + (bit & 3);
            int row = y + (bit >> 2);
            if (column < 0 || column >= COLS || row < 0 || row >= ROWS) return false;
            if (board[row * COLS + column] != 0) return false;
        }
        return true;
    }

    public static void place(int[] board, int piece, int rotation, int x, int y, int value) {
        int mask = mask(piece, rotation);
        for (int bit = 0; bit < 16; bit++) {
            if ((mask & (1 << bit)) == 0) continue;
            int column = x + (bit & 3);
            int row = y + (bit >> 2);
            if (column < 0 || column >= COLS || row < 0 || row >= ROWS) continue;
            board[row * COLS + column] = value;
        }
    }

    public static int dropDistance(int[] board, int piece, int rotation, int x, int y) {
        int distance = 0;
        while (fits(board, piece, rotation, x, y + distance + 1)) {
            distance++;
        }
        return distance;
    }

    public static int clearLines(int[] board) {
        int write = ROWS - 1;
        int cleared = 0;
        for (int row = ROWS - 1; row >= 0; row--) {
            int base = row * COLS;
            boolean full = true;
            for (int column = 0; column < COLS; column++) {
                if (board[base + column] == 0) {
                    full = false;
                    break;
                }
            }
            if (full) {
                cleared++;
                continue;
            }
            if (write != row) {
                System.arraycopy(board, base, board, write * COLS, COLS);
            }
            write--;
        }
        for (int row = write; row >= 0; row--) {
            Arrays.fill(board, row * COLS, row * COLS + COLS, 0);
        }
        return cleared;
    }

    public static int[] kicks(int piece, int from, int to) {
        if (piece == PIECE_O) return NO_KICK;
        int[][] table = piece == PIECE_I ? I_KICKS : JLSTZ_KICKS;
        int[] kicks = table[(from & 3) * 4 + (to & 3)];
        return kicks == null ? NO_KICK : kicks;
    }
}
