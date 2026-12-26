// SPDX-License-Identifier: MIT

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.IntStream;

/**
 * Makes the box pushing levels. Usage: java WarehouseLevels.java <output file> <levels>
 *
 * A warehouse is carved at random and filled with boxes on their goals. Pulling the boxes back as far as they go gives
 * the start, and a full search from there gives the shortest solution. A line is
 * {@code moves|pushes|width|height|rows}, with rows separated by {@code /} in the usual notation. The seed is fixed.
 */
public final class WarehouseLevels {
    static final int[] NONE = {};

    record Level(int moves, int pushes, int turns, int boxes, int width, int height, String rows) {
        /** Pushes that change the box or the direction are what makes a level hard. */
        int difficulty() { return 4 * turns + pushes + moves / 4 + 6 * boxes; }
        String line() { return moves + "|" + pushes + "|" + width + "|" + height + "|" + rows; }
    }

    final int width, height;
    final boolean[] floor;
    final int[] step;

    WarehouseLevels(int width, int height) {
        this.width = width;
        this.height = height;
        floor = new boolean[width * height];
        step = new int[] {-1, 1, -width, width};
    }

    static Level make(long seed) {
        var random = new SplittableRandom(seed);
        var room = new WarehouseLevels(7 + random.nextInt(4), 7 + random.nextInt(3));
        if (!room.carve(random)) return null;
        return room.solve(random, 2 + random.nextInt(3));
    }

    /** Joins a few small rooms with corridors, and keeps the result free of halls where boxes never get in the way. */
    boolean carve(SplittableRandom random) {
        int target = 20 + random.nextInt(14), open = 0;
        int x = 2 + random.nextInt(width - 4), y = 2 + random.nextInt(height - 4);
        for (int tries = 0; tries < 60 && open < target; tries++) {
            int w = 1 + random.nextInt(3), h = w == 1 ? 1 + random.nextInt(4) : 1 + random.nextInt(3);
            for (int dy = 0; dy < h; dy++) for (int dx = 0; dx < w; dx++) {
                int cx = Math.min(width - 2, x + dx), cy = Math.min(height - 2, y + dy);
                if (!floor[cy * width + cx]) {
                    floor[cy * width + cx] = true;
                    open++;
                }
            }
            int at;
            do at = random.nextInt(floor.length); while (!floor[at]);
            x = at % width;
            y = at / width;
            int direction = random.nextInt(4);
            x = Math.clamp(x + (direction == 0 ? -1 : direction == 1 ? 1 : 0), 1, width - 2);
            y = Math.clamp(y + (direction == 2 ? -1 : direction == 3 ? 1 : 0), 1, height - 2);
        }
        for (int top = 1; top < height - 1; top++) for (int left = 1; left < width - 1; left++) {
            if (hall(left, top, 4, 3) || hall(left, top, 3, 4)) return false;
        }
        return open >= 16;
    }

    boolean hall(int left, int top, int w, int h) {
        if (left + w >= width || top + h >= height) return false;
        for (int y = top; y < top + h; y++) for (int x = left; x < left + w; x++) if (!floor[y * width + x]) return false;
        return true;
    }

    Level solve(SplittableRandom random, int boxes) {
        var cells = IntStream.range(0, floor.length).filter(i -> floor[i]).toArray();
        if (cells.length > 34 || cells.length < boxes * 5) return null;
        var index = new int[floor.length];
        Arrays.fill(index, -1);
        for (int i = 0; i < cells.length; i++) index[cells[i]] = i;
        var next = new int[cells.length][4];
        for (int i = 0; i < cells.length; i++) for (int d = 0; d < 4; d++) next[i][d] = index[cells[i] + step[d]];

        long goals = 0;
        int anchor = random.nextInt(cells.length);
        for (int left = boxes; left > 0; ) {
            int cell = random.nextInt(3) == 0 ? random.nextInt(cells.length) : anchor;
            if ((goals >> cell & 1) == 0) {
                goals |= 1L << cell;
                left--;
            }
            int to = next[cell][random.nextInt(4)];
            anchor = to < 0 ? random.nextInt(cells.length) : to;
        }

        // Pull the boxes off the goals, breadth first by pulls. The last new position is the farthest one.
        var seen = new HashSet<Long>();
        var queue = new ArrayDeque<long[]>();
        for (int i = 0; i < cells.length; i++) {
            if ((goals >> i & 1) != 0) continue;
            long at = state(goals, reach(next, goals, i));
            if (seen.add(at)) queue.add(new long[] {goals, Long.numberOfTrailingZeros(reach(next, goals, i)), 0});
        }
        long start = goals;
        int player = -1;
        long deepest = 0;
        while (!queue.isEmpty()) {
            var at = queue.remove();
            long full = at[0], area = reach(next, full, (int) at[1]);
            if (at[2] > deepest && (full & goals) == 0) {
                deepest = at[2];
                start = full;
                player = (int) at[1];
            }
            if (seen.size() > 250_000) return null;
            for (int box = 0; box < cells.length; box++) {
                if ((full >> box & 1) == 0) continue;
                for (int d = 0; d < 4; d++) {
                    int side = next[box][d];
                    if (side < 0 || (area >> side & 1) == 0) continue;
                    int beyond = next[side][d];
                    if (beyond < 0 || (full >> beyond & 1) != 0) continue;
                    long moved = full & ~(1L << box) | 1L << side, reached = reach(next, moved, beyond);
                    if (seen.add(state(moved, reached)))
                        queue.add(new long[] {moved, Long.numberOfTrailingZeros(reached), at[2] + 1});
                }
            }
        }
        if (player < 0 || deepest < 6) return null;
        return shortest(cells, next, goals, start, player, boxes);
    }

    static long reach(int[][] next, long full, int from) {
        long area = 1L << from, edge = area;
        while (edge != 0) {
            int at = Long.numberOfTrailingZeros(edge);
            edge &= edge - 1;
            for (int to : next[at]) {
                if (to < 0 || ((area | full) >> to & 1) != 0) continue;
                area |= 1L << to;
                edge |= 1L << to;
            }
        }
        return area;
    }

    static long state(long full, long area) {
        return full * 64 + Long.numberOfTrailingZeros(area);
    }

    /** The fewest moves, and the fewest pushes among the solutions with so many moves. */
    Level shortest(int[] cells, int[][] next, long goals, long start, int player, int boxes) {
        var best = new HashMap<Long, int[]>(); // moves, pushes, turns, last direction and box
        var layer = new ArrayList<Long>();
        long first = start * 64 + player;
        best.put(first, new int[] {0, 0, 0, -1});
        layer.add(first);
        int[] solved = null;
        while (!layer.isEmpty() && solved == null) {
            if (best.size() > 900_000) return null;
            var after = new ArrayList<Long>();
            for (long at : layer) {
                var cost = best.get(at);
                long full = at >> 6;
                int from = (int) (at & 63);
                for (int d = 0; d < 4; d++) {
                    int to = next[from][d];
                    if (to < 0) continue;
                    long moved = full;
                    int pushes = cost[1], turns = cost[2], last = cost[3];
                    if ((full >> to & 1) != 0) {
                        int beyond = next[to][d];
                        if (beyond < 0 || (full >> beyond & 1) != 0) continue;
                        moved = full & ~(1L << to) | 1L << beyond;
                        pushes++;
                        if (last != to * 4 + d) turns++;
                        last = beyond * 4 + d;
                    }
                    long key = moved * 64 + to;
                    var old = best.get(key);
                    if (old == null) after.add(key);
                    else if (old[0] <= cost[0] || old[1] <= pushes) continue;
                    var value = new int[] {cost[0] + 1, pushes, turns, last};
                    best.put(key, value);
                }
            }
            for (long at : after) {
                if (at >> 6 != goals) continue;
                var cost = best.get(at);
                if (solved == null || cost[1] < solved[1]) solved = cost;
            }
            layer = after;
        }
        if (solved == null || solved[2] < 4) return null;

        // Trim the walls around the level.
        int left = width, right = 0, top = height, bottom = 0;
        for (int cell : cells) {
            left = Math.min(left, cell % width - 1);
            right = Math.max(right, cell % width + 1);
            top = Math.min(top, cell / width - 1);
            bottom = Math.max(bottom, cell / width + 1);
        }
        var index = new int[floor.length];
        Arrays.fill(index, -1);
        for (int i = 0; i < cells.length; i++) index[cells[i]] = i;
        var rows = new StringBuilder();
        for (int y = top; y <= bottom; y++) {
            if (y > top) rows.append('/');
            for (int x = left; x <= right; x++) {
                int i = index[y * width + x];
                if (i < 0) rows.append('#');
                else {
                    boolean goal = (goals >> i & 1) != 0;
                    rows.append((start >> i & 1) != 0 ? goal ? '*' : '$' : i == player ? goal ? '+' : '@' : goal ? '.' : ' ');
                }
            }
        }
        return new Level(solved[0], solved[1], solved[2], boxes, right - left + 1, bottom - top + 1, rows.toString());
    }

    public static void main(String[] args) throws Exception {
        int wanted = Integer.parseInt(args[1]);
        var found = new ConcurrentHashMap<String, Level>();
        // Make many more than needed, so that the picked ones spread evenly over the whole range of difficulty.
        for (long batch = 0; found.size() < wanted * 12 && batch < 400; batch++) {
            long from = batch * 4000;
            IntStream.range(0, 4000).parallel().mapToObj(i -> make(from + i)).filter(Objects::nonNull)
                    .forEach(level -> found.put(level.rows, level));
            if (batch % 5 == 0) System.out.println(batch + ": " + found.size());
        }
        var all = new ArrayList<>(found.values());
        all.sort(Comparator.comparingInt(Level::difficulty).thenComparing(Level::rows));
        var lines = new ArrayList<String>();
        for (int i = 0; i < wanted; i++) {
            // More of the hard ones: they are rare, and the easy ones are alike.
            double part = (double) i / wanted;
            lines.add(all.get((int) (all.size() * (1 - Math.pow(1 - part, 1.8)))).line());
        }
        Files.write(Path.of(args[0]), lines);
        System.out.println(lines.size() + " levels, from " + lines.getFirst() + " to " + lines.getLast());
    }
}
