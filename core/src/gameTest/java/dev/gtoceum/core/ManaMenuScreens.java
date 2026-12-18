// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import appeng.api.stacks.GenericStack;
import appeng.client.gui.AEBaseScreen;
import appeng.menu.SlotSemantics;
import appeng.menu.implementations.IOBusMenu;
import appeng.menu.implementations.InterfaceMenu;
import appeng.menu.me.items.PatternEncodingTermMenu;
import appeng.parts.encoding.EncodingMode;
import dev.gtoceum.core.ae.ManaKey;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Items;

/** Pick up a real tablet, right-click each phantom slot, then encode and read the resulting pattern. */
final class ManaMenuScreens {
    private static final Identifier TABLET = Identifier.parse("botania:mana_tablet");
    private static int phase, step, ticks, visibleTicks;

    static boolean started(Minecraft mc) {
        return step != 0 || phase != 0 || mc.screen instanceof appeng.client.gui.implementations.IOBusScreen;
    }

    static boolean tick(Minecraft mc) {
        if (phase == 3) return false;
        if (++ticks > 240) throw new AssertionError("Mana client menu stalled: " + phase + "/" + step + " " + mc.screen);
        if (!(mc.screen instanceof AEBaseScreen<?> screen)) return true;
        var menu = screen.getMenu();
        Slot target;
        if ((phase == 0 && menu instanceof IOBusMenu) || (phase == 1 && menu instanceof InterfaceMenu)) {
            target = menu.getSlots(SlotSemantics.CONFIG).getFirst();
        } else if (phase == 2 && menu instanceof PatternEncodingTermMenu pattern) {
            if (pattern.getMode() != EncodingMode.PROCESSING) return true;
            target = pattern.getProcessingInputSlots()[0];
        } else return true;
        if (!target.isActive()) return true;
        var held = menu.getCarried();
        var tabletSlot = menu.slots.stream().filter(slot -> slot.container == mc.player.getInventory()
                && TABLET.equals(BuiltInRegistries.ITEM.getKey(slot.getItem().getItem()))).findFirst();
        if (step == 0 && tabletSlot.isPresent() && held.isEmpty()) {
            click(screen, tabletSlot.get(), 0);
        } else if (step == 1 && TABLET.equals(BuiltInRegistries.ITEM.getKey(held.getItem()))) {
            click(screen, target, 1);
        } else if (step == 2 && mana(target) != null) {
            if (!awaitCapture()) return true;
            if (phase == 1) {
                var manager = appeng.client.integrations.jei.JEIPlugin.instance().getIngredientManager();
                var typed = appeng.client.integrations.jei.GenericEntryStackHelper.stackToIngredient(manager, mana(target));
                if (typed == null || !mana(target).equals(
                        appeng.client.integrations.jei.GenericEntryStackHelper.ingredientToStack(typed))) {
                    throw new AssertionError("JEI did not round-trip the Mana stock key and amount");
                }
            }
            GridLoginClient.capture(mc, switch (phase) {
                case 0 -> "mana-export";
                case 1 -> "mana-interface";
                default -> "mana-processing";
            });
            if (phase < 2) {
                screen.onClose();
                phase++;
                step = 0;
                ticks = 0;
                return true;
            }
            var empty = menu.slots.stream().filter(s -> s.container == mc.player.getInventory() && !s.hasItem())
                    .findFirst().orElseThrow();
            click(screen, empty, 0);
        } else if (step == 3 && held.isEmpty()) {
            var stone = menu.slots.stream().filter(s -> s.container == mc.player.getInventory() && s.getItem().is(Items.STONE))
                    .findFirst().orElseThrow();
            click(screen, stone, 0);
        } else if (step == 4 && held.is(Items.STONE)) {
            click(screen, ((PatternEncodingTermMenu) menu).getProcessingOutputSlots()[0], 0);
        } else if (step == 5 && ((PatternEncodingTermMenu) menu).getProcessingOutputSlots()[0].hasItem()) {
            ((PatternEncodingTermMenu) menu).encode();
        } else if (step == 6 && menu.getSlots(SlotSemantics.ENCODED_PATTERN).getFirst().hasItem()) {
            if (!awaitCapture()) return true;
            GridLoginClient.capture(mc, "mana-encoded");
            screen.onClose();
            phase++;
        } else return true;
        step++;
        ticks = 0;
        return true;
    }

    private static boolean awaitCapture() {
        // Screenshots read the last rendered frame, not this tick's synchronized slot state.
        if (++visibleTicks < 6) return false;
        visibleTicks = 0;
        return true;
    }

    private static GenericStack mana(Slot slot) {
        var stack = GenericStack.unwrapItemStack(slot.getItem());
        return stack != null && stack.what() == ManaKey.INSTANCE ? stack : null;
    }

    private static void click(AEBaseScreen<?> screen, Slot slot, int button) {
        var event = new MouseButtonEvent(screen.getGuiLeft() + slot.x + 8, screen.getGuiTop() + slot.y + 8,
                new MouseButtonInfo(button, 0));
        screen.mouseClicked(event, false);
        screen.mouseReleased(event);
    }
}
