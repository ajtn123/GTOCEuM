// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/common/machine/noenergy/game/slotMachine/SlotMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: The same odds and payout for our window. Coins are paid in from the hand or the inventory. The bonus works as before.
package dev.gtoceum.core.common.machine.game;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.utils.ExtendedUseOnContext;
import com.gregtechceu.gtceu.api.machine.TickableSubscription;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.api.sync_system.data_transformers.ValueTransformers;
import com.gregtechceu.gtceu.utils.FormattingUtil;
import dev.gtoceum.core.common.data.GTOEffects;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/** Bets technician coins on each line. A win may also give a bonus that speeds up machines. */
public final class SlotMachine extends GameMachine {
    private static final int[] STEPS = {5, 25, 625};
    private static final double BOOST_CHANCE = 0.3, BET_WEIGHT = 0.3, JITTER = 0.1, CURVE = 2.5, LARGE = 0.5;
    private static final int MAX_AMPLIFIER = 14, MIN_DURATION = 20 * 30, MAX_DURATION = 20 * 60 * 15;
    private static final float[] TUNE = {1, 1.25F, 1.5F, 1.25F, 1.5F, 1.75F, 1.5F, 2};
    private static final int NOTE = 2;
    public static final int WINNING = 16;

    static {
        ValueTransformers.registerCodecTransformer(SlotMachineState.class, SlotMachineState.CODEC,
                ByteBufCodecs.fromCodec(SlotMachineState.CODEC));
    }

    private final SlotMachineRules rules;
    @SaveField private SlotMachineState state = new SlotMachineState();
    private @Nullable UUID spinner;
    private int tune;
    private @Nullable TickableSubscription turning;

    public SlotMachine(BlockEntityCreationInfo info, SlotMachineRules rules) {
        super(info);
        this.rules = rules;
    }

    @Override protected Board board() { return Board.SLOTS; }

    @Override protected Leaderboard leaderboard() { return Leaderboard.SLOT_MACHINE; }

    @Override protected Coins currency() { return Coins.TECH; }

    @Override protected void ensureStarted() {}

    @Override protected boolean canWithdraw() { return super.canWithdraw() && !state.isSpinning(); }

    @Override public void onLoad() {
        super.onLoad();
        follow();
    }

    @Override public void onUnload() {
        super.onUnload();
        turning = null;
    }

    private void follow() {
        if (getLevel() == null || isRemote()) return;
        boolean busy = state.isSpinning() || tune > 0;
        if (busy && turning == null) {
            turning = subscribeServerTick(this::turn);
        } else if (!busy && turning != null) {
            turning.unsubscribe();
            turning = null;
        }
    }

    private void turn() {
        if (state.tickSpin()) pay(state.lastResult());
        if (tune > 0) {
            int played = TUNE.length * NOTE - tune--;
            if (played % NOTE == 0) {
                getLevel().playSound(null, getBlockPos(), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 1, TUNE[played / NOTE]);
            }
        }
        setChanged();
        follow();
    }

    private void pay(SlotMachineResult result) {
        addBalance(result.reward());
        if (result.hasWin()) {
            tune = TUNE.length * NOTE;
            boost(result);
        }
        if (recordHolder() != null) records().spin(recordHolder(), result.bet(), result.reward());
        changed();
    }

    void spin(ServerPlayer player) {
        if (!state.canStart(balance()) || !state.startSpin(random(), rules)) return;
        takeBalance(state.bet());
        spinner = player.getUUID();
        begin(player);
        changed();
        follow();
    }

    /** Even a spin that the machine's removal cuts short pays. */
    @Override protected void cashOut() {
        if (!state.isSpinning()) return;
        while (!state.tickSpin()) ;
        addBalance(state.lastResult().reward());
    }

    private void boost(SlotMachineResult result) {
        if (!(getLevel() instanceof ServerLevel level) || random().nextDouble() >= BOOST_CHANCE || spinner == null) return;
        var player = level.getServer().getPlayerList().getPlayer(spinner);
        if (player == null) return;
        double win = Math.log(Math.max(1, result.reward() / (double) result.bet())) / Math.log(Math.max(2, rules.maxLineMultiplier()));
        double bet = Math.log10(result.bet()) / Math.log10(SlotMachineRules.DEFAULT_MAX_BET);
        double quality = (1 - BET_WEIGHT) * Math.clamp(win, 0, 1) + BET_WEIGHT * Math.clamp(bet, 0, 1);
        quality = Math.pow(Math.clamp(quality + (random().nextDouble() * 2 - 1) * JITTER, 0, 1), CURVE);
        var effect = quality >= LARGE ? GTOEffects.LARGE_MYSTERIOUS_BOOST : GTOEffects.MYSTERIOUS_BOOST;
        player.addEffect(new MobEffectInstance(effect, MIN_DURATION + (int) ((MAX_DURATION - MIN_DURATION) * quality),
                Math.clamp((int) (quality * MAX_AMPLIFIER), 1, MAX_AMPLIFIER), false, true));
        player.sendOverlayMessage(text("slots.bonus", effect.get().getDisplayName()));
    }

    @Override public InteractionResult onUseWithItem(ExtendedUseOnContext context) {
        return deposit(context) ? InteractionResult.SUCCESS : super.onUseWithItem(context);
    }

    /** Takes all coins of one kind from the inventory. */
    private void deposit(ServerPlayer player, int tier) {
        long count = 0;
        for (var stack : player.getInventory().getNonEquipmentItems()) {
            if (!stack.is(currency().item(tier))) continue;
            count += stack.getCount();
            stack.setCount(0);
        }
        addBalance(count * currency().value(tier));
    }

    private void setBet(int bet) {
        state.setBet(bet);
        changed();
    }

    @Override protected void side(Sheet sheet, GameWindow.View view) {
        var info = sheet.section(1);
        var last = state.lastResult();
        info.text(text("slots.last", last == null ? "—" : Component.literal(number(last.reward()))
                .append(Component.translatable("gtceu.universal.padded_parentheses",
                        "x" + FormattingUtil.formatNumbers((double) last.reward() / last.bet())))));
        info.text(text("slots.bet", number(state.bet())));
        var steps = sheet.section(3);
        for (int sign = 1; sign >= -1; sign -= 2) {
            for (int step : STEPS) {
                int change = sign * step;
                steps.button(Component.literal((sign > 0 ? "+" : "−") + step), (player, times) -> setBet(state.bet() + change * times))
                        .enabled(!state.isSpinning()).tip(text("slots.limits", number(SlotMachineRules.DEFAULT_BET),
                                number(SlotMachineRules.DEFAULT_MAX_BET)));
            }
        }
        sheet.section(1).button(text("slots.spin"), (player, times) -> spin(player)).enabled(state.canStart(balance()));
        var coins = sheet.section(text("slots.insert"), 4);
        for (int i = 0; i < currency().count(); i++) {
            int tier = i;
            var item = currency().item(i);
            int held = view.player.getInventory().countItem(item);
            if (held > 0) {
                coins.button(Component.empty(), (player, times) -> deposit(player, tier)).icon(new ItemStack(item, Math.min(held, 99)))
                        .tip(new ItemStack(item).getHoverName(), text("coin_value", number(currency().value(i))));
            }
        }
        if (coins.cells.isEmpty()) sheet.sections.remove(coins);
    }

    /** What each symbol pays for a run from the left, as multiples of the bet. */
    @Override protected void settings(Sheet sheet, GameWindow.View view) {
        int reels = rules.layout().reelCount();
        var table = sheet.section(text("slots.paylines", rules.layout().paylineCount()), reels);
        table.text(text("slots.symbol"));
        for (int run = 2; run <= reels; run++) table.text(Component.literal(String.valueOf(run)));
        for (var symbol : SlotSymbol.values()) {
            table.text(symbol.wild() ? text("slots.wild") : Component.empty()).icon(SlotSymbol.symbolItem(symbol)).tip(SlotSymbol.symbolName(symbol));
            for (int run = 2; run <= reels; run++) {
                table.text(symbol.wild() ? Component.empty() : Component.literal("x" + number(rules.multiplier(symbol, run))));
            }
        }
        sheet.section(1).text(text("slots.bonus_chance", FormattingUtil.formatNumbers(BOOST_CHANCE * 100)));
    }

    @Override public void writeBoard(RegistryFriendlyByteBuf buf, GameWindow.View view) {
        var layout = rules.layout();
        var cells = new int[layout.symbolCount()];
        var last = state.lastResult();
        for (int reel = 0; reel < layout.reelCount(); reel++) for (int row = 0; row < layout.visibleRows(); row++) {
            cells[layout.symbolIndex(reel, row)] = last == null ? reel + row
                    : last.symbolAt(reel, row).id() | (last.isWinningCell(reel, row) ? WINNING : 0);
        }
        buf.writeVarInt(layout.reelCount());
        buf.writeVarIntArray(cells);
        buf.writeBoolean(state.isSpinning());
    }
}
