// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/api/electrochemistry/ReactionBalance.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Scale both sides before rounding storage down to whole Modern fluid units.
package dev.gtoceum.core.api.electrochemistry;

import java.math.BigInteger;

public record ReactionBalance(long firstMultiplier, long secondMultiplier) {
    public static ReactionBalance cross(long firstCharge, long secondCharge) {
        if (firstCharge == 0 || secondCharge == 0 || firstCharge == Long.MIN_VALUE ||
                secondCharge == Long.MIN_VALUE || (firstCharge > 0) == (secondCharge > 0)) return null;
        long a = Math.abs(secondCharge);
        long b = Math.abs(firstCharge);
        long divisor = gcd(a, b);
        return new ReactionBalance(a / divisor, b / divisor);
    }

    public record Charge(ReactionBalance balance, int millibuckets) {}

    /** Increase the minimum charge-balanced batch only when it would store less than one mB. */
    public static Charge fuel(long firstCharge, long secondCharge, boolean firstIsFuel,
                              long energy, long density, int percent) {
        var pair = cross(firstCharge, secondCharge);
        if (pair == null || percent <= 0 || energy <= 0 || density <= 0) return null;
        long x = Math.multiplyExact(pair.firstMultiplier, firstIsFuel ? 100 : percent);
        long y = Math.multiplyExact(pair.secondMultiplier, firstIsFuel ? percent : 100);
        long divisor = gcd(x, y);
        x /= divisor;
        y /= divisor;
        var available = BigInteger.valueOf(energy).multiply(BigInteger.valueOf(firstIsFuel ? x : y))
                .multiply(BigInteger.valueOf(percent));
        var unit = BigInteger.valueOf(density).multiply(BigInteger.valueOf(100));
        var scale = unit.add(available).subtract(BigInteger.ONE).divide(available);
        var stored = available.multiply(scale).divide(unit);
        var limit = BigInteger.valueOf(Integer.MAX_VALUE);
        if (stored.compareTo(limit) > 0 || scale.multiply(BigInteger.valueOf(Math.max(x, y))).compareTo(limit) > 0) {
            return null;
        }
        return new Charge(new ReactionBalance(x * scale.longValueExact(), y * scale.longValueExact()), stored.intValueExact());
    }

    private static long gcd(long a, long b) {
        while (b != 0) {
            long remainder = a % b;
            a = b;
            b = remainder;
        }
        return a;
    }
}
