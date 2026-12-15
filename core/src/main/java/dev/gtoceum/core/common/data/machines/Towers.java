// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/data/machines/Towers.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core and built on GTOCEuM's structure stand-ins: the tower is a GregTech
//   Modern 8 repeatable slice, and a machine reads its layer count with Structure.towerLayers in place of the
//   parameter key.
package dev.gtoceum.core.common.data.machines;

import dev.gtoceum.core.api.pattern.ParamKey;
import dev.gtoceum.core.api.pattern.Piece;
import dev.gtoceum.core.api.pattern.Slot;

final class Towers {

    private Towers() {}

    /** {@code layer}, from {@code min} to {@code max} times on top of the structure, then {@code top}. */
    static Slot layers(Piece layer, Piece top, ParamKey count, int min, int max) {
        return Slot.tower(layer, top, min, max);
    }
}
