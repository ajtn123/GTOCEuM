// SPDX-License-Identifier: MIT
package dev.gtoceum.core.client;

import java.util.ArrayList;
import java.util.List;

import appeng.client.gui.AEBaseScreen;
import appeng.client.gui.me.search.RepoSearch;
import appeng.client.gui.style.Blitter;
import appeng.client.gui.style.PaletteColor;
import appeng.client.gui.style.ScreenStyle;
import appeng.client.gui.widgets.AETextField;
import appeng.core.localization.GuiText;
import appeng.menu.SlotSemantics;
import appeng.menu.me.common.GridInventoryEntry;
import appeng.menu.slot.FakeSlot;
import appeng.util.Icon;
import dev.gtoceum.core.ae.PatternContentMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import org.lwjgl.glfw.GLFW;

/** AE2's normal search grammar and ghost ingredients, with one preference group per row. */
public final class PatternContentScreen extends AEBaseScreen<PatternContentMenu> {
    private static final int ROWS = 5, TOP = 41, LEFT = 24;
    private final List<Slot> filters;
    private final List<Integer> matches = new ArrayList<>();
    private final AETextField search;
    private Button previous, next;
    private int page, revision = -1;

    public PatternContentScreen(PatternContentMenu menu, Inventory inventory, Component title, ScreenStyle style) {
        super(menu, inventory, title, style);
        filters = menu.getSlots(SlotSemantics.CONFIG);
        search = widgets.addTextField("search");
        search.setPlaceholder(GuiText.SearchPlaceholder.text());
        search.setTooltipMessage(List.of(GuiText.SearchTooltip.text(), GuiText.SearchTooltipModId.text(),
                GuiText.SearchTooltipTag.text(), GuiText.SearchTooltipItemId.text()));
        search.setResponder(text -> {
            page = 0;
            revision = -1;
        });
    }

    @Override protected boolean shouldAddToolbar() { return false; }

    @Override protected void init() {
        super.init();
        previous = addRenderableWidget(Button.builder(Component.literal("‹"), b -> show(page - 1))
                .bounds(leftPos + 135, topPos + 19, 17, 16).build());
        next = addRenderableWidget(Button.builder(Component.literal("›"), b -> show(page + 1))
                .bounds(leftPos + 185, topPos + 19, 17, 16).build());
        revision = -1;
    }

    @Override protected void updateBeforeRender() {
        super.updateBeforeRender();
        if (revision == menu.revision()) return;
        revision = menu.revision();
        var searcher = new RepoSearch();
        String query = search.getValue().strip();
        searcher.setSearchString(query);
        matches.clear();
        for (int start = 0; start < filters.size(); start += 9) {
            boolean show = query.isEmpty();
            for (int i = start; !show && i < start + 9; i++) {
                var key = menu.key(i);
                if (key != null) show = searcher.matches(new GridInventoryEntry(i, key, 1, 0, false));
            }
            if (show) matches.add(start / 9);
        }
        show(page);
    }

    private int pages() { return (matches.size() + ROWS - 1) / ROWS; }

    private void show(int requested) {
        page = Math.max(0, Math.min(requested, pages() - 1));
        previous.active = page > 0;
        next.active = page + 1 < pages();
        for (var slot : filters) {
            ((FakeSlot) slot).setActive(false);
            ((FakeSlot) slot).setPosition(-10000, -10000);
        }
        for (int i = 0; i < ROWS && page * ROWS + i < matches.size(); i++) {
            int row = matches.get(page * ROWS + i);
            for (int j = 0; j < 9; j++) {
                var slot = (FakeSlot) filters.get(row * 9 + j);
                slot.setActive(true);
                slot.setPosition(LEFT + j * 18, TOP + i * 18);
            }
        }
    }

    @Override public boolean mouseScrolled(double x, double y, double dx, double dy) {
        if (dy != 0 && isHovering(6, TOP - 1, imageWidth - 12, ROWS * 18, x, y)) {
            show(page + (dy < 0 ? 1 : -1));
            return true;
        }
        return super.mouseScrolled(x, y, dx, dy);
    }

    @Override public boolean keyPressed(KeyEvent event) {
        if (search.isFocused() && (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_ESCAPE)) {
            search.setFocused(false);
            setFocused(null);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override public void drawBG(GuiGraphicsExtractor g, int x, int y, int mouseX, int mouseY, float partialTick) {
        super.drawBG(g, x, y, mouseX, mouseY, partialTick);
        for (var slot : menu.slots) {
            if (slot.isActive()) Blitter.icon(Icon.SLOT_BACKGROUND).dest(x + slot.x - 1, y + slot.y - 1).blit(g);
        }
        for (int i = 0; i < ROWS && page * ROWS + i < matches.size(); i++) {
            int row = matches.get(page * ROWS + i);
            for (int j = 0; j < 9; j++) {
                if (menu.key(row * 9 + j) == null) continue;
                int sx = x + LEFT + j * 18, sy = y + TOP + i * 18;
                g.fill(sx, sy, sx + 16, sy + 16, 0x5945de8b);
                break;
            }
        }
    }

    @Override public void drawFG(GuiGraphicsExtractor g, int x, int y, int mouseX, int mouseY) {
        int color = style.getColor(PaletteColor.DEFAULT_TEXT_COLOR).toARGB();
        g.text(font, font.plainSubstrByWidth(title.getString(), 193), 8, 6, color, false);
        String number = (matches.isEmpty() ? 0 : page + 1) + "/" + pages();
        g.text(font, number, 169 - font.width(number) / 2, 23, color, false);
        if (matches.isEmpty()) g.text(font, label("empty"), LEFT, TOP, color, false);
        g.text(font, Component.translatable("container.inventory"), LEFT, 136, color, false);
        var hint = label("preferred");
        g.text(font, hint, 186 - font.width(hint), 136, 0xff206244, false);
        if (isHovering(180 - font.width(hint), 132, font.width(hint) + 12, 14, mouseX, mouseY))
            g.setTooltipForNextFrame(font, label("help"), mouseX, mouseY);
        for (int i = 0; i < ROWS && page * ROWS + i < matches.size(); i++) {
            int row = matches.get(page * ROWS + i), top = TOP + i * 18;
            String rowNumber = Integer.toString(row + 1);
            g.text(font, rowNumber, 20 - font.width(rowNumber), top + 4, color, false);
            boolean mixed = (menu.mixedTypes & (1 << row)) != 0;
            if (mixed || (menu.conflicts & (1 << row)) != 0) {
                g.text(font, "!", 192, top + 4, 0xff9b2c19, false);
                if (isHovering(186, top, 16, 16, mouseX, mouseY))
                    g.setTooltipForNextFrame(font, label(mixed ? "mixed" : "conflict"), mouseX, mouseY);
            }
        }
    }

    private static Component label(String key) { return Component.translatable("gtoceum_core.ae.preferences." + key); }
}
