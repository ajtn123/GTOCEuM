// SPDX-License-Identifier: MIT
package dev.gtoceum.core.client.game;

import brachy.modularui.drawable.GuiDraw;
import brachy.modularui.screen.viewport.ModularGuiContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Draws with one origin, and answers whether the mouse is on what was just drawn. */
final class Canvas {
    static final int INK = 0xFF2B2B33, FAINT = 0xFF75757F, PALE = 0xFFF4F4F8, GOLD = 0xFFFFC83D;
    private static final int LEFT = 0, NOTHING = -1;

    private final Font font = Minecraft.getInstance().font;
    private ModularGuiContext context;
    private GuiGraphicsExtractor graphics;
    private int x, y, clipTop, clipBottom;
    private int pressed = NOTHING;
    private boolean held, released;
    private List<Component> tooltip = List.of();

    void begin(ModularGuiContext context) {
        this.context = context;
        graphics = context.getGraphics();
        x = y = 0;
        clipTop = Integer.MIN_VALUE;
        clipBottom = Integer.MAX_VALUE;
        tooltip = List.of();
    }

    void end() {
        pressed = NOTHING;
        released = false;
        if (!tooltip.isEmpty()) {
            graphics.setComponentTooltipForNextFrame(font, tooltip, context.getAbsMouseX(), context.getAbsMouseY());
        }
    }

    void press(int button) {
        pressed = button;
        if (button == LEFT) held = true;
    }

    void release(int button) {
        if (button != LEFT || !held) return;
        held = false;
        released = true;
    }

    void move(int dx, int dy) {
        x += dx;
        y += dy;
    }

    /** Only what lies between these rows can be pointed at and is drawn. */
    void clip(int top, int width, int height) {
        clipTop = y + top;
        clipBottom = clipTop + height;
        graphics.enableScissor(x, clipTop, x + width, clipBottom);
    }

    void unclip() {
        clipTop = Integer.MIN_VALUE;
        clipBottom = Integer.MAX_VALUE;
        graphics.disableScissor();
    }

    int mouseX() { return context.getMouseX() - x; }
    int mouseY() { return context.getMouseY() - y; }
    boolean held() { return held; }
    boolean released() { return released; }

    boolean over(int left, int top, int width, int height) {
        int mx = mouseX(), my = mouseY();
        return mx >= left && my >= top && mx < left + width && my < top + height
                && context.getMouseY() >= clipTop && context.getMouseY() < clipBottom;
    }

    boolean pressed(int left, int top, int width, int height) {
        return pressed == LEFT && over(left, top, width, height);
    }

    void rect(float left, float top, float width, float height, int color) {
        GuiDraw.drawRect(graphics, x + left, y + top, width, height, color);
    }

    void frame(int left, int top, int width, int height, int color) {
        rect(left, top, width, 1, color);
        rect(left, top + height - 1, width, 1, color);
        rect(left, top + 1, 1, height - 2, color);
        rect(left + width - 1, top + 1, 1, height - 2, color);
    }

    /** A raised tile with light from the top left. */
    void tile(float left, float top, float width, float height, int color) {
        rect(left, top, width, height, color);
        rect(left, top, width, 1, 0x60FFFFFF);
        rect(left, top, 1, height, 0x60FFFFFF);
        rect(left, top + height - 1, width, 1, 0x50000000);
        rect(left + width - 1, top, 1, height, 0x50000000);
    }

    void well(int left, int top, int width, int height, int color) {
        rect(left, top, width, height, 0xFF3A3A44);
        rect(left + 1, top + 1, width - 2, height - 2, color);
    }

    int width(Component text) { return font.width(text); }

    /** Text that gets smaller when it does not fit. */
    void text(Component text, float left, float top, float room, int color) {
        int width = font.width(text);
        float scale = width > room ? room / width : 1;
        GuiDraw.drawText(graphics, text, x + left, y + top + (1 - scale) * 4, scale, color, false);
    }

    void centered(Component text, float left, float top, float width, float height, int color) {
        centered(text, left, top, width, height, 1, color);
    }

    void centered(Component text, float left, float top, float width, float height, float size, int color) {
        int length = font.width(text);
        float scale = Math.min(size, (width - 2) / Math.max(1, length));
        GuiDraw.drawText(graphics, text, x + left + (width - length * scale) / 2 + scale / 2,
                y + top + (height - 7 * scale) / 2, scale, color, false);
    }

    void item(ItemStack stack, int left, int top, int size) {
        GuiDraw.drawItem(graphics, stack, x + left, y + top, size, size, 0);
    }

    boolean button(int left, int top, int width, int height, Component label, boolean enabled, boolean selected) {
        boolean over = over(left, top, width, height);
        tile(left, top, width, height, !enabled ? 0xFF9A9AA4 : selected ? 0xFF3F7FBF : over ? 0xFF8793B0 : 0xFF6B7489);
        centered(label, left, top, width, height, enabled ? PALE : 0xFFCFCFD6);
        return enabled && clicked(left, top, width, height);
    }

    boolean clicked(int left, int top, int width, int height) {
        if (!pressed(left, top, width, height)) return false;
        pressed = NOTHING;
        sound();
        return true;
    }

    void sound() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1));
    }

    void tooltip(List<Component> lines) { tooltip = lines; }

    /** Covers a finished board. */
    void banner(Component text, int width, int height) {
        rect(0, height / 2f - 12, width, 24, 0xD0202028);
        centered(text, 0, height / 2f - 12, width, 24, GOLD);
    }
}
