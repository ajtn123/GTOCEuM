// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.space;

import dev.architectury.networking.NetworkManager;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.api.research.TeamResearch;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.exodusstudio.stellaris.common.data.PlanetsData;
import org.exodusstudio.stellaris.common.entities.vehicles.LanderEntity;
import org.exodusstudio.stellaris.common.entities.vehicles.RocketEntity;
import org.exodusstudio.stellaris.common.modules.rocket.RocketModules;
import org.exodusstudio.stellaris.common.network.packets.TeleportToPlanetPacket;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/** Opt-in integrated server check in a disposable staged client profile. */
@EventBusSubscriber(modid = GtoceumCore.ID, value = Dist.CLIENT)
public final class SurvivalFlight {
    private enum Phase { TITLE, JOIN, DISCOVERY, MOON, RETURN, EARTH, DONE }
    private static Phase phase = Phase.TITLE;
    private static long start;
    private static Object lastScreen;
    private static CompletableFuture<Void> setup;

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("gtoceum.verify.flight") || phase == Phase.DONE) return;
        var mc = Minecraft.getInstance();
        try {
            if (start == 0) start = System.nanoTime();
            if (mc.screen instanceof net.minecraft.client.gui.screens.DisconnectedScreen ||
                    mc.screen instanceof net.neoforged.neoforge.client.gui.LoadingErrorScreen)
                throw new IllegalStateException("Unexpected client screen " + mc.screen);
            if (lastScreen != mc.screen) {
                lastScreen = mc.screen;
                GtoceumCore.LOGGER.info("Survival flight screen {}", mc.screen);
            }
            if (System.nanoTime() - start > TimeUnit.MINUTES.toNanos(4))
                throw new IllegalStateException("Timed out in " + phase + " screen=" + mc.screen);
            if (phase == Phase.TITLE) {
                if (!(mc.screen instanceof TitleScreen) || mc.getOverlay() != null) return;
                advance(Phase.JOIN);
                mc.createWorldOpenFlows().createFreshLevel("flight", new LevelSettings("flight", GameType.SURVIVAL,
                        LevelSettings.DifficultySettings.DEFAULT, false, WorldDataConfiguration.DEFAULT),
                        new WorldOptions(271828, true, false), WorldPresets::createNormalWorldDimensions, mc.screen);
                return;
            }
            if (setup != null) {
                if (!setup.isDone()) return;
                setup.join();
                setup = null;
            }
            if (mc.player == null || mc.level == null || mc.gameMode == null || mc.screen != null) return;
            if (mc.gameMode.getPlayerMode() != GameType.SURVIVAL || !mc.player.isAlive())
                throw new IllegalStateException("Expected live survival pilot");
            var pilot = mc.player;
            var moon = SpaceBody.MOON.surface();
            switch (phase) {
                case JOIN -> {
                    if (mc.level.dimension() != Level.OVERWORLD || PlanetsData.getPlanet(moon) == null) return;
                    if (PlanetDiscovery.unlocked(pilot, SpaceBody.MOON) ||
                            SpaceTravel.failure(pilot, List.of(SpaceTravel.drive(1)), moon) == null)
                        throw new IllegalStateException("Fresh pilot already has Moon access");
                    prepare(mc, true);
                    advance(Phase.DISCOVERY);
                }
                case DISCOVERY, RETURN -> {
                    if (!(pilot.getVehicle() instanceof RocketEntity rocket) ||
                            !PlanetDiscovery.unlocked(pilot, SpaceBody.MOON)) return;
                    boolean outbound = phase == Phase.DISCOVERY;
                    var to = outbound ? moon : Level.OVERWORLD;
                    if (SpaceTravel.driveTier(rocket.getRocketModules()) != 1) return;
                    if (SpaceTravel.failure(pilot, rocket.getRocketModules(), to) != null ||
                            SpaceTravel.failure(pilot, List.of(), moon) == null)
                        throw new IllegalStateException("Incorrect synchronized drive access");
                    NetworkManager.sendToServer(new TeleportToPlanetPacket(PlanetsData.getPlanet(to), Optional.empty(), false));
                    advance(outbound ? Phase.MOON : Phase.EARTH);
                }
                case MOON, EARTH -> {
                    if (mc.level.dimension() != (phase == Phase.MOON ? moon : Level.OVERWORLD) ||
                            !(pilot.getVehicle() instanceof LanderEntity)) return;
                    if (phase == Phase.MOON) {
                        prepare(mc, false);
                        advance(Phase.RETURN);
                    } else {
                        advance(Phase.DONE);
                        GtoceumCore.LOGGER.info("Survival flight passed");
                        mc.stop();
                    }
                }
            }
        } catch (Throwable failure) {
            GtoceumCore.LOGGER.error("Survival flight failed in " + phase, failure);
            phase = Phase.DONE;
            mc.stop();
        }
    }

    private static void advance(Phase next) {
        phase = next;
        GtoceumCore.LOGGER.info("Survival flight phase {}", phase);
    }

    private static void prepare(Minecraft mc, boolean unlock) {
        var server = mc.getSingleplayerServer();
        var id = mc.player.getUUID();
        setup = server.submit(() -> {
            var player = server.getPlayerList().getPlayer(id);
            var level = player.level();
            if (unlock) PlanetDiscovery.unlock(TeamResearch.get(level), TeamResearch.team(id), SpaceBody.MOON);
            player.stopRiding();
            var rocket = new RocketEntity(BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.parse("stellaris:rocket")), level);
            rocket.setPos(player.position());
            rocket.setRocketModules(new RocketModules(List.of(SpaceTravel.drive(1))));
            rocket.getFuelTank().setFuelAmount(rocket.getTankCapacity());
            if (!level.addFreshEntity(rocket) || !player.startRiding(rocket, true, false))
                throw new IllegalStateException("Cannot board rocket");
        });
    }
}
