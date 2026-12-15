// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/data/GTOFluidStorageKey.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core.
// - Keys use the gtoceum_core namespace. The data generator's language map is left out until the language files are
//   generated.
package dev.gtoceum.core.common.data;

import com.gregtechceu.gtceu.api.data.chemical.material.info.MaterialIconType;
import com.gregtechceu.gtceu.api.fluids.FluidState;
import com.gregtechceu.gtceu.api.fluids.store.FluidStorageKey;
import net.minecraft.resources.Identifier;

import dev.gtoceum.core.GtoceumCore;

public final class GTOFluidStorageKey {
    // %s Charged Electrolyte / %s储能电解液
    public static final FluidStorageKey ENERGY_STORAGE = key("energy_storage");
    // %s Discharged Electrolyte / %s释能电解液
    public static final FluidStorageKey ENERGY_RELEASE = key("energy_release");
    // High Pressure %s / 高压%s
    public static final FluidStorageKey HIGH_PRESSURE_GAS = key("high_pressure_gas");

    private GTOFluidStorageKey() {}

    private static FluidStorageKey key(String id) {
        return new FluidStorageKey(Identifier.fromNamespaceAndPath(GtoceumCore.ID, id),
                MaterialIconType.liquid,
                m -> m.getName() + "_" + id,
                m -> GtoceumCore.ID + ".fluid." + id,
                FluidState.LIQUID, 0);
    }
}
