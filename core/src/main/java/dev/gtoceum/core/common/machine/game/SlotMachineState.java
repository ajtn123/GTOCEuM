// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/common/machine/noenergy/game/slotMachine/SlotMachineState.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: New package, without GTOCore's comments. Saved with Mojang codecs.
package dev.gtoceum.core.common.machine.game;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.RandomSource;

import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.Optional;

public final class SlotMachineState {

    public static final Codec<SlotMachineState> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("bet").forGetter(SlotMachineState::bet),
            Codec.INT.optionalFieldOf("ticks", 0).forGetter(state -> state.spinTicksRemaining),
            SlotMachineResult.CODEC.optionalFieldOf("pending").forGetter(state -> Optional.ofNullable(state.pendingResult)),
            SlotMachineResult.CODEC.optionalFieldOf("last").forGetter(state -> Optional.ofNullable(state.lastResult)))
            .apply(i, (bet, ticks, pending, last) -> new SlotMachineState(bet, ticks, pending.orElse(null), last.orElse(null))));

    private int bet;
    private int spinTicksRemaining;
    private SlotMachineResult pendingResult;
    private SlotMachineResult lastResult;

    public SlotMachineState() {
        this.bet = SlotMachineRules.DEFAULT_BET;
    }

    private SlotMachineState(int bet, int spinTicksRemaining, SlotMachineResult pendingResult,
                             SlotMachineResult lastResult) {
        this.bet = SlotMachineRules.clampBet(bet);
        this.pendingResult = pendingResult;
        this.spinTicksRemaining = pendingResult == null ? 0 : Math.max(0, spinTicksRemaining);
        this.lastResult = lastResult;
    }

    public boolean isSpinning() {
        return pendingResult != null;
    }

    public void setBet(int bet) {
        if (isSpinning()) return;
        this.bet = SlotMachineRules.clampBet(bet);
    }

    public boolean canStart(long balance) {
        return !isSpinning() && balance >= bet;
    }

    public boolean startSpin(RandomSource random, SlotMachineRules rules) {
        Objects.requireNonNull(random, "random");
        if (isSpinning()) return false;
        pendingResult = rules.spin(random, bet);
        spinTicksRemaining = rules.spinTicks();
        return true;
    }

    public boolean tickSpin() {
        if (!isSpinning()) return false;
        if (--spinTicksRemaining > 0) return false;
        lastResult = pendingResult;
        pendingResult = null;
        spinTicksRemaining = 0;
        return true;
    }

    public int bet() {
        return bet;
    }

    public @Nullable SlotMachineResult lastResult() {
        return lastResult;
    }
}
