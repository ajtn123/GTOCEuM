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
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid = GtoceumCore.ID, value = Dist.CLIENT)
public final class GridLoginClient {
    private static int ticks, attempts, cellStep;

    @SubscribeEvent
    public static void checkInventory(net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingIn event) {
        if (Integer.getInteger("gtoceum.verify.loginPort", 0) == 0) return;
        var mc = Minecraft.getInstance();
        cellStep = 0;
        var config = yalter.mousetweaks.Main.config;
        if (config.lmbTweakWithoutItem || !config.lmbTweakWithItem || !config.rmbTweak || !config.wheelTweak) {
            throw new AssertionError("Mouse Tweaks gesture configuration");
        }
        var screen = new net.minecraft.client.gui.screens.inventory.InventoryScreen(event.getPlayer());
        var handler = new yalter.mousetweaks.handlers.GuiContainerHandler(screen);
        var ghost = new brachy.modularui.widgets.slot.ModularSlot(
                new net.neoforged.neoforge.items.ItemStackHandler(1), 0);
        ghost.initialize(null, true);
        if (!handler.isIgnored(ghost)
                || !net.blay09.mods.inventoryessentials.InventoryEssentialsIgnores.shouldIgnoreSlot(screen, ghost)) {
            throw new AssertionError("Inventory gestures must skip ghost slots");
        }
        if (!appeng.client.gui.me.search.ExtraNameSearch.matches(
                net.minecraft.network.chat.Component.literal("钻石"), "zuanshi")) {
            throw new AssertionError("AE2 Pinyin search");
        }
        mc.options.save();
        GtoceumCore.LOGGER.info("Inventory gesture checks passed");
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        int port = Integer.getInteger("gtoceum.verify.loginPort", 0);
        if (port == 0) return;
        var mc = Minecraft.getInstance();
        if (++ticks > 7200) { mc.stop(); return; }
        if (mc.getOverlay() != null) return;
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
        if (cellStep == 4 && mc.screen == null && mc.player != null) {
            var file = dev.ftb.mods.ftbquests.client.ClientQuestFile.getInstance();
            if (file == null) return;
            var task = file.getTask(0x4700000000000206L);
            if (!(task instanceof dev.gtoceum.core.integration.ftb.ResearchTask)) return;
            task.client().onButtonClicked(task, null, true);
            cellStep++;
        } else if (cellStep == 5 && mc.screen instanceof dev.gtoceum.core.client.ResearchScreen tree) {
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
            GtoceumCore.LOGGER.info("Research tree search passed");
            cellStep++;
            tree.onClose();
        }
        if (mc.screen instanceof DisconnectedScreen) {
            if (attempts >= 2 || ticks % 40 != 0) {
                if (attempts >= 2) mc.stop();
                return;
            }
        } else if (!(mc.screen instanceof TitleScreen) || attempts > 0) return;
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
