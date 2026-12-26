// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.mining;

/**
 * Deterministic work cursor, independent of chunk availability and machine speed.
 * Lookups never advance a cut. Only a verified edit or an already open cell does.
 */
final class Excavation {
    enum Phase { READY, SURVEY, DIG, BACKFILL, EXHAUSTED, RESTORED }

    final MinePlan plan;
    final CutLog cuts;
    int cursor;
    int head = -1;
    int target = -1;
    int mined;
    int ore;
    int filled;
    int occupied;
    int quota;
    boolean restore;
    boolean paused;
    Phase phase = Phase.READY;

    Excavation(MinePlan plan, long[] cuts) {
        this.plan = plan;
        this.cuts = new CutLog(cuts);
    }

    boolean pit() {
        return plan.method() == MinePlan.Method.PIT;
    }

    boolean busy() {
        return !paused && (phase == Phase.DIG || phase == Phase.BACKFILL || phase == Phase.SURVEY);
    }

    boolean start() {
        if (phase != Phase.READY) return false;
        phase = Phase.DIG;
        paused = false;
        return true;
    }

    boolean backfill() {
        if (!pit() || cuts.remaining() == 0 || phase == Phase.BACKFILL) return false;
        phase = Phase.BACKFILL;
        paused = false;
        return true;
    }

    /** Shafts first sink the access column, then search the current horizon for a real ore. */
    boolean seeking() {
        return phase == Phase.DIG && !pit() && head >= 0 && target < 0;
    }

    void scanned(boolean found, boolean emptyChunkRow) {
        if (found) {
            target = cursor;
        } else {
            advanceScan(emptyChunkRow);
        }
    }

    private void advanceScan(boolean emptyChunkRow) {
        int layer = plan.layer(cursor);
        cursor = emptyChunkRow ? plan.afterChunkRow(cursor) : plan.next(cursor);
        if (cursor == plan.end()) {
            phase = Phase.EXHAUSTED;
            if (restore) backfill();
        } else if (layer != plan.layer(cursor)) {
            head = -1;
        }
    }

    /** Address of the next physical work cell, valid when not seeking. */
    int address() {
        if (phase == Phase.BACKFILL) return cuts.next();
        if (pit()) return cursor;
        return head < 0 ? plan.centre(plan.layer(cursor)) : target < 0 ? head : plan.step(head, target);
    }

    /** A target vanished between discovery and arrival. Neither mint a drop nor cut towards it. */
    void lostTarget() {
        target = -1;
        advanceScan(false);
    }

    void opened(int address, boolean removed, boolean oreBlock) {
        if (removed) {
            mined++;
            if (oreBlock) ore++;
            if (pit()) cuts.removed(address);
        }
        if (pit()) {
            advanceScan(false);
        } else {
            head = address;
            if (head == target) {
                target = -1;
                advanceScan(false);
            }
        }
        if (removed && phase == Phase.DIG && quota > 0 && ore >= quota) paused = true;
    }

    void restored(boolean placed) {
        if (placed) filled++;
        else occupied++;
        cuts.placedOrOccupied();
        if (cuts.remaining() == 0) phase = Phase.RESTORED;
    }
}
