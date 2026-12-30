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
import net.minecraft.world.phys.Vec3;

import java.util.Set;
import java.util.concurrent.CompletableFuture;

/** Leave the Plant's chunk, return, then reopen the on-disk save before releasing either order. */
public final class PlantRestartClient {
    public static final String SHOT = "window_plant_restart";
    private enum Step { LEAVE, AWAY, RETURN, SAVE, CLOSE, TITLE, JOIN, CHECK, READY, RESUME, CANCELLED }

    private Step step = Step.LEAVE;
    private CompletableFuture<Void> task;
    private int waited;
    private ChemicalPlantMachine original;
    private Vec3 camera;
    private float yaw, pitch;
    private boolean unloaded;
    private boolean reformed;
    private int pendingRemoval;
    private String waitingFor = "the Plant chunk to unload";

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
            case LEAVE -> {
                if (!server.getWorldPath(LevelResource.ROOT).normalize().getFileName().toString().equals("effects"))
                    throw new IllegalStateException("Expected the disposable effects save");
                var id = mc.player.getUUID();
                step = Step.AWAY;
                task = server.submit(() -> {
                    var level = server.overworld();
                    PlantRecoveryTest.verify(level, pos, false);
                    original = (ChemicalPlantMachine) MetaMachine.getMachine(level, pos);
                    var player = server.getPlayerList().getPlayer(id);
                    camera = player.position();
                    yaw = player.getYRot();
                    pitch = player.getXRot();
                    player.teleportTo(level, camera.x - 1024, camera.y, camera.z, Set.of(), yaw, pitch, true);
                });
            }
            case AWAY -> {
                if (++waited > 1200) throw new IllegalStateException("Still waiting for " + waitingFor);
                if (!unloaded) {
                    task = server.submit(() -> {
                        var chunks = server.overworld().getChunkSource();
                        // A missing chunk can still be queued for unload. Returning then can keep the old Plant alive.
                        if (chunks.getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) != null) return;
                        if (!original.isRemoved()) {
                            pendingRemoval++;
                            waitingFor = "the original Plant to be removed";
                            return;
                        }
                        unloaded = true;
                        GtoceumCore.LOGGER.info("Original Chemical Plant removed before return to {} after {} " +
                                "checks with an absent chunk and a live controller", pos, pendingRemoval);
                    });
                    return false;
                }
                var id = mc.player.getUUID();
                step = Step.RETURN;
                waitingFor = "the Plant chunk to reload";
                waited = 0;
                task = server.submit(() -> {
                    server.getPlayerList().getPlayer(id)
                            .teleportTo(server.overworld(), camera.x, camera.y, camera.z, Set.of(), yaw, pitch, true);
                });
            }
            case RETURN -> {
                if (++waited > 1200) throw new IllegalStateException("Still waiting for " + waitingFor);
                if (!reformed) {
                    task = server.submit(() -> {
                        var level = server.overworld();
                        if (level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null) return;
                        waitingFor = "a replacement Chemical Plant";
                        if (!(level.getBlockEntity(pos) instanceof ChemicalPlantMachine plant) || plant == original) return;
                        waitingFor = "the replacement Plant to attach its chamber ports";
                        if (!PlantRecoveryTest.attached(plant)) return;
                        PlantRecoveryTest.verify(level, pos, false);
                        original = null;
                        reformed = true;
                    });
                    return false;
                }
                GtoceumCore.LOGGER.info("Chemical Plant chunk unloaded and reformed with paused A and held B");
                waited = 0;
                step = Step.SAVE;
            }
            case SAVE -> {
                step = Step.CLOSE;
                task = server.submit(() -> {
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
                        || !plant.isFormed() || plant.getPartPositions().length == 0) return false;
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
