// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/common/machine/noenergy/game/slotMachine/SlotMachineRules.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: New package, without GTOCore's comments.
package dev.gtoceum.core.common.machine.game;

import dev.gtoceum.core.common.machine.game.SlotMachineLayout.Payline;
import dev.gtoceum.core.common.machine.game.SlotMachineResult.WinningLine;

import net.minecraft.util.RandomSource;

import java.util.Arrays;
import java.util.Objects;

public final class SlotMachineRules {

    public static final int DEFAULT_BET = 5;
    public static final int DEFAULT_MAX_BET = 78125;

    private static final int[] TIER_SYMBOL_COUNTS = { 46, 10, 10, 14, 9, 5, 3, 1, 1 };

    private static final int[][] WIDE_SYMBOL_COUNTS = {
            { 42, 12, 12, 14, 9, 5, 3, 1, 2 },
            { 12, 42, 12, 14, 9, 5, 3, 1, 2 },
            { 12, 12, 42, 14, 9, 5, 3, 1, 2 },
            { 42, 12, 12, 14, 9, 5, 3, 1, 2 },
            { 12, 42, 12, 14, 9, 5, 3, 1, 2 },
    };

    private static final int[][] WIDE_PAYTABLE = {
            { 2, 2, 2, 3, 4, 6, 15, 25, 0 },
            { 4, 4, 4, 12, 20, 25, 60, 200, 0 },
            { 10, 10, 10, 30, 80, 150, 300, 800, 0 },
    };

    public static final SlotMachineRules CLASSIC = new SlotMachineRules(SlotMachineLayout.CLASSIC, classicReels(), classicPaytable());
    public static final SlotMachineRules WIDE = new SlotMachineRules(SlotMachineLayout.WIDE, wideReels(), widePaytable());

    private final SlotSymbol[][] reelStrips;
    private final SlotMachineLayout layout;
    private final int[][] paytable;
    private final int maxLineMultiplier;

    private SlotMachineRules(SlotMachineLayout layout, SlotSymbol[][] reelStrips, int[][] paytable) {
        if (DEFAULT_BET < 1 || DEFAULT_MAX_BET < DEFAULT_BET) throw new IllegalArgumentException("Invalid bet range");
        this.layout = layout;
        this.reelStrips = reelStrips;
        this.paytable = paytable;
        int maxMultiplier = 0;
        for (int[] multipliers : paytable) {
            for (int multiplier : multipliers) {
                maxMultiplier = Math.max(maxMultiplier, multiplier);
            }
        }
        this.maxLineMultiplier = maxMultiplier;
        if ((long) DEFAULT_MAX_BET * maxMultiplier > Long.MAX_VALUE / layout.paylines().length) {
            throw new IllegalArgumentException("Maximum bet and payline count would overflow total rewards");
        }
    }

    SlotMachineLayout layout() {
        return layout;
    }

    int maxLineMultiplier() {
        return maxLineMultiplier;
    }

    int spinTicks() {
        return layout.spinTicks();
    }

    public int multiplier(SlotSymbol symbol, int matchCount) {
        return paytable[matchCount][symbol.id()];
    }

    private static SlotSymbol[][] classicReels() {
        int[] leftCounts = TIER_SYMBOL_COUNTS;
        SlotSymbol[][] reels = new SlotSymbol[SlotMachineLayout.CLASSIC.reelCount()][];
        for (int reel = 0; reel < reels.length; reel++) {
            int[] counts = Arrays.copyOf(leftCounts, leftCounts.length);
            counts[0] = leftCounts[reel];
            counts[reel] = leftCounts[0];
            reels[reel] = createReel(SlotMachineLayout.CLASSIC, counts, reel);
        }
        return reels;
    }

    private static SlotSymbol[][] wideReels() {
        SlotSymbol[][] reels = new SlotSymbol[WIDE_SYMBOL_COUNTS.length][];
        for (int reel = 0; reel < reels.length; reel++) {
            reels[reel] = createReel(SlotMachineLayout.WIDE, WIDE_SYMBOL_COUNTS[reel], reel);
        }
        return reels;
    }

    private static int[][] classicPaytable() {
        int[][] table = new int[SlotMachineLayout.MAX_REEL_COUNT + 1][SlotSymbol.count()];
        for (int i = 0; i < SlotSymbol.count(); i++) {
            SlotSymbol symbol = SlotSymbol.byId(i);
            table[2][i] = symbol.twoMatchMultiplier();
            table[3][i] = symbol.threeMatchMultiplier();
        }
        return table;
    }

    private static int[][] widePaytable() {
        int[][] table = new int[SlotMachineLayout.MAX_REEL_COUNT + 1][SlotSymbol.count()];
        for (int i = 0; i < WIDE_PAYTABLE.length; i++) {
            System.arraycopy(WIDE_PAYTABLE[i], 0, table[i + 3], 0, SlotSymbol.count());
        }
        return table;
    }

    static int clampBet(int bet) {
        return Math.clamp(bet, DEFAULT_BET, DEFAULT_MAX_BET);
    }

    SlotMachineResult spin(RandomSource random, int bet) {
        Objects.requireNonNull(random, "random");
        int clampedBet = clampBet(bet);
        SlotSymbol[] symbols = new SlotSymbol[layout.symbolCount()];
        for (int reel = 0; reel < layout.reelCount(); reel++) {
            SlotSymbol[] strip = reelStrips[reel];
            int stop = random.nextInt(strip.length);
            for (int row = 0; row < layout.visibleRows(); row++) {
                symbols[layout.symbolIndex(reel, row)] = strip[(stop + row) % strip.length];
            }
        }

        Payline[] paylines = layout.paylines();
        WinningLine[] lines = new WinningLine[paylines.length];
        int lineCount = 0;
        long reward = 0;
        for (Payline payline : paylines) {
            SlotSymbol target = chooseTarget(symbols, payline);
            int matchCount = matchCount(symbols, payline, target);
            int multiplier = multiplier(target, matchCount);
            if (multiplier <= 0) continue;
            long lineReward = (long) clampedBet * multiplier;
            lines[lineCount++] = new WinningLine(payline, target, matchCount, multiplier, lineReward);
            reward += lineReward;
        }
        return new SlotMachineResult(layout, clampedBet, reward, symbols, lines, lineCount);
    }

    private SlotSymbol chooseTarget(SlotSymbol[] symbols, Payline payline) {
        for (int reel = 0; reel < layout.reelCount(); reel++) {
            SlotSymbol symbol = symbols[layout.symbolIndex(reel, payline.row(reel))];
            if (!symbol.wild()) return symbol;
        }
        return SlotSymbol.SYMBOL7;
    }

    private int matchCount(SlotSymbol[] symbols, Payline payline, SlotSymbol target) {
        int count = 0;
        for (int reel = 0; reel < layout.reelCount(); reel++) {
            SlotSymbol symbol = symbols[layout.symbolIndex(reel, payline.row(reel))];
            if (!symbol.wild() && symbol != target) break;
            count++;
        }
        return count;
    }

    private static SlotSymbol[] createReel(SlotMachineLayout layout, int[] symbolCounts, long layoutSeed) {
        int size = 0;
        int symbolCount = SlotSymbol.count();
        if (symbolCounts.length != symbolCount) throw new IllegalArgumentException("A count is required for every symbol");
        for (int count : symbolCounts) {
            if (count < 0) throw new IllegalArgumentException("Symbol counts must not be negative");
            size = Math.addExact(size, count);
        }
        if (size < layout.visibleRows()) throw new IllegalArgumentException("A reel strip must contain at least one visible window");
        int[] placed = new int[symbolCount];
        double[] phases = new double[symbolCount];
        RandomSource layoutRandom = RandomSource.create(layoutSeed);
        int dominantId = 0;
        for (int i = 0; i < symbolCount; i++) {
            phases[i] = layoutRandom.nextDouble();
            if (symbolCounts[i] > symbolCounts[dominantId]) dominantId = i;
        }
        SlotSymbol[] strip = new SlotSymbol[size];
        for (int index = 0; index < size; index++) {
            int selected = -1;
            double earliestPosition = Double.POSITIVE_INFINITY;
            for (int i = 0; i < symbolCount; i++) {
                if (placed[i] >= symbolCounts[i]) continue;
                double position = (placed[i] + phases[i]) / symbolCounts[i];
                if (position < earliestPosition) {
                    selected = i;
                    earliestPosition = position;
                }
            }
            strip[index] = SlotSymbol.byId(selected);
            placed[selected]++;
        }
        int dominantCount = symbolCounts[dominantId];
        int otherCount = size - dominantCount;
        if (3L * dominantCount > size && dominantCount <= 2L * otherCount) {
            SlotSymbol dominant = SlotSymbol.byId(dominantId);
            SlotSymbol[] dispersed = new SlotSymbol[size];
            int index = 0;
            int otherPlaced = 0;
            int dominantPlaced = 0;
            for (SlotSymbol symbol : strip) {
                if (symbol == dominant) continue;
                dispersed[index++] = symbol;
                int target = (int) ((long) ++otherPlaced * dominantCount / otherCount);
                while (dominantPlaced < target) {
                    dispersed[index++] = dominant;
                    dominantPlaced++;
                }
            }
            strip = dispersed;
        }
        return strip;
    }
}
