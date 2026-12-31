// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/common/machine/noenergy/game/minesweeper/MinesweeperCoreMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: The same game for our window and GregTech Modern 8. The machine saves the seed of the mines, not the mines.
package dev.gtoceum.core.common.machine.game;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.util.FakePlayer;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.Stream;

/** Lays a Minesweeper board on the ground beside it. Several players can clear a board together. */
public final class MinesweeperMachine extends GameMachine {
    static final List<Component> DIFFICULTIES = Arrays.stream(MinesweeperRules.Difficulty.ALL)
            .<Component>map(value -> text("minesweeper." + value.name().toLowerCase(Locale.ROOT))).toList();
    static final List<Component> TIERS = Stream.of("novice", "veteran", "elite")
            .<Component>map(tier -> text("minesweeper." + tier)).toList();
    private static final int MAX_EXPLOSIONS = 24;
    private static final int[] SIDE_STEPS = {1, 4, 16}, MINE_STEPS = {1, 16, 128};

    /** A difficulty, or -1 for a campaign level. */
    @SaveField private int difficulty;
    @SaveField private int campaignLevel;
    @SaveField private int customWidth = MinesweeperRules.Difficulty.HELL.width();
    @SaveField private int customHeight = MinesweeperRules.Difficulty.HELL.height();
    @SaveField private int customMines = MinesweeperRules.Difficulty.HELL.mineCount();
    @SaveField private boolean unfolded;
    @SaveField private boolean settled;
    @SaveField private int[] cells = {};
    @SaveField private long boardSeed;
    @SaveField private int firstCell = -1;
    @SaveField private long roundStart;
    @SaveField private @Nullable UUID roundStarter;
    @SaveField private List<UUID> helpers = new ArrayList<>();
    private MinesweeperRules rules = MinesweeperRules.create(MinesweeperRules.Difficulty.EASY);
    private boolean[] mines = {};
    private final IntArrayList touched = new IntArrayList();

    public MinesweeperMachine(BlockEntityCreationInfo info) { super(info); }

    @Override protected Board board() { return Board.MINESWEEPER; }

    @Override protected Leaderboard leaderboard() { return Leaderboard.MINESWEEPER; }

    @Override protected void ensureStarted() {}

    @Override public void onLoad() {
        super.onLoad();
        if (isRemote()) return;
        makeRules();
        if (cells.length != rules.cellCount()) clear();
        else if (firstCell >= 0) mines = MinesweeperBoardGenerator.layout(rules.width(), rules.height(), rules.mineCount(), boardSeed, firstCell);
        else mines = new boolean[rules.cellCount()];
    }

    private boolean isCustom() { return difficulty == MinesweeperRules.Difficulty.CUSTOM.ordinal(); }

    private void makeRules() {
        rules = difficulty < 0 ? MinesweeperRules.createCampaign(MinesweeperCampaign.level(campaignLevel))
                : isCustom() ? MinesweeperRules.createCustom(customWidth, customHeight, customMines)
                : MinesweeperRules.create(MinesweeperRules.Difficulty.ALL[difficulty]);
    }

    private void clear() {
        cells = new int[rules.cellCount()];
        mines = new boolean[rules.cellCount()];
        firstCell = -1;
        boardSeed = 0;
        settled = false;
    }

    // Board in the world

    private BlockPos grid(int x, int z) { return getBlockPos().offset(x, 0, -z); }

    private BlockPos cellPos(int cell) { return grid(cell % rules.width() + 1, cell / rules.width() + 1); }

    BlockPos cellAt(int cell) { return cellPos(cell); }

    private boolean isFrame(int x, int z) { return x == 0 || z == 0 || x == rules.width() + 1 || z == rules.height() + 1; }

    private boolean unlocked(GameRecords records, @Nullable UUID player, int level) {
        return player != null && MinesweeperCampaign.isUnlocked(records.best(Leaderboard.CLEARED, player), level);
    }

    private boolean mayStart(ServerPlayer player) {
        if (!rules.campaign() || unlocked(records(), player.getUUID(), campaignLevel)) return true;
        player.sendOverlayMessage(text("locked"));
        return false;
    }

    void unfold(ServerPlayer player) {
        if (unfolded || !(getLevel() instanceof ServerLevel level) || !mayStart(player)) return;
        for (int x = 0; x <= rules.width() + 1; x++) for (int z = 0; z <= rules.height() + 1; z++) {
            if ((x | z) != 0 && !level.isEmptyBlock(grid(x, z))) {
                player.sendOverlayMessage(text("minesweeper.obstructed"));
                return;
            }
        }
        newRound(player);
        var frame = MinesweeperCell.FRAME.get().defaultBlockState();
        var cell = MinesweeperCell.CELL.get().defaultBlockState();
        for (int x = 0; x <= rules.width() + 1; x++) for (int z = 0; z <= rules.height() + 1; z++) {
            if ((x | z) == 0) continue;
            var pos = grid(x, z);
            level.setBlock(pos, isFrame(x, z) ? frame : cell, Block.UPDATE_CLIENTS);
            if (level.getBlockEntity(pos) instanceof MinesweeperCell.Entity entity) entity.setCore(getBlockPos());
        }
        unfolded = true;
        changed();
    }

    /** Pays for the board if all mines have flags, and takes it away. */
    void packUp() {
        if (!unfolded) return;
        settle();
        removeBoard();
        clear();
        changed();
    }

    private void removeBoard() {
        if (!unfolded || !(getLevel() instanceof ServerLevel level)) return;
        for (int x = 0; x <= rules.width() + 1; x++) for (int z = 0; z <= rules.height() + 1; z++) {
            if ((x | z) == 0) continue;
            var pos = grid(x, z);
            boolean ours = isFrame(x, z) ? level.getBlockState(pos).is(MinesweeperCell.FRAME)
                    : level.getBlockEntity(pos) instanceof MinesweeperCell.Entity entity && getBlockPos().equals(entity.core);
            if (ours) level.removeBlock(pos, false);
        }
        unfolded = false;
    }

    private void restart(ServerPlayer player) {
        if (!unfolded || !mayStart(player)) return;
        settle();
        newRound(player);
        for (int cell = 0; cell < cells.length; cell++) show(cell);
        changed();
    }

    private void show(int cell) {
        var pos = cellPos(cell);
        var state = getLevel().getBlockState(pos);
        if (!state.is(MinesweeperCell.CELL)) return;
        getLevel().setBlock(pos, state.setValue(MinesweeperCell.STATE, MinesweeperCell.shown(cells[cell])), Block.UPDATE_CLIENTS);
    }

    // Round

    private void newRound(ServerPlayer player) {
        clear();
        roundStart = now();
        roundStarter = player instanceof FakePlayer ? null : player.getUUID();
        helpers.clear();
    }

    private void joined(ServerPlayer player) {
        if (player instanceof FakePlayer) return;
        var id = player.getUUID();
        if (roundStarter == null) roundStarter = id;
        else if (!id.equals(roundStarter) && !helpers.contains(id)) helpers.add(id);
    }

    void click(BlockPos pos, ServerPlayer player, boolean flag) {
        if (!unfolded || settled || !allows(player)) return;
        int x = pos.getX() - getBlockPos().getX() - 1, z = getBlockPos().getZ() - pos.getZ() - 1;
        if (x < 0 || z < 0 || x >= rules.width() || z >= rules.height()) return;
        int cell = z * rules.width() + x;
        touched.clear();
        boolean played;
        if (flag) {
            played = rules.toggleFlag(cells, cell, touched);
        } else {
            // The mines are placed after the first click, so it never hits one.
            if (firstCell < 0 && cells[cell] == MinesweeperRules.UNOPENED) {
                var board = MinesweeperBoardGenerator.generate(random(), ((ServerLevel) getLevel()).getSeed(),
                        getBlockPos().asLong(), rules.width(), rules.height(), rules.mineCount(), cell);
                mines = board.mines();
                boardSeed = board.seed();
                firstCell = cell;
            }
            played = cells[cell] >= MinesweeperRules.NUMBER_MIN ? openAround(cell) : rules.open(mines, cells, cell, touched);
            if (played) joined(player);
        }
        if (!played) return;
        for (int other : touched) show(other);
        if (firstCell >= 0 && rules.isOver(mines, cells)) {
            boolean won = rules.isWon(mines, cells);
            long paid = settle();
            player.sendOverlayMessage(!won ? text("minesweeper.lost") : paid > 0 ? text("minesweeper.won", number(paid))
                    : text("minesweeper.cleared"));
        }
        changed();
    }

    /** Opens the cells around a number that has all its flags. */
    private boolean openAround(int cell) {
        int flags = 0;
        for (int direction = 0; direction < MinesweeperRules.DIRECTIONS; direction++) {
            int next = rules.neighbour(cell, direction);
            if (next >= 0 && cells[next] == MinesweeperRules.FLAGGED) flags++;
        }
        if (flags != cells[cell]) return false;
        boolean opened = false;
        for (int direction = 0; direction < MinesweeperRules.DIRECTIONS && !rules.isLost(cells); direction++) {
            int next = rules.neighbour(cell, direction);
            if (next >= 0) opened |= rules.open(mines, cells, next, touched);
        }
        return opened;
    }

    /** Ends the round once and returns what it paid. */
    private long settle() {
        if (!unfolded || settled || firstCell < 0) return 0;
        settled = true;
        if (rules.isLost(cells)) {
            explode();
            return 0;
        }
        boolean won = rules.isWon(mines, cells);
        long paid = rules.payout(rules.foundMines(mines, cells), won);
        var records = records();
        if (won && records != null && roundStarter != null && !isCustom()) {
            if (rules.campaign() && records.clear(Leaderboard.CLEARED, roundStarter, campaignLevel)) {
                paid += MinesweeperCampaign.rewardForLevel(campaignLevel);
            }
            records.time(rules.campaign() ? Leaderboard.campaign(campaignLevel) : leaderboard().id() + "/" + difficulty,
                    GameRecords.players(roundStarter, helpers), now() - roundStart, now());
        }
        addBalance(paid);
        return paid;
    }

    @Override protected void cashOut() { settle(); }

    @Override public void onMachineDestroyed() {
        super.onMachineDestroyed();
        removeBoard();
    }

    /** Hurts those who stand on the board, but does not break blocks. */
    private void explode() {
        int budget = MAX_EXPLOSIONS - 1, seen = 0;
        int stride = Math.max(1, rules.mineCount() / budget);
        for (int cell = 0; cell < cells.length; cell++) {
            if (cells[cell] == MinesweeperRules.DEATH_BOMB) {
                explode(cell, 12, 16, 0.6F);
            } else if (mines[cell] && seen++ % stride == 0 && budget-- > 0) {
                explode(cell, 6, 10, 0.8F);
            }
        }
    }

    private void explode(int cell, float power, float volume, float pitch) {
        var pos = cellPos(cell);
        getLevel().explode(null, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, power, Level.ExplosionInteraction.NONE);
        getLevel().playSound(null, pos, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, volume, pitch);
    }

    // Window

    private void choose(int difficulty, int level) {
        packUp();
        this.difficulty = difficulty;
        campaignLevel = level;
        makeRules();
        clear();
        changed();
    }

    private void resize(int width, int height, int count) {
        customWidth = Math.clamp(width, MinesweeperRules.CUSTOM_MIN_SIDE, MinesweeperRules.CUSTOM_MAX_SIDE);
        customHeight = Math.clamp(height, MinesweeperRules.CUSTOM_MIN_SIDE, MinesweeperRules.CUSTOM_MAX_SIDE);
        customMines = MinesweeperRules.clampMines(customWidth, customHeight, count);
        if (isCustom()) choose(difficulty, campaignLevel);
        changed();
    }

    @Override protected void side(Sheet sheet, GameWindow.View view) {
        var info = sheet.section(1);
        info.text(difficulty >= 0 ? DIFFICULTIES.get(difficulty) : Component.empty()
                .append(TIERS.get(MinesweeperCampaign.tierOf(campaignLevel))).append(" " + MinesweeperCampaign.indexInTier(campaignLevel)));
        info.text(size(rules.width(), rules.height(), rules.mineCount()));
        if (unfolded) {
            info.text(text("minesweeper.flags", rules.flags(cells), rules.mineCount()));
            if (!settled) info.clock(text("time"), roundStart);
        }
        info.text(text("minesweeper.keys.open"));
        info.text(text("minesweeper.keys.flag"));
        var buttons = sheet.section(1);
        if (!unfolded) {
            buttons.button(text("minesweeper.unfold"), (player, times) -> unfold(player)).tip(text("minesweeper.unfold.tip"));
        } else {
            buttons.button(text("restart"), (player, times) -> restart(player));
            buttons.button(text("minesweeper.pack_up"), this::packUp);
        }
    }

    private static Component size(int width, int height, int mines) { return text("minesweeper.size", width, height, mines); }

    @Override protected void settings(Sheet sheet, GameWindow.View view) {
        var presets = sheet.section(text("difficulty"), 3);
        for (var preset : MinesweeperRules.Difficulty.ALL) {
            int value = preset.ordinal();
            var button = presets.button(DIFFICULTIES.get(value), () -> choose(value, 0)).selected(value == difficulty).enabled(value != difficulty);
            if (preset.custom()) button.tip(size(customWidth, customHeight, customMines), text("no_reward"));
            else button.tip(size(preset.width(), preset.height(), preset.mineCount()),
                    text("pays", number(preset.maxReward())));
        }
        var custom = sheet.section(text("minesweeper.custom_size", customWidth, customHeight, customMines), 7);
        steps(custom, "minesweeper.width", SIDE_STEPS, step -> resize(customWidth + step, customHeight, customMines));
        steps(custom, "minesweeper.height", SIDE_STEPS, step -> resize(customWidth, customHeight + step, customMines));
        steps(custom, "minesweeper.mines", MINE_STEPS, step -> resize(customWidth, customHeight, customMines + step));
        long cleared = records().best(Leaderboard.CLEARED, view.player.getUUID());
        for (int tier = 0; tier < MinesweeperCampaign.TIER_COUNT; tier++) {
            var levels = sheet.section(text("minesweeper.campaign", TIERS.get(tier)), 10);
            int first = MinesweeperCampaign.tierStart(tier);
            for (int i = first; i < first + MinesweeperCampaign.tierSize(tier); i++) {
                int target = i;
                var level = MinesweeperCampaign.level(i);
                boolean done = (cleared >> i & 1) != 0;
                levels.button(Component.literal((done ? "✔" : "") + level.index()), () -> choose(-1, target))
                        .selected(difficulty < 0 && campaignLevel == i)
                        .tip(size(level.width(), level.height(), level.minesCount()),
                                text(done ? "minesweeper.cleared" : "minesweeper.first_clear",
                                        number(MinesweeperCampaign.rewardForLevel(i))))
                        .enabled(MinesweeperCampaign.isUnlocked(cleared, i), text("locked"));
            }
        }
    }

    private static void steps(Sheet.Section section, String name, int[] steps, java.util.function.IntConsumer change) {
        section.text(text(name));
        for (int sign = 1; sign >= -1; sign -= 2) for (int step : steps) {
            int by = sign * step;
            section.button(Component.literal((sign > 0 ? "+" : "-") + step), () -> change.accept(by));
        }
    }

    boolean[] mines() { return mines; }

    @Override public void writeBoard(RegistryFriendlyByteBuf buf, GameWindow.View view) {
        buf.writeVarInt(rules.width());
        buf.writeBoolean(unfolded);
        var shown = new byte[cells.length];
        for (int i = 0; i < shown.length; i++) shown[i] = (byte) MinesweeperCell.shown(cells[i]);
        buf.writeByteArray(shown);
    }
}
