// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.mining;

/** Shared by every dimension on one server, including remote rigs and surveys. */
final class MineBudget {
    static final int READS = 16_384;
    static final int WRITES = 128;
    static final int LOADS = 2;
    private int tick;
    private int reads;
    private int writes;
    private int loads;
    private int heads;
    private int lastHeads;
    private int faceReads;
    private int faceWrites;

    MineBudget() {
        reset(0);
    }

    MineBudget at(int now) {
        if (tick != now) reset(now);
        return this;
    }

    private void reset(int now) {
        tick = now;
        lastHeads = Math.max(1, heads);
        heads = 0;
        reads = faceReads = READS;
        writes = faceWrites = WRITES;
        loads = LOADS;
    }

    /** Split capacity using the last tick's demand. Rotate the remainder even at over 128 faces. */
    void beginFace() {
        int rank = Math.floorMod(heads++ + tick, lastHeads);
        faceReads = share(READS, rank);
        faceWrites = share(WRITES, rank);
    }

    private int share(int total, int rank) {
        return total / lastHeads + (rank < total % lastHeads ? 1 : 0);
    }

    boolean canRead() {
        return reads > 0 && faceReads > 0;
    }

    boolean read() {
        if (!canRead()) return false;
        faceReads--;
        reads--;
        return true;
    }

    boolean canWrite() {
        return writes > 0 && faceWrites > 0;
    }

    void wrote() {
        faceWrites--;
        writes--;
    }

    boolean requestLoad() {
        if (loads == 0) return false;
        loads--;
        return true;
    }
}
