// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/common/machine/noenergy/game/klotski/KlotskiRules.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: New package, without GTOCore's comments. Plays our own levels.
package dev.gtoceum.core.common.machine.game;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public final class KlotskiRules {

    private KlotskiRules() {}

    public static final int BOARD_SIZE = 6;
    public static final int LEVEL_COUNT = 1000;
    public static final int CHAPTER_COUNT = 20;
    public static final int CHAPTER_SIZE = 50;

    public static final int TRAIN_TYPE = 1;
    public static final int TARGET_X = 4;
    public static final int TARGET_Y = 2;

    public static final int[] CHAPTER_UNLOCK_STARS = {
            0, 30, 60, 90, 120, 180, 240, 300, 360, 420,
            480, 540, 600, 660, 720, 780, 840, 900, 960, 1020
    };

    public static final int STARS_PER_REWARD = 50;
    public static final int CAMPAIGN_REWARD = 20;
    public static final int CHALLENGE_REWARD = 10;

    public static final int MODE_CAMPAIGN = 0;
    public static final int MODE_CHALLENGE = 1;

    private static final String LEVEL_DATA = "/data/gtoceum_core/game/klotski_levels.txt";

    private static final LevelData[] CAMPAIGN = new LevelData[LEVEL_COUNT];
    private static final LevelData[] CHALLENGE = new LevelData[LEVEL_COUNT];

    static {
        load();
    }

    public record Block(int x, int y, int type) {

        public int width() {
            return switch (type) {
                case 1, 2 -> 2;
                case 3 -> 3;
                default -> 1;
            };
        }

        public int height() {
            return switch (type) {
                case 4 -> 2;
                case 5 -> 3;
                default -> 1;
            };
        }

        public boolean horizontal() {
            return width() > height();
        }

        public boolean vertical() {
            return height() > width();
        }
    }

    public record LevelData(int minMoves, Block[] blocks) {

        public int[] initialPositions() {
            int[] positions = new int[blocks.length * 2];
            for (int index = 0; index < blocks.length; index++) {
                positions[index * 2] = blocks[index].x();
                positions[index * 2 + 1] = blocks[index].y();
            }
            return positions;
        }
    }

    public static LevelData level(int mode, int index) {
        LevelData[] levels = mode == MODE_CHALLENGE ? CHALLENGE : CAMPAIGN;
        return levels[Math.clamp(index, 0, LEVEL_COUNT - 1)];
    }

    public static int starsFor(int moves, int minMoves) {
        if (moves <= minMoves) return 3;
        return moves <= (minMoves * 5 + 3) / 4 ? 2 : 1;
    }

    public static boolean chapterUnlocked(int totalStars, int chapter) {
        int index = Math.clamp(chapter, 0, CHAPTER_COUNT - 1);
        return totalStars >= CHAPTER_UNLOCK_STARS[index];
    }

    public static boolean isSolved(LevelData level, int[] positions) {
        for (int index = 0; index < level.blocks().length; index++) {
            if (level.blocks()[index].type() != TRAIN_TYPE) continue;
            return positions[index * 2] == TARGET_X && positions[index * 2 + 1] == TARGET_Y;
        }
        return false;
    }

    public static boolean canSlide(LevelData level, int[] positions, int index, int targetX, int targetY) {
        if (index < 0 || index >= level.blocks().length || positions.length != level.blocks().length * 2) return false;
        Block block = level.blocks()[index];
        int x = positions[index * 2];
        int y = positions[index * 2 + 1];
        if (targetX == x && targetY == y) return true;
        if (block.horizontal() && targetY != y) return false;
        if (block.vertical() && targetX != x) return false;
        if (targetX < 0 || targetY < 0 ||
                targetX + block.width() > BOARD_SIZE || targetY + block.height() > BOARD_SIZE) {
            return false;
        }
        int stepX = Integer.signum(targetX - x);
        int stepY = Integer.signum(targetY - y);
        int steps = Math.max(Math.abs(targetX - x), Math.abs(targetY - y));
        for (int step = 1; step <= steps; step++) {
            int nextX = x + stepX * step;
            int nextY = y + stepY * step;
            if (!isFree(level, positions, index, nextX, nextY, block.width(), block.height())) return false;
        }
        return true;
    }

    private static boolean isFree(LevelData level, int[] positions, int moving, int x, int y, int width, int height) {
        for (int index = 0; index < level.blocks().length; index++) {
            if (index == moving) continue;
            Block other = level.blocks()[index];
            int otherX = positions[index * 2];
            int otherY = positions[index * 2 + 1];
            if (x < otherX + other.width() && x + width > otherX &&
                    y < otherY + other.height() && y + height > otherY) {
                return false;
            }
        }
        return true;
    }

    private static void load() {
        try (InputStream stream = KlotskiRules.class.getResourceAsStream(LEVEL_DATA)) {
            if (stream == null) throw new IllegalStateException("Missing klotski level data: " + LEVEL_DATA);
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                int line = 0;
                String text;
                while ((text = reader.readLine()) != null) {
                    if (text.isBlank()) continue;
                    int separator = text.indexOf('|');
                    if (separator < 0) throw new IllegalStateException("Bad klotski level line " + (line + 1));
                    int minMoves = Integer.parseInt(text.substring(0, separator).trim());
                    List<Block> blocks = new ArrayList<>();
                    for (String block : text.substring(separator + 1).split(";")) {
                        if (block.isBlank()) continue;
                        String[] parts = block.split(",");
                        if (parts.length < 3) throw new IllegalStateException("Bad klotski block in line " + (line + 1));
                        String type = parts[2].trim();
                        if (type.startsWith("t") || type.startsWith("T")) type = type.substring(1);
                        blocks.add(new Block(Integer.parseInt(parts[0].trim()), Integer.parseInt(parts[1].trim()),
                                Integer.parseInt(type)));
                    }
                    LevelData data = new LevelData(minMoves, blocks.toArray(Block[]::new));
                    if (line < LEVEL_COUNT) {
                        CAMPAIGN[line] = data;
                    } else if (line < LEVEL_COUNT * 2) {
                        CHALLENGE[line - LEVEL_COUNT] = data;
                    } else {
                        break;
                    }
                    line++;
                }
                if (line < LEVEL_COUNT * 2) {
                    throw new IllegalStateException("Klotski level data has only " + line + " levels");
                }
            }
        } catch (java.io.IOException e) {
            throw new IllegalStateException("Unable to read klotski level data", e);
        }
    }
}
