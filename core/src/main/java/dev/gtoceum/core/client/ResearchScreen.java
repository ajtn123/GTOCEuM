// SPDX-License-Identifier: MIT
package dev.gtoceum.core.client;

import dev.gtoceum.core.api.research.ResearchNode;
import dev.gtoceum.core.api.research.ResearchOverview;
import dev.gtoceum.core.api.research.ResearchOverview.Entry;
import dev.gtoceum.core.api.research.ResearchTemplate;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;

public final class ResearchScreen extends Screen {
    private final ResearchOverview view;
    private Entry selected;
    private int page, slot, rows, left, top, split, right, bottom;
    private boolean ready;

    private ResearchScreen(ResearchOverview view) {
        super(label("title"));
        this.view = view;
        selected = view.nodes().stream().filter(this::available).findFirst().orElse(view.nodes().getFirst());
    }

    public static void open(ResearchOverview view) {
        if (view.nodes().isEmpty()) return;
        var client = Minecraft.getInstance();
        var next = new ResearchScreen(view);
        if (client.screen instanceof ResearchScreen old) {
            next.selected = next.entry(old.selected.node());
            next.ready = old.ready && next.available(next.selected);
            next.slot = Math.min(old.slot, Math.max(0, view.slots().size() - 1));
        }
        client.setScreen(next);
    }

    private Entry entry(ResearchNode node) {
        return view.nodes().stream().filter(e -> e.node() == node).findFirst().orElseThrow();
    }

    private boolean available(Entry e) {
        return e.work() < e.required() && e.node().prerequisites().stream().allMatch(n -> entry(n).unlocked());
    }

    private static Component label(String id, Object... args) {
        return Component.translatable("gtoceum_core.tree." + id, args);
    }

    private static Component name(ResearchNode n) {
        return Component.translatableWithFallback("gtoceum_core.technology." + n.getSerializedName(),
                n.getSerializedName().replace('_', ' '));
    }

    private void command(String suffix) {
        if (minecraft.player != null) minecraft.player.connection.sendCommand("gto_research " + suffix);
    }

    private void button(int x, int y, int w, Component text, Runnable action) {
        var clipped = font.width(text) > w - 8 ? Component.literal(font.plainSubstrByWidth(text.getString(), w - 16) + "…") : text;
        var button = Button.builder(clipped, b -> action.run()).bounds(x, y, w, 18).build();
        if (clipped != text) button.setTooltip(Tooltip.create(text));
        addRenderableWidget(button);
    }

    private List<Entry> visible() {
        return ready ? view.nodes().stream().filter(this::available).toList() : view.nodes();
    }

    private void select(Entry e) {
        selected = e;
        if (!available(e)) ready = false;
        rebuildWidgets();
    }

    @Override
    protected void init() {
        int w = Math.min(width - 10, 560);
        int h = Math.min(height - 10, 350);
        left = (width - w) / 2;
        top = (height - h) / 2;
        right = left + w;
        bottom = top + h;
        split = left + w * 2 / 5;
        rows = Math.max(1, (h - 79) / 19);
        var list = visible();
        page = Math.max(0, list.indexOf(selected)) / rows;
        int x = left + 5, y = top + 26, col = split - x - 4;
        button(x, top + 4, col, label(ready ? "ready" : "all"), () -> {
            ready = !ready;
            if (visible().isEmpty()) ready = false;
            select(visible().getFirst());
        });
        for (var e : list.stream().skip((long) page * rows).limit(rows).toList()) {
            var title = Component.literal(e == selected ? "› " : e.unlocked() ? "✓ " : available(e) ? "+ " : "· ")
                    .append(name(e.node()));
            button(x, y, col, title, () -> select(e));
            y += 19;
        }
        int pages = Math.ceilDiv(list.size(), rows);
        button(x, bottom - 51, 23, Component.literal("<"), () -> select(list.get(Math.floorMod(page - 1, pages) * rows)));
        button(split - 27, bottom - 51, 23, Component.literal(">"), () -> select(list.get((page + 1) % pages * rows)));
        int start = split + 6, end = right - 6;
        button(end - 21, top + 4, 21, Component.literal("×"), this::onClose);
        button(end - 102, top + 4, 78, label("refresh"), () -> command("tree"));
        var parents = selected.node().prerequisites();
        int segment = (end - start) / Math.max(1, parents.size());
        for (int i = 0; i < parents.size(); i++) {
            var parent = entry(parents.get(i));
            button(start + segment * i, bottom - 73, segment - 1,
                    Component.literal(parent.unlocked() ? "✓ " : "← ").append(name(parent.node())), () -> select(parent));
        }
        button(start, bottom - 51, end - start, label("details"), () -> {
            command("info " + selected.node().getSerializedName());
            onClose();
        });
        if (!view.slots().isEmpty()) {
            var center = view.slots().get(slot);
            var target = center.target().map(n -> n.getSerializedName()).orElse("—");
            button(x, bottom - 24, w - 135, Component.literal("#" + (slot + 1) + "  " + center.location() + "  " + target), () -> {
                slot = (slot + 1) % view.slots().size();
                rebuildWidgets();
            });
            boolean idle = center.target().isEmpty();
            if (!idle || available(selected)) button(end - 120, bottom - 24, 120, label(idle ? "start" : "cancel"), () -> {
                command(idle ? "start " + (slot + 1) + " " + selected.node().getSerializedName() : "cancel " + (slot + 1));
                command("tree");
            });
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        g.fillGradient(left, top, right, bottom, 0xff142a3c, 0xff09131e);
        g.fill(split, top + 25, right - 1, bottom - 28, 0xff122232);
        int x = split + 7, y = top + 30, w = right - x - 7;
        int white = 0xffebf5fc, teal = 0xff70edcd, grey = 0xffabbdcb;
        g.text(font, (page + 1) + " / " + Math.ceilDiv(visible().size(), rows), left + 35, bottom - 46, grey);
        if (view.slots().isEmpty()) g.text(font, label("no_center"), left + 8, bottom - 19, grey);
        g.text(font, font.plainSubstrByWidth(title.getString(), w - 103), x, top + 9, white);
        var n = selected.node();
        var lines = new java.util.ArrayList<Component>();
        lines.add(name(n));
        lines.add(label(selected.unlocked() ? "done" : available(selected) ? "ready" : "locked"));
        lines.add(Component.literal(selected.work() + " / " + selected.required() + " CWU"));
        for (var need : n.requirements().values().entrySet()) {
            lines.add(Component.translatable("gtoceum_core.research.tag." + need.getKey().getSerializedName())
                    .append(" " + view.points().get(need.getKey()) + " / " + need.getValue()));
        }
        lines.add(label(selected.scanned() ? "scanned" : "scan", n.discoveryKey()));
        lines.add(label("carrier", ResearchTemplate.carrier(n).getHoverName()));
        for (var line : lines) {
            for (var part : font.split(line, w)) {
                if (y + 10 <= bottom - 75) g.text(font, part, x, y, line == lines.getFirst() ? white :
                        line == lines.get(1) ? teal : grey);
                y += 10;
            }
            y += 2;
        }
        super.extractRenderState(g, mouseX, mouseY, delta);
    }

    @Override public boolean isPauseScreen() { return false; }
}
