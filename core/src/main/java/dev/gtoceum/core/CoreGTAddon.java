// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.api.addon.GTAddon;
import com.gregtechceu.gtceu.api.addon.IGTAddon;
import com.gregtechceu.gtceu.api.registry.registrate.GTRegistrate;

/** Registers GTOCEuM Core with GregTech Modern as an addon. */
@GTAddon(GtoceumCore.ID)
public final class CoreGTAddon implements IGTAddon {
    @Override
    public GTRegistrate getRegistrate() {
        return CoreRegistration.REGISTRATE;
    }
}
