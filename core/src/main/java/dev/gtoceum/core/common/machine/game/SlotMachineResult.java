// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/common/machine/noenergy/game/slotMachine/SlotMachineResult.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: New package, without GTOCore's comments. Saved with Mojang codecs.
package dev.gtoceum.core.common.machine.game;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.gtoceum.core.common.machine.game.SlotMachineLayout.Payline;

import java.util.Arrays;
import java.util.Objects;

public final class SlotMachineResult {

    static final Codec<SlotMachineResult> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("layout").forGetter(result -> result.layout.id()),
            Codec.INT.fieldOf("bet").forGetter(SlotMachineResult::bet),
            Codec.LONG.fieldOf("reward").forGetter(SlotMachineResult::reward),
            Codec.INT.listOf().fieldOf("symbols").forGetter(result -> Arrays.stream(result.symbols).map(SlotSymbol::id).toList()),
            WinningLine.CODEC.listOf().fieldOf("lines").forGetter(result -> Arrays.asList(result.winningLines)))
            .apply(i, (layout, bet, reward, symbols, lines) -> fromEncoded(layout, bet, reward,
                    symbols.stream().mapToInt(Integer::intValue).toArray(), lines.toArray(WinningLine[]::new))));

    private final int bet;
    private final long reward;
    private final SlotMachineLayout layout;
    private final SlotSymbol[] symbols;
    private final WinningLine[] winningLines;

    SlotMachineResult(SlotMachineLayout layout, int bet, long reward, SlotSymbol[] symbols, WinningLine[] winningLines, int lineCount) {
        if (bet < SlotMachineRules.DEFAULT_BET) throw new IllegalArgumentException("bet is below the minimum");
        if (reward < 0) throw new IllegalArgumentException("reward must not be negative");
        Objects.requireNonNull(symbols, "symbols");
        Objects.requireNonNull(winningLines, "winningLines");
        if (symbols.length != layout.symbolCount()) {
            throw new IllegalArgumentException("visible symbol count must match the layout");
        }
        this.bet = bet;
        this.reward = reward;
        this.layout = layout;
        this.symbols = Arrays.copyOf(symbols, symbols.length);
        for (SlotSymbol symbol : this.symbols) {
            Objects.requireNonNull(symbol, "symbol");
        }
        if (lineCount < 0 || lineCount > winningLines.length) throw new IllegalArgumentException("Invalid winning line count");
        this.winningLines = Arrays.copyOf(winningLines, lineCount);
        for (WinningLine line : this.winningLines) {
            Objects.requireNonNull(line, "line");
            if (line.payline().rowCount() != layout.reelCount()) {
                throw new IllegalArgumentException("winning line must match the layout");
            }
        }
    }

    public int bet() {
        return bet;
    }

    public long reward() {
        return reward;
    }

    SlotMachineLayout layout() {
        return layout;
    }

    public boolean hasWin() {
        return reward > 0;
    }

    public SlotSymbol symbolAt(int reel, int row) {
        return symbols[layout.symbolIndex(reel, row)];
    }

    public boolean isWinningCell(int reel, int row) {
        for (WinningLine line : winningLines) {
            if (line.reward() > 0 && reel < line.matchCount() && line.payline().row(reel) == row) return true;
        }
        return false;
    }

    private static SlotMachineResult fromEncoded(int layoutId, int bet, long reward, int[] encodedSymbols, WinningLine[] lines) {
        SlotMachineLayout layout = SlotMachineLayout.byId(layoutId);
        SlotSymbol[] loadedSymbols = new SlotSymbol[layout.symbolCount()];
        for (int i = 0; i < loadedSymbols.length; i++) {
            loadedSymbols[i] = i < encodedSymbols.length ? SlotSymbol.byId(encodedSymbols[i]) : SlotSymbol.SYMBOL0;
        }
        int lineCount = 0;
        for (WinningLine line : lines) {
            if (line.payline().rowCount() == layout.reelCount()) lines[lineCount++] = line;
        }
        return new SlotMachineResult(layout, Math.max(SlotMachineRules.DEFAULT_BET, bet), Math.max(0L, reward), loadedSymbols, lines, lineCount);
    }

    record WinningLine(Payline payline, SlotSymbol symbol, int matchCount, int multiplier, long reward) {

        private static final Codec<WinningLine> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("payline").forGetter(line -> line.payline.id()),
                Codec.INT.fieldOf("symbol").forGetter(line -> line.symbol.id()),
                Codec.intRange(2, SlotMachineLayout.MAX_REEL_COUNT).fieldOf("count").forGetter(WinningLine::matchCount),
                Codec.INT.fieldOf("multiplier").forGetter(WinningLine::multiplier),
                Codec.LONG.fieldOf("reward").forGetter(WinningLine::reward))
                .apply(i, (payline, symbol, count, multiplier, reward) -> new WinningLine(
                        Payline.byId(payline), SlotSymbol.byId(symbol), count, Math.max(1, multiplier), Math.max(0L, reward))));

        WinningLine {
            if (payline == null) throw new IllegalArgumentException("payline must not be null");
            if (symbol == null) throw new IllegalArgumentException("symbol must not be null");
            if (matchCount < 2 || matchCount > SlotMachineLayout.MAX_REEL_COUNT) {
                throw new IllegalArgumentException("matchCount must fit a layout");
            }
            if (multiplier <= 0) throw new IllegalArgumentException("multiplier must be positive");
            if (reward < 0) throw new IllegalArgumentException("reward must not be negative");
        }
    }
}
