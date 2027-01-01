// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import brachy.modularui.screen.ModularPanel;
import com.gregtechceu.gtceu.api.mui.GTGuiScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.Connection;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

public final class GridLoginClient {
    // Client data generation scans subscribers without the staged pack's JEI or UI mods.
    @EventBusSubscriber(modid = GtoceumCore.ID, value = Dist.CLIENT)
    public static final class Events {
        private static final int PORT = Integer.getInteger("gtoceum.verify.loginPort", 0);
        private static int configuredAttempt;

        // LoggingIn is too late if the server is still sending the registries. The connection
        // belongs to ConnectScreen until the game has a player and a normal packet listener.
        @SubscribeEvent
        public static void connecting(ClientTickEvent.Pre event) {
            if (PORT == 0 || GridLoginTest.TIMEOUT_SCALE <= 1 || configuredAttempt == attempts) return;
            if (!(Minecraft.getInstance().screen instanceof ConnectScreen screen)) return;
            try {
                var field = ConnectScreen.class.getDeclaredField("connection");
                field.setAccessible(true);
                var connection = (Connection) field.get(screen);
                if (connection == null || !connection.isConnected()) return;
                GridLoginTest.scaleReadTimeout(connection);
                configuredAttempt = attempts;
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("Cannot check the test connection during login", e);
            }
        }

        @SubscribeEvent
        public static void login(net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingIn event) {
            if (PORT == 0) return;
            GridLoginTest.scaleReadTimeout(event.getConnection());
            checkInventory(event);
        }

        @SubscribeEvent
        public static void clientTick(ClientTickEvent.Post event) {
            if (PORT != 0) tick(PORT);
        }

        @SubscribeEvent
        public static void rendered(net.neoforged.neoforge.client.event.ScreenEvent.Render.Post event) {
            if (PORT != 0 && cellStep == 5 && attempts == 1) AutomationScreens.rendered(event.getScreen());
        }
    }
    private static int driveTicks, driveReady;
    private static int ticks, attempts, cellStep, titleTicks, pauseTicks;
    private static int skinIndex, skinTicks, deathTicks;
    private static boolean rejoinExpected;
    private static int hudTicks, originalSlot, machineTicks, machineFrames;
    private static boolean machineChecked;
    private static int machineIndex;
    private static final String[] MACHINE_SCREENS = {"gt-macerator", "village-trading", "xp-obelisk"};

    private static boolean checkingHud(Minecraft mc) {
        if (attempts != 1 || hudTicks >= 40) return false;
        if (mc.screen != null || mc.player == null || mc.level == null) return true;
        var player = mc.player;
        if (hudTicks == 0) {
            originalSlot = player.getInventory().getSelectedSlot();
            player.getInventory().setSelectedSlot(4);
        }
        mc.gui.setOverlayMessage(net.minecraft.network.chat.Component.empty(), false);
        player.setYRot(0);
        player.setXRot(2);
        if (++hudTicks < 40) return true;
        var target = new net.minecraft.core.BlockPos(player.getBlockX(), 201, 52);
        if (player.isCreative() || player.isSpectator() || player.getHealth() <= 40 || player.getArmorValue() != 28
                || player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR_TOUGHNESS) != 16
                || player.getAbsorptionAmount() != 26
                || !mc.level.getBlockState(target).is(com.gregtechceu.gtceu.common.data.GTMachines.MACERATOR[
                        com.gregtechceu.gtceu.api.GTValues.HV].get().getBlock()))
            throw new AssertionError("Missing survival HUD attributes or GT machine at " + target + " / "
                    + player.getHealth() + ", " + player.getArmorValue() + ", " + player.getAbsorptionAmount());
        capture(mc, "survival-hud");
        GtoceumCore.LOGGER.info("Survival HUD with extra health, armor, toughness and absorption passed");
        return true;
    }

    private static boolean checkingMachine(Minecraft mc) {
        if (attempts != 1 || machineChecked) return false;
        if (mc.player == null || mc.gameMode == null) return true;
        if (++machineTicks == 1) {
            int offset = machineIndex == 0 ? 0 : machineIndex == 1 ? -1 : 1;
            var pos = new net.minecraft.core.BlockPos(mc.player.getBlockX() + offset, 201, 52);
            mc.gameMode.useItemOn(mc.player, net.minecraft.world.InteractionHand.MAIN_HAND,
                    new net.minecraft.world.phys.BlockHitResult(pos.getCenter().add(0, 0, -.5),
                            net.minecraft.core.Direction.NORTH, pos, false));
        }
        if (machineTicks > 120) throw new AssertionError(MACHINE_SCREENS[machineIndex] + " did not open " + mc.screen);
        if (!(mc.screen instanceof brachy.modularui.screen.ContainerScreenWrapper machine)) return true;
        if (++machineFrames == 20) capture(mc, MACHINE_SCREENS[machineIndex]);
        if (machineFrames < 26) return true;
        var sprites = brachy.modularui.drawable.GuiSpriteManager.getAtlas().getTextures();
        var animated = sprites.get(net.minecraft.resources.Identifier.parse("modularui:icons/animated_gradient"));
        if (animated == null || !animated.contents().isAnimated()
                || !sprites.containsKey(net.minecraft.resources.Identifier.parse("modularui:slot/item"))
                || sprites.containsKey(net.minecraft.resources.Identifier.parse("minecraft:container/generic_54"))
                || sprites.containsKey(net.minecraft.resources.Identifier.parse("gtceu:base/background")))
            throw new AssertionError("Unexpected ModularUI atlas contents");
        var controls = net.blay09.mods.inventoryessentials.client.InventoryEssentialsClient.getInventoryControls(machine);
        if (machine.getMenu().slots.stream()
                .filter(slot -> !(slot.container instanceof net.minecraft.world.entity.player.Inventory))
                .anyMatch(slot -> controls.sort(machine, slot)))
            throw new AssertionError("Sorting must leave machine slots alone");
        mc.screen.onClose();
        if (++machineIndex < MACHINE_SCREENS.length) {
            machineTicks = -5;
            machineFrames = 0;
            return true;
        }
        mc.player.getInventory().setSelectedSlot(originalSlot);
        machineChecked = true;
        GtoceumCore.LOGGER.info("ModularUI macerator passed with {} GUI sprites", sprites.size());
        return true;
    }

    private static int inventoryTicks;
    private static net.minecraft.world.level.GameType previousMode;

    private static boolean checkingInventoryScreens(Minecraft mc) {
        if (attempts != 1 || inventoryTicks >= 36) return false;
        if (mc.player == null || mc.gameMode == null) return true;
        if (inventoryTicks == 0 && mc.screen != null) return true;
        // Use the normal inventory entry point. Only the disposable client switches UI mode.
        switch (++inventoryTicks) {
            case 1 -> mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
            case 10 -> {
                if (!(mc.screen instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen))
                    throw new AssertionError("Missing survival inventory");
                capture(mc, "inventory");
            }
            case 15 -> mc.screen.onClose();
            case 19 -> {
                previousMode = mc.gameMode.getPreviousPlayerMode();
                mc.gameMode.setLocalMode(net.minecraft.world.level.GameType.CREATIVE);
                mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
            }
            case 30 -> {
                if (!(mc.screen instanceof net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen))
                    throw new AssertionError("Missing creative inventory");
                ControllerModels.checkEquipmentTab(false);
                var pearl = dev.gtoceum.core.api.registry.CoreItems.FROZEN_PEARL.get();
                for (var tab : java.util.List.of(dev.gtoceum.core.common.data.GTOCreativeModeTabs.ITEM.get(),
                        net.minecraft.world.item.CreativeModeTabs.searchTab())) {
                    if (tab.getDisplayItems().stream().filter(stack -> stack.is(pearl)).count() != 1)
                        throw new AssertionError("Expected one frozen pearl in " + tab.getDisplayName());
                }
                capture(mc, "creative-inventory");
            }
            case 36 -> {
                mc.screen.onClose();
                mc.gameMode.setLocalMode(net.minecraft.world.level.GameType.SURVIVAL, previousMode);
                GtoceumCore.LOGGER.info("Survival and creative inventory screens passed");
            }
        }
        return true;
    }

    private static boolean checkingSkins(Minecraft mc) {
        if (attempts != 1 || pauseTicks < 45 || skinIndex >= SkinFixture.BLOCKS.size()) return false;
        if (mc.player == null || mc.level == null || mc.gameMode == null) return true;
        int scale = (mc.getUser().getName().equals("GridWest") ? 1 : 2)
                + (mc.getWindow().getHeight() == 1080 ? 2 : 0);
        if (mc.screen instanceof mezz.jei.api.runtime.IRecipesGui) {
            if (++skinTicks == 35) {
                if (mc.getWindow().getGuiScale() != scale || mc.screen.width != mc.getWindow().getGuiScaledWidth())
                    throw new AssertionError("Unexpected recipe screen scale");
                capture(mc, skinIndex == 3 ? "jei-crafting" : skinIndex == 4 ? "jei-brewing" : "jei-research");
            }
            if (skinIndex == 5 && skinTicks == 40) {
                var runtime = appeng.client.integrations.jei.JEIPlugin.instance();
                ClientCompatibility.nanites(runtime.getRecipeManager());
                runtime.getRecipesGui().showTypes(java.util.stream.IntStream.rangeClosed(1, 3)
                        .mapToObj(dev.gtoceum.core.common.recipe.NaniteCategories::forModule)
                        .map(com.gregtechceu.gtceu.integration.recipeviewer.jei.recipe.GTRecipeJEICategory::machineType)
                        .toList());
            }
            if (skinIndex == 5 && skinTicks == 70) capture(mc, "jei-nanites");
            if (skinIndex == 5 && skinTicks == 75) ChemistryJeiClient.show();
            if (skinIndex == 5 && skinTicks == 95) capture(mc, "jei-chemistry");
            if (skinTicks == (skinIndex == 5 ? 100 : 40)) mc.screen.onClose();
            return true;
        }
        var pos = SkinFixture.position(mc.getUser().getName().equals("GridEast") ? 48 : 64, skinIndex);
        if (skinTicks == 0) {
            if (mc.screen != null || !mc.level.getBlockState(pos).is(SkinFixture.BLOCKS.get(skinIndex))) return true;
            // Some clients round the configured GUI scale up to an even number.
            mc.getWindow().setGuiScale(scale);
            mc.gameMode.useItemOn(mc.player, net.minecraft.world.InteractionHand.MAIN_HAND,
                    new net.minecraft.world.phys.BlockHitResult(pos.getCenter(), net.minecraft.core.Direction.UP, pos, false));
            skinTicks++;
        } else if (mc.screen instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>) {
            if (++skinTicks == 15) capture(mc, "skin-" + skinIndex);
            if (skinIndex >= 3 && skinTicks == 20) {
                var runtime = appeng.client.integrations.jei.JEIPlugin.instance();
                var research = dev.gtoceum.core.integration.jei.ResearchJeiPlugin.TYPE;
                if (skinIndex == 5) {
                    var manager = runtime.getRecipeManager();
                    var focus = runtime.getJeiHelpers().getFocusFactory().createFocus(
                            mezz.jei.api.recipe.RecipeIngredientRole.OUTPUT, mezz.jei.api.constants.VanillaTypes.ITEM_STACK,
                            net.minecraft.world.item.Items.PRISMARINE_CRYSTALS.getDefaultInstance());
                    var trades = manager.createRecipeLookup(dev.ftb.mods.ftbxmodcompat.ftbquests.jei.JEIRecipeTypes.QUEST)
                            .limitFocus(java.util.List.of(focus)).get().toList();
                    if (trades.stream().noneMatch(trade -> trade.quest.id == dev.gtoceum.core.integration.ftb.QuestLogin.TRADE
                            && trade.hasInput(net.minecraft.world.item.Items.PRISMARINE_SHARD.getDefaultInstance())))
                        throw new AssertionError("Quest reward missing from JEI " + trades.size());
                    GtoceumCore.LOGGER.info("JEI quest input and output link passed");
                    var pages = manager.createRecipeLookup(research).get().toList();
                    if (pages.size() != dev.gtoceum.core.api.research.ResearchNode.values().size()
                            || pages.stream().noneMatch(page -> page.hasSample() && page.hasProducts()))
                        throw new AssertionError("Research guide missing synchronized samples or outputs " + pages.size());
                    var scanner = com.gregtechceu.gtceu.common.data.GTRecipeTypes.SCANNER_RECIPES.get();
                    var scans = manager.createRecipeLookup(com.gregtechceu.gtceu.integration.recipeviewer.jei.recipe
                            .GTRecipeJEICategory.TYPES.apply(scanner.getCategory())).get()
                            .filter(recipe -> recipe.data.contains("survey_body")).toList();
                    long expected = java.util.Arrays.stream(dev.gtoceum.core.api.space.SpaceBody.values())
                            .filter(body -> body.tier() > 0 && body.installed()).count();
                    if (expected == 0 || scans.size() != expected || scans.stream().anyMatch(recipe ->
                            recipe.data.contains(dev.gtoceum.core.api.space.PlanetScanner.SCAN) ||
                                    dev.gtoceum.core.common.recipe.ProcessInformation.lines(recipe).size() < 2))
                        throw new AssertionError("JEI chip reader displays " + scans.size() + "/" + expected);
                    GtoceumCore.LOGGER.info("JEI research pages {} with samples {} and gated products {}, surveys {}",
                            pages.size(), pages.stream().filter(p -> p.hasSample()).count(),
                            pages.stream().filter(p -> p.hasProducts()).count(), scans.size());
                }
                var type = skinIndex == 3 ? mezz.jei.api.constants.RecipeTypes.CRAFTING
                        : skinIndex == 4 ? mezz.jei.api.constants.RecipeTypes.BREWING : research;
                runtime.getRecipesGui().showTypes(java.util.List.of(type));
                return true;
            }
            if (skinIndex == 1) {
                if (skinTicks == 20) appeng.integration.abstraction.ItemListMod.setSearchText("diamond");
                if (skinTicks == 35) capture(mc, "jei-search");
                if (skinTicks == 40) appeng.integration.abstraction.ItemListMod.setSearchText("");
                if (skinTicks < 45) return true;
            }
            if (skinTicks >= 20) {
                mc.screen.onClose();
                skinTicks = 0;
                skinIndex++;
                if (skinIndex == SkinFixture.BLOCKS.size()) mc.resizeGui();
            }
        }
        return true;
    }

    static void capture(Minecraft mc, String name) {
        net.minecraft.client.Screenshot.grab(mc.gameDirectory, name + ".png",
                mc.getMainRenderTarget(), 1, message -> GtoceumCore.LOGGER.info("Menu {}", message.getString()));
    }

    private static void clickMenu(Minecraft mc, String key) {
        var mui = (icyllis.modernui.mc.MuiScreen) mc.screen;
        var root = (icyllis.modernui.view.ViewGroup) mui.getFragment().requireView();
        var label = net.minecraft.client.resources.language.I18n.get(key);
        root.post(() -> {
            for (int i = 0; i < root.getChildCount(); i++) {
                if (root.getChildAt(i) instanceof icyllis.modernui.widget.TextView text
                        && label.contentEquals(text.getText())) {
                    text.performClick();
                    return;
                }
            }
            throw new AssertionError("Missing menu button " + label);
        });
    }

    private static boolean checkingMenu(Minecraft mc) {
        if (attempts == 0 && mc.screen instanceof net.minecraft.client.gui.screens.options.OptionsScreen options) {
            options.onClose();
            titleTicks = 50;
            return true;
        }
        if (attempts == 0 && dev.gtoceum.core.client.menu.OdysseyMenus.isTitle(mc.screen)) {
            if (mc.screen instanceof TitleScreen || mc.screen.isPauseScreen()) throw new AssertionError("Title menu");
            if (titleTicks == 0 && mc.options.overrideWidth > 0 && mc.options.overrideHeight > 0) {
                mc.getWindow().setWindowed(mc.options.overrideWidth, mc.options.overrideHeight);
            }
            if (titleTicks == 45) return true; // Wait for the UI thread.
            if (++titleTicks == 40) capture(mc, "main-menu");
            if (titleTicks == 45) clickMenu(mc, "options.title");
            return titleTicks < 66;
        }
        if (attempts != 1 || mc.player == null || mc.player.tickCount < 12 || pauseTicks > 44) return false;
        if (pauseTicks == 0) {
            if (mc.screen != null) return true;
            mc.setScreen(new net.minecraft.client.gui.screens.PauseScreen(true));
        }
        if (!(mc.screen instanceof icyllis.modernui.mc.MuiScreen) || !mc.screen.isPauseScreen())
            throw new AssertionError("Pause menu");
        // Keep one-time login notices out of the fixture screenshots.
        if (++pauseTicks == 30) {
            mc.getToastManager().clear();
            mc.gui.getChat().clearMessages(false);
        }
        if (pauseTicks == 40) capture(mc, "pause-menu");
        if (pauseTicks == 45) clickMenu(mc, "menu.returnToGame");
        return true;
    }

    private static void checkInventory(net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingIn event) {
        var mc = Minecraft.getInstance();
        cellStep = 0;
        driveTicks = driveReady = 0;
        var screen = new net.minecraft.client.gui.screens.inventory.InventoryScreen(event.getPlayer());
        var ghost = new brachy.modularui.widgets.slot.ModularSlot(
                new com.gregtechceu.gtceu.api.transfer.item.CustomItemStackHandler(1), 0);
        ghost.initialize(null, true);
        if (!net.blay09.mods.inventoryessentials.InventoryEssentialsIgnores.shouldIgnoreSlot(screen, ghost)) {
            throw new AssertionError("Inventory gestures must skip ghost slots");
        }
        if (!appeng.client.gui.me.search.ExtraNameSearch.matches(
                net.minecraft.network.chat.Component.literal("钻石"), "zuanshi")) {
            throw new AssertionError("AE2 Pinyin search");
        }
        mc.options.save();
        GtoceumCore.LOGGER.info("Inventory gesture checks passed");
    }

    private static void tick(int port) {
        var mc = Minecraft.getInstance();
        if (++ticks > GridLoginTest.SESSION_TICKS || ticks % 20 == 0 && java.nio.file.Files.exists(java.nio.file.Path.of("../../stop-login-test"))) {
            mc.stop();
            return;
        }
        if (mc.screen instanceof net.minecraft.client.gui.screens.DeathScreen && mc.player != null) {
            if (++deathTicks == 10) {
                mc.player.respawn();
                mc.setScreen(null);
            }
            return;
        }
        deathTicks = 0;
        if (mc.getOverlay() != null || checkingMenu(mc) || (pauseTicks == 45 && (checkingHud(mc) || checkingMachine(mc)))
                || (pauseTicks == 45 && checkingInventoryScreens(mc)) || checkingSkins(mc)
                || (pauseTicks == 45 && (MapScreens.tick(mc, attempts) || ArtworkScreen.tick(mc, attempts)))) return;
        if (mc.player != null && mc.player.tickCount >= 12 && cellStep < 4) {
            if (cellStep % 2 == 0 && mc.screen == null) {
                String action = cellStep == 0 ? appeng.api.features.HotkeyAction.PORTABLE_ITEM_CELL
                        : appeng.api.features.HotkeyAction.PORTABLE_FLUID_CELL;
                var mapping = appeng.client.Hotkeys.getHotkeyMapping(action);
                if (mapping == null || mapping.mapping().isUnbound())
                    throw new AssertionError("Unbound fixture shortcut " + action);
                net.minecraft.client.KeyMapping.click(mapping.mapping().getKey());
                cellStep++;
            } else if (cellStep % 2 == 1 && mc.screen instanceof appeng.client.gui.me.common.MEStorageScreen<?> screen) {
                var expected = cellStep == 1 ? appeng.menu.me.common.MEStorageMenu.PORTABLE_ITEM_CELL_TYPE
                        : appeng.menu.me.common.MEStorageMenu.PORTABLE_FLUID_CELL_TYPE;
                if (screen.getMenu().getType() != expected) throw new AssertionError("Wrong portable screen");
                screen.onClose();
                if (++cellStep == 4) GtoceumCore.LOGGER.info("Portable cell screens passed");
            }
        }
        if ((cellStep == 4 || cellStep == 7) && mc.screen instanceof appeng.client.gui.me.common.MEStorageScreen<?> terminal) {
            var drives = terminal.getMenu().getSlots(appeng.menu.SlotSemantics.STORAGE_CELL);
            if (drives.size() != 5 || drives.stream().anyMatch(slot -> !slot.hasItem() || slot.x < 170)
                    || drives.getLast().y - drives.getFirst().y != 72) {
                if (++driveTicks > 120) throw new AssertionError("Missing right-hand portable cell panel "
                        + drives.stream().map(s -> s.x + "," + s.y + " " + s.getItem()).toList());
                return;
            }
            if (cellStep == 7) {
                ChemistryJeiClient.checkResync(false);
                rejoinExpected = true;
                GtoceumCore.LOGGER.info("Mounted terminal reopened after recipe sync");
                terminal.onClose();
                cellStep++;
                return;
            }
            if (++driveReady == 10) {
                if (attempts == 1) capture(mc, "issue-terminal");
                else ChemistryJeiClient.checkResync(true);
            }
            if (driveReady == 16) {
                terminal.onClose();
                cellStep++;
            }
            return;
        }
        if (cellStep == 5 && attempts == 1 && AutomationScreens.tick(mc)) return;
        if (cellStep == 5 && mc.screen == null && mc.player != null) {
            var file = dev.ftb.mods.ftbquests.client.ClientQuestFile.getInstance();
            if (file == null) return;
        var task = file.getTask(0xF12006L);
            if (!(task instanceof dev.gtoceum.core.integration.ftb.ResearchTask)) return;
            task.client().onButtonClicked(task, null, true);
            cellStep++;
        } else if (cellStep == 6 && mc.screen instanceof dev.gtoceum.core.client.ResearchScreen tree) {
            ClientCompatibility.guidebook();
            var search = tree.children().stream().filter(net.minecraft.client.gui.components.EditBox.class::isInstance)
                    .map(net.minecraft.client.gui.components.EditBox.class::cast).findFirst().orElseThrow();
            String database = dev.gtoceum.core.api.research.ResearchNode.require("data_base").title().getString();
            var selected = tree.children().stream().filter(net.minecraft.client.gui.components.Button.class::isInstance)
                    .map(net.minecraft.client.gui.components.Button.class::cast)
                    .anyMatch(button -> button.getMessage().getString().startsWith("› " + database.substring(0, 1)));
            if (!selected) throw new AssertionError("Research tree selection");
            search.setValue("nothing_matches_this_text");
            var next = tree.children().stream().filter(net.minecraft.client.gui.components.EditBox.class::isInstance)
                    .map(net.minecraft.client.gui.components.EditBox.class::cast).findFirst().orElseThrow();
            next.setValue("WETWARE_TECH");
            if (tree.children().stream().filter(net.minecraft.client.gui.components.Button.class::isInstance)
                    .map(net.minecraft.client.gui.components.Button.class::cast)
                    .noneMatch(button -> button.getMessage().getString().startsWith("› ")))
                throw new AssertionError("Research search must select the matching row");
            var templates = net.minecraft.client.resources.language.I18n.get("gtoceum_core.tree.templates");
            tree.children().stream().filter(net.minecraft.client.gui.components.Button.class::isInstance)
                    .map(net.minecraft.client.gui.components.Button.class::cast)
                    .filter(button -> button.getMessage().getString().equals(templates)).findFirst().orElseThrow()
                    .onPress(new net.minecraft.client.input.KeyEvent(257, 0, 0));
            if (!(mc.screen instanceof dev.gtoceum.core.client.TemplateScreen browser))
                throw new AssertionError("Research templates did not open");
            var templateSearch = browser.children().stream().filter(net.minecraft.client.gui.components.EditBox.class::isInstance)
                    .map(net.minecraft.client.gui.components.EditBox.class::cast).findFirst().orElseThrow();
            templateSearch.setValue("COMPONENT_IN_ASSEMBLY_LINE");
            if (browser.children().size() <= 4) throw new AssertionError("Expected assembly templates");
            browser.onClose();
            GtoceumCore.LOGGER.info("Research tree search passed");
            cellStep++;
            tree.onClose();
        }
        if (mc.screen instanceof DisconnectedScreen) {
            if (!rejoinExpected || attempts >= 2) {
                mc.stop();
                return;
            }
            if (ticks % 40 != 0) return;
        } else if (!dev.gtoceum.core.client.menu.OdysseyMenus.isTitle(mc.screen) || attempts > 0) return;
        if (attempts == 0) checkPanelTiming(mc);
        if (!appeng.util.Platform.formatPower(32, true).equals("32 EU/t")) {
            throw new AssertionError("Pack AE2 power display should show 32 EU/t for 32 AE/t");
        }
        String address = "127.0.0.1:" + port;
        attempts++;
        ConnectScreen.startConnecting(new TitleScreen(), mc, ServerAddress.parseString(address),
                new ServerData("Grid test", address, ServerData.Type.LAN), false, null);
    }

    private static void checkPanelTiming(Minecraft mc) {
        class TestPanel extends ModularPanel<TestPanel> {
            TestPanel() { super("animation_test"); }
            int duration() { return getAnimator().getDuration(); }
        }
        var panel = new TestPanel().size(100, 80);
        var screen = new GTGuiScreen(panel);
        screen.constructOverlay(mc.screen);
        try {
            screen.onResize(mc.screen.width, mc.screen.height);
            int expected = mc.getUser().getName().equals("GridWest") ? 375 : 250;
            if (!panel.isOpening() || panel.duration() != expected) {
                throw new AssertionError("Expected GregTech panel to open in " + expected + " ms, got " + panel.duration());
            }
        } finally {
            screen.getPanelManager().closeAll();
            screen.getPanelManager().dispose();
        }
    }
}
