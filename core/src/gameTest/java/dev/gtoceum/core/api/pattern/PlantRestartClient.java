// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.pattern;

import com.gregtechceu.gtceu.api.machine.MetaMachine;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.client.menu.OdysseyMenus;
import dev.gtoceum.core.common.chemistry.ChemicalPlantMachine;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.PrimaryLevelData;

import java.util.concurrent.CompletableFuture;

/** Close the disposable gallery world and reopen its on-disk save before touching the paid orders. */
public final class PlantRestartClient {
    public static final String SHOT = "window_plant_restart";
    private enum Step { SAVE, CLOSE, TITLE, JOIN, CHECK, READY, RESUME, CANCELLED }

    private Step step = Step.SAVE;
    private CompletableFuture<Void> task;
    private int waited;

    public static ChemicalPlantMachine prepare(ServerLevel level, BlockPos pos) {
        var factory = new FactoryLines(level);
        factory.plantChambers(factory.startPlant(pos.east(32)));
        GtoceumCore.LOGGER.info("Plant pressure, vacuum and chamber routing passed");
        return PlantRecoveryTest.prepare(level, pos);
    }

    public boolean rejoined(Minecraft mc, BlockPos pos) {
        var server = mc.getSingleplayerServer();
        if (task != null) {
            if (!task.isDone()) return false;
            task.join();
            task = null;
        }
        switch (step) {
            case SAVE -> {
                if (!server.getWorldPath(LevelResource.ROOT).normalize().getFileName().toString().equals("effects"))
                    throw new IllegalStateException("Expected the disposable effects save");
                step = Step.CLOSE;
                task = server.submit(() -> {
                    PlantRecoveryTest.verify(server.overworld(), pos, false);
                    // The generated flat test world uses the same experimental registries on both starts.
                    if (server.getWorldData() instanceof PrimaryLevelData data) data.withConfirmedWarning(true);
                    if (!server.saveEverything(true, true, true)) throw new IllegalStateException("Plant save failed");
                });
            }
            case CLOSE -> {
                step = Step.TITLE;
                mc.disconnectFromWorld(ClientLevel.DEFAULT_QUIT_MESSAGE);
                if (!server.isShutdown() || mc.getSingleplayerServer() != null || mc.level != null)
                    throw new IllegalStateException("The original integrated server did not shut down");
                GtoceumCore.LOGGER.info("Saved paid Chemical Plant and closed the integrated server");
            }
            case TITLE -> {
                if (!OdysseyMenus.isTitle(mc.screen) || mc.getOverlay() != null) return false;
                step = Step.JOIN;
                mc.createWorldOpenFlows().openWorld("effects", () -> step = Step.CANCELLED);
            }
            case JOIN -> {
                if (++waited > 2400) throw new IllegalStateException("Plant world did not reopen at " + mc.screen);
                if (server == null || mc.level == null || mc.player == null || mc.gameMode == null
                        || !(MetaMachine.getMachine(mc.level, pos) instanceof ChemicalPlantMachine plant)
                        || !plant.isFormed()) return false;
                step = Step.CHECK;
                task = server.submit(() -> PlantRecoveryTest.verify(server.overworld(), pos, false));
            }
            case CHECK -> {
                GtoceumCore.LOGGER.info("Reopened Chemical Plant with paused A and held B");
                mc.options.hideGui = true;
                step = Step.READY;
            }
            case READY -> { return true; }
            case CANCELLED -> throw new IllegalStateException("Cancelled loading the saved Chemical Plant");
            default -> throw new IllegalStateException("Unexpected restart step " + step);
        }
        return false;
    }

    /** Keep both paid batches intact until the screenshot writer has finished. */
    public boolean resume(Minecraft mc, BlockPos pos) {
        if (step == Step.READY) {
            step = Step.RESUME;
            var server = mc.getSingleplayerServer();
            task = server.submit(() -> PlantRecoveryTest.verify(server.overworld(), pos, true));
        }
        if (!task.isDone()) return false;
        task.join();
        GtoceumCore.LOGGER.info("Saved Chemical Plant resumed and delivered both paid orders exactly once");
        return true;
    }
}
