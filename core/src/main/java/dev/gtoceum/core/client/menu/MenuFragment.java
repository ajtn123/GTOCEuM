// SPDX-License-Identifier: MIT
package dev.gtoceum.core.client.menu;

import java.util.ArrayList;
import java.util.List;

import icyllis.modernui.fragment.Fragment;
import icyllis.modernui.mc.SimpleScreen;
import icyllis.modernui.mc.MuiScreen;
import icyllis.modernui.mc.ScreenCallback;
import icyllis.modernui.util.DataSet;
import icyllis.modernui.view.KeyEvent;
import icyllis.modernui.view.LayoutInflater;
import icyllis.modernui.view.View;
import icyllis.modernui.view.ViewGroup;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.CreditsAndAttributionScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.ShareToLanScreen;
import net.minecraft.client.gui.screens.achievement.StatsScreen;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.multiplayer.SafetyScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.social.SocialInteractionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.server.dialog.Dialogs;
import net.minecraft.tags.DialogTags;
import net.neoforged.neoforge.client.gui.modlist.ModListScreen;
import org.lwjgl.glfw.GLFW;

public final class MenuFragment extends Fragment implements ScreenCallback {
    record Action(String label, Runnable run) {}
    private final List<Action> actions = new ArrayList<>();
    private boolean paused;
    private Screen host;
    private Action credits;

    static boolean isTitle(Screen screen) {
        return screen instanceof MuiScreen mui && mui.getFragment() instanceof MenuFragment menu && !menu.paused;
    }

    static Screen create(Minecraft mc, Screen parent, boolean paused) {
        var menu = new MenuFragment();
        menu.paused = paused;
        menu.host = new SimpleScreen(menu, menu, null, parent.getTitle()) {
            @Override
            public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
                if (!paused) graphics.fillGradient(0, 0, width, height, 0xff060d1e, 0xff153553);
            }
        };
        if (paused) menu.pauseActions(mc, parent);
        else menu.titleActions(mc, parent);
        menu.credits = new Action(I18n.get("title.credits"), () -> mc.setScreen(new CreditsAndAttributionScreen(parent)));
        return menu.host;
    }

    private void add(String key, Runnable action) {
        actions.add(new Action(I18n.get(key), action));
    }

    private void titleActions(Minecraft mc, Screen parent) {
        var resume = LastSession.resume(mc, parent);
        if (resume != null) add("gui.continue", resume);
        add("menu.singleplayer", () -> mc.setScreen(new SelectWorldScreen(parent)));
        add("menu.multiplayer", mc.allowsMultiplayer() ? () -> mc.setScreen(mc.options.skipMultiplayerWarning
                ? new JoinMultiplayerScreen(parent) : new SafetyScreen(parent)) : null);
        settings(mc, parent);
        add("menu.quit", mc::stop);
    }

    private void pauseActions(Minecraft mc, Screen parent) {
        add("menu.returnToGame", () -> mc.setScreen(null));
        add("gui.advancements", () -> mc.setScreen(new AdvancementsScreen(mc.player.connection.getAdvancements(), parent)));
        add("gui.stats", () -> mc.setScreen(new StatsScreen(parent, mc.player.getStats())));
        settings(mc, parent);
        var local = mc.getSingleplayerServer();
        if (local != null && !local.isPublished()) {
            add("menu.shareToLan", () -> mc.setScreen(new ShareToLanScreen(parent)));
        } else {
            add("menu.playerReporting", () -> mc.setScreen(new SocialInteractionsScreen(parent)));
        }
        var connection = mc.player.connection;
        var registry = connection.registryAccess().lookupOrThrow(Registries.DIALOG);
        var extra = registry.get(DialogTags.PAUSE_SCREEN_ADDITIONS);
        if (extra.isPresent() && extra.get().size() == 1) {
            addDialog(mc, parent, extra.get().get(0));
        } else if (extra.isPresent() && extra.get().size() > 1) {
            registry.get(Dialogs.CUSTOM_OPTIONS).ifPresent(dialog -> addDialog(mc, parent, dialog));
        } else if (!connection.serverLinks().isEmpty()) {
            registry.get(Dialogs.SERVER_LINKS).ifPresent(dialog -> addDialog(mc, parent, dialog));
        }
        actions.add(new Action(CommonComponents.disconnectButtonLabel(mc.isLocalServer()).getString(),
                () -> mc.getReportingContext().draftReportHandled(mc, parent,
                        () -> mc.disconnectFromWorld(ClientLevel.DEFAULT_QUIT_MESSAGE), true)));
    }

    private void addDialog(Minecraft mc, Screen parent, net.minecraft.core.Holder<net.minecraft.server.dialog.Dialog> dialog) {
        actions.add(new Action(dialog.value().common().computeExternalTitle().getString(),
                () -> mc.player.connection.showDialog(dialog, parent)));
    }

    private void settings(Minecraft mc, Screen parent) {
        add("options.title", () -> mc.setScreen(new OptionsScreen(parent, mc.options, paused)));
        add("fml.menu.mods", () -> mc.setScreen(ModListScreen.create(parent)));
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, DataSet state) {
        return new MenuLayout(requireContext(), paused, actions, credits, action -> {
            var mc = Minecraft.getInstance();
            mc.schedule(() -> {
                if (mc.screen == host) action.run();
            });
        });
    }

    @Override public boolean isPauseScreen() { return paused; }
    @Override public boolean shouldBlurBackground() { return false; }
    @Override public boolean shouldClose() { return paused; }
    @Override public boolean isBackKey(int key, KeyEvent event) { return paused && key == GLFW.GLFW_KEY_ESCAPE; }
}
