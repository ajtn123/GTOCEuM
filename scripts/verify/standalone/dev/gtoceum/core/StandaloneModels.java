// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.GTCEu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/** Opt-in GT8 test client. Only the Chemistry profile needs a world for the creative inventory. */
@EventBusSubscriber(modid = GTCEu.MOD_ID, value = Dist.CLIENT)
public final class StandaloneModels {
    private static CompletableFuture<Void> reload;
    private static Map<Identifier, ControllerModels.Appearance> before;
    private static long started;
    private static boolean opening, done;

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (done || !Boolean.getBoolean("gtoceum.smoke.models")) return;
        var mc = Minecraft.getInstance();
        try {
            if (started == 0) started = System.nanoTime();
            if (mc.screen instanceof DisconnectedScreen ||
                    mc.screen instanceof net.neoforged.neoforge.client.gui.LoadingErrorScreen ||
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
            if (chemistry) {
                // Item components are bound during login. Building stacks on the title screen is too early.
                if (!opening && mc.screen instanceof TitleScreen) {
                    opening = true;
                    mc.createWorldOpenFlows().createFreshLevel("equipment", new LevelSettings("equipment",
                            GameType.CREATIVE, LevelSettings.DifficultySettings.DEFAULT, true,
                            WorldDataConfiguration.DEFAULT), new WorldOptions(1, false, false),
                            registries -> registries.lookupOrThrow(Registries.WORLD_PRESET)
                                    .getOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), mc.screen);
                    return;
                }
                if (mc.level == null || mc.player == null || mc.screen != null || mc.player.tickCount < 20) return;
                // Change operator visibility on the second pass to invalidate the tab contents cache.
                CreativeModeTabs.tryRebuildTabContents(mc.level.enabledFeatures(), reload != null, mc.level.registryAccess());
                ControllerModels.checkEquipmentTab(true);
            }
            ControllerModels.check(mc, chemistry, false);
            var fluids = ControllerModels.fluids(mc);
            if (before != null && !before.equals(fluids))
                throw new IllegalStateException("Fluid textures or tints changed across a resource reload");
            GTCEu.LOGGER.info("Standalone controller models passed {} reload, Chemistry={}, fluid models={}",
                    reload == null ? "before" : "after", chemistry, fluids.size());
            if (reload == null) {
                before = fluids;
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
