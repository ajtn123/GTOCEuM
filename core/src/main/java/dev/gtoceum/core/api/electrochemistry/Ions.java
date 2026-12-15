// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/api/electrochemistry/Ions.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use a fixed ion set and Modern recipe data for the electroplating bath.
package dev.gtoceum.core.api.electrochemistry;

public enum Ions {
    PROTON(1), CHLORIDE(-1), SODIUM(1), RHODIUM(3), BERYLLIUM(2), CUPRIC(2), TITANIUM3(3),
    HYDROXIDE(-1), GOLD_CHLORIDE(-1), SUPERCRITICAL_OXYGEN(-2), ANIMIUM(-1);

    private final int charge;
    Ions(int charge) { this.charge = charge; }
    public int charge() { return charge; }
}
