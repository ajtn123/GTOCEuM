// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/common/machine/noenergy/game/AbstractGameMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Draws through GameWindow. Balance, records and access are the same.
package dev.gtoceum.core.common.machine.game;

import brachy.modularui.factory.PosGuiData;
import brachy.modularui.screen.UISettings;
import brachy.modularui.value.sync.PanelSyncManager;
import brachy.modularui.widget.ParentWidget;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.utils.ExtendedUseOnContext;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.feature.IMuiMachine;
import com.gregtechceu.gtceu.api.machine.mui.MachineUIPanelBuilder;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.utils.FormattingUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.util.FakePlayer;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * A game that pays coins. The machine keeps what was won until a player takes it out, and drops it when it is broken.
 * A round only counts for the records when one player played it alone.
 */
public abstract class GameMachine extends MetaMachine implements IMuiMachine, GameWindow.Host {
    /** Which board the client draws. */
    public enum Board {
        SLOTS, GAME_2048, GAME_24, JUST_GET_10, KLOTSKI, MINESWEEPER, NUMBER_PUZZLE, SLIDEY, SOKOBAN, SUDOKU, TETRIS
    }

    protected static final int IDLE = 0, PLAYING = 1, OVER = 2;
    private static final int PLAY = 0, SETTINGS = 1;
    public static final int WIDTH = 272, HEIGHT = 186;

    @SaveField private long balance;
    @SaveField private boolean allowOthers = true;
    @SaveField private @Nullable UUID starter;
    @SaveField private boolean multiplayer;
    private @Nullable UUID opener;
    private int revision;
    private long watched = Long.MIN_VALUE / 2;

    protected GameMachine(BlockEntityCreationInfo info) { super(info); }

    protected abstract Board board();

    protected abstract Leaderboard leaderboard();

    /** The state of the round and its buttons, beside the board. */
    protected abstract void side(Sheet sheet, GameWindow.View view);

    /** The sizes, levels or variants that this game has. */
    protected void settings(Sheet sheet, GameWindow.View view) {}

    /** Called on the server when a player opens the window. Starts a round when there is none. */
    protected abstract void ensureStarted();

    /** Pays for a round that has not paid yet. Called when a round ends and when the machine is removed. */
    protected void cashOut() {}

    protected Coins currency() { return Coins.GAME; }

    public static MutableComponent text(String key, Object... args) {
        return Component.translatable("gtoceum_core.game." + key, args);
    }

    protected static String number(long value) { return FormattingUtil.formatNumbers(value); }

    public static Component duration(long ticks) {
        long seconds = ticks / 20;
        return Component.literal(seconds >= 3600 ? "%d:%02d:%02d".formatted(seconds / 3600, seconds / 60 % 60, seconds % 60)
                : "%d:%02d".formatted(seconds / 60, seconds % 60));
    }

    /** The game day and time of a record. */
    static Component day(long time) {
        long hour = time % 24000;
        return text("day", number(time / 24000 + 1), "%02d:%02d".formatted(hour / 1000, hour % 1000 * 60 / 1000));
    }

    // Balance

    public final long balance() { return balance; }

    public final void addBalance(long amount) {
        balance += Math.min(Math.max(0, amount), Long.MAX_VALUE - balance);
        changed();
    }

    protected final void takeBalance(long amount) { balance -= amount; }

    protected boolean canWithdraw() { return balance > 0; }

    private void withdraw(ServerPlayer player) {
        if (!canWithdraw()) return;
        balance = currency().give(player.getInventory(), balance);
        changed();
    }

    @Override public void onMachineDestroyed() {
        super.onMachineDestroyed();
        if (!(getLevel() instanceof ServerLevel level)) return;
        cashOut();
        currency().drop(level, getBlockPos(), balance);
        balance = 0;
    }

    // Access

    private boolean isOwner(Player player) {
        var id = getOwnerUUID();
        if (id == null || id.equals(player.getUUID()) || player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)) return true;
        var owner = getOwner();
        return owner != null && (owner.isPlayerInTeam(player) || owner.isPlayerFriendly(player));
    }

    @Override public boolean allows(ServerPlayer player) {
        return !(player instanceof FakePlayer) && !isRemoved() && (allowOthers || isOwner(player));
    }

    @Override public boolean shouldOpenUI(Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(player instanceof ServerPlayer server) || allows(server)) return true;
        server.sendOverlayMessage(text("no_permission"));
        return false;
    }

    // Round

    protected final void begin(@Nullable ServerPlayer player) {
        starter = player == null ? opener : player.getUUID();
        multiplayer = false;
    }

    /** The player who gets the record, if the round counts. */
    protected final @Nullable UUID recordHolder() { return multiplayer ? null : starter; }

    protected final @Nullable MinecraftServer server() {
        return getLevel() instanceof ServerLevel level ? level.getServer() : null;
    }

    protected final @Nullable GameRecords records() {
        var server = server();
        return server == null ? null : GameRecords.get(server);
    }

    /** Pays for the points above a minimum and saves the record. */
    protected final void payScore(int score, int peak, int free, int pointsPerCoin, int recordMinimum) {
        addBalance((score - free) / pointsPerCoin);
        var records = records();
        if (records != null && recordHolder() != null) {
            records.score(leaderboard().id(), recordHolder(), recordMinimum, score, peak, now());
        }
    }

    protected final long now() { return getLevel().getGameTime(); }

    protected final RandomSource random() { return getLevel().getRandom(); }

    protected final void changed() {
        revision++;
        setChanged();
    }

    /** Whether a window is open now. */
    protected final boolean isWatched() { return now() - watched <= 2; }

    // Window

    @Override public MachineUIPanelBuilder getPanelBuilder(PosGuiData data, PanelSyncManager sync, UISettings settings) {
        return MachineUIPanelBuilder.panelBuilder(this).attachInventory(false);
    }

    @Override public void buildMainUI(ParentWidget<?> main, PosGuiData data, PanelSyncManager sync, UISettings settings) {
        main.child(new GameWindow(this, WIDTH, HEIGHT));
        if (data.getPlayer() instanceof ServerPlayer player) opened(player);
    }

    @Override public void opened(ServerPlayer player) {
        opener = player.getUUID();
        if (starter == null) starter = opener;
        else if (!starter.equals(opener)) multiplayer = true;
        watched = now();
        ensureStarted();
    }

    @Override public void watched(GameWindow.View view) { watched = now(); }

    @Override public int revision() {
        var records = records();
        return revision + (records == null ? 0 : records.revision());
    }

    @Override public List<Component> tabs() { return List.of(text("tab.play"), text("tab.settings"), text("tab.records")); }

    @Override public final int board(GameWindow.View view) { return view.tab == PLAY ? board().ordinal() : NO_BOARD; }

    @Override public final Sheet side(GameWindow.View view) {
        var sheet = new Sheet();
        sheet.section(1).text(text("balance", number(balance)));
        side(sheet, view);
        sheet.section(1).button(text("withdraw"), (player, times) -> withdraw(player)).enabled(canWithdraw());
        return sheet;
    }

    @Override public final Sheet page(GameWindow.View view) {
        var sheet = new Sheet();
        if (view.tab == SETTINGS) {
            settings(sheet, view);
            sheet.section(text("access"), 1).button(text(allowOthers ? "allow_others" : "owner_only"), () -> {
                allowOthers = !allowOthers;
                changed();
            }).enabled(isOwner(view.player), text("only_owner"));
        } else {
            leaderboard().page(sheet, GameRecords.get(view.player.level().getServer()), view);
        }
        return sheet;
    }

    /** Coins in the hand go into the balance of machines that take them. */
    protected final boolean deposit(ExtendedUseOnContext context) {
        long value = currency().value(context.getItemInHand());
        if (value == 0 || !(context.getPlayer() instanceof ServerPlayer player) || !allows(player)) return value > 0;
        var stack = context.getItemInHand();
        addBalance(value * stack.getCount());
        stack.setCount(0);
        return true;
    }
}
