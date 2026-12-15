// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/api/machine/part/IRadiationHatch.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core.
package dev.gtoceum.core.api.machine.part;

/** A part that gives its multiblock a radiation dose, in sieverts. */
public interface IRadiationHatch {

    int getRadioactivity();
}
