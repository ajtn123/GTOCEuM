// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/common/machine/noenergy/game/GameBoardCatalog.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: One enum for all boards. The game machines and the command use it.
package dev.gtoceum.core.common.machine.game;

import com.gregtechceu.gtceu.utils.FormattingUtil;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.UsernameCache;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static dev.gtoceum.core.common.machine.game.GameMachine.day;
import static dev.gtoceum.core.common.machine.game.GameMachine.duration;
import static dev.gtoceum.core.common.machine.game.GameMachine.text;

/** The tables of the best players. Some games have one for each size, difficulty or variant. */
public enum Leaderboard {
    SLOT_MACHINE("spins", "staked", "won", "return"),
    JUST_GET_10("best_score", "best_merged"),
    GAME_2048("best_score", "best_merged"),
    GAME_24("duration"),
    NUMBER_PUZZLE("duration"),
    KLOTSKI("stars"),
    TETRIS("best_score", "lines"),
    SLIDEY("best_score", "lines"),
    SUDOKU("duration"),
    SOKOBAN("stars"),
    MINESWEEPER("duration");

    static final String SLOTS = "slot_machine", CLEARED = "minesweeper_cleared";
    static final int PRESETS = MinesweeperRules.Difficulty.CUSTOM.ordinal();
    private static final int SHOWN = 50;

    private final List<String> columns;

    Leaderboard(String... columns) { this.columns = List.of(columns); }

    public String id() { return name().toLowerCase(java.util.Locale.ROOT); }

    public Component title() { return Component.translatable("block.gtoceum_core." + (this == MINESWEEPER ? "minesweeper_core" :
            this == SLOT_MACHINE ? id() : this == JUST_GET_10 ? "just_get_10_game_machine" : id() + "_machine")); }

    public List<Component> pages() {
        return switch (this) {
            case GAME_24 -> Game24Machine.RANGES;
            case NUMBER_PUZZLE -> IntStream.range(0, NumberPuzzleRules.SIZE_COUNT).mapToObj(NumberPuzzleMachine::size).toList();
            case KLOTSKI -> KlotskiMachine.MODES;
            case SUDOKU -> SudokuMachine.DIFFICULTIES;
            case MINESWEEPER -> {
                var pages = new ArrayList<>(MinesweeperMachine.DIFFICULTIES.subList(0, PRESETS));
                pages.addAll(MinesweeperMachine.TIERS);
                yield pages;
            }
            default -> List.of();
        };
    }

    public List<Component> subs() { return this == SUDOKU ? SudokuMachine.VARIANTS : List.of(); }

    /** The name of the player and of each column. */
    public List<Component> header() {
        var header = new ArrayList<Component>();
        header.add(text("column.player"));
        for (var column : columns) header.add(text("column." + column));
        return header;
    }

    private record Row(String players, long[] values) {}

    private Map<String, long[]> source(GameRecords records, int page, int sub) {
        if (this == SUDOKU) return records.rows(id() + "/" + page + "/" + sub);
        if (this == MINESWEEPER && page >= PRESETS) {
            int tier = page - PRESETS, first = MinesweeperCampaign.tierStart(tier);
            var sums = new HashMap<String, long[]>();
            for (int level = first; level < first + MinesweeperCampaign.tierSize(tier); level++) {
                records.rows(campaign(level)).forEach((players, row) -> {
                    var sum = sums.computeIfAbsent(players, key -> new long[2]);
                    sum[0] += row[0];
                    sum[1]++;
                });
            }
            return sums;
        }
        return records.rows(pages().isEmpty() ? id() : id() + "/" + page);
    }

    static String campaign(int level) { return "minesweeper_campaign/" + level; }

    private Comparator<Row> order() {
        return switch (this) {
            case SLOT_MACHINE -> Comparator.<Row>comparingDouble(row -> -share(row.values)).thenComparingLong(row -> -row.values[2])
                    .thenComparingLong(row -> -row.values[0]);
            case JUST_GET_10, GAME_2048, TETRIS, SLIDEY -> Comparator.<Row>comparingLong(row -> -row.values[0])
                    .thenComparingLong(row -> -row.values[2]).thenComparingLong(row -> row.values[1]);
            case KLOTSKI, SOKOBAN -> Comparator.comparingLong(row -> -GameRecords.totalStars(row.values));
            case GAME_24, NUMBER_PUZZLE, SUDOKU, MINESWEEPER -> Comparator.<Row>comparingLong(row -> row.values[0])
                    .thenComparingLong(row -> row.values[1]);
        };
    }

    private static double share(long[] row) { return row[1] == 0 ? 0 : (double) row[2] / row[1]; }

    private static Component number(long value) { return Component.literal(FormattingUtil.formatNumbers(value)); }

    /** Adds one cell for each column of each row, with the day of the record as its tooltip. */
    void fill(Sheet.Section table, GameRecords records, int page, int sub) {
        boolean campaign = this == MINESWEEPER && page >= PRESETS;
        source(records, page, sub).entrySet().stream().map(entry -> new Row(entry.getKey(), entry.getValue()))
                .sorted(order().thenComparing(Row::players)).limit(SHOWN).forEach(row -> {
            var values = row.values;
            table.text(names(row.players));
            switch (this) {
                case SLOT_MACHINE -> {
                    table.text(number(values[0]));
                    table.text(number(values[1]));
                    table.text(number(values[2]));
                    table.text(Component.literal(FormattingUtil.formatNumber2Places(share(values) * 100) + "%"));
                }
                case JUST_GET_10, GAME_2048, TETRIS, SLIDEY -> {
                    table.text(number(values[0])).tip(day(values[1]));
                    table.text(this != GAME_2048 ? number(values[2]) : Component.literal(
                            Game2048Machine.tier(Long.numberOfTrailingZeros(values[2]) - 1))).tip(day(values[3]));
                }
                case KLOTSKI, SOKOBAN -> table.text(number(GameRecords.totalStars(values)));
                case GAME_24, NUMBER_PUZZLE, SUDOKU, MINESWEEPER -> table.text(duration(values[0])).tip(!campaign ? day(values[1]) :
                        text("cleared_of", number(values[1]), number(MinesweeperCampaign.tierSize(page - PRESETS))));
            }
        });
    }

    public List<List<Component>> rows(GameRecords records, int page, int sub) {
        var table = new Sheet().section(columns.size() + 1);
        fill(table, records, page, sub);
        return IntStream.range(0, table.cells.size() / table.columns).mapToObj(row -> table.cells
                .subList(row * table.columns, (row + 1) * table.columns).stream().map(cell -> cell.label).toList()).toList();
    }

    void page(Sheet sheet, GameRecords records, GameWindow.View view) {
        var pages = pages();
        if (!pages.isEmpty()) {
            view.page = Math.clamp(view.page, 0, pages.size() - 1);
            var section = sheet.section(Math.min(4, pages.size()));
            for (int i = 0; i < pages.size(); i++) {
                int page = i;
                section.button(pages.get(i), () -> view.page = page).selected(page == view.page);
            }
        }
        var subs = subs();
        if (!subs.isEmpty()) {
            view.sub = Math.clamp(view.sub, 0, subs.size() - 1);
            var section = sheet.section(4);
            for (int i = 0; i < subs.size(); i++) {
                int sub = i;
                section.button(subs.get(i), () -> view.sub = sub).selected(sub == view.sub);
            }
        }
        var table = sheet.section(columns.size() + 1);
        for (var column : header()) table.text(column).selected(true);
        int before = table.cells.size();
        fill(table, records, view.page, view.sub);
        if (table.cells.size() == before) sheet.section(1).text(text("no_record"));
    }

    private static Component names(String players) {
        return Component.literal(Arrays.stream(players.split(",")).map(UUID::fromString).map(player -> {
            var name = UsernameCache.getLastKnownUsername(player);
            return name == null ? player.toString().substring(0, 8) : name;
        }).collect(Collectors.joining(" + ")));
    }
}
