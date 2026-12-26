// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.mining;

import java.util.BitSet;

/** Run directly with a small heap, or from the quarry integration GameTest. */
public final class MiningPlanChecks {
    private MiningPlanChecks() {}

    public static void main(String[] args) {
        for (int r : new int[]{1, 2, 3, 4, 7, 8, 15, 16, 23, 32, 63, 128}) {
            for (int depth : new int[]{1, 4, MinePlan.pitDepth(r)}) {
                geometry(new MinePlan(-15, 90, -17, r, depth, MinePlan.Method.PIT));
            }
        }
        guideExample();
        backfill();
        shaft(MinePlan.Method.SHAFT);
        shaft(MinePlan.Method.RAISE);
        quotas();
        budget();
        System.out.println("Mining plan checks passed");
    }

    private static void geometry(MinePlan plan) {
        int count = 0;
        int last = -1;
        int rows = 0;
        for (int i = 0; i < plan.end(); i = plan.next(i)) {
            require(i > last, "Non-monotone cut");
            int layer = plan.y() - plan.yAt(i);
            int r = plan.radius() - 2 * (layer / 4);
            require(Math.abs(plan.xAt(i) - plan.x()) <= r && Math.abs(plan.zAt(i) - plan.z()) <= r, "Ledge cut");
            if (last >= 0) {
                int delta = Math.abs(plan.xAt(i) - plan.xAt(last)) + Math.abs(plan.zAt(i) - plan.zAt(last));
                int expected = plan.layer(last) == layer ? 1 : layer % MinePlan.BENCH == 0 ? 2 * MinePlan.SETBACK : 0;
                require(delta == expected, "Pit's head jumped across a row");
            }
            last = i;
            count++;
        }
        for (int i = 0; i < plan.end();) {
            int next = plan.afterChunkRow(i);
            require(next > i && next <= plan.end(), "Invalid chunk skip");
            int first = i;
            do {
                require((plan.xAt(i) >> 4) == (plan.xAt(first) >> 4) && plan.zAt(i) == plan.zAt(first) &&
                        plan.layer(i) == plan.layer(first), "Palette skip crossed chunk or row boundary");
                i = plan.next(i);
                rows++;
            } while (i < next);
            require(i == next, "Skipped onto ledge");
        }
        int expected = 0;
        for (int layer = 0; layer < plan.depth(); layer++) {
            int width = plan.radius() * 2 + 1 - 4 * (layer / 4);
            expected += width * width;
        }
        require(rows == count && count == plan.volume() && count == expected, "Area mismatch");
    }

    private static void guideExample() {
        var plan = new MinePlan(0, 64, 0, 8, 12, MinePlan.Method.PIT);
        require(plan.volume() == 2156, "Three benches of widths 17, 13 and 9");
        var work = new Excavation(plan, new long[0]);
        work.restore = true;
        work.start();
        int visited = 0;
        while (work.phase == Excavation.Phase.DIG) {
            work.opened(work.address(), ++visited % 350 != 0, false);
        }
        require(visited == 2156 && work.cuts.remaining() == 2150, "Skip six natural cavities");
        while (work.busy()) work.restored(work.cuts.remaining() > 2);
        require(work.filled == 2148 && work.occupied == 2, "Leave two player blocks intact");
    }

    private static void backfill() {
        var plan = new MinePlan(0, 60, -4, 12, 16, MinePlan.Method.PIT);
        var work = new Excavation(plan, new long[0]);
        require(!work.busy() && !work.backfill() && work.start(), "Must opt in before cutting");
        var taken = new BitSet();
        while (work.cursor < plan.end() / 2) {
            int index = work.address();
            boolean rock = index % 7 != 0;
            if (rock) taken.set(index);
            work.opened(index, rock, false);
        }
        require(work.cuts.remaining() == taken.cardinality(), "Count caves as open, never as cut");
        var reloaded = new Excavation(plan, work.cuts.words());
        require(reloaded.backfill(), "Can backfill a partial cut");
        int previous = Integer.MAX_VALUE;
        int used = 0;
        while (reloaded.busy()) {
            int address = reloaded.address();
            require(address < previous && taken.get(address), "Filled an uncut cell");
            require(address == reloaded.address(), "No supply must leave the cursor unchanged");
            boolean free = address % 5 != 0;
            if (free) used++;
            reloaded.restored(free);
            taken.clear(address);
            previous = address;
        }
        require(taken.isEmpty() && reloaded.filled == used && reloaded.occupied > 0, "Wrong filler debit");
        require(reloaded.phase == Excavation.Phase.RESTORED && reloaded.cuts.words().length == 0, "Fill not complete");
        require(!reloaded.start() && !reloaded.backfill(), "Restored pit replayed");
    }

    private static void shaft(MinePlan.Method method) {
        var plan = new MinePlan(15, 40, -33, 8, 6, method);
        var work = new Excavation(plan, new long[0]);
        work.start();
        int previous = -1;
        int ores = 0;
        var assay = new Assay();
        while (work.busy()) {
            if (work.seeking()) {
                boolean found = work.cursor % 83 == 11;
                if (found) assay.record(plan, work.cursor, "test");
                work.scanned(found, false);
                if (found && work.target % 2 == 0) work.lostTarget();
                continue;
            }
            int index = work.address();
            if (work.head < 0) {
                require(plan.xAt(index) == plan.x() && plan.zAt(index) == plan.z(), "Missing main shaft");
            } else {
                require(Math.abs(plan.xAt(index) - plan.xAt(previous)) +
                        Math.abs(plan.zAt(index) - plan.zAt(previous)) <= 1, "Unconnected gallery");
            }
            boolean hit = work.target == index;
            if (hit) ores++;
            work.opened(index, true, hit);
            previous = index;
        }
        require(ores > 0 && ores == work.ore && work.mined > ores && work.cuts.remaining() == 0, "Shaft yields");
        int total = 0;
        for (int count : assay.slice(-1)) total += count;
        require(total == assay.ore && total > ores, "Survey is a snapshot, drops use live blocks");
    }

    private static void quotas() {
        var plan = new MinePlan(0, 0, 0, 5, 6, MinePlan.Method.PIT);
        var work = new Excavation(plan, new long[0]);
        work.quota = 2;
        work.restore = true;
        work.start();
        work.opened(0, true, true);
        work.opened(1, true, false);
        require(work.busy(), "Spoil counted towards ore quota");
        work.opened(2, true, true);
        require(work.paused && !work.busy(), "Quota exceeded");
        work.paused = false;
        work.quota = 0;
        while (work.phase == Excavation.Phase.DIG) work.opened(work.address(), true, false);
        require(work.phase == Excavation.Phase.BACKFILL && work.cuts.remaining() == plan.volume(), "Auto backfill");
    }

    private static void budget() {
        var budget = new MineBudget();
        for (int i = 0; i < MineBudget.READS; i++) require(budget.at(1).read(), "Early throttle");
        require(!budget.at(1).read(), "Scan overrun");
        for (int i = 0; i < MineBudget.WRITES; i++) budget.wrote();
        require(!budget.at(1).canWrite() && budget.at(2).canWrite() && budget.read(), "Budget reset");
        for (int i = 0; i < MineBudget.LOADS; i++) require(budget.requestLoad(), "Ticket budget");
        require(!budget.requestLoad(), "Unbounded tickets");
        int[] visits = new int[193];
        for (int tick = 3; tick <= 196; tick++) {
            int edits = 0;
            for (int i = 0; i < visits.length; i++) {
                budget.at(tick).beginFace();
                while (budget.canWrite()) {
                    budget.wrote();
                    edits++;
                    if (tick != 3) visits[i]++;
                }
            }
            require(edits == MineBudget.WRITES, "Unshared capacity or cap exceeded");
        }
        for (int n : visits) require(n == MineBudget.WRITES, "Starved controller");
    }

    private static void require(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }
}
