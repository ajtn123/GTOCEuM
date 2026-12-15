// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/api/electrochemistry/IonAmount.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use a fixed ion set and Modern recipe data for the electroplating bath.
package dev.gtoceum.core.api.electrochemistry;

import java.util.Objects;

public record IonAmount(Ions ion, long amount) {
    public IonAmount {
        Objects.requireNonNull(ion);
        if (amount <= 0) throw new IllegalArgumentException("Ion amount must be positive");
    }
}
