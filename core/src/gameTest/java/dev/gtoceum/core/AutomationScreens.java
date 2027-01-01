// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import appeng.api.parts.IPartHost;
import appeng.api.stacks.AEItemKey;
import appeng.client.gui.widgets.AETextField;
import appeng.client.integrations.jei.JEIPlugin;
import appeng.menu.SlotSemantics;
import appeng.menu.implementations.InterfaceMenu;
import appeng.menu.implementations.SetStockAmountMenu;
import com.glodblock.github.extendedae.client.gui.GuiTagExportBus;
import com.glodblock.github.extendedae.client.gui.GuiTagStorageBus;
import dev.gtoceum.core.ae.ExchangeStorageMonitor;
import dev.gtoceum.core.client.PatternContentScreen;
import dev.gtoceum.core.client.TagBrowser;
import mezz.jei.api.constants.VanillaTypes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Drive JEI's registered drop handler, AE2's own amount submenu and both ExtendedAE tag editors. */
final class AutomationScreens {
    private static int phase, ticks;
    private static Screen lastRendered;
    private static int renderedRevision;
    private static Screen pendingCapture;
    private static int captureFrames;

    // A packet can update all 288 filters several client ticks before AE2 lays out the visible page.
    static void rendered(Screen screen) {
        if (screen == pendingCapture) captureFrames++;
        if (phase >= 12) return;
        lastRendered = screen;
        if (screen instanceof PatternContentScreen pattern) renderedRevision = pattern.getMenu().revision();
    }

    // Wait for the updated slots to reach the render target, even if several ticks run between frames.
    static boolean readyToCapture(Screen screen) {
        if (pendingCapture != screen) {
            pendingCapture = screen;
            captureFrames = 0;
            Minecraft.getInstance().getToastManager().clear();
        }
        if (captureFrames < 2) return false;
        pendingCapture = null;
        return true;
    }

    static boolean tick(Minecraft mc) {
        if (phase == 13) return ManaMenuScreens.tick(mc);
        // The server can open the mana bus before the monitor has rendered its rate.
        if (phase == 12 && ManaMenuScreens.started(mc) && ManaMenuScreens.tick(mc)) return true;
        if (mc.player == null) return true;
        if (++ticks > 180) throw new AssertionError("Automation phase " + phase + " stalled on " + mc.screen);
        if (ticks < 10 || (mc.screen != null && mc.screen != lastRendered)) return true;
        if (mc.screen instanceof PatternContentScreen screen) {
            var menu = screen.getMenu();
            if (renderedRevision != menu.revision()) return true;
            var slots = menu.getSlots(SlotSemantics.CONFIG);
            long active = slots.stream().filter(s -> s.isActive()).count();
            if (phase == 0) {
                if (menu.key(279) == null || menu.conflicts != 2 || menu.mixedTypes != 4) return true;
                if (slots.size() != 288 || active != 45)
                    throw new AssertionError("Pattern page expected 45/288 active slots, got " + active + "/" + slots.size());
                GridLoginClient.capture(mc, "pattern-content");
                screen.children().stream().filter(AETextField.class::isInstance).map(AETextField.class::cast)
                        .findFirst().orElseThrow().setValue("*redstone");
            } else if (phase == 1) {
                if (!slots.get(287).isActive() || active != 9)
                    throw new AssertionError("Pattern search did not isolate row 32, got " + active + " active slots");
                var jei = JEIPlugin.instance();
                var cobble = new ItemStack(Items.COBBLESTONE);
                var ingredient = jei.getIngredientManager().createTypedIngredient(VanillaTypes.ITEM_STACK, cobble, false).orElseThrow();
                var targets = jei.getScreenHelper().getGhostIngredientHandlers(screen).stream()
                        .flatMap(handler -> handler.getTargetsTyped(screen, ingredient, true).stream()).toList();
                if (targets.size() != 9) throw new AssertionError("Expected nine JEI ghost targets, found " + targets.size());
                targets.getLast().accept(cobble);
            } else {
                if (!AEItemKey.of(Items.COBBLESTONE).equals(menu.key(287)) || menu.conflicts != (2 | Integer.MIN_VALUE))
                    return true;
                if (!readyToCapture(screen)) return true;
                GridLoginClient.capture(mc, "pattern-filtered");
                screen.onClose();
            }
        } else if (mc.screen instanceof appeng.client.gui.AEBaseScreen<?> screen
                && screen.getMenu() instanceof InterfaceMenu menu) {
            var slots = menu.getSlots(SlotSemantics.CONFIG);
            if (slots.size() != 9 || slots.getFirst().getSlotIndex() != 27 || slots.getLast().getSlotIndex() != 35)
                throw new AssertionError("Cable interface did not open page four");
            if (phase == 3) {
                GridLoginClient.capture(mc, "cable-interface");
                menu.openSetAmountMenu(35);
            } else if (phase == 5) {
                screen.onClose();
            } else return true;
        } else if (phase == 4 && mc.screen instanceof appeng.client.gui.AEBaseScreen<?> screen
                && screen.getMenu() instanceof SetStockAmountMenu amount) {
            if (amount.getInitialAmountLong() != 3_000_000_000L || amount.getMaxAmountLong() < 5_000_000_000L)
                throw new AssertionError("Truncated stock limit on cable interface");
            GridLoginClient.capture(mc, "cable-amount");
            amount.confirmLong(5_000_000_000L);
        } else if (mc.screen instanceof GuiTagStorageBus || mc.screen instanceof GuiTagExportBus) {
            if (phase == 6 || phase == 9) {
                GridLoginClient.capture(mc, phase == 6 ? "tag-storage" : "tag-export");
                press(mc.screen, "#");
            } else if (phase == 8 || phase == 11) {
                mc.screen.onClose();
            } else return true;
        } else if (mc.screen instanceof TagBrowser browser && (phase == 7 || phase == 10)) {
            if (phase == 10) press(browser, net.minecraft.client.resources.language.I18n.get("gtoceum_core.ae.tags.deny"));
            String tag = phase == 7 ? "minecraft:planks" : "minecraft:water";
            var search = browser.children().stream().filter(EditBox.class::isInstance).map(EditBox.class::cast)
                    .findFirst().orElseThrow();
            if (!search.getValue().equals(tag)) search.setValue(tag);
            if (phase == 7) {
                if (!readyToCapture(browser)) return true;
                GridLoginClient.capture(mc, "tag-browser");
            }
            press(browser, tag);
        } else if (phase == 12 && mc.screen == null && mc.level != null) {
            var pos = new BlockPos(mc.getUser().getName().equals("GridEast") ? 50 : 66, 200, 48);
            mc.player.lookAt(EntityAnchorArgument.Anchor.EYES, pos.getCenter().add(-0.5, 0, 0));
            if (ticks < 26 || !(mc.level.getBlockEntity(pos) instanceof IPartHost host)
                    || !(host.getPart(Direction.WEST) instanceof ExchangeStorageMonitor monitor)
                    || monitor.getRateText() == null || !"+20/s".equals(monitor.getRateText().getString())) return true;
            GridLoginClient.capture(mc, "exchange-monitor");
        } else return true;
        GtoceumCore.LOGGER.info("Automation client phase {} passed", phase);
        lastRendered = null; // A search can change the layout without changing the menu revision.
        ticks = 0;
        phase++;
        return true;
    }

    private static void press(Screen screen, String label) {
        var button = screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                .filter(b -> b.active && b.visible && b.getMessage().getString().equals(label)).findFirst()
                .orElseThrow(() -> new AssertionError("Missing " + label + " on " + screen));
        button.onPress(new KeyEvent(257, 0, 0));
    }
}
