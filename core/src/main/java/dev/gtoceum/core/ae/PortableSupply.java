// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import appeng.api.config.Actionable;
import appeng.api.config.PowerMultiplier;
import appeng.api.networking.WirelessTerminalAccessEvent;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKeyType;
import appeng.api.storage.StorageHelper;
import appeng.api.storage.cells.IBasicCellItem;
import appeng.api.upgrades.Upgrades;
import appeng.core.definitions.AEItems;
import appeng.integration.modules.curios.CuriosIntegration;
import appeng.items.contents.PortableCellMenuHost;
import appeng.items.tools.powered.PortableCellItem;
import appeng.menu.locator.ItemMenuHostLocator;
import appeng.menu.locator.MenuLocators;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.multiblock.util.AutobuildHelper;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.data.recipe.VanillaRecipeHelper;
import dev.gtoceum.core.api.recipe.CoreRecipes;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.TriState;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

final class PortableSupply {
    static void setup() {
        AutobuildHelper.setCarriedStorage(PortableSupply::extract);
        AutobuildHelper.AEWrapper.setPermissionCheck((player, grid) ->
                NeoForge.EVENT_BUS.post(new WirelessTerminalAccessEvent(player, grid)).getDenialReason() == null);
        for (var cell : List.of(AEItems.PORTABLE_ITEM_CELL1K, AEItems.PORTABLE_ITEM_CELL4K,
                AEItems.PORTABLE_ITEM_CELL16K, AEItems.PORTABLE_ITEM_CELL64K, AEItems.PORTABLE_ITEM_CELL256K,
                AEItems.PORTABLE_ITEM_CELL1M, AEItems.PORTABLE_ITEM_CELL4M)) {
            for (var card : List.of(CoreAE.PICKUP, CoreAE.MAGNET, CoreAE.RESTOCK, CoreAE.DEPOSIT)) {
                Upgrades.add(card.get(), cell, 1);
            }
        }
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, PortableSupply::pickup);
        NeoForge.EVENT_BUS.addListener(PortableSupply::tick);
    }

    static void recipes() {
        card(CoreAE.PICKUP.get(), "pickup", GTMachines.ITEM_COLLECTOR[GTValues.LV].getBlock().asItem());
        card(CoreAE.MAGNET.get(), "magnet", GTItems.ITEM_MAGNET_LV.asItem());
        card(CoreAE.RESTOCK.get(), "restock", GTItems.ROBOT_ARM_LV.asItem());
        card(CoreAE.DEPOSIT.get(), "deposit", GTItems.CONVEYOR_MODULE_LV.asItem());
    }

    private static void card(Item result, String name, Item ingredient) {
        VanillaRecipeHelper.addShapelessRecipe(CoreRecipes.output(), CoreAE.id("cell_" + name + "_card"),
                new ItemStack(result), AEItems.BASIC_CARD.asItem(), ingredient);
    }

    private static List<PortableCellMenuHost<?>> cells(ServerPlayer player, Item card) {
        var result = new ArrayList<PortableCellMenuHost<?>>();
        var inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            var stack = inv.getItem(i);
            if (stack.getItem() instanceof PortableCellItem) {
                add(result, player, stack, MenuLocators.forInventorySlot(i), card);
            } else if (stack.getItem() instanceof IssueTerminal terminal) {
                var host = player.containerMenu instanceof appeng.menu.AEBaseMenu menu
                        && menu.getTarget() instanceof IssueTerminal.Host open && open.getItemStack() == stack
                        ? open : terminal.getMenuHost(player, MenuLocators.forInventorySlot(i), null);
                host.collect(result, card);
            }
        }
        CuriosIntegration.forEachStack(player, (type, index, stack) -> {
            if (stack.getItem() instanceof PortableCellItem) {
                add(result, player, stack, MenuLocators.forCurioSlot(type, index), card);
            }
        });
        return result;
    }

    private static void add(List<PortableCellMenuHost<?>> out, ServerPlayer player, ItemStack stack,
                            ItemMenuHostLocator locator, Item card) {
        if (!(stack.getItem() instanceof PortableCellItem cell) || cell.getKeyType() != AEKeyType.items()) return;
        if (card != null && !cell.getUpgrades(stack).isInstalled(card)) return;
        // An open terminal caches its inventory. A second view could overwrite a concurrent transfer.
        var host = player.containerMenu instanceof appeng.menu.AEBaseMenu menu
                && menu.getTarget() instanceof PortableCellMenuHost<?> open && open.getItemStack() == stack
                ? open : cell.getMenuHost(player, locator, null);
        if (host != null && host.getLinkStatus().connected()) out.add(host);
    }

    private static int extract(ServerPlayer player, Item item, int limit, boolean simulate) {
        var key = AEItemKey.of(item);
        int count = 0;
        for (var host : cells(player, null)) {
            count += (int) StorageHelper.poweredExtraction(host, host.getInventory(), key, limit - count,
                    IActionSource.ofPlayer(player), simulate ? Actionable.SIMULATE : Actionable.MODULATE);
            if (count == limit) break;
        }
        return count;
    }

    private static int store(ServerPlayer player, ItemStack stack, List<PortableCellMenuHost<?>> cells, boolean matching) {
        if (stack.isEmpty() || stack.getItem() instanceof IBasicCellItem || stack.getItem() instanceof IssueTerminal) return 0;
        var key = AEItemKey.of(stack);
        int before = stack.getCount();
        for (var host : cells) {
            if (matching && host.getInventory().extract(key, 1, Actionable.SIMULATE, IActionSource.ofPlayer(player)) == 0) {
                continue;
            }
            stack.shrink((int) host.insert(player, key, stack.getCount(), Actionable.MODULATE));
            if (stack.isEmpty()) break;
        }
        return before - stack.getCount();
    }

    static boolean deposit(Player user) {
        if (!(user instanceof ServerPlayer player) || player.isSpectator()) return false;
        var cells = cells(player, CoreAE.DEPOSIT.get());
        if (cells.isEmpty()) return false;
        var inv = player.getInventory();
        for (int i = 9; i < inv.getNonEquipmentItems().size(); ++i) {
            store(player, inv.getItem(i), cells, true);
        }
        inv.setChanged();
        return true;
    }

    private static boolean eligible(ServerPlayer player, ItemEntity entity) {
        return entity.isAlive() && !entity.hasPickUpDelay() && !player.isSpectator()
                && (entity.getTarget() == null || entity.getTarget().equals(player.getUUID()));
    }

    static void pickup(ItemEntityPickupEvent.Pre event) {
        var entity = event.getItemEntity();
        if (!(event.getPlayer() instanceof ServerPlayer player) || event.canPickup() == TriState.FALSE
                || !eligible(player, entity)) return;
        var stack = entity.getItem().copy();
        int count = store(player, stack, cells(player, CoreAE.PICKUP.get()), false);
        if (count == 0) return;
        player.take(entity, count);
        // Vanilla captured the old stack before this event. Retry any remainder next tick.
        event.setCanPickup(TriState.FALSE);
        if (stack.isEmpty()) {
            entity.discard();
        } else {
            entity.setItem(stack);
        }
    }

    private static void tick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % 10 == 0
                && player.isAlive() && !player.isSpectator() && !player.isShiftKeyDown()) {
            restock(player);
            attract(player);
        }
    }

    static void restock(ServerPlayer player) {
        for (var host : cells(player, CoreAE.RESTOCK.get())) {
            for (int i = 0; i < 9; ++i) {
                var stack = player.getInventory().getItem(i);
                if (stack.isEmpty() || stack.getCount() >= stack.getMaxStackSize()) continue;
                int amount = (int) StorageHelper.poweredExtraction(host, host.getInventory(), AEItemKey.of(stack),
                        stack.getMaxStackSize() - stack.getCount(), IActionSource.ofPlayer(player), Actionable.MODULATE);
                if (amount > 0) {
                    stack.grow(amount);
                    player.getInventory().setChanged();
                }
            }
        }
    }

    static void attract(ServerPlayer player) {
        var hosts = cells(player, CoreAE.MAGNET.get());
        if (hosts.isEmpty()) return;
        var level = player.level();
        for (var entity : level.getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(6))) {
            if (!eligible(player, entity) || entity.distanceToSqr(player) > 36 || entity.distanceToSqr(player) < 1
                    || entity.getPersistentData().contains("PreventRemoteMovement")
                    || entity.getItem().getItem() instanceof IBasicCellItem || !player.hasLineOfSight(entity)) continue;
            var nearest = level.getNearestPlayer(entity, 6);
            if (nearest != null && nearest != player) continue;
            for (var host : hosts) {
                if (host.insert(player, AEItemKey.of(entity.getItem()), 1, Actionable.SIMULATE) != 1
                        || host.extractAEPower(1, Actionable.SIMULATE, PowerMultiplier.CONFIG) < 1) continue;
                host.extractAEPower(1, Actionable.MODULATE, PowerMultiplier.CONFIG);
                entity.setDeltaMovement(player.position().subtract(entity.position()).normalize().scale(0.6));
                break;
            }
        }
    }
}
