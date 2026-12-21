// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/common/machine/noenergy/tradingstation/TradingStationMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - One window with the shops above the goods. No trade uses fluids, so the station has no tanks.
// - Trades with energy use the station's ME network. Only the players on the card can trade.
package dev.gtoceum.core.common.trade;

import appeng.api.networking.IManagedGridNode;
import brachy.modularui.api.drawable.Text;
import brachy.modularui.factory.PosGuiData;
import brachy.modularui.screen.UISettings;
import brachy.modularui.value.sync.PanelSyncManager;
import brachy.modularui.widget.ParentWidget;
import brachy.modularui.widget.scroll.VerticalScrollData;
import brachy.modularui.widgets.SlotGroupWidget;
import brachy.modularui.widgets.layout.Grid;
import brachy.modularui.widgets.slot.ItemSlot;
import brachy.modularui.widgets.slot.ModularSlot;
import brachy.modularui.widgets.slot.SlotGroup;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.feature.IMuiMachine;
import com.gregtechceu.gtceu.api.machine.mui.MachineUIPanelBuilder;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.api.transfer.item.CustomItemStackHandler;
import com.gregtechceu.gtceu.integration.ae2.machine.feature.IGridConnectedMachine;
import com.gregtechceu.gtceu.utils.FormattingUtil;
import dev.gtoceum.core.common.data.ArcadeItems;
import dev.gtoceum.core.common.machine.game.GameWindow;
import dev.gtoceum.core.common.machine.game.Sheet;
import dev.gtoceum.core.common.wireless.energy.MEPowerNode;
import dev.gtoceum.core.common.wireless.energy.WirelessGrid;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.util.FakePlayer;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Trades for the customer whose membership card is inside. A higher tier holds more goods. */
public final class TradingStationMachine extends MetaMachine
        implements IMuiMachine, IGridConnectedMachine, GameWindow.Host {
    private static final int WIDTH = 278, SHOPS = 110, GOODS_WIDTH = 41, REFRESH_TICKS = 100;

    @SaveField private final CustomItemStackHandler input;
    @SaveField private final CustomItemStackHandler output;
    @SaveField private final CustomItemStackHandler card = new CustomItemStackHandler(1);
    @SaveField private final MEPowerNode node = attachTrait(new MEPowerNode(this));
    private boolean online;
    private int revision;

    public TradingStationMachine(BlockEntityCreationInfo info, int tier) {
        super(info);
        input = new CustomItemStackHandler(slots(tier));
        output = new CustomItemStackHandler(slots(tier));
        card.setFilter(TradingStationMachine::isCard);
        for (var goods : List.of(input, output, card)) goods.setOnContentsChanged(this::changed);
    }

    public static int slots(int tier) { return 32 * tier; }

    private static boolean isCard(ItemStack stack) { return stack.is(ArcadeItems.MEMBERSHIP_CARD.get()); }

    private void changed() {
        revision++;
        setChanged();
    }

    public CustomItemStackHandler input() { return input; }

    public CustomItemStackHandler output() { return output; }

    public CustomItemStackHandler card() { return card; }

    @Override public IManagedGridNode getMainNode() { return node.getMainNode(); }

    @Override public boolean isOnline() { return online; }

    @Override public void setOnline(boolean value) { online = value; }

    @Override public void onMachineDestroyed() {
        super.onMachineDestroyed();
        if (!(getLevel() instanceof ServerLevel level)) return;
        for (var goods : List.of(input, output, card)) {
            for (int slot = 0; slot < goods.getSlots(); slot++) {
                Block.popResource(level, getBlockPos(), goods.getStackInSlot(slot));
                goods.setStackInSlotNoCallback(slot, ItemStack.EMPTY);
            }
        }
    }

    // Trading

    public @Nullable MembershipCard.Account account() { return MembershipCard.account(card.getStackInSlot(0)); }

    /** Null if the player may not trade here. */
    public @Nullable Trade.Context context(ServerPlayer player) {
        var account = account();
        if (account == null || !account.allows(player.getUUID())) return null;
        return new Trade.Context(player.level(), getBlockPos(), account.owner().id(), input, output,
                WirelessGrid.inspect(this, player));
    }

    private void trade(Trade trade, ServerPlayer player, int times) {
        var context = context(player);
        boolean done = context != null && trade.run(context, times) > 0;
        getLevel().playSound(null, getBlockPos(), done ? SoundEvents.ALLAY_ITEM_GIVEN : SoundEvents.GENERIC_EXPLODE.value(),
                SoundSource.BLOCKS, 1, 1.4F);
        changed();
    }

    // Window

    @Override public boolean allows(ServerPlayer player) { return !(player instanceof FakePlayer) && !isRemoved(); }

    @Override public int revision() {
        // Energy and limits change on their own.
        var level = (ServerLevel) getLevel();
        return revision + Wallets.get(level.getServer()).revision() + (int) (level.getGameTime() / REFRESH_TICKS);
    }

    private List<Shops.Shop> shops() { return Shops.all(getLevel().registryAccess()); }

    @Override public List<Component> tabs() { return shops().stream().map(Shops.Shop::title).toList(); }

    @Override public Sheet page(GameWindow.View view) {
        var sheet = new Sheet();
        var account = account();
        var context = context(view.player);
        var shop = shops().get(view.tab);
        var state = sheet.section(1);
        if (account == null) state.text(Trade.text("no_card"));
        else if (context == null) state.text(Trade.text("not_on_card", account.owner().name()));
        else if (!context.wallets().has(context.customer())) state.text(Trade.text("no_account"));
        else if (view.tab == 0) {
            state.text(Trade.text("card.owner", account.owner().name()));
            if (!account.shared().isEmpty()) state.text(Trade.text("card.shared", account.names()));
            PalmSizedBank.Counter.money(sheet, context.wallets(), context.customer());
        } else if (shop.name().equals("energy")) {
            state.text(context.power() == null ? Trade.text("no_network")
                    : Trade.text("network", FormattingUtil.formatNumbers(WirelessGrid.room(context.power(), false))));
        }
        for (var shelf : shop.shelves()) {
            if (shelf.trades().isEmpty()) continue;
            var section = sheet.section(shelf.title(), 4);
            for (var trade : shelf.trades()) {
                section.button(trade.label(), (player, times) -> trade(trade, player, times)).icon(trade.icon())
                        .enabled(context != null && trade.times(context) > 0)
                        .tip(trade.describe(context).toArray(Component[]::new));
            }
        }
        return sheet;
    }

    @Override public MachineUIPanelBuilder getPanelBuilder(PosGuiData data, PanelSyncManager sync, UISettings settings) {
        return MachineUIPanelBuilder.panelBuilder(this).attachInventory(false);
    }

    @Override public void buildMainUI(ParentWidget<?> main, PosGuiData data, PanelSyncManager sync, UISettings settings) {
        main.size(WIDTH, SHOPS + 94);
        main.child(new GameWindow(this, WIDTH, SHOPS));
        main.child(goods(sync, "input", input, true).pos(0, SHOPS + 14));
        main.child(goods(sync, "output", output, false).pos(WIDTH - GOODS_WIDTH, SHOPS + 14));
        main.child(label("input").pos(0, SHOPS + 4));
        main.child(label("output").pos(WIDTH - GOODS_WIDTH, SHOPS + 4));
        main.child(new ItemSlot().slot(new ModularSlot(card, 0).filter(TradingStationMachine::isCard).singletonSlotGroup(200))
                .tooltip(tip -> tip.addLine(Text.dynamic(() -> Trade.text("card_slot")))).pos(130, SHOPS + 1));
        main.child(SlotGroupWidget.playerInventory(false).disableSortButtons().pos(58, SHOPS + 20));
    }

    private static brachy.modularui.widgets.TextWidget<?> label(String key) {
        return Text.dynamic(() -> Trade.text(key)).asWidget();
    }

    /** Two columns that scroll. */
    private static Grid goods(PanelSyncManager sync, String name, CustomItemStackHandler goods, boolean put) {
        var group = new SlotGroup(name, 2, 100, put);
        sync.registerSlotGroup(group);
        return new Grid().size(GOODS_WIDTH, 72).scrollable(new VerticalScrollData()).minColWidth(18).minRowHeight(18)
                .gridOfSizeWidth(goods.getSlots(), 2, (x, y, index) -> new ItemSlot()
                        .slot(new ModularSlot(goods, index).slotGroup(group).accessibility(put, true)));
    }
}
