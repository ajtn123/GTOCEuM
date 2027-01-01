// SPDX-License-Identifier: MIT
package dev.gtoceum.core.client;

import com.gregtechceu.gtceu.client.renderer.machine.DynamicRenderManager;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.client.effect.MachineEffect;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;

/** The part of the core that only a client constructs. Machine models name the render types, so they come first. */
@Mod(value = GtoceumCore.ID, dist = Dist.CLIENT)
public final class CoreClient {

    public CoreClient() {
        DynamicRenderManager.register(GtoceumCore.id("effect"), MachineEffect.TYPE);
        if (net.neoforged.fml.ModList.get().isLoaded("fusion")) FusionFaces.install();
    }
}
