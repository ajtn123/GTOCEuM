// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.mojang.logging.LogUtils;
import net.neoforged.fml.common.Mod;

import dev.gtoceum.core.api.data.material.GTOMaterialIconSet;
import dev.gtoceum.core.api.data.tag.GTOTagPrefix;
import dev.gtoceum.core.common.data.GTOElements;
import dev.gtoceum.core.common.data.GTOMaterials;

@Mod(GtoceumCore.ID)
public final class GtoceumCore {
    public static final String ID = "gtoceum_core";

    public GtoceumCore() {
        // Registrate entries must be declared before the registry events fire.
        GTOElements.init();
        GTOMaterialIconSet.init();
        GTOMaterials.init();
        GTOTagPrefix.init();
        LogUtils.getLogger().info("GTOCEuM Core initialized");
    }
}
