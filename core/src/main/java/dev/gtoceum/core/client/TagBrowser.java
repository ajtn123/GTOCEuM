// SPDX-License-Identifier: MIT
package dev.gtoceum.core.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.TreeSet;

import appeng.api.behaviors.ContainerItemStrategies;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.AEKeyType;
import appeng.client.gui.AEBaseScreen;
import com.glodblock.github.extendedae.client.gui.GuiTagExportBus;
import com.glodblock.github.extendedae.client.gui.GuiTagStorageBus;
import com.glodblock.github.extendedae.client.gui.widget.MultilineTextFieldWidget;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.ScreenEvent;

/** Keep ExtendedAE's own editor and packet validation. Both fields accept the same tag expression language. */
public final class TagBrowser extends Screen {
    private final List<MultilineTextFieldWidget> fields;
    private final List<String> tags;
    private final List<Button> rows = new ArrayList<>();
    private List<String> matches;
    private int left, top, panelWidth, panelHeight, page, field;
    private Button previous, next;
    private String query = "";

    static void install(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof AEBaseScreen<?> screen)
                || !(screen instanceof GuiTagStorageBus || screen instanceof GuiTagExportBus)) return;
        var fields = screen.children().stream().filter(MultilineTextFieldWidget.class::isInstance)
                .map(MultilineTextFieldWidget.class::cast).sorted(Comparator.comparingInt(MultilineTextFieldWidget::getY))
                .toList();
        if (fields.size() != 2) return;
        event.addListener(Button.builder(Component.literal("#"), b -> Minecraft.getInstance().pushGuiLayer(
                        new TagBrowser(fields, screen.getMenu().getCarried())))
                .bounds(screen.getGuiLeft() + 127, screen.getGuiTop() + 3, 19, 17)
                .tooltip(Tooltip.create(label("open"))).build());
    }

    private TagBrowser(List<MultilineTextFieldWidget> fields, ItemStack sample) {
        super(label("title"));
        this.fields = fields;
        var names = new TreeSet<String>();
        if (sample.isEmpty()) {
            for (var type : List.of(AEKeyType.items(), AEKeyType.fluids()))
                type.getTagNames().forEach(tag -> names.add(tag.location().toString()));
        } else {
            matchingTags(AEItemKey.of(sample), names);
            var content = ContainerItemStrategies.getContainedStack(sample);
            if (content != null) matchingTags(content.what(), names);
        }
        tags = List.copyOf(names);
    }

    private static void matchingTags(AEKey key, TreeSet<String> names) {
        key.getType().getTagNames().filter(key::isTagged).forEach(tag -> names.add(tag.location().toString()));
    }

    private static Component label(String key) { return Component.translatable("gtoceum_core.ae.tags." + key); }

    @Override public boolean isPauseScreen() { return false; }

    @Override protected void init() {
        panelWidth = Math.min(324, width - 12);
        int count = Math.max(1, Math.min(10, (height - 108) / 18));
        panelHeight = 96 + 18 * count;
        left = (width - panelWidth) / 2;
        top = (height - panelHeight) / 2;
        int x = left + 7, y = top + 21, w = panelWidth - 14;
        var search = new EditBox(font, x, y, w, 17, label("search"));
        search.setHint(label("search"));
        search.setValue(query);
        search.setResponder(value -> {
            query = value;
            filter();
        });
        addRenderableWidget(search);
        setInitialFocus(search);
        for (int i = 0; i < 2; i++) {
            int target = i;
            var button = addRenderableWidget(Button.builder(label(i == 0 ? "allow" : "deny"), b -> {
                field = target;
                rebuildWidgets();
            }).bounds(x + i * (w / 2 + 1), y + 20, w / 2 - 1, 17).build());
            button.active = field != i;
        }
        rows.clear();
        for (int row = 0; row < count; row++) {
            int index = row;
            rows.add(addRenderableWidget(Button.builder(Component.empty(), b -> choose(index))
                    .bounds(x, top + 61 + row * 18, w, 18).build()));
        }
        previous = addRenderableWidget(Button.builder(Component.literal("‹"), b -> show(page - 1))
                .bounds(x, top + panelHeight - 28, 24, 19).build());
        next = addRenderableWidget(Button.builder(Component.literal("›"), b -> show(page + 1))
                .bounds(x + 74, top + panelHeight - 28, 24, 19).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> onClose())
                .bounds(x + w - 80, top + panelHeight - 28, 80, 19).build());
        int current = page;
        filter();
        show(current);
    }

    private void filter() {
        String term = query.strip().toLowerCase(Locale.ROOT);
        matches = tags.stream().filter(tag -> tag.contains(term)).toList();
        show(0);
    }

    private void show(int requested) {
        page = Math.clamp(requested, 0, Math.max(0, pages() - 1));
        previous.active = page > 0;
        next.active = page + 1 < pages();
        for (int i = 0; i < rows.size(); i++) {
            var button = rows.get(i);
            int index = page * rows.size() + i;
            button.visible = index < matches.size();
            if (!button.visible) continue;
            var name = matches.get(index);
            button.setMessage(Component.literal(font.plainSubstrByWidth(name, button.getWidth() - 10)));
            button.setTooltip(Tooltip.create(Component.literal(name).append("\n").append(label("hint"))));
        }
    }

    private int pages() { return Math.ceilDiv(matches.size(), rows.size()); }

    private void choose(int row) {
        var input = fields.get(field);
        String selected = matches.get(page * rows.size() + row);
        if (minecraft.hasControlDown()) {
            minecraft.keyboardHandler.setClipboard(selected);
            return;
        }
        var old = input.getValue().strip();
        String result = old.isEmpty() || minecraft.hasShiftDown() ? selected : old + " | " + selected;
        if (result.length() > 1024) {
            minecraft.player.sendOverlayMessage(label("limit"));
            return;
        }
        input.setValue(result);
        onClose();
    }

    @Override public boolean mouseScrolled(double x, double y, double dx, double dy) {
        if (dy == 0) return false;
        show(page + (dy < 0 ? 1 : -1));
        return true;
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        g.fill(left, top, left + panelWidth, top + panelHeight, 0xff202434);
        g.text(font, title, left + 8, top + 7, 0xffeeeeff, false);
        if (matches.isEmpty()) g.text(font, label("empty"), left + 10, top + 65, 0xffffddae, false);
        String number = (matches.isEmpty() ? 0 : page + 1) + "/" + pages();
        g.text(font, number, left + 55 - font.width(number) / 2, top + panelHeight - 22, 0xffeeeeff, false);
        super.extractRenderState(g, mouseX, mouseY, partialTick);
    }
}
