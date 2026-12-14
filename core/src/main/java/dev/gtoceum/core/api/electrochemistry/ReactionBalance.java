// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore) at c63ceb70:
// src/main/java/com/gtocore/api/electrochemistry/ReactionBalance.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use a fixed ion set and Modern recipe data for the electroplating bath.
package dev.gtoceum.core.api.electrochemistry;

public record ReactionBalance(long firstMultiplier, long secondMultiplier) {
    public static ReactionBalance cross(long firstCharge, long secondCharge) {
        if (firstCharge == 0 || secondCharge == 0 || firstCharge == Long.MIN_VALUE ||
                secondCharge == Long.MIN_VALUE || (firstCharge > 0) == (secondCharge > 0)) return null;
        long a = Math.abs(secondCharge);
        long b = Math.abs(firstCharge);
        long divisor = gcd(a, b);
        return new ReactionBalance(a / divisor, b / divisor);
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
