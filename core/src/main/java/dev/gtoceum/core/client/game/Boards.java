// SPDX-License-Identifier: MIT
package dev.gtoceum.core.client.game;

import com.gregtechceu.gtceu.api.GTValues;
import dev.gtoceum.core.common.machine.game.Game2048Machine;
import dev.gtoceum.core.common.machine.game.Game2048Rules;
import dev.gtoceum.core.common.machine.game.Game24Machine;
import dev.gtoceum.core.common.machine.game.Game24Rules;
import dev.gtoceum.core.common.machine.game.GameMachine;
import dev.gtoceum.core.common.machine.game.JustGet10Rules;
import dev.gtoceum.core.common.machine.game.KlotskiRules;
import dev.gtoceum.core.common.machine.game.SlideyRules;
import dev.gtoceum.core.common.machine.game.SlotMachine;
import dev.gtoceum.core.common.machine.game.SlotSymbol;
import dev.gtoceum.core.common.machine.game.SokobanMachine;
import dev.gtoceum.core.common.machine.game.SokobanRules;
import dev.gtoceum.core.common.machine.game.TetrisMachine;
import dev.gtoceum.core.common.machine.game.TetrisRules;
import net.minecraft.client.Minecraft;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/** The boards of all games but Sudoku. */
final class Boards {
    private Boards() {}

    private static final int WELL = 0xFF50505C, EMPTY = 0xFF62626F;
    private static final int[] COLORS = {0xFF4FA3D9, 0xFFE0B23C, 0xFFB565C9, 0xFF5CB85C, 0xFFD9534F, 0xFF5468C4, 0xFFE08A3C};
    private static final int NO_KEY = -1;

    private static Component plain(Object value) { return Component.literal(String.valueOf(value)); }

    private static Component over() { return GameMachine.text("over"); }

    private static Component solved() { return GameMachine.text("solved"); }

    /** Black or white, whichever can be read on the color. */
    private static int ink(int color) {
        int light = (color >> 16 & 255) * 3 + (color >> 8 & 255) * 6 + (color & 255);
        return light > 1400 ? 0xFF202028 : 0xFFFFFFFF;
    }

    /** Arrow keys and WASD as {@link SokobanRules} directions: left, right, up and down. */
    private static int direction(int key) {
        return switch (key) {
            case GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_A -> SokobanRules.DIR_LEFT;
            case GLFW.GLFW_KEY_RIGHT, GLFW.GLFW_KEY_D -> SokobanRules.DIR_RIGHT;
            case GLFW.GLFW_KEY_UP, GLFW.GLFW_KEY_W -> SokobanRules.DIR_UP;
            case GLFW.GLFW_KEY_DOWN, GLFW.GLFW_KEY_S -> SokobanRules.DIR_DOWN;
            default -> NO_KEY;
        };
    }

    /** A tile in the color of its voltage tier. */
    private static void tier(Canvas canvas, int index, int left, int top, int size, boolean light) {
        int color = 0xFF000000 | GTValues.VC[Math.min(index, GTValues.VC.length - 1)];
        canvas.tile(left, top, size, size, color);
        if (light) canvas.frame(left, top, size, size, 0xFFFFFFFF);
        canvas.centered(Component.literal(Game2048Machine.tier(index)), left, top, size, size, 1.5F, ink(color));
    }

    static final class Slots extends BoardView {
        private int reels = 3;
        private int[] cells = {};
        private boolean spinning;

        @Override void read(RegistryFriendlyByteBuf buf) {
            reels = buf.readVarInt();
            cells = buf.readVarIntArray();
            spinning = buf.readBoolean();
        }

        @Override void draw(Canvas canvas) {
            canvas.well(0, 0, SIZE, SIZE, 0xFF7A2430);
            int rows = Math.max(1, cells.length / reels), size = Math.min((SIZE - 12) / reels, (SIZE - 12) / rows);
            int left = (SIZE - reels * size) / 2, top = (SIZE - rows * size) / 2, icon = Math.min(32, size - 6);
            var level = Minecraft.getInstance().level;
            long time = level == null ? 0 : level.getGameTime();
            for (int i = 0; i < cells.length; i++) {
                int x = left + i % reels * size, y = top + i / reels * size;
                boolean win = !spinning && (cells[i] & SlotMachine.WINNING) != 0;
                canvas.well(x + 1, y + 1, size - 2, size - 2, win && time / 5 % 2 == 0 ? 0xFFFFE08A : 0xFFE9E4D4);
                int id = spinning ? (int) ((time * 5 + i * 7L + i % reels * time) % SlotSymbol.values().length)
                        : cells[i] & SlotMachine.WINNING - 1;
                var symbol = SlotSymbol.byId(id);
                canvas.item(SlotSymbol.symbolItem(symbol), x + (size - icon) / 2, y + (size - icon) / 2, icon);
                if (!spinning && canvas.over(x, y, size, size)) {
                    canvas.tooltip(List.of(SlotSymbol.symbolName(symbol)));
                }
            }
        }
    }

    static final class Merge extends BoardView {
        private int[] cells = {};
        private boolean over;

        @Override void read(RegistryFriendlyByteBuf buf) {
            cells = buf.readVarIntArray();
            over = buf.readBoolean();
        }

        @Override void draw(Canvas canvas) {
            canvas.well(0, 0, SIZE, SIZE, WELL);
            int side = (int) Math.sqrt(cells.length), size = SIZE / Math.max(1, side);
            for (int i = 0; i < cells.length; i++) {
                int x = i % side * size + 2, y = i / side * size + 2;
                if (cells[i] <= 0) canvas.rect(x, y, size - 4, size - 4, EMPTY);
                else tier(canvas, Integer.numberOfTrailingZeros(cells[i]) - 1, x, y, size - 4, false);
            }
            if (over) canvas.banner(over(), SIZE, SIZE);
        }

        @Override boolean key(int key) {
            var direction = switch (direction(key)) {
                case SokobanRules.DIR_LEFT -> Game2048Rules.Direction.LEFT;
                case SokobanRules.DIR_RIGHT -> Game2048Rules.Direction.RIGHT;
                case SokobanRules.DIR_UP -> Game2048Rules.Direction.UP;
                case SokobanRules.DIR_DOWN -> Game2048Rules.Direction.DOWN;
                default -> null;
            };
            if (direction == null) return false;
            window.play(direction.ordinal());
            return true;
        }
    }

    static final class Groups extends BoardView {
        private int[] cells = {};
        private int selected;
        private boolean over;

        @Override void read(RegistryFriendlyByteBuf buf) {
            cells = buf.readVarIntArray();
            selected = buf.readVarInt();
            over = buf.readBoolean();
        }

        @Override void draw(Canvas canvas) {
            canvas.well(0, 0, SIZE, SIZE, WELL);
            int size = SIZE / JustGet10Rules.SIZE;
            for (int i = 0; i < cells.length; i++) {
                int x = i % JustGet10Rules.SIZE * size + 2, y = i / JustGet10Rules.SIZE * size + 2;
                if (cells[i] >= JustGet10Rules.VALUE_MIN) tier(canvas, cells[i] - 1, x, y, size - 3, (selected >> i & 1) != 0);
                if (!over && canvas.clicked(x, y, size - 3, size - 3)) window.play(i);
            }
            if (over) canvas.banner(over(), SIZE, SIZE);
        }
    }

    static final class Cards extends BoardView {
        private static final int[] OPERATORS = {Game24Rules.ADD, Game24Rules.SUB, Game24Rules.MUL, Game24Rules.DIV,
                Game24Rules.LEFT, Game24Rules.RIGHT};
        private int[] numbers = {}, tokens = {};
        private int result;
        private String hint = "";

        @Override void read(RegistryFriendlyByteBuf buf) {
            numbers = buf.readVarIntArray();
            tokens = buf.readVarIntArray();
            result = buf.readVarInt();
            hint = buf.readUtf();
        }

        private static String card(int value) {
            return switch (value) {
                case 1 -> "A";
                case 11 -> "J";
                case 12 -> "Q";
                case 13 -> "K";
                default -> String.valueOf(value);
            };
        }

        @Override void draw(Canvas canvas) {
            canvas.well(0, 0, SIZE, SIZE, 0xFF2F6B4A);
            boolean open = result != Game24Machine.SOLVED;
            int width = SIZE / Game24Rules.NUMBER_COUNT;
            for (int i = 0; i < numbers.length; i++) {
                boolean used = false;
                for (int token : tokens) used |= token == i;
                int x = i * width + 4;
                canvas.tile(x, 6, width - 8, 48, used ? 0xFF8FA598 : 0xFFF6F1E4);
                canvas.centered(plain(card(numbers[i])), x, 6, width - 8, 40, 2, i % 2 == 0 ? 0xFFB03030 : 0xFF26262C);
                if (numbers[i] == 1 || numbers[i] > 10) canvas.centered(plain(numbers[i]), x, 42, width - 8, 10, 0.8F, 0xFF77777F);
                if (!used && open && canvas.clicked(x, 6, width - 8, 48)) window.play(i);
            }
            var text = new StringBuilder();
            for (int token : tokens) {
                text.append(Game24Rules.isNumberToken(token) ? String.valueOf(numbers[token]) : Game24Rules.tokenText(token)).append(' ');
            }
            canvas.well(4, 60, SIZE - 8, 22, 0xFFF4F4F8);
            canvas.centered(plain(text.toString().trim()), 4, 60, SIZE - 8, 22, 1.5F, Canvas.INK);
            int each = (SIZE - 8) / OPERATORS.length;
            for (int i = 0; i < OPERATORS.length; i++) {
                if (canvas.button(4 + i * each, 88, each - 2, 20, plain(Game24Rules.tokenText(OPERATORS[i])), open, false)) {
                    window.play(OPERATORS[i]);
                }
            }
            each = (SIZE - 8) / 3;
            boolean some = open && tokens.length > 0;
            if (canvas.button(4, 114, each - 2, 18, GameMachine.text("game_24.undo"), some, false)) window.play(Game24Machine.UNDO);
            if (canvas.button(4 + each, 114, each - 2, 18, GameMachine.text("game_24.clear"), some, false)) window.play(Game24Machine.CLEAR);
            if (canvas.button(4 + 2 * each, 114, each - 2, 18, plain("= 24"), some, false)) window.play(Game24Machine.SUBMIT);
            var line = result == Game24Machine.SOLVED ? solved() : result == Game24Machine.WRONG ? GameMachine.text("game_24.wrong")
                    : hint.isEmpty() ? GameMachine.text("game_24.goal") : plain(hint);
            canvas.centered(line, 4, 140, SIZE - 8, 20, result == Game24Machine.WRONG ? 0xFFFFA0A0 : Canvas.GOLD);
        }

        @Override boolean key(int key) {
            int move = switch (key) {
                case GLFW.GLFW_KEY_BACKSPACE -> Game24Machine.UNDO;
                case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> Game24Machine.SUBMIT;
                default -> NO_KEY;
            };
            if (move != NO_KEY) window.play(move);
            return move != NO_KEY;
        }
    }

    static final class Tiles extends BoardView {
        private int side = 3;
        private int[] cells = {};
        private boolean solved;

        @Override void read(RegistryFriendlyByteBuf buf) {
            side = buf.readVarInt();
            cells = buf.readVarIntArray();
            solved = buf.readBoolean();
        }

        @Override void draw(Canvas canvas) {
            canvas.well(0, 0, SIZE, SIZE, WELL);
            int size = SIZE / side;
            for (int i = 0; i < cells.length; i++) {
                if (cells[i] == 0) continue;
                int x = i % side * size + 1, y = i / side * size + 1;
                boolean home = cells[i] == i + 1;
                canvas.tile(x, y, size - 2, size - 2, home ? 0xFF6DAA78 : 0xFFD8C39A);
                canvas.centered(plain(cells[i]), x, y, size - 2, size - 2, side < 6 ? 2 : 1, home ? 0xFFFFFFFF : Canvas.INK);
                if (!solved && canvas.clicked(x, y, size - 2, size - 2)) window.play(i);
            }
            if (solved) canvas.banner(solved(), SIZE, SIZE);
        }

        @Override boolean key(int key) {
            int direction = direction(key), blank = 0;
            if (direction == NO_KEY) return false;
            while (blank < cells.length && cells[blank] != 0) blank++;
            // The tile moves in the direction of the key, so it comes from the other side of the gap.
            int cell = switch (direction) {
                case SokobanRules.DIR_LEFT -> blank % side == side - 1 ? NO_KEY : blank + 1;
                case SokobanRules.DIR_RIGHT -> blank % side == 0 ? NO_KEY : blank - 1;
                case SokobanRules.DIR_UP -> blank + side;
                default -> blank - side;
            };
            if (!solved && cell >= 0 && cell < cells.length) window.play(cell);
            return true;
        }
    }

    /** Moves the piece under the mouse along one axis while the button is down, and plays the move when it is let go. */
    private abstract static class Dragging extends BoardView {
        private int grabbed = NO_KEY, from;

        abstract boolean fits(int piece, int steps);

        abstract void play(int piece, int steps);

        final void grab(Canvas canvas, int piece, int left, int top, int width, int height, boolean horizontal) {
            if (!canvas.pressed(left, top, width, height)) return;
            grabbed = piece;
            from = horizontal ? canvas.mouseX() : canvas.mouseY();
        }

        /** How far the piece is from its place, in pixels. */
        final float offset(Canvas canvas, int piece, int size, boolean horizontal) {
            if (piece != grabbed) return 0;
            int moved = (horizontal ? canvas.mouseX() : canvas.mouseY()) - from, sign = Integer.signum(moved);
            int room = 0;
            while (room * size < Math.abs(moved) && fits(piece, sign * (room + 1))) room++;
            int offset = sign * Math.min(Math.abs(moved), room * size);
            if (canvas.held()) return offset;
            grabbed = NO_KEY;
            int steps = Math.round((float) offset / size);
            if (steps != 0) play(piece, steps);
            return steps * size;
        }

        final void drop() { grabbed = NO_KEY; }
    }

    static final class Cars extends Dragging {
        private KlotskiRules.LevelData level = new KlotskiRules.LevelData(0, new KlotskiRules.Block[0]);
        private int[] positions = {};
        private boolean solved;

        @Override void read(RegistryFriendlyByteBuf buf) {
            var types = buf.readVarIntArray();
            positions = buf.readVarIntArray();
            solved = buf.readBoolean();
            var blocks = new KlotskiRules.Block[types.length];
            for (int i = 0; i < blocks.length; i++) blocks[i] = new KlotskiRules.Block(positions[2 * i], positions[2 * i + 1], types[i]);
            level = new KlotskiRules.LevelData(0, blocks);
            drop();
        }

        private int x(int piece, int steps) { return positions[2 * piece] + (level.blocks()[piece].horizontal() ? steps : 0); }

        private int y(int piece, int steps) { return positions[2 * piece + 1] + (level.blocks()[piece].horizontal() ? 0 : steps); }

        @Override boolean fits(int piece, int steps) {
            return KlotskiRules.canSlide(level, positions, piece, x(piece, steps), y(piece, steps));
        }

        @Override void play(int piece, int steps) { window.play(piece, x(piece, steps), y(piece, steps)); }

        @Override void draw(Canvas canvas) {
            canvas.well(0, 0, SIZE, SIZE, WELL);
            int size = SIZE / KlotskiRules.BOARD_SIZE;
            for (int i = 0; i < KlotskiRules.BOARD_SIZE * KlotskiRules.BOARD_SIZE; i++) {
                canvas.rect(i % KlotskiRules.BOARD_SIZE * size + 1, i / KlotskiRules.BOARD_SIZE * size + 1, size - 2, size - 2, EMPTY);
            }
            canvas.rect(SIZE - 3, KlotskiRules.TARGET_Y * size + 2, 3, size - 4, Canvas.GOLD);
            for (int i = 0; i < level.blocks().length; i++) {
                var block = level.blocks()[i];
                boolean horizontal = block.horizontal(), train = block.type() == KlotskiRules.TRAIN_TYPE;
                int x = positions[2 * i] * size, y = positions[2 * i + 1] * size;
                int width = block.width() * size, height = block.height() * size;
                boolean movable = !solved && (horizontal || block.vertical());
                if (movable) grab(canvas, i, x, y, width, height, horizontal);
                float offset = movable ? offset(canvas, i, size, horizontal) : 0;
                canvas.tile(x + (horizontal ? offset : 0) + 2, y + (horizontal ? 0 : offset) + 2, width - 4, height - 4,
                        train ? 0xFFD9423C : !horizontal && !block.vertical() ? 0xFF3C3C44 : COLORS[(i * 5 + block.type()) % 4]);
            }
            if (solved) canvas.banner(solved(), SIZE, SIZE);
        }
    }

    static final class Bars extends Dragging {
        private int[] blocks = {};
        private boolean over;

        @Override void read(RegistryFriendlyByteBuf buf) {
            blocks = buf.readVarIntArray();
            over = buf.readBoolean();
            drop();
        }

        private int count() { return blocks.length / SlideyRules.STRIDE; }

        @Override boolean fits(int piece, int steps) { return SlideyRules.canMove(blocks, count(), piece, steps); }

        @Override void play(int piece, int steps) {
            window.play(SlideyRules.blockRow(blocks, piece), SlideyRules.blockColumn(blocks, piece), steps);
        }

        @Override void draw(Canvas canvas) {
            int size = Math.min(SIZE / SlideyRules.COLS, SIZE / SlideyRules.ROWS);
            int left = (SIZE - size * SlideyRules.COLS) / 2, top = (SIZE - size * SlideyRules.ROWS) / 2;
            canvas.well(0, 0, SIZE, SIZE, WELL);
            canvas.rect(left, top, size * SlideyRules.COLS, size * SlideyRules.ROWS, EMPTY);
            for (int i = 0; i < count(); i++) {
                int x = left + SlideyRules.blockColumn(blocks, i) * size, y = top + SlideyRules.blockRow(blocks, i) * size;
                int width = SlideyRules.blockLength(blocks, i) * size;
                if (!over) grab(canvas, i, x, y, width, size, true);
                canvas.tile(x + offset(canvas, i, size, true) + 1, y + 1, width - 2, size - 2,
                        COLORS[Math.floorMod(SlideyRules.blockColor(blocks, i), COLORS.length)]);
            }
            if (over) canvas.banner(over(), SIZE, SIZE);
        }
    }

    static final class Warehouse extends BoardView {
        private int width = 1, player;
        private int[] tiles = {}, boxes = {};
        private boolean solved;

        @Override void read(RegistryFriendlyByteBuf buf) {
            width = buf.readVarInt();
            tiles = buf.readVarIntArray();
            boxes = buf.readVarIntArray();
            player = buf.readVarInt();
            solved = buf.readBoolean();
        }

        @Override void draw(Canvas canvas) {
            canvas.well(0, 0, SIZE, SIZE, WELL);
            int height = tiles.length / width, size = Math.min(24, (SIZE - 4) / Math.max(width, Math.max(1, height)));
            int left = (SIZE - width * size) / 2, top = (SIZE - height * size) / 2;
            for (int i = 0; i < tiles.length; i++) {
                int x = left + i % width * size, y = top + i / width * size;
                switch (tiles[i]) {
                    case SokobanMachine.WALL -> canvas.tile(x, y, size, size, 0xFF8A6F5A);
                    case SokobanMachine.FLOOR -> canvas.rect(x, y, size, size, 0xFFCFC8B8);
                    case SokobanMachine.GOAL -> {
                        canvas.rect(x, y, size, size, 0xFFCFC8B8);
                        canvas.rect(x + size * 0.35F, y + size * 0.35F, size * 0.3F, size * 0.3F, 0xFFD9423C);
                    }
                    default -> {}
                }
            }
            for (int box : boxes) {
                int x = left + box % width * size, y = top + box / width * size;
                canvas.tile(x + 1, y + 1, size - 2, size - 2, tiles[box] == SokobanMachine.GOAL ? 0xFF5CB85C : 0xFFD9A441);
                canvas.frame(x + 3, y + 3, size - 6, size - 6, 0x60000000);
            }
            if (tiles.length > 0) {
                int x = left + player % width * size, y = top + player / width * size;
                canvas.rect(x + size * 0.3F, y + size * 0.1F, size * 0.4F, size * 0.35F, 0xFFE9B995);
                canvas.rect(x + size * 0.2F, y + size * 0.45F, size * 0.6F, size * 0.45F, 0xFF3F7FBF);
            }
            if (solved) canvas.banner(solved(), SIZE, SIZE);
        }

        @Override boolean key(int key) {
            int direction = direction(key);
            if (direction == NO_KEY) return false;
            window.play(direction);
            return true;
        }
    }

    static final class Falling extends BoardView {
        private int[] board = new int[TetrisRules.CELLS];
        private int piece = TetrisRules.NONE, rotation, column, row, next;
        private boolean over;

        @Override void read(RegistryFriendlyByteBuf buf) {
            board = buf.readVarIntArray();
            piece = buf.readVarInt() - 1;
            rotation = buf.readVarInt();
            column = buf.readVarInt() - 4;
            row = buf.readVarInt() - 4;
            next = buf.readVarInt();
            over = buf.readBoolean();
        }

        private static void piece(Canvas canvas, int piece, int rotation, int left, int top, int size, int color) {
            int mask = TetrisRules.mask(piece, rotation);
            for (int i = 0; i < 16; i++) {
                if ((mask >> i & 1) != 0) canvas.tile(left + i % 4 * size, top + i / 4 * size, size, size, color);
            }
        }

        @Override void draw(Canvas canvas) {
            canvas.well(0, 0, SIZE, SIZE, WELL);
            int size = SIZE / TetrisRules.ROWS, left = 10, top = (SIZE - size * TetrisRules.ROWS) / 2;
            canvas.rect(left, top, size * TetrisRules.COLS, size * TetrisRules.ROWS, 0xFF24242B);
            for (int i = 0; i < board.length; i++) {
                if (board[i] > 0) {
                    canvas.tile(left + i % TetrisRules.COLS * size, top + i / TetrisRules.COLS * size, size, size, COLORS[board[i] - 1]);
                }
            }
            if (piece != TetrisRules.NONE) {
                canvas.clip(top, SIZE, size * TetrisRules.ROWS);
                int fall = TetrisRules.dropDistance(board, piece, rotation, column, row);
                piece(canvas, piece, rotation, left + column * size, top + (row + fall) * size, size, 0x40FFFFFF);
                piece(canvas, piece, rotation, left + column * size, top + row * size, size, COLORS[piece]);
                canvas.unclip();
            }
            int side = left + size * TetrisRules.COLS + 10;
            canvas.text(GameMachine.text("tetris.next"), side, 8, SIZE - side - 4, Canvas.PALE);
            canvas.well(side, 20, 4 * size + 8, 4 * size + 8, 0xFF24242B);
            piece(canvas, next, 0, side + 4, 24, size, COLORS[next]);
            if (over) canvas.banner(over(), SIZE, SIZE);
        }

        @Override boolean key(int key) {
            int move = switch (key) {
                case GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_A -> TetrisMachine.LEFT;
                case GLFW.GLFW_KEY_RIGHT, GLFW.GLFW_KEY_D -> TetrisMachine.RIGHT;
                case GLFW.GLFW_KEY_DOWN, GLFW.GLFW_KEY_S -> TetrisMachine.DOWN;
                case GLFW.GLFW_KEY_UP, GLFW.GLFW_KEY_W, GLFW.GLFW_KEY_X -> TetrisMachine.ROTATE;
                case GLFW.GLFW_KEY_Z, GLFW.GLFW_KEY_Q -> TetrisMachine.ROTATE_BACK;
                case GLFW.GLFW_KEY_SPACE -> TetrisMachine.DROP;
                default -> NO_KEY;
            };
            if (move != NO_KEY && !over) window.play(move);
            return move != NO_KEY;
        }
    }

    /** A map of the board that lies in the world. */
    static final class Mines extends BoardView {
        private static final int[] NUMBERS = {0xFF2B50D8, 0xFF2F8F3A, 0xFFD0342C, 0xFF23247A, 0xFF7A1F1F, 0xFF1F7A7A, 0xFF202020, 0xFF707070};
        private int width = 1;
        private boolean unfolded;
        private byte[] cells = {};

        @Override void read(RegistryFriendlyByteBuf buf) {
            width = buf.readVarInt();
            unfolded = buf.readBoolean();
            cells = buf.readByteArray();
        }

        @Override void draw(Canvas canvas) {
            canvas.well(0, 0, SIZE, SIZE, WELL);
            int height = cells.length / width;
            float size = Math.min(16, (SIZE - 4F) / Math.max(width, Math.max(1, height)));
            float left = (SIZE - width * size) / 2, top = (SIZE - height * size) / 2, gap = size > 5 ? 1 : 0.25F;
            for (int i = 0; i < cells.length; i++) {
                // The machine stands at the south-west corner, so the first row is the lowest one.
                float x = left + i % width * size, y = top + (height - 1 - i / width) * size;
                int cell = cells[i];
                canvas.rect(x, y, size - gap, size - gap, switch (cell) {
                    case 0 -> 0xFFA9A9B4;
                    case 10 -> 0xFFE0A030;
                    case 11 -> 0xFF303038;
                    case 12 -> 0xFFE03030;
                    default -> 0xFFE4E4EA;
                });
                if (cell >= 1 && cell <= 8) {
                    if (size >= 8) canvas.centered(plain(cell), x, y, size - gap, size - gap, NUMBERS[cell - 1]);
                    else canvas.rect(x + size * 0.3F, y + size * 0.3F, size * 0.35F, size * 0.35F, NUMBERS[cell - 1]);
                }
            }
            if (!unfolded) canvas.banner(GameMachine.text("minesweeper.idle"), SIZE, SIZE);
        }
    }
}
