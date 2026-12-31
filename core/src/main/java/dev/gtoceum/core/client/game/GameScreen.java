// SPDX-License-Identifier: MIT
package dev.gtoceum.core.client.game;

import brachy.modularui.api.widget.Interactable;
import brachy.modularui.screen.viewport.ModularGuiContext;
import dev.gtoceum.core.common.machine.game.GameMachine;
import dev.gtoceum.core.common.machine.game.GameWindow;
import dev.gtoceum.core.common.machine.game.Sheet;
import net.minecraft.client.Minecraft;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;

import java.util.List;

/** The client's half of {@link GameWindow}: tabs, and below them a page or a board with a column beside it. */
public final class GameScreen {
    private static final int TAB = 14, ROW = 13, LINE = 10, ICON = 18, GAP = 2;

    private final GameWindow window;
    private final Canvas canvas = new Canvas();
    private int tab;
    private List<Component> tabs = List.of();
    private Sheet sheet = new Sheet();
    private int boardKind = GameWindow.Host.NO_BOARD;
    private BoardView board;
    private int scroll, scrollRoom;

    public GameScreen(GameWindow window) { this.window = window; }

    public void read(int tab, List<Component> tabs, int kind, RegistryFriendlyByteBuf buf) {
        if (tab != this.tab || kind != boardKind) scroll = 0;
        this.tab = tab;
        this.tabs = tabs;
        sheet = Sheet.read(buf);
        if (kind != boardKind) {
            board = kind < 0 ? null : create(GameMachine.Board.values()[kind]);
            if (board != null) board.window = window;
            boardKind = kind;
        }
        if (board != null) board.read(buf);
    }

    private static BoardView create(GameMachine.Board board) {
        return switch (board) {
            case SLOTS -> new Boards.Slots();
            case GAME_2048 -> new Boards.Merge();
            case GAME_24 -> new Boards.Cards();
            case JUST_GET_10 -> new Boards.Groups();
            case KLOTSKI -> new Boards.Cars();
            case MINESWEEPER -> new Boards.Mines();
            case NUMBER_PUZZLE -> new Boards.Tiles();
            case SLIDEY -> new Boards.Bars();
            case SOKOBAN -> new Boards.Warehouse();
            case SUDOKU -> new SudokuView();
            case TETRIS -> new Boards.Falling();
        };
    }

    public void press(int button) { canvas.press(button); }

    public void release(int button) { canvas.release(button); }

    public void scroll(double amount) { scroll = Math.clamp(scroll - (int) (amount * 2 * ROW), 0, scrollRoom); }

    public boolean key(int key) { return board != null && board.key(key); }

    public void draw(ModularGuiContext context, int width, int height) {
        canvas.begin(context);
        int each = tabs.isEmpty() ? 0 : Math.min(72, width / tabs.size());
        for (int i = 0; i < tabs.size(); i++) {
            if (canvas.button(i * each, 0, each - 1, TAB - 1, tabs.get(i), true, i == tab) && i != tab) window.selectTab(i);
        }
        canvas.move(0, TAB + GAP);
        int room = height - TAB - GAP;
        if (board == null) {
            canvas.well(0, 0, width, room, 0xFFD9D9E0);
            sheet(GameWindow.PAGE, 4, width - 8, room);
        } else {
            board.draw(canvas);
            canvas.move(BoardView.SIZE + 4, 0);
            sheet(GameWindow.SIDE, 0, width - BoardView.SIZE - 4, room);
        }
        canvas.end();
    }

    private void sheet(int area, int margin, int width, int height) {
        canvas.move(margin, margin);
        int room = height - 2 * margin;
        canvas.clip(0, width, room);
        int top = -scroll;
        for (int s = 0; s < sheet.sections.size(); s++) {
            var section = sheet.sections.get(s);
            if (!section.title.getString().isEmpty()) {
                canvas.text(section.title, 0, top, width, Canvas.FAINT);
                top += LINE;
            }
            int each = (width + GAP) / section.columns;
            int rowHeight = 0;
            for (int i = 0; i < section.cells.size(); i++) {
                int column = i % section.columns;
                if (column == 0 && i > 0) {
                    top += rowHeight;
                    rowHeight = 0;
                }
                var cell = section.cells.get(i);
                int size = !cell.icon.isEmpty() ? ICON + GAP : cell.button ? ROW + GAP : LINE;
                rowHeight = Math.max(rowHeight, size);
                if (top + size < 0 || top > room) continue;
                if (cell(cell, column * each, top, each - GAP, size - (cell.button ? GAP : 0))) {
                    int times = !Interactable.hasControlDown() ? 1 : Interactable.hasShiftDown() ? 100 : 10;
                    window.click(area, s, i, cell.token, times);
                }
            }
            top += rowHeight + 3;
        }
        canvas.unclip();
        scrollRoom = Math.max(0, top + scroll - room);
        scroll = Math.min(scroll, scrollRoom);
        if (scrollRoom > 0) {
            float part = (float) room / (room + scrollRoom);
            canvas.rect(width - 1, room * (1 - part) * scroll / scrollRoom, 2, room * part, 0x80404048);
        }
        canvas.move(-margin, -margin);
    }

    private boolean cell(Sheet.Cell cell, int left, int top, int width, int height) {
        boolean clicked = false;
        if (!cell.icon.isEmpty()) {
            if (cell.button) clicked = canvas.button(left, top, width, height, Component.empty(), cell.enabled, cell.selected);
            boolean alone = cell.label.getString().isEmpty() || width < 2 * ICON;
            canvas.item(cell.icon, alone ? left + (width - 16) / 2 : left + 1, top + 1, 16);
            if (!alone) canvas.text(cell.label, left + ICON + 1, top + 5, width - ICON - 2, cell.button ? Canvas.PALE : Canvas.INK);
        } else if (cell.button) {
            clicked = canvas.button(left, top, width, height, cell.label, cell.enabled, cell.selected);
        } else {
            var text = cell.clock < 0 ? cell.label : Component.translatable("gtceu.universal.label", cell.label, time(cell.clock));
            canvas.text(text, left, top, width, cell.selected ? 0xFF1E5E9E : Canvas.INK);
        }
        if (!cell.tips.isEmpty() && canvas.over(left, top, width, height)) canvas.tooltip(cell.tips);
        return clicked;
    }

    private static Component time(long since) {
        var level = Minecraft.getInstance().level;
        return GameMachine.duration(level == null ? 0 : Math.max(0, level.getGameTime() - since));
    }
}
