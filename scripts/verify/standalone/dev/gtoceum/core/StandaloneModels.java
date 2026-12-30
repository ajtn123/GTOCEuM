// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.GTCEu;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/** Opt-in GT8 test client. Check the loaded models without creating a world or depending on Core. */
@EventBusSubscriber(modid = GTCEu.MOD_ID, value = Dist.CLIENT)
public final class StandaloneModels {
    private static CompletableFuture<Void> reload;
    private static long started;
    private static boolean done;

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (done || !Boolean.getBoolean("gtoceum.smoke.models")) return;
        var mc = Minecraft.getInstance();
        try {
            if (started == 0) started = System.nanoTime();
            if (mc.screen instanceof net.neoforged.neoforge.client.gui.LoadingErrorScreen ||
                    System.nanoTime() - started > TimeUnit.MINUTES.toNanos(10))
                throw new IllegalStateException("Cannot finish client loading at " + mc.screen);
            if (!mc.isGameLoadFinished() || mc.getOverlay() != null) return;
            if (reload != null) {
                if (!reload.isDone()) return;
                reload.join();
            }
            boolean chemistry = Boolean.getBoolean("gtoceum.smoke.chemistry");
            if (ModList.get().isLoaded("gregtech_chemistry") != chemistry || ModList.get().isLoaded("gtoceum_core"))
                throw new IllegalStateException("Unexpected mods for the standalone model check");
            ControllerModels.check(mc, chemistry, false);
            GTCEu.LOGGER.info("Standalone controller models passed {} reload, Chemistry={}",
                    reload == null ? "before" : "after", chemistry);
            if (reload == null) {
                reload = mc.reloadResourcePacks();
                return;
            }
        } catch (Throwable failure) {
            GTCEu.LOGGER.error("Standalone controller models failed", failure);
        }
        done = true;
        mc.stop();
    }
}
