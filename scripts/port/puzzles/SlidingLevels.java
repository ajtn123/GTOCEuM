// SPDX-License-Identifier: MIT

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.IntStream;

/**
 * Makes the sliding block levels: the long car has to reach the right side of a 6×6 board.
 * Usage: java SlidingLevels.java <output file> <campaign levels> <challenge levels>
 *
 * Each level is the position of its board that is farthest from a solution, so it cannot be made harder by moving a
 * block. A line is {@code fewest moves|x,y,tTYPE;...}; one move slides one block any distance. The seed is fixed.
 */
public final class SlidingLevels {
    static final int SIZE = 6, ROW = 2;
    /** 1 is the car, 2 and 3 lie, 4 and 5 stand. */
    static final int[] LENGTH = {0, 2, 2, 3, 2, 3};

    record Level(int moves, int[] blocks, int[] types, int states) {
        String line() {
            var text = new StringBuilder().append(moves).append('|');
            for (int i = 0; i < types.length; i++) {
                if (i > 0) text.append(';');
                text.append(blocks[i] % SIZE).append(',').append(blocks[i] / SIZE).append(",t").append(types[i]);
            }
            return text.toString();
        }
    }

    static boolean lies(int type) { return type <= 3; }

    static long mask(int cell, int type) {
        long mask = 0;
        for (int i = 0; i < LENGTH[type]; i++) mask |= 1L << cell + (lies(type) ? i : i * SIZE);
        return mask;
    }

    /** A block only moves in its own line, so a board is one digit from 0 to 4 for each block. */
    static int key(int[] offsets) {
        int key = 0;
        for (int offset : offsets) key = key * 5 + offset;
        return key;
    }

    static Level make(long seed) {
        var random = new SplittableRandom(seed);
        int count = 8 + random.nextInt(6);
        var types = new int[count];
        var cells = new int[count];
        types[0] = 1;
        cells[0] = ROW * SIZE + random.nextInt(4);
        long used = mask(cells[0], 1);
        int placed = 1;
        for (int attempt = 0; attempt < 200 && placed < count; attempt++) {
            int type = switch (random.nextInt(10)) { case 0, 1, 2 -> 2; case 3 -> 3; case 4, 5, 6, 7 -> 4; default -> 5; };
            int line = random.nextInt(SIZE), offset = random.nextInt(SIZE - LENGTH[type] + 1);
            if (type <= 3 && line == ROW) continue; // It could never leave the car's way.
            int cell = lies(type) ? line * SIZE + offset : offset * SIZE + line;
            long mask = mask(cell, type);
            if ((used & mask) != 0) continue;
            used |= mask;
            types[placed] = type;
            cells[placed++] = cell;
        }
        if (placed < count || count > 13) return null;

        var lines = new int[count];
        var start = new int[count];
        for (int i = 0; i < count; i++) {
            lines[i] = lies(types[i]) ? cells[i] / SIZE : cells[i] % SIZE;
            start[i] = lies(types[i]) ? cells[i] % SIZE : cells[i] / SIZE;
        }
        // Everything that can be reached, then the distance of each position to the nearest solution.
        var ids = new HashMap<Integer, Integer>();
        var states = new ArrayList<int[]>();
        ids.put(key(start), 0);
        states.add(start);
        var edges = new ArrayList<int[]>();
        for (int at = 0; at < states.size(); at++) {
            if (states.size() > 60_000) return null;
            var state = states.get(at);
            long full = 0;
            for (int i = 0; i < count; i++) full |= mask(cell(types[i], lines[i], state[i]), types[i]);
            var out = new ArrayList<Integer>();
            for (int i = 0; i < count; i++) {
                long others = full & ~mask(cell(types[i], lines[i], state[i]), types[i]);
                for (int step = -1; step <= 1; step += 2) {
                    for (int to = state[i] + step; to >= 0 && to + LENGTH[types[i]] <= SIZE; to += step) {
                        if ((others & mask(cell(types[i], lines[i], to), types[i])) != 0) break;
                        var next = state.clone();
                        next[i] = to;
                        int id = ids.computeIfAbsent(key(next), k -> { states.add(next); return states.size() - 1; });
                        out.add(id);
                    }
                }
            }
            edges.add(out.stream().mapToInt(Integer::intValue).toArray());
        }
        var distance = new int[states.size()];
        Arrays.fill(distance, -1);
        var queue = new ArrayDeque<Integer>();
        for (int i = 0; i < distance.length; i++) {
            if (states.get(i)[0] == 4) {
                distance[i] = 0;
                queue.add(i);
            }
        }
        int best = -1;
        while (!queue.isEmpty()) {
            int at = queue.remove();
            best = at;
            for (int to : edges.get(at)) {
                if (distance[to] >= 0) continue;
                distance[to] = distance[at] + 1;
                queue.add(to);
            }
        }
        if (best < 0 || distance[best] < 3) return null;
        var hardest = states.get(best);
        var blocks = new int[count];
        for (int i = 0; i < count; i++) blocks[i] = cell(types[i], lines[i], hardest[i]);
        return new Level(distance[best], blocks, types, states.size());
    }

    static int cell(int type, int line, int offset) {
        return lies(type) ? line * SIZE + offset : offset * SIZE + line;
    }

    public static void main(String[] args) throws Exception {
        int campaign = Integer.parseInt(args[1]), challenge = Integer.parseInt(args[2]);
        // Keep only so many levels of each length, or most of them would take five moves.
        var byMoves = new ConcurrentHashMap<Integer, Map<String, Level>>();
        int quota = (campaign + challenge) / 24;
        long batch = 0;
        while (true) {
            long from = batch++ * 40_000;
            IntStream.range(0, 40_000).parallel().mapToObj(i -> make(from + i)).filter(Objects::nonNull)
                    .forEach(level -> byMoves.computeIfAbsent(level.moves, k -> new ConcurrentHashMap<>()).put(level.line(), level));
            int enough = byMoves.values().stream().mapToInt(levels -> Math.min(quota, levels.size())).sum();
            System.out.println(batch + ": " + enough + " of " + (campaign + challenge) + ", longest " + Collections.max(byMoves.keySet()));
            if (enough >= campaign + challenge || batch == 120) break;
        }
        var chosen = new ArrayList<Level>();
        for (var levels : byMoves.values()) {
            levels.values().stream().sorted(Comparator.comparingInt(Level::states).thenComparing(Level::line))
                    .skip(Math.max(0, levels.size() - quota) / 2).limit(quota).forEach(chosen::add);
        }
        chosen.sort(Comparator.comparingInt(Level::moves).thenComparingInt(Level::states).thenComparing(Level::line));
        // The challenge starts where a quarter of the campaign ends; both get harder from level to level.
        var first = new ArrayList<Level>();
        var second = new ArrayList<Level>();
        int total = Math.min(chosen.size(), campaign + challenge), easy = campaign / 4;
        for (int i = 0; i < total; i++) {
            boolean toCampaign = i < easy || second.size() >= challenge
                    || first.size() < campaign && (long) (first.size() - easy) * challenge <= (long) second.size() * (campaign - easy);
            (toCampaign ? first : second).add(chosen.get(chosen.size() - total + i));
        }
        first.addAll(second);
        Files.write(Path.of(args[0]), first.stream().map(Level::line).toList());
        System.out.println(first.size() + " levels, " + first.getFirst().moves + " to " + chosen.getLast().moves + " moves");
    }
}
