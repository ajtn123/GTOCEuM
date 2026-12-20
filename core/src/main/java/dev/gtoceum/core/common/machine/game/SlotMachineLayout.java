// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/common/machine/noenergy/game/slotMachine/SlotMachineLayout.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: New package, without GTOCore's comments.
package dev.gtoceum.core.common.machine.game;

public enum SlotMachineLayout {

    CLASSIC(0, 3, 3, 20,
            Payline.TOP, Payline.MIDDLE, Payline.BOTTOM, Payline.DIAGONAL_DOWN, Payline.DIAGONAL_UP),
    WIDE(1, 5, 3, 20,
            Payline.WIDE_MIDDLE, Payline.WIDE_TOP, Payline.WIDE_BOTTOM, Payline.WIDE_V, Payline.WIDE_LAMBDA,
            Payline.WIDE_TOP_NOTCH, Payline.WIDE_BOTTOM_NOTCH, Payline.WIDE_TOP_EDGES, Payline.WIDE_BOTTOM_EDGES);

    private static final SlotMachineLayout[] VALUES = values();
    static final int MAX_REEL_COUNT;

    static {
        int max = 0;
        for (SlotMachineLayout layout : VALUES) {
            max = Math.max(max, layout.reelCount);
        }
        MAX_REEL_COUNT = max;
    }

    private final int id;
    private final int reelCount;
    private final int visibleRows;
    private final int spinTicks;
    private final Payline[] paylines;

    SlotMachineLayout(int id, int reelCount, int visibleRows, int spinTicks, Payline... paylines) {
        this.id = id;
        this.reelCount = reelCount;
        this.visibleRows = visibleRows;
        this.spinTicks = spinTicks;
        this.paylines = paylines;
    }

    public int id() {
        return id;
    }

    public int reelCount() {
        return reelCount;
    }

    public int visibleRows() {
        return visibleRows;
    }

    public int spinTicks() {
        return spinTicks;
    }

    Payline[] paylines() {
        return paylines;
    }

    int symbolCount() {
        return reelCount * visibleRows;
    }

    public int paylineCount() {
        return paylines.length;
    }

    int symbolIndex(int reel, int row) {
        if (reel < 0 || reel >= reelCount) throw new IndexOutOfBoundsException(reel);
        if (row < 0 || row >= visibleRows) throw new IndexOutOfBoundsException(row);
        return row * reelCount + reel;
    }

    static SlotMachineLayout byId(int id) {
        return id < 0 || id >= VALUES.length ? CLASSIC : VALUES[id];
    }

    enum Payline {

        TOP(0, 0, 0, 0),
        MIDDLE(1, 1, 1, 1),
        BOTTOM(2, 2, 2, 2),
        DIAGONAL_DOWN(3, 0, 1, 2),
        DIAGONAL_UP(4, 2, 1, 0),
        WIDE_MIDDLE(5, 1, 1, 1, 1, 1),
        WIDE_TOP(6, 0, 0, 0, 0, 0),
        WIDE_BOTTOM(7, 2, 2, 2, 2, 2),
        WIDE_V(8, 0, 1, 2, 1, 0),
        WIDE_LAMBDA(9, 2, 1, 0, 1, 2),
        WIDE_TOP_NOTCH(10, 0, 0, 1, 0, 0),
        WIDE_BOTTOM_NOTCH(11, 2, 2, 1, 2, 2),
        WIDE_TOP_EDGES(12, 1, 0, 0, 0, 1),
        WIDE_BOTTOM_EDGES(13, 1, 2, 2, 2, 1);

        private static final Payline[] VALUES = values();

        private final int id;
        private final int[] rows;

        Payline(int id, int... rows) {
            this.id = id;
            this.rows = rows;
        }

        int id() {
            return id;
        }

        int rowCount() {
            return rows.length;
        }

        int row(int reel) {
            return rows[reel];
        }

        static Payline byId(int id) {
            return id < 0 || id >= VALUES.length ? MIDDLE : VALUES[id];
        }
    }
}
