// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.space;

import appeng.core.definitions.AEBlocks;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import dev.architectury.fluid.FluidStack;
import dev.architectury.networking.NetworkManager;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.MachinePortTest;
import dev.gtoceum.core.ae.NetworkTest;
import dev.gtoceum.core.client.StarMapScreen;
import dev.gtoceum.core.common.wireless.energy.WirelessGrid;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientChatReceivedEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import org.exodusstudio.stellaris.common.data.PlanetsData;
import org.exodusstudio.stellaris.common.entities.vehicles.LanderEntity;
import org.exodusstudio.stellaris.common.entities.vehicles.RocketEntity;
import org.exodusstudio.stellaris.common.modules.rocket.RocketModules;
import org.exodusstudio.stellaris.common.fluid.FluidUtil;
import org.exodusstudio.stellaris.common.menus.PlanetSelectionMenu;
import org.exodusstudio.stellaris.common.modules.space_suit.SpaceSuitModules;
import org.exodusstudio.stellaris.common.network.packets.KeyHandlerPacket;
import org.exodusstudio.stellaris.common.registries.DataComponentsRegistry;
import org.exodusstudio.stellaris.common.registries.ItemsRegistry;
import org.exodusstudio.stellaris.common.registries.ModulesRegistry;
import org.exodusstudio.stellaris.common.utils.Utils;
import org.exodusstudio.stellaris.common.network.packets.TeleportToPlanetPacket;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/** Opt-in integrated server check in a disposable staged client profile. */
public final class SurvivalFlight {
    // Client data generation also scans GameTest subscribers but has no Stellaris classes.
    @EventBusSubscriber(modid = GtoceumCore.ID, value = Dist.CLIENT)
    public static final class Bootstrap {
        @SubscribeEvent
        public static void setup(net.neoforged.fml.event.lifecycle.FMLClientSetupEvent event) {
            if (Boolean.getBoolean("gtoceum.verify.flight"))
                net.neoforged.neoforge.common.NeoForge.EVENT_BUS.register(SurvivalFlight.class);
        }
    }
    private enum Phase { TITLE, JOIN, RESEARCH, AIM, GRID, STOCK, SAVED, WARNING, ORBIT, HOME, DISCOVERY, ASCENT, MOON, WALK, RETURN, HOMEWARD, EARTH, DONE }
    private static int overviewTicks;
    private static BlockPos gridTarget;
    private static boolean gridReady;
    private static final int FUEL = SpaceTravel.launchCost(1);
    private static volatile long oxygenCapacity;
    private static boolean braking;
    private static int missingLanderTicks;
    private static boolean thrust;
    private static boolean captured;
    private static int mapTicks;
    private static double altitude;
    private static long remaining;
    private static float health;
    private static volatile Phase phase = Phase.TITLE;

    @SubscribeEvent
    public static void powerLift(net.neoforged.neoforge.event.tick.ServerTickEvent.Pre event) {
        if (phase == Phase.ORBIT || phase == Phase.HOME) StationTest.maintainLift(event.getServer().overworld());
    }

    // Observe the actual descent even if the client is still loading the new dimension.
    private static int observedLander = -1;
    private static boolean observedThrust;

    @SubscribeEvent
    public static void observeDescent(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) {
        if (phase != Phase.MOON && phase != Phase.EARTH) return;
        for (var pilot : event.getServer().getPlayerList().getPlayers()) {
            if (!(pilot.getVehicle() instanceof LanderEntity lander)) continue;
            if (observedLander == lander.getId() && observedThrust == lander.isThrusting()) continue;
            observedLander = lander.getId();
            observedThrust = lander.isThrusting();
            GtoceumCore.LOGGER.info("Server lander in {} at {} thrust {} landed {}", pilot.level().dimension(),
                    lander.getY(), observedThrust, lander.hasLanded());
        }
    }
    private static final long PHASE_TIMEOUT = TimeUnit.MINUTES.toNanos(
            3L * Integer.getInteger("gtoceum.verify.clientTimeoutScale", 1));
    private static long start;
    private static Object lastScreen;
    private static String pendingShot;
    private static boolean frameReady;
    private static String ringWarning;
    private static boolean warningDrawn;
    private static int warningTick, warningFrames;
    private static CameraType previousCamera;
    private static CompletableFuture<Void> setup;

    // The server can finish the shelter check before the message reaches the pilot.
    @SubscribeEvent
    public static void warning(ClientChatReceivedEvent.System event) {
        if (phase != Phase.WARNING || !event.isOverlay()) return;
        var expected = Component.translatable("gtoceum_core.space.hazard_ring").getString();
        if (event.getMessage().getString().equals(expected)) {
            ringWarning = expected;
            warningTick = Minecraft.getInstance().gui.getGuiTicks();
            GtoceumCore.LOGGER.info("Flight received Saturn Ring warning");
        }
    }

    @SubscribeEvent
    public static void warningLayer(RenderGuiLayerEvent.Post event) {
        if (ringWarning == null || !"earth-warning".equals(pendingShot) ||
                !event.getName().equals(VanillaGuiLayers.OVERLAY_MESSAGE)) return;
        // The layer event also fires with no text. Read this pass's draw list, which
        // can differ from the main GUI render state when a mod caches the HUD.
        try {
            var field = GuiGraphicsExtractor.class.getDeclaredField("guiRenderState");
            field.setAccessible(true);
            var gui = (GuiRenderState) field.get(event.getGuiGraphics());
            gui.forEachText(line -> {
                var content = new StringBuilder();
                line.text.accept((offset, style, codepoint) -> {
                    content.appendCodePoint(codepoint);
                    return true;
                });
                if (ringWarning.contentEquals(content) && line.bounds() != null && (line.color >>> 24) > 0) {
                    if (!warningDrawn && warningFrames == 0)
                        GtoceumCore.LOGGER.info("Flight warning text at {} on {}x{}", line.bounds(),
                                event.getGuiGraphics().guiWidth(), event.getGuiGraphics().guiHeight());
                    warningDrawn = true;
                }
            });
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Cannot inspect the flight warning layer", e);
        }
    }

    // A slow client may run several ticks, open a screen and close it between two frames.
    @SubscribeEvent
    public static void rendered(RenderFrameEvent.Post event) {
        if (pendingShot == null) return;
        var mc = Minecraft.getInstance();
        frameReady = mc.screen == lastScreen && mc.getOverlay() == null;
        if (phase == Phase.WARNING) {
            // Gnetum builds the next HUD over several passes. When the layer is
            // drawn again on a later frame the previous HUD has been presented.
            if (frameReady && warningDrawn && ++warningFrames == 2)
                GtoceumCore.LOGGER.info("Flight drew Saturn Ring warning on two HUD frames");
            frameReady &= warningFrames >= 2;
        }
        warningDrawn = false;
    }

    // Keep flight and exposure damage observable without random attacks during descent.
    @SubscribeEvent
    public static void prepareWorld(net.neoforged.neoforge.event.server.ServerStartedEvent event) {
        if (!Boolean.getBoolean("gtoceum.verify.flight")) return;
        var server = event.getServer();
        for (var level : server.getAllLevels()) level.getGameRules().set(GameRules.SPAWN_MONSTERS, false, server);
    }

    @SubscribeEvent
    public static void excludeArrows(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event) {
        // Structure mobs can fire flaming arrows even with natural monster spawning disabled.
        if (Boolean.getBoolean("gtoceum.verify.flight") && !event.getLevel().isClientSide() &&
                event.getEntity() instanceof net.minecraft.world.entity.projectile.arrow.AbstractArrow)
            event.setCanceled(true);
    }

    @SubscribeEvent
    public static void damage(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post event) {
        if (Boolean.getBoolean("gtoceum.verify.flight") && event.getEntity() instanceof Player)
            GtoceumCore.LOGGER.info("Flight damage from {} health {}", event.getSource(), event.getEntity().getHealth());
    }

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
                if (pendingShot != null)
                    throw new IllegalStateException(pendingShot + " replaced before capture by " + mc.screen);
                lastScreen = mc.screen;
                GtoceumCore.LOGGER.info("Survival flight screen {}", mc.screen);
            }
            if (System.nanoTime() - start > PHASE_TIMEOUT)
                throw new IllegalStateException("Timed out in " + phase + " screen=" + mc.screen);
            if (pendingShot != null) {
                if (phase == Phase.WARNING && !frameReady && mc.gui.getGuiTicks() - warningTick >= 60)
                    throw new IllegalStateException("Ring warning expired after " + warningFrames + " HUD frames");
                if (!frameReady) return;
                GtoceumCore.LOGGER.info("Flight rendered {} on {}", pendingShot,
                        mc.screen == null ? "HUD" : mc.screen.getClass().getSimpleName());
                net.minecraft.client.Screenshot.grab(mc.gameDirectory, pendingShot + ".png", mc.getMainRenderTarget(),
                        1, message -> GtoceumCore.LOGGER.info("Flight HUD {}", message.getString()));
                pendingShot = null;
                return;
            }
            if (phase == Phase.TITLE) {
                if (!dev.gtoceum.core.client.menu.OdysseyMenus.isTitle(mc.screen) || mc.getOverlay() != null) return;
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
            if (mc.player == null || mc.level == null || mc.gameMode == null) return;
            if (phase == Phase.RESEARCH || phase == Phase.GRID) {
                boolean research = phase == Phase.RESEARCH;
                if (research ? !(mc.screen instanceof dev.gtoceum.core.client.ResearchScreen) :
                        !(mc.screen instanceof dev.gtoceum.core.client.GridScreen)) return;
                if (++overviewTicks == 8) capture(mc, research ? "research" : "grid");
                if (overviewTicks < 12) return;
                overviewTicks = 0;
                if (!research && mc.screen.children().stream().filter(AbstractButton.class::isInstance)
                        .map(AbstractButton.class::cast).noneMatch(b -> b.active && b.visible && b.getMessage().getString()
                                .equals(Component.translatable("gtoceum_core.grid.pin").getString())))
                    throw new IllegalStateException("Owned ME array missing from the grid map");
                mc.screen.onClose();
                if (research) {
                    advance(Phase.AIM);
                } else {
                    GtoceumCore.LOGGER.info("Survival grid map showed the pilot's powered storage array");
                    var server = mc.getSingleplayerServer();
                    var id = mc.player.getUUID();
                    mc.player.setXRot(0);
                    setup = server.submit(() -> NetworkTest.stockScreen(server.getPlayerList().getPlayer(id), true));
                    advance(Phase.STOCK);
                }
                return;
            }
            if (phase == Phase.STOCK) {
                if (!(mc.screen instanceof appeng.client.gui.me.crafting.SetStockAmountScreen) ||
                        !(mc.player.containerMenu instanceof appeng.menu.implementations.SetStockAmountMenu editor) ||
                        editor.getMaxAmountLong() == 0 || ++overviewTicks < 10) return;
                if (editor.getInitialAmountLong() != 3_000_000_000L || editor.getMaxAmountLong() < 5_000_000_000L)
                    throw new IllegalStateException("Tier V amount sync");
                if (overviewTicks == 10) {
                    capture(mc, "stock");
                    return;
                }
                editor.confirmLong(5_000_000_000L);
                overviewTicks = 0;
                advance(Phase.SAVED);
                return;
            }
            if (phase == Phase.SAVED) {
                if (mc.player.containerMenu instanceof appeng.menu.implementations.SetStockAmountMenu) return;
                var server = mc.getSingleplayerServer();
                var id = mc.player.getUUID();
                setup = server.submit(() -> {
                    var player = server.getPlayerList().getPlayer(id);
                    NetworkTest.stockScreen(player, false);
                    SatelliteCenterTest.survey(player);
                    equip(player);
                    player.sendOverlayMessage(SpaceTravelTest.checkShelter(server.getLevel(SpaceBody.SATURN_RING.surface())));
                });
                advance(Phase.WARNING);
                return;
            }
            if (mc.screen != null && !(mc.player.containerMenu instanceof PlanetSelectionMenu)) return;
            if (mc.gameMode.getPlayerMode() != GameType.SURVIVAL || !mc.player.isAlive())
                throw new IllegalStateException("Expected live survival pilot");
            var pilot = mc.player;
            var moon = SpaceBody.MOON.surface();
            switch (phase) {
                case WARNING, ORBIT -> {
                    boolean up = phase == Phase.WARNING;
                    if (up && ringWarning == null) return;
                    if (!up && mc.level.dimension() != SpaceBody.EARTH.orbit()) return;
                    if (!up) {
                        pilot.lookAt(EntityAnchorArgument.Anchor.EYES, StationTest.LIFT_TOP.east().getCenter());
                        if (mc.levelRenderer.countRenderedSections() == 0) return;
                    }
                    if (++overviewTicks == 6) capture(mc, up ? "warning" : "elevator");
                    if (overviewTicks < 10) return;
                    overviewTicks = 0;
                    if (!up) pilot.setXRot(0);
                    var server = mc.getSingleplayerServer();
                    var id = pilot.getUUID();
                    setup = server.submit(() -> StationTest.ride(server.getPlayerList().getPlayer(id), up));
                    advance(up ? Phase.ORBIT : Phase.HOME);
                }
                case HOME -> {
                    if (mc.level.dimension() != Level.OVERWORLD) return;
                    prepare(mc);
                    advance(Phase.DISCOVERY);
                }
                case JOIN -> {
                    if (pilot.tickCount < 240) return; // Let the pack's welcome chat fade before capturing overlays.
                    if (mc.level.dimension() != Level.OVERWORLD || PlanetsData.getPlanet(moon) == null) return;
                    if (PlanetDiscovery.unlocked(pilot, SpaceBody.MOON) ||
                            SpaceTravel.failure(pilot, List.of(SpaceTravel.drive(1)), moon) == null)
                        throw new IllegalStateException("Fresh pilot already has Moon access");
                    pilot.connection.sendCommand("gto_research tree");
                    var server = mc.getSingleplayerServer();
                    var id = pilot.getUUID();
                    gridTarget = pilot.blockPosition().above(4);
                    setup = server.submit(() -> {
                        var level = server.overworld();
                        SatelliteCenterTest.prepareScanner(level);
                        NetworkTest.prepareStock(server.getPlayerList().getPlayer(id));
                        level.setBlockAndUpdate(gridTarget.below(), Blocks.AIR.defaultBlockState());
                        var tower = MachinePortTest.buildTower(level, gridTarget, id);
                        if (!tower.isFormed()) throw new IllegalStateException("ME storage array formation failed");
                        tower.store(tower.capacity().shiftRight(1));
                        level.setBlockAndUpdate(gridTarget.relative(tower.getFrontFacing()),
                                AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
                    });
                    advance(Phase.RESEARCH);
                }
                case AIM -> {
                    // Wait for the real rotation packet and AE pathing before trying the player command.
                    pilot.lookAt(EntityAnchorArgument.Anchor.EYES, gridTarget.getCenter());
                    if (gridReady) {
                        pilot.connection.sendCommand("gto_grid map");
                        advance(Phase.GRID);
                        return;
                    }
                    var server = mc.getSingleplayerServer();
                    var id = pilot.getUUID();
                    setup = server.submit(() -> {
                        var player = server.getPlayerList().getPlayer(id);
                        var hit = player.pick(player.blockInteractionRange(), 1, false);
                        if (!(hit instanceof BlockHitResult block) || hit.getType() != HitResult.Type.BLOCK
                                || !block.getBlockPos().equals(gridTarget)) return;
                        var node = WirelessGrid.inspect(MetaMachine.getMachine(player.level(), gridTarget), player);
                        gridReady = node != null && WirelessGrid.overview(node).towers().size() == 1;
                    });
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
                    if (rocket.getFuel() != FUEL || oxygen(pilot) <= 0) return;
                    if (!Utils.isLivingInSpaceSuit(pilot)) throw new IllegalStateException("Unsealed flight suit");
                    altitude = rocket.getY();
                    captured = false;
                    health = pilot.getHealth();
                    // From inside the rocket both ascent captures can show only the cabin wall.
                    previousCamera = mc.options.getCameraType();
                    mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                    GtoceumCore.LOGGER.info("Launching at {} with {} health and {} oxygen", altitude, health, oxygen(pilot));
                    NetworkManager.sendToServer(new KeyHandlerPacket("start_rocket", true));
                    advance(outbound ? Phase.ASCENT : Phase.HOMEWARD);
                }
                case ASCENT, HOMEWARD -> {
                    if (!captured && pilot.getVehicle() instanceof RocketEntity rocket && rocket.getY() > altitude + 60) {
                        capture(mc, "ascent");
                        captured = true;
                        return;
                    }
                    if (!(pilot.containerMenu instanceof PlanetSelectionMenu) || mc.screen == null) return;
                    if (previousCamera != null) {
                        mc.options.setCameraType(previousCamera);
                        previousCamera = null;
                    }
                    if (phase == Phase.ASCENT && mapTicks < 100) {
                        if (mapTicks++ == 0) {
                            press(mc, "gtoceum_core.space.map");
                            return;
                        }
                        if (!(mc.screen instanceof StarMapScreen map)) throw new AssertionError("Missing star map");
                        if (mapTicks == 40) capture(mc, "map");
                        if (mapTicks == 50) press(mc, SpaceBody.SATURN_RING.translationKey());
                        if (mapTicks == 75) capture(mc, "ring");
                        if (mapTicks == 80) press(mc, "gtoceum_core.space.map_barnarda");
                        if (mapTicks == 90) press(mc, SpaceBody.BARNARDA_C.translationKey());
                        if (mapTicks == 100) map.onClose();
                        return;
                    }
                    if (!(pilot.getVehicle() instanceof RocketEntity rocket) || !rocket.isTimerOver() ||
                            rocket.getY() < altitude + 100)
                        throw new IllegalStateException("Planet menu opened before ascent");
                    boolean outbound = phase == Phase.ASCENT;
                    var to = outbound ? moon : Level.OVERWORLD;
                    NetworkManager.sendToServer(new TeleportToPlanetPacket(PlanetsData.getPlanet(to), Optional.empty(), false));
                    // The lander can fall while the client is still loading the destination. Hold the brake
                    // from departure and reassert it on boarding, using the same input as a manual flight.
                    NetworkManager.sendToServer(new KeyHandlerPacket("key_jump", true));
                    braking = thrust = false;
                    missingLanderTicks = 0;
                    captured = false;
                    advance(outbound ? Phase.MOON : Phase.EARTH);
                }
                case MOON, EARTH -> {
                    if (mc.level.dimension() != (phase == Phase.MOON ? moon : Level.OVERWORLD)) return;
                    if (!(pilot.getVehicle() instanceof LanderEntity lander)) {
                        if (!braking && !pilot.onGround()) missingLanderTicks = 0;
                        else if (++missingLanderTicks > 20)
                            throw new IllegalStateException("No lander at " + pilot.blockPosition() +
                                    ", boarded=" + braking + ", thrust=" + thrust);
                        return;
                    }
                    missingLanderTicks = 0;
                    if (!braking) {
                        altitude = lander.getY();
                        GtoceumCore.LOGGER.info("Client boarded lander at {} with {} oxygen", altitude, oxygen(pilot));
                        NetworkManager.sendToServer(new KeyHandlerPacket("key_jump", true));
                        braking = true;
                    }
                    thrust |= lander.isThrusting();
                    if (!captured && thrust && lander.getY() < altitude - 60) {
                        capture(mc, "descent");
                        captured = true;
                        return;
                    }
                    if (!lander.hasLanded()) return;
                    NetworkManager.sendToServer(new KeyHandlerPacket("key_jump", false));
                    GtoceumCore.LOGGER.info("Touchdown {} to {} health {}/{} oxygen {} thrust {}", altitude,
                            lander.getY(), pilot.getHealth(), pilot.getMaxHealth(), oxygen(pilot), thrust);
                    if (!thrust || altitude - lander.getY() < 100 || pilot.getHealth() < health)
                        throw new IllegalStateException("Unsafe touchdown");
                    if (phase == Phase.MOON) {
                        remaining = oxygen(pilot);
                        if (remaining <= 0 || remaining >= oxygenCapacity)
                            throw new IllegalStateException("Tier 1 lunar oxygen " + remaining + "/" + oxygenCapacity);
                        var server = mc.getSingleplayerServer();
                        var id = pilot.getUUID();
                        setup = server.submit(() -> server.getPlayerList().getPlayer(id).stopRiding());
                        advance(Phase.WALK);
                    } else {
                        advance(Phase.DONE);
                        GtoceumCore.LOGGER.info("Survival flight passed");
                        mc.stop();
                    }
                }
                case WALK -> {
                    if (pilot.isPassenger() || oxygen(pilot) > remaining - 10) return;
                    if (!Utils.isLivingInSpaceSuit(pilot) || oxygen(pilot) <= 0 || pilot.getHealth() < health)
                        throw new IllegalStateException("Lunar life support failed");
                    GtoceumCore.LOGGER.info("Lunar oxygen remaining {}", oxygen(pilot));
                    prepare(mc);
                    advance(Phase.RETURN);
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
        start = System.nanoTime();
        GtoceumCore.LOGGER.info("Survival flight phase {}", phase);
    }

    private static void press(Minecraft mc, String key) {
        mc.screen.children().stream().filter(AbstractButton.class::isInstance).map(AbstractButton.class::cast)
                .filter(b -> b.active && b.getMessage().equals(Component.translatable(key)))
                .findFirst().orElseThrow(() -> new AssertionError("Missing map control " + key))
                .onPress(new KeyEvent(257, 0, 0));
    }

    private static void capture(Minecraft mc, String leg) {
        String name = mc.level.dimension() == SpaceBody.EARTH.orbit() ? "orbit" :
                mc.level.dimension() == Level.OVERWORLD ? "earth" : "moon";
        pendingShot = name + "-" + leg;
        frameReady = false;
    }

    private static long oxygen(Player player) {
        var tank = FluidUtil.getItemFluidStorage(player.getItemBySlot(EquipmentSlot.HEAD));
        return tank == null ? 0 : tank.getFluidInTank(0).getAmount();
    }

    private static void equip(Player player) {
        var helmet = BuiltInRegistries.ITEM.getValue(Identifier.parse("stellaris:space_suit_helmet")).getDefaultInstance();
        helmet.set(DataComponentsRegistry.SPACE_SUIT_MODULES.get(), new SpaceSuitModules(List.of(ModulesRegistry.OXYGEN_MODULE_T1.get())));
        var oxygen = GTMaterials.Oxygen.getFluid();
        var tank = FluidUtil.getItemFluidStorage(helmet);
        oxygenCapacity = tank.getTankCapacity(0);
        if (oxygenCapacity <= 0 || tank.fill(FluidStack.create(oxygen, oxygenCapacity), false) != oxygenCapacity)
            throw new IllegalStateException("Could not fill oxygen module");
        player.setItemSlot(EquipmentSlot.HEAD, helmet);
        player.setItemSlot(EquipmentSlot.CHEST, ItemsRegistry.SPACE_SUIT_CHESTPLATE.get().getDefaultInstance());
        player.setItemSlot(EquipmentSlot.LEGS, ItemsRegistry.SPACE_SUIT_LEGGINGS.get().getDefaultInstance());
        player.setItemSlot(EquipmentSlot.FEET, ItemsRegistry.SPACE_SUIT_BOOTS.get().getDefaultInstance());
        // Carry the return propellant through the dimension change. Nothing is filled on the Moon.
        for (int leg = 0; leg < 2; leg++) {
            var cell = ItemsRegistry.FLUID_CELL.get().getDefaultInstance();
            if (FluidUtil.getItemFluidStorage(cell).fill(FluidStack.create(SpaceTravel.fuelFluid(1), FUEL), false) != FUEL ||
                    !player.getInventory().add(cell)) throw new IllegalStateException("Could not pack fuel for leg " + leg);
        }
        GtoceumCore.LOGGER.info("Tier 1 launch supplies: {} oxygen and two {} mB fuel cells", oxygenCapacity, FUEL);
    }

    private static void prepare(Minecraft mc) {
        var server = mc.getSingleplayerServer();
        var id = mc.player.getUUID();
        setup = server.submit(() -> {
            var player = server.getPlayerList().getPlayer(id);
            var level = player.level();
            player.stopRiding();
            var rocket = new RocketEntity(BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.parse("stellaris:rocket")), level);
            var base = player.blockPosition();
            int top = base.getY();
            for (var pos : net.minecraft.core.BlockPos.betweenClosed(base.offset(-1, 0, -1), base.offset(1, 0, 1)))
                top = Math.max(top, level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ()));
            var pad = base.atY(top);
            for (var pos : net.minecraft.core.BlockPos.betweenClosed(pad.offset(-1, 0, -1), pad.offset(1, 0, 1)))
                level.setBlockAndUpdate(pos, Blocks.SMOOTH_STONE.defaultBlockState());
            rocket.setPos(pad.getX() + 0.5, top + 1, pad.getZ() + 0.5);
            rocket.setRocketModules(new RocketModules(List.of(SpaceTravel.drive(1))));
            var inventory = player.getInventory();
            int slot = 0;
            while (slot < inventory.getContainerSize()) {
                var stack = inventory.getItem(slot);
                if (stack.is(ItemsRegistry.FLUID_CELL.get()) && !FluidUtil.isItemFluidEmpty(stack)) break;
                slot++;
            }
            if (slot == inventory.getContainerSize()) throw new IllegalStateException("Missing carried launch fuel");
            rocket.getInventory().setItem(0, inventory.removeItem(slot, 1));
            rocket.tryFillUpRocket();
            var empty = rocket.getInventory().getItem(1);
            if (rocket.getFuel() != FUEL || !rocket.getInventory().getItem(0).isEmpty() ||
                    !empty.is(ItemsRegistry.FLUID_CELL.get()) || !FluidUtil.isItemFluidEmpty(empty))
                throw new IllegalStateException("Rocket refueling failed " + rocket.getFuel());
            if (!level.addFreshEntity(rocket) || !player.startRiding(rocket, true, false))
                throw new IllegalStateException("Cannot board rocket");
        });
    }
}
