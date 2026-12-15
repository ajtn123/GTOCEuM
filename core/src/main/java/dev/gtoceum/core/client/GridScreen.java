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
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/** Follow a repeater in either direction, including dimensions with no local storage. */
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
        for (var link : view.links()) {
            names.add(link.from());
            if (!link.to().isEmpty()) names.add(link.to());
        }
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

    private List<String> neighbors() {
        var result = new ArrayList<String>();
        String name = worlds.get(world);
        for (var edge : view.links()) {
            if (edge.from().equals(name)) result.add(edge.to());
            else if (edge.to().equals(name)) result.add(edge.from());
        }
        return result;
    }

    @Override protected void init() {
        w = Math.min(500, width - 12);
        h = Math.min(310, height - 12);
        left = (width - w) / 2;
        top = (height - h) / 2;
        rows = Math.max(1, (h - 68) / 32);
        String selected = worlds.get(world);
        button(left + 5, top + 5, 20, "<", () -> go(world - 1));
        button(left + 27, top + 5, w - 144, selected, () -> go(world + 1));
        button(left + w - 115, top + 5, 20, ">", () -> go(world + 1));
        button(left + w - 93, top + 5, 65, Component.translatable("gtoceum_core.tree.refresh").getString(),
                () -> minecraft.player.connection.sendCommand("gto_grid map"));
        button(left + w - 25, top + 5, 20, "×", this::onClose);
        var neighbors = neighbors();
        var towers = view.towers().stream().filter(t -> t.world().equals(selected)).toList();
        pages = Math.max(1, Math.ceilDiv(Math.max(neighbors.size(), towers.size()), rows));
        int i = 0;
        for (var edge : view.links()) {
            if (!edge.from().equals(selected) && !edge.to().equals(selected)) continue;
            if (i / rows == page) {
                var target = neighbors.get(i);
                button(left + 6, top + 36 + 32 * (i % rows), w / 2 - 16,
                        GTValues.VN[edge.tier()] + " ↔ " + (target.isEmpty() ? "—" : target),
                        () -> { if (!target.isEmpty()) go(worlds.indexOf(target)); });
            }
            i++;
        }
        if (pages > 1) {
            button(left + 5, top + h - 23, 23, "<", () -> { page = Math.floorMod(page - 1, pages); rebuildWidgets(); });
            button(left + w - 28, top + h - 23, 23, ">", () -> { page = (page + 1) % pages; rebuildWidgets(); });
        }
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        g.fillGradient(left, top, left + w, top + h, 0xff10273b, 0xff07121f);
        int x = left + w / 2 + 4, y = top + 35, width = w / 2 - 12;
        g.fill(x - 8, top + 29, x - 7, top + h - 28, 0xff416377);
        var towers = view.towers().stream().filter(t -> t.world().equals(worlds.get(world))).toList();
        if (view.links().isEmpty() && towers.isEmpty()) {
            int line = y;
            for (var part : font.split(Component.translatable("gtoceum_core.grid.empty"), w / 2 - 16)) {
                g.text(font, part, left + 8, line, 0xffa8cbdf);
                line += 12;
            }
        }
        for (var t : towers.stream().skip((long) page * rows).limit(rows).toList()) {
            var cap = new BigInteger(t.capacity());
            int fill = cap.signum() == 0 ? 0 : new BigInteger(t.stored()).multiply(BigInteger.valueOf(width)).divide(cap).intValue();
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
        g.text(font, Component.translatable("gtoceum_core.grid.count", neighbors().size(), towers.size(), page + 1, pages),
                left + 35, top + h - 18, 0xffbfe3f1);
        super.extractRenderState(g, mouseX, mouseY, delta);
    }

    @Override public boolean isPauseScreen() { return false; }
}
