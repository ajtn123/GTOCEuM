// SPDX-License-Identifier: MIT
package dev.gtoceum.core.client;

import com.gregtechceu.gtceu.api.GTValues;
import dev.gtoceum.core.common.wireless.energy.GridOverview;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.math.BigInteger;
import java.util.LinkedHashSet;
import java.util.List;

/** Inspect storage on the selected ME grid, grouped by dimension. */
public final class GridScreen extends Screen {
    private final GridOverview view;
    private final List<String> worlds;
    private int world, page, left, top, w, h, rows, pages;

    private GridScreen(GridOverview view) {
        super(Component.literal("/gto_grid"));
        this.view = view;
        var names = new LinkedHashSet<String>();
        names.add(view.origin());
        for (var tower : view.towers()) names.add(tower.world());
        worlds = List.copyOf(names);
    }

    public static void open(GridOverview view) {
        var client = Minecraft.getInstance();
        var screen = new GridScreen(view);
        if (client.screen instanceof GridScreen last)
            screen.world = Math.max(0, screen.worlds.indexOf(last.worlds.get(last.world)));
        client.setScreen(screen);
    }

    private void go(int index) {
        world = Math.floorMod(index, worlds.size());
        page = 0;
        rebuildWidgets();
    }

    private void button(int x, int y, int width, String text, Runnable action) {
        String shown = font.width(text) <= width - 8 ? text : font.plainSubstrByWidth(text, width - 16) + "…";
        var control = Button.builder(Component.literal(shown), b -> action.run()).bounds(x, y, width, 18).build();
        if (!shown.equals(text)) control.setTooltip(Tooltip.create(Component.literal(text)));
        addRenderableWidget(control);
    }

    @Override protected void init() {
        w = Math.min(500, width - 12);
        h = Math.min(310, height - 12);
        left = (width - w) / 2;
        top = (height - h) / 2;
        rows = Math.max(1, (h - 83) / 32);
        String selected = worlds.get(world);
        button(left + 5, top + 5, 20, "<", () -> go(world - 1));
        button(left + 27, top + 5, w - 144, selected, () -> go(world + 1));
        button(left + w - 115, top + 5, 20, ">", () -> go(world + 1));
        button(left + w - 93, top + 5, 65, Component.translatable("gtoceum_core.tree.refresh").getString(),
                () -> minecraft.player.connection.sendCommand("gto_grid map"));
        button(left + w - 25, top + 5, 20, "×", this::onClose);
        var towers = view.towers().stream().filter(t -> t.world().equals(selected)).toList();
        pages = Math.max(1, Math.ceilDiv(towers.size(), rows));
        if (pages > 1) {
            button(left + 5, top + h - 23, 23, "<", () -> { page = Math.floorMod(page - 1, pages); rebuildWidgets(); });
            button(left + w - 28, top + h - 23, 23, ">", () -> { page = (page + 1) % pages; rebuildWidgets(); });
        }
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        g.fillGradient(left, top, left + w, top + h, 0xff10273b, 0xff07121f);
        int x = left + 8, y = top + 50, width = w - 16;
        var flow = Component.translatable("gtoceum_core.grid.flow", view.input(), view.output());
        g.text(font, font.plainSubstrByWidth(flow.getString(), width), x, top + 31, 0xff62e3c7);
        var towers = view.towers().stream().filter(t -> t.world().equals(worlds.get(world))).toList();
        if (towers.isEmpty()) {
            int line = y;
            for (var part : font.split(Component.translatable("gtoceum_core.grid.empty"), w - 16)) {
                g.text(font, part, left + 8, line, 0xffa8cbdf);
                line += 12;
            }
        }
        for (var t : towers.stream().skip((long) page * rows).limit(rows).toList()) {
            var cap = new BigInteger(t.capacity());
            int fill = cap.signum() == 0 ? 0 : new BigInteger(t.stored()).min(cap).multiply(BigInteger.valueOf(width)).divide(cap).intValue();
            String tier = t.tier() < 0 ? "—" : GTValues.VN[t.tier()];
            g.text(font, font.plainSubstrByWidth(tier + "  " + t.position(), width), x, y, 0xffeaf5ff);
            g.fill(x, y + 11, x + width, y + 14, 0xff304f63);
            g.fill(x, y + 11, x + fill, y + 14, 0xff62e3c7);
            String text = t.stored() + " / " + t.capacity() + " EU";
            g.text(font, font.plainSubstrByWidth(text, width), x, y + 17, 0xffa8cbdf);
            if (mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + 30)
                g.setTooltipForNextFrame(font, Component.literal(text + "   " + t.throughput() + " EU/t"), mouseX, mouseY);
            y += 32;
        }
        g.text(font, Component.translatable("gtoceum_core.grid.count", towers.size(), page + 1, pages),
                left + 35, top + h - 18, 0xffbfe3f1);
        super.extractRenderState(g, mouseX, mouseY, delta);
    }

    @Override public boolean isPauseScreen() { return false; }
}
