package dev.gtoceum.core;

import com.mojang.logging.LogUtils;
import net.neoforged.fml.common.Mod;

@Mod(GtoceumCore.ID)
public final class GtoceumCore {
    public static final String ID = "gtoceum_core";

    public GtoceumCore() {
        LogUtils.getLogger().info("GTOCEuM Core initialized");
    }
}
