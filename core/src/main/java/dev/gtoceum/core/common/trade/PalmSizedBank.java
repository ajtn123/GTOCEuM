// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/common/item/PalmSizedBankBehavior.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Draws through GameWindow. Buttons send fixed amounts, and there is no page of raw records.
package dev.gtoceum.core.common.trade;

import brachy.modularui.factory.PlayerInventoryGuiData;
import brachy.modularui.screen.ModularPanel;
import brachy.modularui.screen.UISettings;
import brachy.modularui.value.sync.PanelSyncManager;
import com.gregtechceu.gtceu.api.mui.IItemUIHolder;
import com.gregtechceu.gtceu.common.mui.GTGuiTextures;
import dev.gtoceum.core.common.data.ArcadeItems;
import dev.gtoceum.core.common.machine.game.GameWindow;
import dev.gtoceum.core.common.machine.game.Sheet;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/** Opens an account, sends money to other customers and issues membership cards. */
public final class PalmSizedBank implements IItemUIHolder {
    private static final int WIDTH = 220, HEIGHT = 150, MARGIN = 6;
    public static final int CARD_PRICE = 15;

    @Override
    public ModularPanel<?> buildUI(PlayerInventoryGuiData<?> data, PanelSyncManager sync, UISettings settings) {
        return new ModularPanel<>("palm_sized_bank").size(WIDTH + 2 * MARGIN, HEIGHT + 2 * MARGIN)
                .background(GTGuiTextures.BACKGROUND)
                .child(new GameWindow(new Counter(data.getPlayer(), data::getUsedItemStack), WIDTH, HEIGHT).pos(MARGIN, MARGIN));
    }

    /** One open window. */
    public static final class Counter implements GameWindow.Host {
        private static final int ACCOUNT = 0, TRANSFER = 1, HELP_LINES = 4;
        private final @Nullable MinecraftServer server;
        private final Supplier<ItemStack> held;
        private final Set<UUID> shared = new HashSet<>();
        private @Nullable UUID target;
        private Currency currency = Currency.TECH;
        private int revision;

        public Counter(Player player, Supplier<ItemStack> held) {
            this.held = held;
            server = player instanceof ServerPlayer customer ? customer.level().getServer() : null;
            if (server != null) Wallets.get(server).rename(player);
        }

        @Override public boolean allows(ServerPlayer player) { return held.get().is(ArcadeItems.PALM_SIZED_BANK.get()); }

        @Override public int revision() { return revision + Wallets.get(server).revision(); }

        @Override public List<Component> tabs() {
            return List.of(Trade.text("bank.account"), Trade.text("bank.transfer"), Trade.text("bank.card"));
        }

        @Override public Sheet page(GameWindow.View view) {
            var sheet = new Sheet();
            var id = view.player.getUUID();
            var wallets = Wallets.get(server);
            if (!wallets.has(id)) {
                sheet.section(1).text(Trade.text("bank.none"));
                sheet.section(1).button(Trade.text("bank.open"), () -> wallets.open(view.player))
                        .tip(Trade.text("bank.welcome", Trade.number(Wallets.WELCOME_COINS)));
                return sheet;
            }
            switch (view.tab) {
                case ACCOUNT -> account(sheet, wallets, id);
                case TRANSFER -> transfer(sheet, wallets, id);
                default -> card(sheet, wallets, id, view.player);
            }
            return sheet;
        }

        static void money(Sheet sheet, Wallets wallets, UUID id) {
            var section = sheet.section(Trade.text("money"), 2);
            for (var currency : Currency.values()) {
                section.text(Component.translatable("gtceu.universal.label", currency.title(),
                        Trade.number(wallets.amount(id, currency))));
            }
        }

        private void account(Sheet sheet, Wallets wallets, UUID id) {
            sheet.section(1).text(Trade.text("card.owner", wallets.name(id)));
            money(sheet, wallets, id);
            var help = sheet.section(Trade.text("bank.help"), 1);
            for (int i = 1; i <= HELP_LINES; i++) help.text(Trade.text("bank.help." + i));
        }

        private void transfer(Sheet sheet, Wallets wallets, UUID id) {
            var kinds = sheet.section(Trade.text("bank.currency"), 2);
            for (var kind : Currency.values()) {
                kinds.button(kind.title(), () -> {
                    currency = kind;
                    revision++;
                }).selected(kind == currency);
            }
            customers(sheet.section(Trade.text("bank.target"), 2), wallets, id, customer -> customer.equals(target),
                    customer -> target = customer);
            long have = wallets.amount(id, currency);
            var amounts = sheet.section(Trade.text("bank.amount", Trade.number(have)), 5);
            for (long amount = 1; amount <= 10000; amount *= 10) {
                long sent = amount;
                amounts.button(Component.literal(Trade.number(sent)), (sender, times) -> {
                    if (target != null && wallets.has(target) && wallets.take(id, currency, sent * times)) {
                        wallets.add(target, currency, sent * times);
                    }
                }).enabled(target != null && have >= sent).tip(Trade.text("more"));
            }
        }

        private void card(Sheet sheet, Wallets wallets, UUID id, ServerPlayer player) {
            sheet.section(1).button(Trade.text("bank.issue"), () -> {
                if (!wallets.take(id, Currency.TECH, CARD_PRICE)) return;
                var members = wallets.customers().stream().filter(shared::contains)
                        .map(other -> new MembershipCard.Member(other, wallets.name(other))).toList();
                var card = MembershipCard.issue(ArcadeItems.MEMBERSHIP_CARD.asStack(),
                        new MembershipCard.Account(new MembershipCard.Member(id, wallets.name(id)), members));
                if (!player.getInventory().add(card)) player.drop(card, false);
            }).enabled(wallets.amount(id, Currency.TECH) >= CARD_PRICE)
                    .tip(Trade.text("bank.price", Trade.number(CARD_PRICE)));
            customers(sheet.section(Trade.text("bank.share"), 2), wallets, id, shared::contains, customer -> {
                if (!shared.remove(customer)) shared.add(customer);
            });
        }

        private void customers(Sheet.Section section, Wallets wallets, UUID self, java.util.function.Predicate<UUID> selected,
                               java.util.function.Consumer<UUID> click) {
            for (var customer : wallets.customers()) {
                if (customer.equals(self)) continue;
                section.button(Component.literal(wallets.name(customer)), () -> {
                    click.accept(customer);
                    revision++;
                }).selected(selected.test(customer));
            }
            if (section.cells.isEmpty()) section.text(Trade.text("bank.alone"));
        }
    }
}
