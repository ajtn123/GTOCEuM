// SPDX-License-Identifier: MIT
package dev.gtoceum.core.client;

import dev.gtoceum.core.api.space.PlanetDiscovery;
import dev.gtoceum.core.api.space.SpaceBody;
import dev.gtoceum.core.api.space.SpaceTravel;
import dev.gtoceum.core.api.research.SpaceProgressOverview;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.event.ScreenEvent;
import org.exodusstudio.stellaris.client.screens.tablet.application.planets.PlanetSelectionAppScreen;
import org.exodusstudio.stellaris.common.entities.vehicles.RocketEntity;

import java.util.Arrays;
import java.util.List;

import static com.gregtechceu.gtceu.utils.FormattingUtil.formatNumbers;

/** Survey planning only. The underlying Stellaris menu and server retain control of travel. */
public final class StarMapScreen extends Screen {
    private List<Boolean> researchStatus = List.of();
    public static void setResearchStatus(List<Boolean> status) {
        if (Minecraft.getInstance().screen instanceof StarMapScreen map) map.researchStatus = List.copyOf(status);
    }
    private static final int INK = 0xffeaf5ff, DIM = 0xff99b5cc, GOLD = 0xffffc86b, AQUA = 0xff6ee8da;
    private final List<SpaceBody> bodies = Arrays.stream(SpaceBody.values()).filter(SpaceBody::installed).toList();
    private SpaceBody selected;
    private int left, top, w, h, split;

    StarMapScreen() {
        super(label("map"));
        selected = bodies.stream().filter(b -> !known(b)).findFirst().orElse(SpaceBody.EARTH);
    }

    static void addButton(ScreenEvent.Init.Post event) {
        if (event.getScreen() instanceof PlanetSelectionAppScreen screen) {
            event.addListener(Button.builder(label("map"), b -> Minecraft.getInstance().pushGuiLayer(new StarMapScreen()))
                    .bounds(screen.getLeftPos() + 115, Math.max(1, screen.getTopPos() - 20), 80, 18).build());
        }
    }

    private static boolean known(SpaceBody body) {
        return PlanetDiscovery.unlocked(Minecraft.getInstance().player, body);
    }

    private static Component label(String key, Object... args) {
        return Component.translatable("gtoceum_core.space." + key, args);
    }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    protected void init() {
        requestResearchStatus();
        w = Math.min(width - 8, 570);
        h = Math.min(height - 8, 320);
        left = (width - w) / 2;
        top = (height - h) / 2;
        split = left + w - Math.clamp(w * 2 / 5, 142, 188);
        int x = left + 6;
        for (var galaxy : SpaceBody.Galaxy.values()) {
            var first = bodies.stream().filter(b -> b.galaxy() == galaxy).findFirst();
            if (first.isEmpty()) continue;
            int size = (w - 42) / 3;
            var tab = addRenderableWidget(Button.builder(galaxy.displayName(), b -> {
                selected = first.get();
                rebuildWidgets();
            }).bounds(x, top + 5, size, 18).build());
            tab.active = selected.galaxy() != galaxy;
            x += size + 3;
        }
        addRenderableWidget(Button.builder(Component.literal("×"), b -> onClose())
                .bounds(left + w - 24, top + 5, 18, 18).build());
        for (var body : bodies) {
            if (body.galaxy() == selected.galaxy()) addRenderableWidget(new BodyButton(body));
        }
    }

    private static void requestResearchStatus() {
        var player = Minecraft.getInstance().player;
        if (player != null) player.connection.sendCommand("gto_research map");
    }

    // Schematic coordinates deliberately separate moons from their parent planets at the same radius.
    private record Point(int x, int y) {}
    private static Point position(SpaceBody body) {
        return switch (body) {
            case SOLAR_SURFACE -> new Point(50, 50);
            case MERCURY -> new Point(38, 35);
            case VENUS -> new Point(63, 30);
            case EARTH -> new Point(31, 58);
            case MOON -> new Point(20, 73);
            case MARS -> new Point(64, 66);
            case CERES -> new Point(78, 47);
            case IO -> new Point(17, 29);
            case GANYMEDE -> new Point(29, 11);
            case SATURN_RING -> new Point(49, 88);
            case TITAN -> new Point(78, 84);
            case ENCELADUS -> new Point(81, 13);
            case PLUTO -> new Point(6, 49);
            case BARNARDA_C, GLACIO -> new Point(77, 32);
        };
    }

    private final class BodyButton extends AbstractButton {
        private final SpaceBody body;

        BodyButton(SpaceBody body) {
            super(left + 10 + (split - left - 20) * position(body).x / 100 - 8,
                    top + 28 + (h - 53) * position(body).y / 100 - 8, 16, 16,
                    Component.translatable(body.translationKey()));
            this.body = body;
            setTooltip(Tooltip.create(getMessage()));
        }

        @Override
        public void onPress(InputWithModifiers input) { selected = body; }

        @Override
        protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
            int x = getX() + 8, y = getY() + 8;
            int color = known(body) ? AQUA : DIM;
            if (body == SpaceBody.SOLAR_SURFACE) color = GOLD;
            if (selected == body || isHoveredOrFocused()) g.outline(x - 7, y - 7, 15, 15, GOLD);
            g.fill(x - 3, y - 2, x + 4, y + 3, color);
            g.fill(x - 2, y - 3, x + 3, y + 4, color);
            if (!known(body)) g.fill(x - 1, y - 1, x + 2, y + 2, 0xff101b30);
            if (split - left >= 225 || selected == body || known(body)) {
                int tx = Math.clamp(x, left + 4 + font.width(getMessage()) / 2, split - 4 - font.width(getMessage()) / 2);
                g.centeredText(font, getMessage(), tx, y + 8, selected == body ? GOLD : color);
            }
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) { defaultButtonNarrationText(output); }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        int bottom = top + h, end = left + w;
        g.fillGradient(left, top, end, bottom, 0xff0c1b30, 0xff050c18);
        g.outline(left, top, w, h, 0xff41647d);
        g.fill(split, top + 27, end - 1, bottom - 1, 0xff122239);
        int cx = (left + split) / 2, cy = top + 28 + (h - 53) / 2;
        for (int i = 1; i < 130; i++) {
            int sx = left + 3 + i * 73 % (split - left - 6), sy = top + 28 + i * i * 17 % (h - 51);
            g.fill(sx, sy, sx + 1, sy + 1, 0xff486582);
        }
        for (int radius : new int[]{19, 30, 43}) {
            for (double a = 0; a < Math.PI * 2; a += 0.035) {
                int px = cx + (int) (Math.cos(a) * (split - left - 20) * radius / 100);
                int py = cy + (int) (Math.sin(a) * (h - 53) * radius / 100);
                g.fill(px, py, px + 1, py + 1, 0xff294562);
            }
        }
        g.fill(cx - 4, cy - 4, cx + 5, cy + 5, GOLD);
        g.text(font, label("map_team", bodies.stream().filter(StarMapScreen::known).count(), bodies.size()),
                left + 9, bottom - 15, AQUA);
        int x = split + 7, y = top + 34;
        var player = minecraft.player;
        var body = selected;
        g.text(font, Component.translatable(body.translationKey()), x, y, INK);
        y += 15;
        g.text(font, label("map_radius", formatNumbers(body.stellarDistance() / 100.0)), x, y, DIM);
        g.text(font, label("map_power", formatNumbers(body.receiverCWU(100000))), x, y + 11, DIM);
        y += 25;
        var lines = new java.util.ArrayList<Component>();
        if (body == SpaceBody.of(player.level().dimension())) lines.add(label("map_here"));
        if (body == SpaceBody.EARTH) lines.add(label("map_home"));
        else if (!known(body)) {
            lines.add(label("map_survey", body.ordinal(), body.tier()));
            lines.add(label("map_launch", new net.neoforged.neoforge.fluids.FluidStack(
                    SpaceTravel.fuelFluid(body.tier()), 16000).getHoverName()));
        } else lines.add(label("discovered", Component.translatable(body.translationKey()), body.tier()));
        var special = SpaceTravel.requiredModule(body);
        if (special != null) lines.add(label("module", special.asItem().getDefaultInstance().getHoverName()));
        if (body != SpaceBody.EARTH && player.getVehicle() instanceof RocketEntity rocket) {
            lines.add(label("map_crew", SpaceTravel.driveTier(rocket.getRocketModules())));
            var failure = SpaceTravel.equipment(body, rocket.getRocketModules());
            if (failure == null) lines.add(label("map_equipped"));
            else if (SpaceTravel.driveTier(rocket.getRocketModules()) < body.tier()) lines.add(failure);
        }
        if (body == SpaceBody.SATURN_RING) lines.add(label("map_ring"));
        else if (body == SpaceBody.SOLAR_SURFACE) lines.add(label("map_solar_suit"));
        else if (body != SpaceBody.EARTH) lines.add(label("map_seal"));
        for (var line : lines) {
            for (var part : font.split(line, end - x - 6)) {
                if (y + 10 < bottom) g.text(font, part, x, y, line == lines.getFirst() ? GOLD : INK);
                y += 10;
            }
            y += h < 260 ? 2 : 4;
        }
        y += 2;
        var research = SpaceProgressOverview.NODES;
        if (y + 10 < bottom) g.text(font, label("map_progression"), x, y, GOLD);
        y += 10;
        for (int i = 0; i < researchStatus.size(); i++) {
            boolean complete = researchStatus.get(i);
            var status = label(complete ? "map_research_complete" : "map_research_pending",
                    Component.translatable("gtoceum_core.technology." + research.get(i)));
            if (y + 10 < bottom) g.text(font, font.plainSubstrByWidth(status.getString(), end - x - 6), x, y, complete ? AQUA : DIM);
            y += 10;
        }
        if (y + 12 < bottom) g.text(font, font.plainSubstrByWidth(label("map_no_quests").getString(), end - x - 6), x, y + 2, DIM);
        super.extractRenderState(g, mouseX, mouseY, delta);
    }
}
