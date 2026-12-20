// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/common/machine/noenergy/game/sokoban/SokobanRules.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: New package, without GTOCore's comments. Plays our own 1000 levels.
package dev.gtoceum.core.common.machine.game;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

public final class SokobanRules {

    private SokobanRules() {}

    public static final int LEVEL_COUNT = 1000;
    public static final int CHAPTER_SIZE = 50;
    public static final int CHAPTERS_PER_MAJOR = 5;
    public static final int CHAPTER_COUNT = (LEVEL_COUNT + CHAPTER_SIZE - 1) / CHAPTER_SIZE;
    public static final int MAJOR_COUNT = CHAPTER_COUNT / CHAPTERS_PER_MAJOR;
    public static final int STARS_PER_CHAPTER = 50;
    public static final int STARS_PER_REWARD = 50;
    public static final int REWARD_COINS = 200;

    public static final int DIR_LEFT = 0;
    public static final int DIR_RIGHT = 1;
    public static final int DIR_UP = 2;
    public static final int DIR_DOWN = 3;

    public static final char WALL = '#';
    public static final char GOAL = '.';

    private static final String LEVEL_DATA = "/data/gtoceum_core/game/sokoban_levels.txt";

    private static final LevelData[] LEVELS = new LevelData[LEVEL_COUNT];

    static {
        load();
    }

    public record LevelData(int width, int height, int bestMoves, int bestPushes, char[] tiles, boolean[] inside,
                            int playerCell, int[] boxes, int goalCount) {}

    public static LevelData level(int index) {
        return LEVELS[Math.clamp(index, 0, LEVEL_COUNT - 1)];
    }

    public static int chapterOf(int level) {
        return Math.clamp(level, 0, LEVEL_COUNT - 1) / CHAPTER_SIZE;
    }

    public static int levelInChapter(int level) {
        return Math.clamp(level, 0, LEVEL_COUNT - 1) % CHAPTER_SIZE;
    }

    public static int majorOf(int level) {
        return chapterOf(level) / CHAPTERS_PER_MAJOR;
    }

    public static int chapterStart(int chapter) {
        return Math.max(0, chapter) * CHAPTER_SIZE;
    }

    public static int chapterLevels(int chapter) {
        return Math.clamp(LEVEL_COUNT - chapterStart(chapter), 0, CHAPTER_SIZE);
    }

    public static boolean chapterUnlocked(int totalStars, int chapter, int previousChapterLastStars) {
        if (chapter <= 0) return true;
        return totalStars >= chapter * STARS_PER_CHAPTER || previousChapterLastStars > 0;
    }

    public static boolean levelUnlocked(int level, int totalStars, int previousLevelStars,
                                        int previousChapterLastStars) {
        int chapter = chapterOf(level);
        return chapterUnlocked(totalStars, chapter, previousChapterLastStars) &&
                (levelInChapter(level) == 0 || previousLevelStars > 0);
    }

    public static int starsFor(int moves, int pushes, int bestMoves, int bestPushes) {
        if (moves <= bestMoves && pushes <= bestPushes) return 3;
        return moves <= allowed(bestMoves) && pushes <= allowed(bestPushes) ? 2 : 1;
    }

    private static int allowed(int reference) {
        return (reference * 5 + 3) / 4;
    }

    public static boolean wall(LevelData level, int cell) {
        return level.tiles()[cell] == WALL;
    }

    public static int boxAt(int[] boxes, int cell) {
        for (int index = 0; index < boxes.length; index++) {
            if (boxes[index] == cell) return index;
        }
        return -1;
    }

    public static int step(LevelData level, int playerCell, int[] boxes, int direction) {
        int width = level.width();
        int height = level.height();
        int x = playerCell % width;
        int y = playerCell / width;
        int dx = direction == DIR_LEFT ? -1 : direction == DIR_RIGHT ? 1 : 0;
        int dy = direction == DIR_UP ? -1 : direction == DIR_DOWN ? 1 : 0;
        int targetX = x + dx;
        int targetY = y + dy;
        if (targetX < 0 || targetY < 0 || targetX >= width || targetY >= height) return -1;
        int target = targetY * width + targetX;
        if (level.tiles()[target] == WALL) return -1;
        int box = boxAt(boxes, target);
        if (box >= 0) {
            int beyondX = targetX + dx;
            int beyondY = targetY + dy;
            if (beyondX < 0 || beyondY < 0 || beyondX >= width || beyondY >= height) return -1;
            int beyond = beyondY * width + beyondX;
            if (level.tiles()[beyond] == WALL || boxAt(boxes, beyond) >= 0) return -1;
            boxes[box] = beyond;
        }
        return target;
    }

    public static boolean pushesBox(LevelData level, int playerCell, int[] boxes, int direction) {
        int width = level.width();
        int x = playerCell % width;
        int y = playerCell / width;
        int dx = direction == DIR_LEFT ? -1 : direction == DIR_RIGHT ? 1 : 0;
        int dy = direction == DIR_UP ? -1 : direction == DIR_DOWN ? 1 : 0;
        int targetX = x + dx;
        int targetY = y + dy;
        if (targetX < 0 || targetY < 0 || targetX >= width || targetY >= level.height()) return false;
        int target = targetY * width + targetX;
        return level.tiles()[target] != WALL && boxAt(boxes, target) >= 0;
    }

    public static boolean isSolved(LevelData level, int[] boxes) {
        if (boxes.length != level.goalCount()) return false;
        char[] tiles = level.tiles();
        for (int cell : boxes) {
            if (tiles[cell] != GOAL) return false;
        }
        return true;
    }

    private static void load() {
        try (InputStream stream = SokobanRules.class.getResourceAsStream(LEVEL_DATA)) {
            if (stream == null) throw new IllegalStateException("Missing sokoban level data: " + LEVEL_DATA);
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                int index = 0;
                String text;
                while ((text = reader.readLine()) != null) {
                    if (text.isEmpty()) continue;
                    if (index >= LEVEL_COUNT) throw new IllegalStateException("Sokoban level data has too many levels");
                    LEVELS[index] = parse(text, index + 1);
                    index++;
                }
                if (index < LEVEL_COUNT) {
                    throw new IllegalStateException("Sokoban level data has only " + index + " levels");
                }
            }
        } catch (java.io.IOException e) {
            throw new IllegalStateException("Unable to read sokoban level data", e);
        }
    }

    private static LevelData parse(String text, int number) {
        int first = text.indexOf('|');
        int second = text.indexOf('|', first + 1);
        int third = text.indexOf('|', second + 1);
        int fourth = text.indexOf('|', third + 1);
        if (first < 0 || second < 0 || third < 0 || fourth < 0) {
            throw new IllegalStateException("Bad sokoban level " + number);
        }
        int bestMoves = Integer.parseInt(text.substring(0, first));
        int bestPushes = Integer.parseInt(text.substring(first + 1, second));
        int width = Integer.parseInt(text.substring(second + 1, third));
        int height = Integer.parseInt(text.substring(third + 1, fourth));
        String[] rows = text.substring(fourth + 1).split("/", -1);
        if (width <= 0 || height <= 0 || rows.length != height) {
            throw new IllegalStateException("Bad sokoban level size " + number);
        }

        char[] tiles = new char[width * height];
        int player = -1;
        int goalCount = 0;
        int[] boxes = new int[width * height];
        int boxCount = 0;
        for (int y = 0; y < height; y++) {
            String row = rows[y];
            for (int x = 0; x < width; x++) {
                int cell = y * width + x;
                if (x >= row.length()) {
                    tiles[cell] = WALL;
                    continue;
                }
                char symbol = row.charAt(x);
                switch (symbol) {
                    case '#' -> tiles[cell] = WALL;
                    case '.' -> {
                        tiles[cell] = GOAL;
                        goalCount++;
                    }
                    case '$' -> {
                        tiles[cell] = ' ';
                        boxes[boxCount++] = cell;
                    }
                    case '*' -> {
                        tiles[cell] = GOAL;
                        goalCount++;
                        boxes[boxCount++] = cell;
                    }
                    case '@' -> {
                        tiles[cell] = ' ';
                        player = cell;
                    }
                    case '+' -> {
                        tiles[cell] = GOAL;
                        goalCount++;
                        player = cell;
                    }
                    default -> tiles[cell] = ' ';
                }
            }
        }
        if (player < 0) throw new IllegalStateException("Sokoban level " + number + " has no player");

        boolean[] inside = floodInside(tiles, width, height, player, boxes, boxCount);
        return new LevelData(width, height, bestMoves, bestPushes, tiles, inside, player,
                java.util.Arrays.copyOf(boxes, boxCount), goalCount);
    }

    private static boolean[] floodInside(char[] tiles, int width, int height, int start, int[] boxes, int boxCount) {
        boolean[] inside = new boolean[width * height];
        int[] queue = new int[width * height];
        int tail = 0;
        tail = seed(tiles, inside, queue, tail, start);
        for (int index = 0; index < boxCount; index++) {
            tail = seed(tiles, inside, queue, tail, boxes[index]);
        }
        for (int cell = 0; cell < tiles.length; cell++) {
            if (tiles[cell] == GOAL) tail = seed(tiles, inside, queue, tail, cell);
        }
        int head = 0;
        while (head < tail) {
            int cell = queue[head++];
            int x = cell % width;
            int y = cell / width;
            if (x > 0) tail = visit(tiles, inside, queue, tail, cell - 1);
            if (x + 1 < width) tail = visit(tiles, inside, queue, tail, cell + 1);
            if (y > 0) tail = visit(tiles, inside, queue, tail, cell - width);
            if (y + 1 < height) tail = visit(tiles, inside, queue, tail, cell + width);
        }
        return inside;
    }

    private static int seed(char[] tiles, boolean[] inside, int[] queue, int tail, int cell) {
        if (cell < 0 || cell >= tiles.length || inside[cell] || tiles[cell] == WALL) return tail;
        inside[cell] = true;
        queue[tail] = cell;
        return tail + 1;
    }

    private static int visit(char[] tiles, boolean[] inside, int[] queue, int tail, int cell) {
        if (inside[cell] || tiles[cell] == WALL) return tail;
        inside[cell] = true;
        queue[tail] = cell;
        return tail + 1;
    }
}
