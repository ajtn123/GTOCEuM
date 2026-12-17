// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.api.registry.registrate.GTRegistrate;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;

/** GTOCEuM Core's registrate. GregTech Modern registers its event listeners when it is created. */
public final class CoreRegistration {
    public static final GTRegistrate REGISTRATE = GTRegistrate.create(GtoceumCore.ID)
            // GregTech's tab generators already feed the vanilla search tab.
            .defaultCreativeTab((ResourceKey<CreativeModeTab>) null);

    private CoreRegistration() {}
}
