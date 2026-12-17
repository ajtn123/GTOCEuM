// SPDX-License-Identifier: MIT
package dev.gtoceum.core.client;

import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import dev.gtoceum.core.api.research.ResearchNode;
import dev.gtoceum.core.api.research.ResearchOverview;
import dev.gtoceum.core.api.research.ResearchTemplate;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/** Browse synchronized assembly templates. Research, ownership, distance, carrier and payment stay server-side. */
public final class TemplateScreen extends Screen {
    private record Row(String id, ResearchNode node, ItemStack item, boolean unlocked) {
        boolean matches(String term) {
            return term.isEmpty() || id.contains(term) || node.getSerializedName().contains(term)
                    || TerminalSearch.contains(item.getHoverName(), term) || TerminalSearch.contains(node.title(), term);
        }
    }

    private final Screen parent;
    private final List<Row> entries;
    private List<Row> visible;
    private String query = "";
    private int page, left, top, widthPx, heightPx;
    private EditBox search;

    TemplateScreen(Screen parent, ResearchOverview view, ResearchNode focus) {
        super(label("templates"));
        this.parent = parent;
        entries = Stream.of(GTRecipeTypes.ASSEMBLY_LINE_RECIPES.get(), GTORecipeTypes.SUPRACHRONAL_ASSEMBLY_LINE_RECIPES.get())
                .flatMap(type -> type.getCategories().stream().flatMap(category -> type.getRecipesInCategory(category).stream()))
                .filter(ResearchTemplate::requiresTemplate).distinct()
                .map(recipe -> row(view, recipe))
                .sorted(Comparator.comparing((Row row) -> row.node != focus)
                        .thenComparing(row -> !row.unlocked).thenComparing(Row::id))
                .toList();
    }

    private static Row row(ResearchOverview view, GTRecipe recipe) {
        var node = ResearchTemplate.node(recipe);
        var item = RecipeHelper.getOutputItems(recipe).stream().findFirst().orElse(ItemStack.EMPTY);
        boolean unlocked = view.nodes().stream().anyMatch(entry -> entry.node() == node && entry.unlocked());
        return new Row(ResearchTemplate.exportName(recipe), node, item, unlocked);
    }

    private static Component label(String key, Object... args) {
        return Component.translatable("gtoceum_core.tree." + key, args);
    }

    @Override protected void init() {
        widthPx = Math.min(460, width - 10);
        heightPx = Math.min(310, height - 10);
        left = (width - widthPx) / 2;
        top = (height - heightPx) / 2;
        int count = Math.max(1, (heightPx - 75) / 22);
        var filtered = entries.stream().filter(row -> row.matches(query.strip().toLowerCase(Locale.ROOT))).toList();
        int pages = Math.max(1, Math.ceilDiv(filtered.size(), count));
        page = Math.floorMod(page, pages);
        visible = filtered.subList(page * count, Math.min(filtered.size(), (page + 1) * count));
        search = new EditBox(font, left + 7, top + 21, widthPx - 14, 17, label("find_template"));
        search.setMaxLength(120);
        search.setHint(label("find_template"));
        search.setValue(query);
        search.setResponder(text -> {
            int cursor = search.getCursorPosition();
            query = text;
            page = 0;
            rebuildWidgets();
            setFocused(search);
            search.setCursorPosition(Math.min(cursor, text.length()));
        });
        addRenderableWidget(search);
        for (int i = 0; i < visible.size(); i++) {
            var row = visible.get(i);
            var button = Button.builder(label(row.unlocked ? "record_now" : "template_locked"), b -> {
                if (minecraft.player != null) minecraft.player.connection.sendCommand("gto_research export " + row.id);
                minecraft.setScreen(null);
            }).bounds(left + widthPx - 85, top + 43 + i * 22, 78, 18).build();
            button.active = row.unlocked;
            button.setTooltip(Tooltip.create(Component.literal(row.id + "\n").append(row.node.title()).append("\n")
                    .append(label("carrier", ResearchTemplate.carrier(row.node).getHoverName())).append("\n")
                    .append(label("export_help"))));
            addRenderableWidget(button);
        }
        int bottom = top + heightPx - 23;
        addRenderableWidget(Button.builder(Component.literal("<"), b -> { page--; rebuildWidgets(); })
                .bounds(left + 6, bottom, 22, 17).build()).active = pages > 1;
        addRenderableWidget(Button.builder(Component.literal(">"), b -> { page++; rebuildWidgets(); })
                .bounds(left + 90, bottom, 22, 17).build()).active = pages > 1;
        addRenderableWidget(Button.builder(CommonComponents.GUI_BACK, b -> onClose())
                .bounds(left + widthPx - 85, bottom, 78, 17).build());
        pageLabel = (page + 1) + " / " + pages;
    }

    private String pageLabel;

    @Override public void onClose() { minecraft.setScreen(parent); }
    @Override public boolean isPauseScreen() { return false; }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int x, int y, float delta) {
        g.fillGradient(left, top, left + widthPx, top + heightPx, 0xff142a3c, 0xff09131e);
        g.text(font, title, left + 7, top + 7, 0xfff4c580);
        if (visible.isEmpty()) g.text(font, label("no_match"), left + 8, top + 50, 0xffbdcbd4);
        for (int i = 0; i < visible.size(); i++) {
            var row = visible.get(i);
            int rowY = top + 44 + i * 22;
            if (!row.item.isEmpty()) g.item(row.item, left + 8, rowY);
            String title = row.item.isEmpty() ? row.id : row.item.getHoverName().getString();
            g.text(font, font.plainSubstrByWidth(title, widthPx - 118), left + 28, rowY - 1, 0xffedf5fc);
            g.text(font, font.plainSubstrByWidth(row.node.title().getString(), widthPx - 118),
                    left + 28, rowY + 9, row.unlocked ? 0xff88d6ac : 0xffe5b66a);
        }
        g.text(font, pageLabel, left + 37, top + heightPx - 18, 0xffbdcbd4);
        super.extractRenderState(g, x, y, delta);
    }
}
