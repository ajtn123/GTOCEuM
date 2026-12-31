// SPDX-License-Identifier: MIT
package dev.gtoceum.core.client;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.utils.FormattingUtil;
import dev.gtoceum.core.api.mining.MinePlan;
import dev.gtoceum.core.api.mining.MiningOrders;
import dev.gtoceum.core.api.mining.MiningOrders.Action;
import dev.gtoceum.core.utils.Places;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.Locale;
import java.util.UUID;

/** The plan is staged on the server before the player can authorize any excavation. */
public final class MiningScreen extends Screen {
    private static final int W = 310, H = 226;
    private static final int GOLD = 0xfff1c375, WHITE = 0xffedf4f5, MUTED = 0xffacc4c9, GREEN = 0xff85dfb6;
    private CompoundTag data;
    private final UUID token;
    private UUID site;
    private int left, top, radius, depth, quota, age, slice = -1, page;
    private boolean draft, pit, marked, restore, confirm, confirmFill, report, help;
    private Direction supply = Direction.UP;
    private MinePlan plan;

    private MiningScreen(CompoundTag data) {
        super(label("title"));
        token = UUID.fromString(data.getStringOr("token", ""));
        update(data);
    }

    public static void open(CompoundTag data) {
        var client = Minecraft.getInstance();
        if (client.screen instanceof MiningScreen screen && screen.token.toString().equals(data.getStringOr("token", ""))) {
            if (data.getBooleanOr("refresh", false) && (screen.draft ||
                    !screen.site.toString().equals(data.getStringOr("site", "")))) return;
            screen.update(data);
            screen.rebuildWidgets();
        } else if (!data.getBooleanOr("refresh", false)) {
            client.setScreen(new MiningScreen(data));
        }
    }

    private static Component label(String key, Object... args) {
        return Component.translatable("gtoceum_core.mining." + key, args);
    }

    private static String lower(String text) {
        return text.toLowerCase(Locale.ROOT);
    }

    private String text(String key) { return data.getStringOr(key, ""); }
    private boolean flag(String key) { return data.getBooleanOr(key, false); }
    private int number(String key) { return data.getIntOr(key, 0); }
    private Component place(String world, String pos) {
        return Places.text(Identifier.parse(text(world)), BlockPos.of(data.getLongOr(pos, 0)));
    }

    private void update(CompoundTag next) {
        data = next;
        UUID selected = UUID.fromString(text("site"));
        boolean changed = !selected.equals(site);
        site = selected;
        if (changed) {
            confirm = confirmFill = report = false;
            slice = -1;
            page = 0;
        }
        if (site.equals(MiningOrders.NONE)) {
            if (changed && !draft) newPlan();
            return;
        }
        draft = help = false;
        var centre = BlockPos.of(data.getLongOr("origin", 0));
        radius = number("radius");
        depth = number("depth");
        plan = new MinePlan(centre.getX(), centre.getY(), centre.getZ(), radius, depth,
                MinePlan.Method.valueOf(text("method")));
        pit = plan.method() == MinePlan.Method.PIT;
        restore = flag("restore");
        quota = number("quota");
        supply = Direction.valueOf(text("supply"));
    }

    private void newPlan() {
        draft = true;
        pit = false;
        marked = flag("remote");
        supply = Direction.UP;
        radius = Math.min(number("maxRadius"), 16);
        depth = Math.clamp(depthLimit() - 5, 1, 96);
        quota = 0;
        restore = confirm = confirmFill = report = false;
        plan = null;
    }

    private void send(Action action, int value) {
        confirm = confirmFill = false;
        ClientPacketDistributor.sendToServer(new MiningOrders.Request(token, site, action, value, depth, quota,
                supply, restore, marked, pit));
    }

    private void send(Action action) {
        send(action, radius);
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override public void tick() {
        if (!draft && !confirm && !confirmFill && ++age % 20 == 0 && flag("busy")) send(Action.REFRESH);
    }

    private Button button(int x, int y, int width, Component name, Runnable click) {
        var button = Button.builder(name, ignored -> click.run()).bounds(left + x, top + y, width, 17).build();
        return addRenderableWidget(button);
    }

    private void numberBox(int x, int y, int width, int value, int digits, java.util.function.IntConsumer set) {
        var box = new EditBox(font, left + x, top + y, width, 16, Component.empty());
        box.setMaxLength(digits);
        box.setFilter(s -> s.chars().allMatch(c -> c >= '0' && c <= '9'));
        box.setValue(Integer.toString(value));
        box.setResponder(s -> set.accept(s.isEmpty() ? 0 : Integer.parseInt(s)));
        addRenderableWidget(box);
    }

    @Override protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
        if (help) {
            button(8, 202, 90, CommonComponents.GUI_BACK, () -> { help = false; rebuildWidgets(); });
            return;
        }
        button(181, 5, 18, Component.literal("<"), () -> send(Action.SELECT, draft ? 0 : number("index") - 1))
                .active = number("count") > 1 || draft && number("count") > 0;
        button(238, 5, 18, Component.literal(">"), () -> send(Action.SELECT, number("index") + 1))
                .active = number("count") > 1 || draft && number("count") > 0;
        button(259, 5, 44, label("new"), () -> { newPlan(); rebuildWidgets(); })
                .active = !draft && number("count") < number("slots");
        if (draft) draftControls();
        else siteControls();
        button(237, 202, 66, CommonComponents.GUI_DONE, this::onClose);
    }

    private void draftControls() {
        button(8, 31, 98, label(pit ? "pit" : flag("raise") ? "raise" : "shaft"), () -> {
            pit = !pit;
            if (!pit) marked = flag("remote");
            depth = Math.min(depth, depthLimit());
            rebuildWidgets();
        }).active = flag("pit");
        button(110, 31, 192, label(marked ? "use_mark" : pit ? "front" : "beneath"), () -> {
            marked = !marked;
            depth = Math.min(depth, depthLimit());
            rebuildWidgets();
        }).active = pit && !flag("remote") && !text("markWorld").isEmpty();
        numberBox(75, 76, 42, radius, 3, v -> radius = v);
        numberBox(75, 97, 42, depth, 3, v -> depth = v);
        numberBox(75, 118, 73, quota, 8, v -> quota = v);
        feedControls(149);
        var review = button(8, 202, 140, label("plan"), () -> send(Action.PLAN));
        review.setTooltip(Tooltip.create(label("plan_hint")));
        review.active = !marked || !text("markWorld").isEmpty();
        button(151, 202, 82, label("help"), () -> { help = true; rebuildWidgets(); });
    }

    private void feedControls(int y) {
        button(8, y, 142, label("supply", label(lower(supply.name()))), () -> {
            supply = Direction.values()[(supply.ordinal() + 1) % Direction.values().length];
            if (!draft) send(Action.SETTINGS);
            rebuildWidgets();
        }).active = pit && (draft || !text("phase").equals("RESTORED"));
        boolean filling = !draft && text("phase").equals("BACKFILL");
        button(153, y, 149, label(filling ? "backfill" : restore && pit ? "auto" : "leave"), () -> {
            restore = !restore;
            if (!draft) send(Action.SETTINGS);
            rebuildWidgets();
        }).active = pit && (draft || !filling && !text("phase").equals("EXHAUSTED") && !text("phase").equals("RESTORED"));
    }

    private void siteControls() {
        var phase = text("phase");
        boolean ready = phase.equals("READY");
        boolean finished = phase.equals("EXHAUSTED") || phase.equals("RESTORED");
        button(8, 126, 72, label(flag("busy") ? "pause" : flag("paused") ? "resume" : "start"),
                () -> send(flag("busy") ? Action.PAUSE : Action.START)).active = !finished;
        button(82, 126, 72, label("survey"), () -> { report = true; send(Action.SURVEY); }).active = ready;
        var fill = button(156, 126, 72, label(confirmFill ? "fill_now" : "backfill"), () -> {
            if (confirmFill || finished) {
                confirmFill = false;
                send(Action.BACKFILL);
            } else {
                confirm = false;
                confirmFill = true;
                rebuildWidgets();
            }
        });
        fill.active = pit && number("remaining") > 0 && !phase.equals("BACKFILL");
        fill.setTooltip(Tooltip.create(label("fill_hint")));
        button(230, 126, 72, label(report ? "section" : "report"), () -> { confirm = confirmFill = false; report = !report; rebuildWidgets(); })
                .active = flag("surveyed") || phase.equals("SURVEY");
        feedControls(146);
        var limit = button(8, 166, 106, label("quota_set", quota == 0 ? "∞" : quota), () -> {
            int n = number("ore");
            quota = quota >= plan.volume() ? 0 : quota == 0 ? n + 64 : quota <= n + 64 ? n + 256 :
                    quota <= n + 256 ? n + 1024 : quota <= n + 1024 ? n + 4096 : 0;
            send(Action.SETTINGS);
        });
        limit.active = !finished && !phase.equals("BACKFILL");
        limit.setTooltip(Tooltip.create(label("quota_hint")));
        button(117, 166, 91, label("priority"), () -> send(Action.FIRST)).active = number("index") > 0;
        button(211, 166, 91, label("outline"), () -> { send(Action.OUTLINE); onClose(); })
                .active = minecraft.level != null && minecraft.level.dimension().identifier().toString().equals(text("world"));
        if (report) {
            button(9, 100, 75, label(slice < 0 ? "all_depths" : "slice", slice + 1), () -> {
                confirm = confirmFill = false;
                slice = slice >= 7 ? -1 : slice + 1;
                rebuildWidgets();
            }).active = number("tier") >= GTValues.IV;
            button(277, 100, 24, Component.literal(">"), () -> {
                confirm = confirmFill = false;
                page = (page + 1) % Math.max(1, Math.ceilDiv(number("types"), 4));
                rebuildWidgets();
            }).active = number("types") > 4;
        }
        var remove = button(8, 202, 142, label(confirm ? "confirm" : "remove"), () -> {
            if (confirm) {
                confirm = false;
                send(Action.REMOVE);
            } else {
                confirmFill = false;
                confirm = true;
                rebuildWidgets();
            }
        });
        remove.active = !flag("busy");
        remove.setTooltip(Tooltip.create(label("forget_hint")));
        button(153, 202, 80, label("refresh"), () -> { confirm = confirmFill = false; send(Action.REFRESH); });
    }

    private void line(GuiGraphicsExtractor g, int x, int y, int length, Component msg, int color) {
        g.text(font, font.plainSubstrByWidth(msg.getString(), length), left + x, top + y, color);
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int x, int y, float delta) {
        g.fillGradient(left, top, left + W, top + H, 0xff19313e, 0xff0b171f);
        g.fill(left + 7, top + 25, left + W - 7, top + 26, 0xff4b7480);
        if (help) {
            line(g, 9, 10, 280, label("help"), GOLD);
            int row = top + 34;
            for (String key : new String[]{"help_text", "plan_hint", "fill_hint"}) {
                for (var part : font.split(label(key), W - 24)) {
                    g.text(font, part, left + 12, row, key.equals("help_text") ? WHITE : MUTED);
                    row += 11;
                }
                row += 6;
            }
            super.extractRenderState(g, x, y, delta);
            return;
        }
        int tier = number("tier");
        line(g, 9, 10, 169, label("header", tier == GTValues.ULV ?
                Component.translatable("material.gtceu.steam") : GTValues.VN[tier]), GOLD);
        g.text(font, (draft ? "+" : String.valueOf(number("index") + 1)) + "/" + number("count"),
                left + 202, top + 10, WHITE);
        if (draft) drawDraft(g);
        else drawSite(g);
        if (!text("error").isEmpty()) line(g, 9, 188, 292, label("wait." + text("error")), 0xffff9982);
        super.extractRenderState(g, x, y, delta);
    }

    private int depthLimit() {
        int limit = pit ? MinePlan.pitDepth(radius) : MinePlan.MAX_DEPTH;
        int available = marked ? number("markDepth") : number(pit ? "pitDepth" : "available");
        return available > 0 ? Math.min(limit, available) : limit;
    }

    private void drawDraft(GuiGraphicsExtractor g) {
        line(g, 9, 54, 292, marked && !text("markWorld").isEmpty() ? place("markWorld", "mark") :
                label(marked ? "need_mark" : pit ? "pit_hint" : "shaft_hint"), MUTED);
        line(g, 9, 80, 63, label("radius"), WHITE);
        line(g, 9, 101, 63, label("depth"), WHITE);
        line(g, 9, 122, 63, label("quota"), WHITE);
        line(g, 123, 80, 172, label("limit", number("maxRadius"), radius * 2 + 1), MUTED);
        int limit = depthLimit();
        line(g, 123, 101, 172, label("depth_limit", limit), depth > limit ? GOLD : MUTED);
        line(g, 155, 122, 145, label("unlimited"), MUTED);
        line(g, 9, 173, 292, label(pit ? "feed_hint" : flag("pit") ? "pit_unlock" : "shaft_hint"), GOLD);
        if (text("error").isEmpty()) line(g, 9, 188, 292,
                label("preview_rate", FormattingUtil.formatNumbers(number(pit ? "pitRate" : "shaftRate") / 40.0)), GREEN);
    }

    private void drawSite(GuiGraphicsExtractor g) {
        line(g, 9, 31, 292, place("world", "origin"), WHITE);
        g.fill(left + 7, top + 44, left + 303, top + 121, 0xff0b1b23);
        if (report) drawReport(g);
        else drawSection(g);
        Component status = confirmFill ? label("fill_warning") : flag("disabled") ? label("disabled") : flag("paused") ? label("paused") :
                !text("reason").isEmpty() ? label("wait." + text("reason")) : label(lower(text("phase")));
        if (text("error").isEmpty()) line(g, 9, 188, 292, status, text("reason").isEmpty() ? GREEN : GOLD);
    }

    private void drawSection(GuiGraphicsExtractor g) {
        int h = Math.min(60, plan.depth());
        for (int row = 0; row < h; row++) {
            int layer = row * plan.depth() / h;
            int inset = 38 * plan.inset(layer) / plan.radius();
            int reach = pit ? 38 - inset : row % 9 == 8 ? 25 : 2;
            int y = top + 51 + 60 * row / h;
            g.fill(left + 13, y, left + 91, top + 51 + 60 * (row + 1) / h, 0xff53616a);
            g.fill(left + 52 - reach, y, left + 53 + reach, top + 51 + 60 * (row + 1) / h,
                    plan.first(layer) < number("progress") ? 0xff427565 : 0xff172e36);
        }
        int at = number("address");
        int yy = top + 51 + 60 * plan.layer(at) / plan.depth();
        g.fill(left + 12, yy, left + 92, yy + 1, GOLD);
        line(g, 101, 50, 196, label("size", label(lower(text("method"))), plan.width(), plan.depth()), GOLD);
        line(g, 101, 63, 196, label("bounds", plan.x() - radius, plan.x() + radius,
                plan.z() - radius, plan.z() + radius), WHITE);
        line(g, 101, 76, 196, label("bottom", plan.yAt(plan.end() - 1), FormattingUtil.formatNumbers(plan.volume())),
                MUTED);
        line(g, 101, 89, 196, number("mined") == 0 && number("original") >= 0 ?
                label("original", FormattingUtil.formatNumbers(number("original"))) : label("yields",
                        FormattingUtil.formatNumbers(number("ore")),
                                FormattingUtil.formatNumbers(number("mined") - number("ore"))), WHITE);
        line(g, 101, 102, 196, pit && text("reason").isEmpty() ? label("holes",
                FormattingUtil.formatNumbers(number("filled")), FormattingUtil.formatNumbers(number("remaining"))) :
                label("head", plan.xAt(at), plan.yAt(at), plan.zAt(at)), GREEN);
    }

    private void drawReport(GuiGraphicsExtractor g) {
        int[] values = data.getIntArray("density").orElseGet(() -> new int[0]);
        int[] cells = new int[64];
        int max = 1;
        for (int i = 0; i < values.length; i++) {
            if (slice < 0 || i / 64 == slice) max = Math.max(max, cells[i % 64] += values[i]);
        }
        for (int i = 0; i < 64; i++) {
            int px = left + 21 + 6 * (i % 8);
            int py = top + 48 + 6 * (i / 8);
            int n = (int) (180 * Math.sqrt((double) cells[i] / max));
            int color = n == 0 ? 0xff1b3745 : 0xff464c2a + (n << 16) + (n * 3 / 4 << 8);
            g.fill(px, py, px + 5, py + 5, color);
        }
        line(g, 91, 49, 207, flag("surveyed") ? number("tier") >= GTValues.HV ?
                label("estimate", FormattingUtil.formatNumbers(number("estimate")),
                        FormattingUtil.formatNumbers(number("waste"))) : label("sample") :
                label("scanning", 100L * number("progress") / plan.end()), GOLD);
        for (int i = 0; i < 4 && 4 * page + i < number("types"); i++) {
            int index = 4 * page + i;
            var id = Identifier.tryParse(text("name" + index));
            if (id == null) continue;
            var material = GTRegistries.MATERIALS.getValue(id);
            var name = material == null ? BuiltInRegistries.BLOCK.getValue(id).getName() : material.getLocalizedOreName();
            String suffix = number("tier") >= GTValues.HV ? "  × " + number("amount" + index) : "";
            line(g, 91, 62 + i * 11, 195, name.copy().append(suffix), WHITE);
        }
        line(g, 91, 107, 181, label("sample_hint"), MUTED);
    }
}
