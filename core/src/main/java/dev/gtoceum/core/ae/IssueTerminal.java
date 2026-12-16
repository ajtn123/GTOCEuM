// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import appeng.api.config.*;
import appeng.api.implementations.menuobjects.IMenuItem;
import appeng.api.implementations.menuobjects.IPortableTerminal;
import appeng.api.implementations.menuobjects.ItemMenuHost;
import appeng.api.inventories.ISegmentedInventory;
import appeng.api.inventories.InternalInventory;
import appeng.api.storage.cells.StorageCell;
import appeng.items.contents.PortableCellMenuHost;
import appeng.util.inv.AppEngInternalInventory;
import appeng.util.inv.InternalInventoryHost;
import java.util.ArrayList;
import java.util.List;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.*;
import appeng.api.util.IConfigManager;
import appeng.helpers.WirelessCraftingTerminalMenuHost;
import appeng.items.contents.StackDependentSupplier;
import appeng.items.tools.powered.PortableCellItem;
import appeng.me.storage.NetworkStorage;
import appeng.menu.ISubMenu;
import appeng.menu.MenuOpener;
import appeng.menu.locator.ItemMenuHostLocator;
import appeng.menu.locator.MenuLocators;
import appeng.menu.me.items.CraftingTermMenu;
import appeng.parts.reporting.CraftingTerminalPart;
import appeng.util.inv.SupplierInternalInventory;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;

/** Local crafting and five removable drives. No grid link or built-in storage. */
public final class IssueTerminal extends Item implements IMenuItem {
    private static final int SIZE = 5;
    public IssueTerminal(Properties properties) { super(properties); }

    @Override public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!level.isClientSide()) MenuOpener.open(CraftingTermMenu.TYPE, player, MenuLocators.forHand(player, hand));
        return InteractionResult.SUCCESS;
    }

    @Override public Host getMenuHost(Player player, ItemMenuHostLocator locator, BlockHitResult hit) {
        return new Host(this, player, locator);
    }

    // This locator is local to the open terminal. It is never sent over the network.
    private record Installed(ItemStack stack) implements ItemMenuHostLocator {
        @Override public ItemStack locateItem(Player player) { return stack; }
        @Override public BlockHitResult hitResult() { return null; }
    }

    private static final class MountedCell extends PortableCellMenuHost<PortableCellItem> {
        private final StorageCell inventory;
        private final Runnable save;

        MountedCell(PortableCellItem cell, Player player, ItemStack stack, Runnable save) {
            super(cell, player, new Installed(stack), (p, menu) -> {});
            this.save = save;
            inventory = StorageCells.getCellInventory(stack, this::persist);
        }

        private void persist() {
            inventory.persist();
            save.run();
        }

        @Override public StorageCell getInventory() { return inventory; }

        @Override public double extractAEPower(double amount, Actionable mode, PowerMultiplier multiplier) {
            var drawn = super.extractAEPower(amount, mode, multiplier);
            if (!mode.isSimulate() && drawn > 0 && !getItem().isStandardIssue()) save.run();
            return drawn;
        }
    }

    private static final class Drives implements InternalInventoryHost {
        private final ItemStack terminal;
        private final Player player;
        private final AppEngInternalInventory cells;
        private final List<MountedCell> hosts = new ArrayList<>();
        private MEStorage mounted;

        Drives(Player player, ItemStack stack) {
            this.player = player;
            terminal = stack;
            cells = new AppEngInternalInventory(this, SIZE, 1) {
                @Override public boolean isItemValid(int slot, ItemStack stack) {
                    return stack.getItem() instanceof PortableCellItem;
                }
            };
            cells.fromItemContainerContents(stack.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY));
        }

        @Override public boolean isClientSide() { return player.level().isClientSide(); }

        @Override public void onChangeInventory(AppEngInternalInventory inventory, int slot) {
            if (player instanceof net.minecraft.server.level.ServerPlayer server
                    && inventory.getStackInSlot(slot).getItem() instanceof PortableCellItem cell && !cell.isStandardIssue()) {
                var advancement = server.level().getServer().getAdvancements().get(CoreAE.id("issue/warranty_void"));
                if (advancement != null) server.getAdvancements().award(advancement, "install");
            }
        }

        @Override public void saveChangedInventory(AppEngInternalInventory inventory) {
            mounted = null;
            save();
        }

        void save() {
            terminal.set(DataComponents.CONTAINER, cells.toItemContainerContents());
        }

        MEStorage storage() {
            if (mounted == null) {
                hosts.clear();
                for (var stack : cells) {
                    if (stack.getItem() instanceof PortableCellItem cell)
                        hosts.add(new MountedCell(cell, player, stack, this::save));
                }
                mounted = Host.mount(hosts);
            }
            return mounted;
        }
    }

    public static final class Host extends ItemMenuHost<IssueTerminal> implements IPortableTerminal, ISegmentedInventory {
        private final StackDependentSupplier<Drives> drives;
        private final InternalInventory bays;
        private final InternalInventory crafting;
        private final MEStorage storage;
        private final IConfigManager settings;

        Host(IssueTerminal item, Player player, ItemMenuHostLocator locator) {
            super(item, player, locator);
            crafting = new SupplierInternalInventory<>(new StackDependentSupplier<>(this::getItemStack,
                    stack -> WirelessCraftingTerminalMenuHost.createCraftingInv(player, stack)));
            drives = new StackDependentSupplier<>(this::getItemStack, stack -> new Drives(player, stack));
            bays = new SupplierInternalInventory<>(() -> drives.get().cells);
            storage = new SupplierStorage(() -> drives.get().storage());
            settings = IConfigManager.builder(this::getItemStack)
                    .registerSetting(Settings.SORT_BY, SortOrder.NAME)
                    .registerSetting(Settings.VIEW_MODE, ViewItems.ALL)
                    .registerSetting(Settings.SORT_DIRECTION, SortDir.ASCENDING).build();
        }

        @Override public InternalInventory getPortableCells() { return bays; }

        void collect(List<PortableCellMenuHost<?>> out, Item card) {
            var active = drives.get();
            active.storage();
            for (var host : active.hosts) {
                var cell = host.getItem();
                if (cell.getKeyType() == appeng.api.stacks.AEKeyType.items()
                        && (card == null || cell.getUpgrades(host.getItemStack()).isInstalled(card))
                        && host.getLinkStatus().connected()) out.add(host);
            }
        }

        private static MEStorage mount(List<MountedCell> cells) {
            var network = new NetworkStorage();
            for (var power : cells) {
                var stack = power.getItemStack();
                var cell = power.getItem();
                var inventory = power.getInventory();
                network.mount(0, new MEStorage() {
                    @Override public Component getDescription() { return stack.getHoverName(); }
                    @Override public void getAvailableStacks(KeyCounter out) {
                        if (cell.isStandardIssue() || cell.getAECurrentPower(stack) > 0) inventory.getAvailableStacks(out);
                    }
                    @Override public boolean isPreferredStorageFor(AEKey key, IActionSource source) {
                        return inventory.isPreferredStorageFor(key, source);
                    }
                    @Override public long insert(AEKey key, long amount, Actionable mode, IActionSource source) {
                        if (key instanceof AEItemKey item && (item.getItem() instanceof IssueTerminal
                                || item.getItem() instanceof PortableCellItem)) return 0;
                        return StorageHelper.poweredInsert(power, inventory, key, amount, source, mode);
                    }
                    @Override public long extract(AEKey key, long amount, Actionable mode, IActionSource source) {
                        return StorageHelper.poweredExtraction(power, inventory, key, amount, source, mode);
                    }
                });
            }
            return network;
        }

        @Override public InternalInventory getSubInventory(Identifier id) {
            return CraftingTerminalPart.INV_CRAFTING.equals(id) ? crafting : null;
        }
        @Override public MEStorage getInventory() { return storage; }
        @Override public IConfigManager getConfigManager() { return settings; }
        @Override public ILinkStatus getLinkStatus() { return ILinkStatus.ofConnected(); }
        @Override public ItemStack getMainMenuIcon() { return getItemStack(); }
        @Override public double extractAEPower(double amount, Actionable mode, PowerMultiplier multiplier) { return amount; }
        @Override public void returnToMainMenu(Player player, ISubMenu subMenu) {
            MenuOpener.open(CraftingTermMenu.TYPE, player, getLocator(), true);
        }
    }
}
