// SPDX-License-Identifier: MIT
package dev.gtoceum.core.client;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.common.recipe.condition.DimensionCondition;
import com.gregtechceu.gtceu.integration.map.WaypointManager;
import com.gregtechceu.gtceu.utils.FormattingUtil;
import dev.gtoceum.core.common.wireless.energy.GridOverview;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.neoforged.fml.ModList;

import java.math.BigInteger;
import java.util.LinkedHashSet;
import java.util.List;

/** Inspect storage on the selected ME grid, grouped by dimension. */
public final class GridScreen extends Screen {
    private final GridOverview view;
    private final List<String> worlds;
    private static final boolean WORLD_MAP = ModList.get().isLoaded("xaeroworldmap");
    private int world, page, left, top, w, h, rows, pages, chart;
    private List<GridOverview.Tower> towers;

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
        if (client.screen instanceof GridScreen last) {
            screen.world = Math.max(0, screen.worlds.indexOf(last.worlds.get(last.world)));
            screen.page = last.page;
        }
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
        button(left + 27, top + 5, w - 144, selected.isEmpty() ? "—" :
                DimensionCondition.getDimensionName(Identifier.parse(selected)).getString(), () -> go(world + 1));
        button(left + w - 115, top + 5, 20, ">", () -> go(world + 1));
        button(left + w - 93, top + 5, 65, Component.translatable("gtoceum_core.tree.refresh").getString(),
                () -> minecraft.player.connection.sendCommand("gto_grid map"));
        button(left + w - 25, top + 5, 20, "×", this::onClose);
        towers = view.towers().stream().filter(t -> t.world().equals(selected)).toList();
        pages = Math.max(1, Math.ceilDiv(towers.size(), rows));
        page = Math.min(page, pages - 1);
        chart = w >= 380 && !towers.isEmpty() ? Math.min(w / 3, h - 86) : 0;
        if (WORLD_MAP) button(left + w - 116, top + h - 23, 86, label("map").getString(),
                () -> WorldMapLink.open(this));
        if (WaypointManager.isActive()) {
            int y = top + 53;
            for (var tower : towers.stream().skip((long) page * rows).limit(rows).toList()) {
                button(left + w - chart - 58, y, 50,
                        label(FacilityWaypoints.pinned(tower.location()) ? "unpin" : "pin").getString(), () -> {
                            FacilityWaypoints.toggle(tower.location(), label("array"));
                            rebuildWidgets();
                        });
                y += 32;
            }
        }
        if (pages > 1) {
            button(left + 5, top + h - 23, 23, "<", () -> { page = Math.floorMod(page - 1, pages); rebuildWidgets(); });
            button(left + w - 28, top + h - 23, 23, ">", () -> { page = (page + 1) % pages; rebuildWidgets(); });
        }
    }

    private static Component label(String key) {
        return Component.translatable("gtoceum_core.grid." + key);
    }

    @Override public boolean keyPressed(KeyEvent event) {
        if (WORLD_MAP && WorldMapLink.matches(event) && WorldMapLink.open(this)) return true;
        return super.keyPressed(event);
    }

    /** North-up projection of the selected dimension. Never fetch chunks or request another grid's data. */
    private void chart(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        int x = left + w - chart - 7, y = top + 50;
        var positions = towers.stream().map(tower -> tower.location().pos()).toList();
        BlockPos player = minecraft.player != null && minecraft.player.level().dimension() == towers.getFirst().location().dimension()
                ? minecraft.player.blockPosition() : null;
        var start = player == null ? positions.getFirst() : player;
        int minX = start.getX(), maxX = minX, minZ = start.getZ(), maxZ = minZ;
        for (var pos : positions) {
            minX = Math.min(minX, pos.getX());
            maxX = Math.max(maxX, pos.getX());
            minZ = Math.min(minZ, pos.getZ());
            maxZ = Math.max(maxZ, pos.getZ());
        }
        double scale = (chart - 24.0) / Math.max(32, Math.max(maxX - minX, maxZ - minZ));
        double originX = x + chart / 2.0 - (minX + maxX) * .5 * scale;
        double originZ = y + chart / 2.0 - (minZ + maxZ) * .5 * scale;
        g.fill(x, y, x + chart, y + chart, 0xff06121f);
        for (int i = 1; i < 4; i++) {
            int offset = chart * i / 4;
            g.fill(x + offset, y, x + offset + 1, y + chart, 0xff1e3547);
            g.fill(x, y + offset, x + chart, y + offset + 1, 0xff1e3547);
        }
        g.text(font, "N", x + 3, y + 3, 0xff98b4c6);
        if (player != null) {
            int px = (int) Math.round(originX + player.getX() * scale);
            int pz = (int) Math.round(originZ + player.getZ() * scale);
            g.fill(px - 5, pz, px + 6, pz + 1, 0xfff9faff);
            g.fill(px, pz - 5, px + 1, pz + 6, 0xfff9faff);
        }
        for (int i = 0; i < positions.size(); i++) {
            var pos = positions.get(i);
            int px = (int) Math.round(originX + pos.getX() * scale);
            int pz = (int) Math.round(originZ + pos.getZ() * scale);
            int row = i - page * rows;
            boolean highlighted = row >= 0 && row < rows && mouseX >= left + 5 && mouseX < x
                    && mouseY >= y + 32 * row && mouseY < y + 32 * row + 30;
            int size = highlighted ? 4 : 2;
            int color = FacilityWaypoints.pinned(towers.get(i).location()) ? 0xffffbb75 : 0xff62e3c7;
            g.fill(px - size, pz - size, px + size + 1, pz + size + 1, color);
            if (Math.abs(mouseX - px) <= 3 && Math.abs(mouseY - pz) <= 3)
                g.setTooltipForNextFrame(font, Component.literal(pos.toShortString()), mouseX, mouseY);
        }
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        g.fillGradient(left, top, left + w, top + h, 0xff10273b, 0xff07121f);
        int x = left + 8, y = top + 50, width = w - 16;
        g.text(font, font.plainSubstrByWidth(view.flow().getString(), width), x, top + 31, 0xff62e3c7);
        if (chart > 0) chart(g, mouseX, mouseY);
        width -= chart == 0 ? 0 : chart + 6;
        if (WaypointManager.isActive() && !towers.isEmpty()) width -= 56;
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
            g.text(font, font.plainSubstrByWidth(tier + " · " + t.position(), width), x, y, 0xffeaf5ff);
            g.fill(x, y + 11, x + width, y + 14, 0xff304f63);
            g.fill(x, y + 11, x + fill, y + 14, 0xff62e3c7);
            String text = t.contents();
            g.text(font, font.plainSubstrByWidth(text, width), x, y + 17, 0xffa8cbdf);
            if (mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + 30)
                g.setTooltipForNextFrame(font, Component.literal(text + " · " + FormattingUtil.formatNumbers(t.throughput()) + " EU/t"), mouseX, mouseY);
            y += 32;
        }
        String count = Component.translatable("gtoceum_core.grid.count", towers.size(), page + 1, pages).getString();
        g.text(font, font.plainSubstrByWidth(count, w - (WORLD_MAP ? 155 : 70)), left + 35, top + h - 18, 0xffbfe3f1);
        super.extractRenderState(g, mouseX, mouseY, delta);
    }

    @Override public boolean isPauseScreen() { return false; }
}
