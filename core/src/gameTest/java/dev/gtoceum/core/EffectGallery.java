// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableMultiblockMachine;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic;
import com.gregtechceu.gtceu.client.bloom.BloomShaderManager;
import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;
import dev.gtoceum.core.api.pattern.ChamberPanelFixture;
import dev.gtoceum.core.api.pattern.PlantRestartClient;
import dev.gtoceum.core.api.space.ElevatorMachines;
import dev.gtoceum.core.client.effect.GodForgeRing;
import dev.gtoceum.core.common.data.ArcadeItems;
import dev.gtoceum.core.common.data.machines.ArcadeMachines;
import dev.gtoceum.core.common.machine.game.GameWindow;
import dev.gtoceum.core.common.trade.MembershipCard;
import dev.gtoceum.core.common.trade.TradingStationMachine;
import dev.gtoceum.core.common.trade.Wallets;
import dev.gtoceum.core.common.data.GTOItems;
import dev.gtoceum.core.common.data.GTOMachines;
import dev.gtoceum.core.common.data.machines.GeneratorMultiblock;
import dev.gtoceum.core.common.data.machines.MagicMultiblocks;
import dev.gtoceum.core.common.data.machines.MultiBlockA;
import dev.gtoceum.core.common.data.machines.MultiBlockB;
import dev.gtoceum.core.common.data.machines.MultiBlockD;
import dev.gtoceum.core.common.data.machines.MultiBlockE;
import dev.gtoceum.core.common.data.machines.MultiBlockH;
import dev.gtoceum.core.common.data.machines.MultiBlockI;
import dev.gtoceum.core.common.machine.generator.WindMillTurbineMachine;
import dev.gtoceum.core.common.machine.multiblock.electric.IsaMillMachine;
import dev.gtoceum.core.common.machine.multiblock.electric.miner.DigitalMiner;
import dev.gtoceum.core.common.machine.multiblock.part.maintenance.ModularHatchPartMachine;
import dev.gtoceum.core.common.machine.multiblock.water.WaterPurificationPlantMachine;
import dev.gtoceum.core.common.machine.multiblock.water.WaterPurificationUnitMachine;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.machines.GTMultiMachines;
import net.minecraft.world.InteractionHand;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.Minecraft;
import net.irisshaders.iris.api.v0.IrisApi;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * Opt-in look at every machine effect. A disposable client builds each machine from its previewed blocks, tells itself
 * that the machine works and takes a screenshot. The server's machines stay idle. The shots named window_ open a
 * machine's window instead.
 */
public final class EffectGallery {

    @EventBusSubscriber(modid = GtoceumCore.ID, value = Dist.CLIENT)
    public static final class Bootstrap {
        @SubscribeEvent
        public static void setup(net.neoforged.fml.event.lifecycle.FMLClientSetupEvent event) {
            if (!CHOICE.equals("false"))
                net.neoforged.neoforge.common.NeoForge.EVENT_BUS.register(EffectGallery.class);
        }
    }

    /** Eye and target are blocks behind, beside and above the controller. */
    private record Shot(String name, Supplier<? extends MachineDefinition> machine, Vec3 eye, Vec3 target, int ticks) {
        ChamberPanelFixture chambers() {
            return switch (name) {
                case "window_chemical_plant" -> ChamberPanelFixture.PLANT;
                case "window_chemical_complex" -> ChamberPanelFixture.COMPLEX;
                default -> null;
            };
        }
    }

    private static Shot shot(String name, Supplier<? extends MachineDefinition> machine, int eyeBack, int eyeSide,
                             int eyeUp, int back, int side, int up) {
        return new Shot(name, machine, new Vec3(eyeBack, eyeSide, eyeUp), new Vec3(back, side, up), 60);
    }

    private static Shot window(String name, Supplier<? extends MachineDefinition> machine) {
        return shot("window_" + name, machine, -4, 0, 1, 0, 0, 0);
    }

    /** A machine's tooltip as the player sees it, and with Shift held. */
    private static final class TipScreen extends Screen {
        private final MachineDefinition definition;
        private final List<net.minecraft.network.chat.Component> all = new java.util.ArrayList<>();

        TipScreen(MachineDefinition definition, boolean full) {
            super(net.minecraft.network.chat.Component.empty());
            this.definition = definition;
            if (full) dev.gtoceum.core.api.tooltip.MachineTips.show(
                    List.of(dev.gtoceum.core.common.data.translation.GTOMachineTooltipsA.DataCenterTooltips), all, true);
        }

        @Override
        public void extractRenderState(net.minecraft.client.gui.GuiGraphicsExtractor graphics, int mouseX, int mouseY,
                                       float partial) {
            super.extractRenderState(graphics, mouseX, mouseY, partial);
            if (all.isEmpty()) graphics.setTooltipForNextFrame(minecraft.font, definition.asStack(), 0, 20);
            else graphics.setComponentTooltipForNextFrame(minecraft.font, all, 0, 20);
        }
    }

    private static Shot hatch(String id) {
        return hatch(id, id);
    }

    private static Shot hatch(String name, String id) {
        return window(name, () -> com.gregtechceu.gtceu.api.registry.GTRegistries.MACHINES.getValue(GtoceumCore.id(id)));
    }

    /** Names of the effects to show, "true" for all or "false" to leave the client alone. */
    private static final String CHOICE = System.getProperty("gtoceum.verify.effects", "false");

    private static final List<Shot> SHOTS = java.util.stream.Stream.of(
            shot("spire", MagicMultiblocks.COSMIC_CELESTIAL_SPIRE_OF_CONVERGENCE, -9, 9, 14, 5, 0, 8),
            new Shot("god_forge", MultiBlockD.GOD_FORGE, new Vec3(30, 110, 60), new Vec3(115, 0, 0), 240),
            shot("eye_of_harmony", MultiBlockD.EYE_OF_HARMONY, 16, 11, 5, 16, 0, 0),
            shot("blue_star", GeneratorMultiblock.ADVANCED_HYPER_REACTOR, 0, 26, 22, 18, 0, 8),
            shot("star", GeneratorMultiblock.ANNIHILATE_GENERATOR, -30, 80, 60, 39, 0, 30),
            shot("elevator", ElevatorMachines.ELEVATOR, -24, 14, 6, 1, 0, 24),
            shot("great_elevator", ElevatorMachines.SUPER, -24, 14, 6, 1, 0, 24),
            shot("engraving", MultiBlockE.DIMENSIONAL_FOCUS_ENGRAVING_ARRAY, 10, 12, -12, 22, 0, -18),
            shot("plasma_column", MultiBlockD.HYPERDIMENSIONAL_PLASMA_FUSION_CORE, -60, 45, 45, 7, 0, 38),
            shot("vortex", MultiBlockA.STELLAR_FORGE, -80, 45, 50, 2, 0, 31),
            shot("solar_storm", MultiBlockI.SOLAR_STORM_AGGREGATION_REACTOR, -130, 90, 70, 5, 0, 85),
            shot("black_hole", MultiBlockH.KERR_NEWMAN_HOMOGENIZER, 24, 7, 4, 34, 0, 0),
            shot("fusion", MultiBlockD.KUANGBIAO_ONE_GIANT_NUCLEAR_FUSION_REACTOR, -6, 24, 34, 19, 0, 10),
            shot("fusion_ring", () -> MultiBlockD.FUSION_REACTOR[GTValues.UHV].get(), -3, 9, 10, 7, 0, 0),
            shot("assembly_beams", MultiBlockD.ADVANCED_ASSEMBLY_LINE, -4, 0, 3, 1, 0, 0),
            shot("pigments", MultiBlockI.PIGMENT_MIXER, -8, 10, 12, 5, 0, 2),
            shot("digestion_tank", MultiBlockD.DISSOLVING_TANK, -2, 4, 8, 3, 0, 1),
            shot("dissolving_tank", MultiBlockD.DISSOLVING_TANK, -4, 5, 4, 2, 0, 1),
            shot("clarifier", MultiBlockB.CLARIFIER_PURIFICATION_UNIT, -4, 6, 12, 6, 0, 1),
            shot("mining_area", MultiBlockA.DIGITAL_MINER, -24, 20, 24, 1, 0, -10),
            shot("link_range", MultiBlockB.WATER_PURIFICATION_PLANT, -55, 35, 30, 0, 0, 0),
            shot("window_plant", MultiBlockB.WATER_PURIFICATION_PLANT, -4, 0, 1, 0, 0, 0),
            shot("window_unit", MultiBlockB.HIGH_ENERGY_LASER_PURIFICATION_UNIT, -4, 0, 1, 0, 0, 0),
            shot("window_clarifier", MultiBlockB.CLARIFIER_PURIFICATION_UNIT, -4, 0, 1, 0, 0, 0),
            shot("window_hatch", GTOMachines.MODULAR_CONFIGURATION_MAINTENANCE_HATCH, -4, 0, 1, 0, 0, 0),
            window("chemistry_jei", () -> GTMachines.CHEMICAL_REACTOR[GTValues.LV].get()),
            window("reactor_ulv", () -> GTOMachines.ULV_CHEMICAL_REACTOR[GTValues.ULV].get()),
            window("reactor_lv", () -> GTMachines.CHEMICAL_REACTOR[GTValues.LV].get()),
            window("reactor_large", GTMultiMachines.LARGE_CHEMICAL_REACTOR),
            window("chemical_plant", MultiBlockA.CHEMICAL_PLANT),
            window("chemical_complex", MultiBlockA.CHEMICAL_COMPLEX),
            window("slots", ArcadeMachines.SLOT_MACHINE), window("wide_slots", ArcadeMachines.WIDE_SLOT_MACHINE),
            window("just_get_10", ArcadeMachines.JUST_GET_10), window("2048", ArcadeMachines.GAME_2048),
            window("24", ArcadeMachines.GAME_24), window("number_puzzle", ArcadeMachines.NUMBER_PUZZLE),
            window("klotski", ArcadeMachines.KLOTSKI), window("tetris", ArcadeMachines.TETRIS),
            window("slidey", ArcadeMachines.SLIDEY), window("sudoku", ArcadeMachines.SUDOKU),
            window("sokoban", ArcadeMachines.SOKOBAN), window("minesweeper", ArcadeMachines.MINESWEEPER_CORE),
            window("station", () -> ArcadeMachines.TRADING_STATION[GTValues.HV].get()),
            window("station_goods", () -> ArcadeMachines.TRADING_STATION[GTValues.LV].get()),
            window("coin_miner", ArcadeMachines.VIRTUAL_COIN_MINER),
            window("bank", () -> ArcadeMachines.TRADING_STATION[GTValues.LV].get()),
            hatch("me_tag_filter_input_bus_v2"), hatch("me_tag_filter_stock_bus_v2"),
            hatch("me_requestable_input_bus_machine_v2"), hatch("me_input_buffer_part_machine_v2"),
            hatch("me_export_buffer_v2"), hatch("me_muffler_hatch_v2"), hatch("me_extend_pattern_buffer_v2"),
            hatch("me_big_storage_access_hatch"), hatch("me_io_storage_access_hatch"),
            hatch("me_configurable_storage_access_hatch"), hatch("me_energy_access_hatch"),
            hatch("me_energy_substation"), hatch("me_void_box"), hatch("popup_marks", "me_void_box"),
            hatch("popup_tags", "me_tag_filter_stock_bus_v2"),
            hatch("tip_timer", "redstone_timer"), hatch("tip_cracker", "steam_cracker"),
            hatch("tip_forge", "nano_forge"), hatch("tip_center", "data_center"),
            hatch("tip_turbine", "steam_mega_turbine"), hatch("tip_overclock", "uev_overclock_hatch"),
            hatch("tip_full", "data_center"),
            hatch("popup_pattern", "me_input_buffer_part_machine_v2"), hatch("infinite_resource_provider"),
            shot("wind_mill", () -> GTOMachines.WIND_MILL_TURBINE[GTValues.LV].get(), 4, 2, 1, 0, 0, 0),
            shot("grind_balls", MultiBlockD.ISA_MILL, 0, 0, 0, 0, 0, 0),
            window("plant_restart", MultiBlockA.CHEMICAL_PLANT))
            // Closing the world is opt-in, even when photographing the full gallery.
            .filter(shot -> CHOICE.equals("true") ? !shot.name.equals(PlantRestartClient.SHOT)
                    : List.of(CHOICE.split(",")).contains(shot.name)).toList();

    private static final int SPACING = 1024, HEIGHT = 60;
    private static int at = -1, waited, settled;
    private static final long SESSION_TIMEOUT = TimeUnit.MINUTES.toNanos(
            15L * Integer.getInteger("gtoceum.verify.clientTimeoutScale", 1));
    private static long start;
    private static CompletableFuture<BlockPos> built;
    private static CompletableFuture<Void> screenshot;
    private static Screen pendingWindow;
    private static boolean windowRendered, openingJei;
    private static ChemistryJeiClient.ChamberCheck chamberCheck;
    private static ChemistryJeiClient.ReactorCheck reactorCheck;
    private static PlantRestartClient restart;
    private static BlockPos subject;
    private static boolean done;

    @SubscribeEvent
    public static void rendered(RenderFrameEvent.Post event) {
        if (pendingWindow != null) {
            var mc = Minecraft.getInstance();
            windowRendered = mc.screen == pendingWindow && mc.getOverlay() == null;
        }
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (done) return;
        var mc = Minecraft.getInstance();
        try {
            if (start == 0) start = System.nanoTime();
            if (System.nanoTime() - start > SESSION_TIMEOUT)
                throw new IllegalStateException("Timed out at " + at + " screen " + mc.screen);
            // Several client ticks can elapse within a single frame. The framebuffer
            // can still show the machine underneath a newly opened JEI page.
            if (pendingWindow != null) {
                var shot = SHOTS.get(at);
                if (mc.screen != pendingWindow)
                    throw new IllegalStateException(shot.name + " was replaced before capture by " + mc.screen);
                if (!windowRendered) return;
                if (chamberCheck != null || restart != null)
                    ChemistryJeiClient.checkChamberBounds(mc, restart != null ? 0 : shot.chambers().slot);
                GtoceumCore.LOGGER.info("Effect rendered {} on {}", shot.name, pendingWindow.getClass().getName());
                pendingWindow = null;
                capture(mc, shot);
                return;
            }
            if (screenshot != null) {
                // The screenshot writer runs asynchronously. Keep the last frame alive until it finishes.
                if (!screenshot.isDone()) return;
                if (reactorCheck != null && !reactorCheck.finish(mc, subject)) return;
                if (restart != null && !restart.resume(mc, subject)) return;
                screenshot = null;
                if (SHOTS.get(at).name.startsWith("window_")) mc.player.closeContainer();
                next(mc);
                return;
            }
            if (at < 0) {
                if (mc.level != null && mc.player != null) {
                    if (++waited < 40) return;
                    mc.options.hideGui = true;
                    next(mc);
                } else if (waited == 0 && dev.gtoceum.core.client.menu.OdysseyMenus.isTitle(mc.screen) &&
                        mc.getOverlay() == null) {
                            waited = 1;
                            mc.createWorldOpenFlows().createFreshLevel("effects", new LevelSettings("effects",
                                    GameType.CREATIVE, LevelSettings.DifficultySettings.DEFAULT, true,
                                    WorldDataConfiguration.DEFAULT), new WorldOptions(1, false, false),
                                    registries -> registries.lookupOrThrow(
                                            net.minecraft.core.registries.Registries.WORLD_PRESET)
                                            .getOrThrow(WorldPresets.FLAT).value().createWorldDimensions(),
                                    mc.screen);
                        }
                return;
            }
            if (!built.isDone()) return;
            if (subject == null) subject = built.join();
            if (restart != null && !restart.rejoined(mc, subject)) return;
            var shot = SHOTS.get(at);
            var machine = MetaMachine.getMachine(mc.level, subject);
            if (machine == null || machine instanceof MultiblockControllerMachine controller && !controller.isFormed()) {
                if (++waited > 600) throw new IllegalStateException(shot.name + " never reached the client " + machine);
                return;
            }
            boolean reactor = shot.name.startsWith("window_reactor_");
            boolean jei = shot.name.equals("window_chemistry_jei");
            if (!reactor && shot.chambers() == null && restart == null) work(machine);
            boolean window = shot.name.startsWith("window_");
            if (shot.name.startsWith("window_tip_")) {
                if (settled == 20) mc.setScreen(new TipScreen(machine.getDefinition(), shot.name.endsWith("full")));
            } else if (window && !reactor && !jei && shot.chambers() == null) {
                // The client has to know the bank before it opens.
                if (shot.name.equals("window_bank") && settled == 5) hold(mc, ArcadeItems.PALM_SIZED_BANK.asStack());
                serve(mc, settled == 20, shot.name.equals("window_bank"));
                if (shot.name.equals("window_station_goods") && settled == 35) window(mc.screen).selectTab(3);
                if (shot.name.startsWith("window_popup_") && settled == 35) popup(mc.screen);
            } else if (!window && mc.screen != null) mc.setScreen(null);
            // Pictures wait for the terrain, which can take a while after a jump of a thousand blocks.
            if (missing(mc) > 0 || mc.levelRenderer.countRenderedSections() == 0 ||
                    !mc.levelRenderer.hasRenderedAllSections()) {
                if (++waited > 1200) throw new IllegalStateException(shot.name + " terrain is never drawn: " +
                        missing(mc) + " chunks missing, " + mc.levelRenderer.countRenderedSections() + " sections, " +
                        mc.levelRenderer.getSectionStatistics() + " at " + mc.player.position());
                settled = 0;
                // After such a jump Sodium can draw nothing at all until the camera moves.
                if (mc.levelRenderer.countRenderedSections() == 0 && missing(mc) == 0) {
                    if (waited % 300 == 299) {
                        GtoceumCore.LOGGER.info("Effect {} reloads the terrain", shot.name);
                        mc.levelRenderer.allChanged();
                    } else if (waited % 40 == 39) {
                        mc.player.setYRot(mc.player.getYRot() + (waited % 80 == 39 ? 0.5F : -0.5F));
                    }
                }
                return;
            }
            settled++;
            // The same can happen to sections that are counted but not drawn yet.
            if (settled <= 40 && settled % 10 == 0)
                mc.player.setYRot(mc.player.getYRot() + (settled % 20 == 0 ? 0.5F : -0.5F));
            if (settled < shot.ticks) return;
            if (restart != null && !ChemistryJeiClient.paidPlant(mc, settled - shot.ticks)) return;
            // Terrain rebuilds can restart the settling timer. Open each synced panel only once.
            if (jei) {
                if (!openingJei) {
                    serve(mc, true, false);
                    openingJei = true;
                    return;
                }
                if (!(mc.screen instanceof brachy.modularui.api.IMuiScreen)) {
                    if (settled - shot.ticks > 400) throw new IllegalStateException("Missing reactor behind JEI");
                    return;
                }
                ChemistryJeiClient.show();
            }
            if (reactor) {
                if (reactorCheck == null) {
                    reactorCheck = new ChemistryJeiClient.ReactorCheck(mc, subject);
                    serve(mc, true, false);
                }
                if (!reactorCheck.ready(mc, subject)) return;
            }
            if (shot.chambers() != null) {
                if (chamberCheck == null) {
                    chamberCheck = new ChemistryJeiClient.ChamberCheck(shot.chambers());
                    serve(mc, true, false);
                }
                if (!chamberCheck.ready(mc, subject)) return;
            }
            if (window && mc.screen == null) throw new IllegalStateException(shot.name + " does not open");
            if (shot.name.equals("god_forge") && GodForgeRing.turning() != 1 && settled < 900) return;
            if (shot.name.equals("god_forge") && GodForgeRing.turning() != 1)
                throw new IllegalStateException("The ring of the God Forge does not turn");
            GtoceumCore.LOGGER.info("Effect {} at {} fps, {} sections, machine {}, eye {} in {}, waited {}", shot.name, mc.getFps(),
                    mc.levelRenderer.countRenderedSections(), subject, mc.player.getEyePosition(),
                    mc.level.getBlockState(BlockPos.containing(mc.player.getEyePosition())).getBlock(), waited);
            var pool = machine.getTrait(dev.gtoceum.core.api.machine.multiblock.RecordedFluid.class);
            if (pool != null && pool.getFluidOffsets().isEmpty())
                throw new IllegalStateException(shot.name + " does not know its fluid cells on the client");
            if (window) {
                pendingWindow = mc.screen;
                windowRendered = false;
            } else capture(mc, shot);
        } catch (Throwable failure) {
            GtoceumCore.LOGGER.error("Effect gallery failed", failure);
            done = true;
            mc.stop();
        }
    }

    private static void capture(Minecraft mc, Shot shot) {
        boolean shaders = IrisApi.getInstance().isShaderPackInUse();
        if (shaders != BloomShaderManager.isShaderPackActive())
            throw new IllegalStateException(shot.name + " uses a different rendering path from Iris");
        GtoceumCore.LOGGER.info("Effect capture {} shaders={}", shot.name, shaders);
        var saved = new CompletableFuture<Void>();
        screenshot = saved;
        Screenshot.grab(mc.gameDirectory, "effect-" + shot.name + ".png", mc.getMainRenderTarget(), 1, message -> {
            GtoceumCore.LOGGER.info("Effect {}", message.getString());
            saved.complete(null);
        });
    }

    /** Keeps the server's machine in the state that its window shows, and opens the window. */
    private static void serve(Minecraft mc, boolean open, boolean bank) {
        var server = mc.getSingleplayerServer();
        var id = mc.player.getUUID();
        var pos = subject;
        server.execute(() -> {
            var machine = MetaMachine.getMachine(server.overworld(), pos);
            if (machine instanceof WaterPurificationUnitMachine unit)
                unit.getRecipeLogic().setStatus(RecipeLogic.Status.WORKING);
            var player = server.getPlayerList().getPlayer(id);
            if (open && machine instanceof TradingStationMachine station) {
                Wallets.get(server).open(player);
                station.card().setStackInSlot(0, MembershipCard.issue(ArcadeItems.MEMBERSHIP_CARD.asStack(),
                        new MembershipCard.Account(new MembershipCard.Member(id, player.getName().getString()), List.of())));
                station.input().setStackInSlot(0, GTMachines.HULL[GTValues.LV].asStack(3));
                station.output().setStackInSlot(0, ArcadeItems.COKE[GTValues.LV].asStack(5));
            }
            if (open && bank) {
                player.getMainHandItem().use(server.overworld(), player, InteractionHand.MAIN_HAND);
            } else if (open) {
                // GT8 can register the panel on the definition, including the single-block reactors.
                com.gregtechceu.gtceu.api.mui.factory.MachineUIFactory.INSTANCE.open(player, pos);
            }
        });
    }

    private static void hold(Minecraft mc, ItemStack stack) {
        var server = mc.getSingleplayerServer();
        var id = mc.player.getUUID();
        server.execute(() -> server.getPlayerList().getPlayer(id).setItemInHand(InteractionHand.MAIN_HAND, stack));
    }

    private static GameWindow window(Screen screen) {
        var found = new GameWindow[1];
        brachy.modularui.widget.WidgetTree.foreachChildBFS(((brachy.modularui.api.IMuiScreen) screen).screen().getMainPanel(),
                widget -> {
                    if (widget instanceof GameWindow window) found[0] = window;
                    return found[0] == null;
                });
        return found[0];
    }

    /** Presses the window's buttons until one opens a panel. */
    private static void popup(Screen screen) {
        var ui = ((brachy.modularui.api.IMuiScreen) screen).screen();
        brachy.modularui.widget.WidgetTree.foreachChildBFS(ui.getMainPanel(), widget -> {
            if (widget instanceof brachy.modularui.widgets.ButtonWidget<?> button) button.onMousePressed(0);
            return ui.getPanelManager().getOpenPanels().size() < 2;
        });
    }

    /** Terrain is only drawn once the chunks next to it have arrived as well. */
    private static int missing(Minecraft mc) {
        int missing = 0;
        var center = mc.player.chunkPosition();
        for (int x = -8; x <= 8; x++)
            for (int z = -8; z <= 8; z++)
                if (!mc.level.getChunkSource().hasChunk(center.x() + x, center.z() + z)) missing++;
        return missing;
    }

    private static void next(Minecraft mc) {
        at++;
        waited = settled = 0;
        subject = null;
        chamberCheck = null;
        reactorCheck = null;
        openingJei = false;
        if (at == SHOTS.size()) {
            GtoceumCore.LOGGER.info("Effect gallery passed");
            done = true;
            mc.stop();
            return;
        }
        var shot = SHOTS.get(at);
        restart = shot.name.equals(PlantRestartClient.SHOT) ? new PlantRestartClient() : null;
        var server = mc.getSingleplayerServer();
        var id = mc.player.getUUID();
        built = server.submit(() -> {
            var level = server.overworld();
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(),
                    "time set 12800");
            var player = server.getPlayerList().getPlayer(id);
            player.setGameMode(GameType.SPECTATOR);
            // The opt-in restart must also unload when it is the only shot and spawn stays active.
            var origin = new BlockPos((restart == null ? at : at + 1) * SPACING, HEIGHT, 0);
            player.teleportTo(level, origin.getX(), HEIGHT + 20, origin.getZ() - 20, Set.of(), 0, 0, true);
            var definition = shot.machine.get();
            MetaMachine machine;
            if (restart != null) {
                machine = PlantRestartClient.prepare(level, origin);
            } else if (shot.chambers() != null) {
                machine = shot.chambers().form(level, (MultiblockMachineDefinition) definition, origin);
            } else {
                level.setBlockAndUpdate(origin, definition.getBlock().defaultBlockState());
                machine = definition instanceof MultiblockMachineDefinition multiblock ?
                        MachinePortTest.formPlaced(level, multiblock, origin, false) :
                        MetaMachine.getMachine(level, origin);
            }
            if (shot.name.equals("digestion_tank")) MachinePortTest.fitDigester(level,
                    (dev.gtoceum.core.common.machine.multiblock.electric.DissolvingTankMachine) machine);
            if (machine instanceof MultiblockControllerMachine controller && !controller.isFormed())
                throw new IllegalStateException(shot.name + " does not form: " +
                        controller.getDefaultPatternState().getErrors());
            var subject = origin;
            var eye = shot.eye;
            var target = shot.target;
            if (machine instanceof WindMillTurbineMachine mill) mill.exchange(new ItemStack(GTOItems.WOOD_ROTOR.get()));
            if (machine instanceof DigitalMiner miner) {
                miner.getRecipeLogic().resetArea(false);
                miner.setShowRange(true);
            }
            if (machine instanceof WaterPurificationPlantMachine plant) {
                plant.setRangeShown(true);
                var unit = origin.east(18);
                var placed = MultiBlockB.FLOCCULATION_PURIFICATION_UNIT.get();
                level.setBlockAndUpdate(unit, placed.getBlock().defaultBlockState());
                MachinePortTest.formPlaced(level, placed, unit, false);
            }
            if (machine instanceof ModularHatchPartMachine hatch) {
                hatch.install(new ItemStack(GTOMachines.ELECTRIC_HEATER.asItem()));
                hatch.install(new ItemStack(GTOMachines.VACUUM_CONFIGURATION_HATCH.asItem()));
            }
            var front = machine.getFrontFacing();
            if (machine instanceof IsaMillMachine mill) {
                subject = mill.getBallHatch().getBlockPos();
                front = mill.getBallHatch().getFrontFacing();
                eye = new Vec3(-5, 2, 1);
            }
            var back = front.getOpposite();
            var side = front.getAxis().isHorizontal() ? front.getClockWise() : net.minecraft.core.Direction.EAST;
            var center = Vec3.atCenterOf(subject);
            var from = place(center, back, side, eye);
            var look = place(center, back, side, target).subtract(from);
            float yaw = (float) (Mth.atan2(look.z, look.x) * Mth.RAD_TO_DEG) - 90;
            float pitch = (float) (-Mth.atan2(look.y, look.horizontalDistance()) * Mth.RAD_TO_DEG);
            player.teleportTo(level, from.x, from.y - player.getEyeHeight(), from.z, Set.of(), yaw, pitch, true);
            return subject;
        });
    }

    private static Vec3 place(Vec3 center, net.minecraft.core.Direction back, net.minecraft.core.Direction side,
                              Vec3 offset) {
        return center.add(back.getUnitVec3().scale(offset.x)).add(side.getUnitVec3().scale(offset.y))
                .add(0, offset.z, 0);
    }

    /** Makes this client believe that the machine works. */
    private static void work(MetaMachine machine) throws ReflectiveOperationException {
        if (machine instanceof WorkableMultiblockMachine workable) {
            // The server can send its idle state again at any time, so this repeats every tick.
            var logic = workable.getRecipeLogic();
            set(RecipeLogic.class, logic, "status", RecipeLogic.Status.WORKING);
            set(RecipeLogic.class, logic, "isActive", true);
            if (logic.getLastUnrolledRecipe() == null)
                set(RecipeLogic.class, logic, "lastUnrolledRecipe", GTRecipeBuilder.ofRaw()
                        .outputFluids(new FluidStack(Fluids.WATER, 1000)).duration(200).build());
        }
        if (machine instanceof dev.gtoceum.core.common.machine.multiblock.electric.AdvancedFusionReactorMachine)
            set(machine.getClass(), machine, "modules", 4);
        if (machine instanceof com.gregtechceu.gtceu.common.machine.multiblock.electric.AssemblyLineMachine line)
            line.rendererLineCount = 2.5F;
        if (machine instanceof WindMillTurbineMachine) set(machine.getClass(), machine, "turn", 9F);
        if (machine instanceof dev.gtoceum.core.common.machine.multiblock.part.BallHatchPartMachine)
            set(machine.getClass(), machine, "isWorking", true);
    }

    private static void set(Class<?> type, Object target, String name, Object value) throws ReflectiveOperationException {
        var field = type.getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }
}
