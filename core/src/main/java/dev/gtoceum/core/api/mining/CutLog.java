// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.mining;

import java.util.BitSet;

/**
 * Only successful removals are logged. Backfill follows the exact cut in reverse order.
 * Save the bits rather than millions of world positions. No entry is consumed while
 * placement is waiting for a block, energy, permission or a loaded chunk.
 */
final class CutLog {
    private final BitSet cells;
    private int count;
    private int last;

    CutLog(long[] words) {
        cells = BitSet.valueOf(words);
        count = cells.cardinality();
        last = cells.length() - 1;
    }

    long[] words() {
        return cells.toLongArray();
    }

    void removed(int address) {
        if (!cells.get(address)) {
            cells.set(address);
            count++;
            last = Math.max(last, address);
        }
    }

    int remaining() {
        return count;
    }

    int next() {
        return last;
    }

    void placedOrOccupied() {
        cells.clear(last);
        count--;
        last = cells.previousSetBit(last - 1);
    }
}
