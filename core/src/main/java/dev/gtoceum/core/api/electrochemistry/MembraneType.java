// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/api/electrochemistry/MembraneType.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use a fixed ion set and Modern recipe data for the electroplating bath.
package dev.gtoceum.core.api.electrochemistry;

public enum MembraneType {
    PROTON, CATION, ANION;

    public boolean permits(Ions ion) {
        return this == (ion == Ions.PROTON ? PROTON : ion.charge() > 0 ? CATION : ANION);
    }
}
