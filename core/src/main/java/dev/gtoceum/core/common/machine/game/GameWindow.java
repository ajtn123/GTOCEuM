// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.machine.game;

import brachy.modularui.api.widget.IGuiAction;
import brachy.modularui.api.value.ISyncOrValue;
import brachy.modularui.api.widget.Interactable;
import brachy.modularui.screen.viewport.ModularGuiContext;
import brachy.modularui.theme.WidgetThemeEntry;
import brachy.modularui.value.sync.SyncHandler;
import brachy.modularui.widget.Widget;
import dev.gtoceum.core.client.game.GameScreen;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

/**
 * The window of the arcade machines and the Trading Station. The server sends what to draw when something changes,
 * and the client sends clicks and moves. The host checks each of them.
 */
public final class GameWindow extends Widget<GameWindow> implements Interactable {
    /** What a player looks at. Each open window has its own. */
    public static final class View {
        public final ServerPlayer player;
        public int tab;
        public int page;
        public int sub;

        View(ServerPlayer player) { this.player = player; }
    }

    public interface Host {
        int NO_BOARD = -1;

        /** Changes whenever an open window has to be drawn again. */
        int revision();

        List<Component> tabs();

        /** Which board the client draws on this tab, or {@link #NO_BOARD} for a page. */
        default int board(View view) { return NO_BOARD; }

        default void writeBoard(RegistryFriendlyByteBuf buf, View view) {}

        /** The column beside a board. */
        default Sheet side(View view) { return new Sheet(); }

        Sheet page(View view);

        default void play(View view, int[] move) {}

        boolean allows(ServerPlayer player);

        default void opened(ServerPlayer player) {}

        /** Called each tick for each open window. */
        default void watched(View view) {}
    }

    private static final int SNAPSHOT = 0, TAB = 0, CLICK = 1, MOVE = 2;
    private static final int MAX_MOVE = 4;
    public static final int SIDE = 0, PAGE = 1;

    private final Link link;
    private GameScreen screen;

    public GameWindow(Host host, int width, int height) {
        size(width, height);
        link = new Link(host);
        setSyncOrValue(link);
        listenGuiAction((IGuiAction.KeyPressed) (context, modifiers) -> isValid() && screen().key(context.getLastKeyCode()));
    }

    @Override public boolean isValidSyncOrValue(@NotNull ISyncOrValue value) { return value instanceof Link; }

    private GameScreen screen() {
        if (screen == null) screen = new GameScreen(this);
        return screen;
    }

    public void selectTab(int tab) { link.syncToServer(TAB, buf -> buf.writeVarInt(tab)); }

    public void click(int area, int section, int cell, int token, int times) {
        link.syncToServer(CLICK, buf -> {
            buf.writeByte(area);
            buf.writeVarInt(section);
            buf.writeVarInt(cell);
            buf.writeInt(token);
            buf.writeVarInt(times);
        });
    }

    public void play(int... move) { link.syncToServer(MOVE, buf -> buf.writeVarIntArray(move)); }

    @Override public void draw(ModularGuiContext context, WidgetThemeEntry<?> theme) {
        screen().draw(context, getArea().width, getArea().height);
    }

    @Override public @NotNull Result onMousePressed(int button) {
        screen().press(button);
        return Result.SUCCESS;
    }

    @Override public boolean onMouseReleased(int button) {
        screen().release(button);
        return true;
    }

    @Override public boolean onMouseScrolled(double x, double y) {
        screen().scroll(y);
        return true;
    }

    private final class Link extends SyncHandler<Link> {
        private final Host host;
        private View view;
        private int revision;
        private boolean stale = true;

        private Link(Host host) {
            this.host = host;
            allowC2S(true);
        }

        private View view() {
            if (view == null) view = new View((ServerPlayer) getSyncManager().getPlayer());
            return view;
        }

        @Override public void detectAndSendChanges(boolean init) {
            var view = view();
            host.watched(view);
            if (!init && !stale && revision == host.revision()) return;
            stale = false;
            revision = host.revision();
            syncToClient(SNAPSHOT, buf -> {
                var tabs = host.tabs();
                buf.writeVarInt(view.tab);
                buf.writeVarInt(tabs.size());
                for (var tab : tabs) ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buf, tab);
                int board = host.board(view);
                buf.writeVarInt(board + 1);
                if (board == Host.NO_BOARD) {
                    host.page(view).write(buf);
                } else {
                    host.side(view).write(buf);
                    host.writeBoard(buf, view);
                }
            });
        }

        @Override public void readOnClient(int id, RegistryFriendlyByteBuf buf) {
            int tab = buf.readVarInt();
            var tabs = new ArrayList<Component>();
            for (int i = buf.readVarInt(); i > 0; i--) tabs.add(ComponentSerialization.TRUSTED_STREAM_CODEC.decode(buf));
            screen().read(tab, tabs, buf.readVarInt() - 1, buf);
        }

        @Override public void readOnServer(int id, RegistryFriendlyByteBuf buf) {
            var view = view();
            if (!host.allows(view.player)) return;
            switch (id) {
                case TAB -> {
                    int tab = buf.readVarInt();
                    if (tab < 0 || tab >= host.tabs().size() || tab == view.tab) return;
                    view.tab = tab;
                    view.page = view.sub = 0;
                }
                case CLICK -> {
                    boolean side = buf.readByte() == SIDE;
                    if (side == (host.board(view) == Host.NO_BOARD)) return;
                    (side ? host.side(view) : host.page(view))
                            .click(view.player, buf.readVarInt(), buf.readVarInt(), buf.readInt(), buf.readVarInt());
                }
                case MOVE -> {
                    if (host.board(view) == Host.NO_BOARD) return;
                    host.play(view, buf.readVarIntArray(MAX_MOVE));
                }
                default -> { return; }
            }
            stale = true;
        }
    }
}
