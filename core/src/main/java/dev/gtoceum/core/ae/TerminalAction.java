// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.networking.security.IActionHost;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.helpers.IPatternTerminalLogicHost;
import appeng.helpers.patternprovider.PatternContainer;
import appeng.menu.AEBaseMenu;
import appeng.menu.MenuOpener;
import appeng.menu.implementations.FacilityMenu;
import appeng.menu.implementations.PatternAccessTermMenu;
import appeng.menu.me.crafting.CraftConfirmMenu;
import appeng.menu.me.items.PatternEncodingTermMenu;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import static com.gregtechceu.gtceu.utils.FormattingUtil.formatNumbers;

/** Client sends an action only. Pattern contents, order amounts and destinations all come from the live menu. */
public record TerminalAction(int menuId, int action) implements CustomPacketPayload {
    static final int SWITCH = 0, NEXT = 1, SEND = 2, ORDER = 3, BATCH = 4;
    static final Type<TerminalAction> TYPE = new Type<>(CoreAE.id("terminal_action"));
    static final StreamCodec<RegistryFriendlyByteBuf, TerminalAction> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, TerminalAction::menuId, ByteBufCodecs.VAR_INT, TerminalAction::action,
            TerminalAction::new);
    private static final Map<ServerPlayer, java.lang.ref.WeakReference<PatternContainer>> selection = new WeakHashMap<>();

    @Override
    public Type<TerminalAction> type() {
        return TYPE;
    }

    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(TYPE, CODEC, (packet, context) ->
                packet.apply((ServerPlayer) context.player()));
    }

    private void apply(ServerPlayer player) {
        if (!(player.containerMenu instanceof AEBaseMenu menu) || menu.containerId != menuId
                || !menu.stillValid(player) || !(menu.getTarget() instanceof IActionHost host)) return;
        // Switching installed pages edits only this terminal. Keep it available out of range.
        if (action == SWITCH && !(host instanceof DualTerminal) && CoreAE.hasWirelessPages()
                && (menu instanceof FacilityMenu || menu instanceof PatternEncodingTermMenu
                    || menu instanceof PatternAccessTermMenu)) {
            WirelessPages.switchPage(player, host);
            return;
        }
        var node = host.getActionableNode();
        if (node == null || !node.isActive()) return;
        var grid = node.getGrid();
        if (menu instanceof CraftConfirmMenu confirm && action == ORDER && confirm.getPlan() != null) {
            var missing = new KeyCounter();
            for (var entry : confirm.getPlan().getEntries()) {
                if (entry.getMissingAmount() > 0) missing.add(entry.getWhat(), entry.getMissingAmount());
            }
            order(player, menu, host, grid, missing, false);
            return;
        }
        if (!(host instanceof DualTerminal) && !(CoreAE.hasWirelessPages() && WirelessPages.canSwitch(host))) return;
        if (menu instanceof PatternAccessTermMenu && action == SWITCH) {
            MenuOpener.open(PatternEncodingTermMenu.TYPE, player, menu.getLocator());
            return;
        }
        if (!(menu instanceof PatternEncodingTermMenu encoder) || !(host instanceof IPatternTerminalLogicHost part)) return;
        if (action == SWITCH) {
            MenuOpener.open(PatternAccessTermMenu.TYPE, player, menu.getLocator());
        } else if (action == ORDER) {
            var inputs = part.getLogic().getEncodedInputInv();
            var amounts = new KeyCounter();
            for (int i = 0; i < inputs.size(); i++) {
                var stack = inputs.getStack(i);
                if (stack != null) amounts.add(stack.what(), Math.max(1, stack.amount()));
            }
            order(player, menu, host, grid, amounts, true);
        } else if (action == NEXT || action == SEND || action == BATCH) {
            var targets = providers(grid);
            if (targets.isEmpty()) {
                tell(player, "no_provider");
                return;
            }
            if (action == BATCH) {
                int sent = 0;
                for (var target : targets) {
                    if (deliver(encoder, part, target)) sent++;
                }
                tell(player, "sent", sent);
                return;
            }
            var selected = selection.get(player);
            int index = selected == null ? -1 : targets.indexOf(selected.get());
            if (action == NEXT || index < 0) {
                var next = targets.get((index + 1) % targets.size());
                selection.put(player, new java.lang.ref.WeakReference<>(next));
                tell(player, "provider", targets.indexOf(next) + 1, targets.size(), next.getTerminalGroup().name());
                if (action == NEXT || selected != null) return;
            }
            tell(player, "sent", deliver(encoder, part, targets.get(Math.max(0, index))) ? 1 : 0);
        }
    }

    private static List<PatternContainer> providers(IGrid grid) {
        var list = new ArrayList<PatternContainer>();
        for (var node : grid.getNodes()) {
            if (node.isActive() && node.getOwner() instanceof PatternContainer target
                    && target.isVisibleInTerminal() && target.getGrid() == grid && !list.contains(target)) {
                list.add(target);
            }
        }
        list.sort(Comparator.comparingLong(PatternContainer::getTerminalSortOrder));
        return list;
    }

    private static boolean deliver(PatternEncodingTermMenu menu, IPatternTerminalLogicHost part, PatternContainer target) {
        var output = part.getLogic().getEncodedPatternInv();
        if (output.getStackInSlot(0).isEmpty()) menu.encode();
        var pattern = output.getStackInSlot(0);
        if (pattern.isEmpty() || !appeng.api.crafting.PatternDetailsHelper.isEncodedPattern(pattern)) return false;
        var rest = target.getTerminalPatternInventory().addItems(pattern.copy());
        if (rest.getCount() == pattern.getCount()) return false;
        output.setItemDirect(0, rest);
        part.markForSave();
        return true;
    }

    static List<GenericStack> deficits(IGrid grid, IActionSource source, KeyCounter requested, boolean subtractStock) {
        var result = new ArrayList<GenericStack>();
        for (var entry : requested) {
            var key = entry.getKey();
            long amount = entry.getLongValue();
            if (subtractStock && amount > 0) {
                amount -= grid.getStorageService().getInventory().extract(key, amount, Actionable.SIMULATE, source);
            }
            if (amount > 0) result.add(new GenericStack(key, amount));
        }
        return result;
    }

    private static void order(ServerPlayer player, AEBaseMenu menu, IActionHost host, IGrid grid,
            KeyCounter amounts, boolean subtractStock) {
        var orders = new ArrayList<GenericStack>();
        for (var stack : deficits(grid, new appeng.me.helpers.PlayerSource(player, host), amounts, subtractStock)) {
            if (stack.amount() <= Integer.MAX_VALUE && !grid.getCraftingService().getCraftingFor(stack.what()).isEmpty()) {
                orders.add(stack);
            } else {
                tell(player, "unavailable", stack.what().getDisplayName(), formatNumbers(stack.amount()));
            }
        }
        if (orders.isEmpty()) {
            tell(player, "no_orders");
        } else {
            CraftConfirmMenu.openWithAmounts(host, player, menu.getLocator(), orders);
        }
    }

    static void tell(ServerPlayer player, String key, Object... args) {
        player.sendSystemMessage(Component.translatable("gtoceum_core.ae." + key, args));
    }
}
