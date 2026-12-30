// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.parts.IPartItem;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.api.storage.MEStorage;
import appeng.api.util.AEColor;
import appeng.blockentity.networking.CableBusBlockEntity;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;
import com.glodblock.github.extendedae.common.parts.PartTagExportBus;
import com.glodblock.github.extendedae.common.parts.PartTagStorageBus;
import dev.ftb.mods.ftbquests.quest.ServerQuestFile;
import dev.gtoceum.core.GtoceumCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;

/** Separate per-player grids so one editor can never satisfy another player's checks. */
public final class AutomationFixture {
    private final PatternContentTerminal preferences;
    private final TieredInterface.Part part;
    private final PartTagStorageBus storageBus;
    private final PartTagExportBus exportBus;
    private final ExchangeStorageMonitor monitor;
    private final NetworkMachine detector;
    private final TunnelPair tunnels;
    private final ManaMenuFixture manaMenus;
    private final AEItemKey emerald = AEItemKey.of(Items.EMERALD);
    private final AEFluidKey water = AEFluidKey.of(Fluids.WATER);
    private final AEItemKey iron = AEItemKey.of(Items.IRON_INGOT);
    private int phase, ticks;
    private MEStorage store;

    public AutomationFixture(ServerPlayer player, int base) {
        var level = player.level();
        var pos = new BlockPos(base + 2, 200, 48);
        tunnels = net.neoforged.fml.ModList.get().isLoaded("betterp2p") ? new TunnelPair(player, pos.west(4)) : null;
        level.setBlockAndUpdate(pos.below(), AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
        level.setBlockAndUpdate(pos.below(2), AEBlocks.DRIVE.block().defaultBlockState());
        var drive = (DriveBlockEntity) level.getBlockEntity(pos.below(2));
        drive.getInternalInventory().setItemDirect(0, AEItems.ITEM_CELL_1K.stack());
        drive.getInternalInventory().setItemDirect(1, AEItems.FLUID_CELL_1K.stack());
        level.setBlockAndUpdate(pos.below().north(), CoreAE.QUEST.get().defaultBlockState());
        detector = (NetworkMachine) level.getBlockEntity(pos.below().north());
        level.setBlockAndUpdate(pos, AEBlocks.CABLE_BUS.block().defaultBlockState());
        var cable = (CableBusBlockEntity) level.getBlockEntity(pos);
        manaMenus = new ManaMenuFixture(player, pos.above().west());
        cable.addPart(AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT), null, null);
        preferences = cable.addPart(CoreAE.CONTENT.get(), Direction.UP, player);
        part = cable.addPart(CoreAE.INTERFACE_PARTS.get(3).get(), Direction.EAST, player);
        monitor = cable.addPart(CoreAE.MONITOR.get(), Direction.WEST, player);
        storageBus = (PartTagStorageBus) cable.addPart(tagPart("tag_storage_bus"), Direction.NORTH, player);
        exportBus = (PartTagExportBus) cable.addPart(tagPart("tag_export_bus"), Direction.SOUTH, player);
        var cobble = new GenericStack(AEItemKey.of(Items.COBBLESTONE), 1);
        preferences.rules.setStack(0, new GenericStack(AEItemKey.of(Items.STONE), 1));
        preferences.rules.setStack(1, cobble);
        preferences.rules.setStack(9, new GenericStack(AEItemKey.of(Items.DIORITE), 1));
        preferences.rules.setStack(10, cobble);
        preferences.rules.setStack(18, new GenericStack(water, 1000));
        preferences.rules.setStack(19, cobble);
        preferences.rules.setStack(279, new GenericStack(AEItemKey.of(Items.REDSTONE), 1));
        player.setShiftKeyDown(true);
        try {
            for (int i = 0; i < 3; i++) part.onUseWithoutItem(player, Vec3.ZERO);
        } finally {
            player.setShiftKeyDown(false);
        }
        part.getConfig().setStack(35, new GenericStack(AEItemKey.of(Items.OAK_PLANKS), 3_000_000_000L));
    }

    private static IPartItem<?> tagPart(String path) {
        return (IPartItem<?>) BuiltInRegistries.ITEM.getOptional(Identifier.fromNamespaceAndPath("extendedae", path))
                .orElseThrow();
    }

    public boolean tick(ServerPlayer player) {
        if (++ticks > 900) throw new IllegalStateException("Automation screen stalled in phase " + phase
                + " for " + player.getGameProfile().name() + " with " + player.containerMenu.getClass().getSimpleName());
        if (store != null) store.insert(iron, 1, Actionable.MODULATE, IActionSource.empty());
        if (player.containerMenu != player.inventoryMenu) return false;
        if (phase == 0) {
            if (!preferences.accessible(player)) return false;
            store = preferences.getGridNode().getGrid().getStorageService().getInventory();
            if (store.insert(emerald, 16, Actionable.MODULATE, IActionSource.empty()) != 16
                    || store.insert(water, 3000, Actionable.MODULATE, IActionSource.empty()) != 3000)
                throw new IllegalStateException("Failed to load detector grid");
            if (!monitor.onUseItemOn(new ItemStack(Items.IRON_INGOT), player, InteractionHand.MAIN_HAND, Vec3.ZERO))
                throw new IllegalStateException("Exchange monitor failed to start");
            monitor.setLocked(true);
            detector.owner = player.getUUID();
            preferences.onUseWithoutItem(player, Vec3.ZERO);
        } else if (phase == 1) {
            if (!AEItemKey.of(Items.COBBLESTONE).equals(preferences.rules.getKey(287))
                    || preferences.conflicts != (2 | Integer.MIN_VALUE) || preferences.mixedTypes != 4)
                throw new IllegalStateException("Invalid JEI filter or conflict result " + preferences.conflicts);
            part.onUseWithoutItem(player, Vec3.ZERO);
        } else if (phase == 2) {
            if (part.getConfig().getStack(35).amount() != 5_000_000_000L || part.getStorage().getStack(35) != null)
                throw new IllegalStateException("Cable interface long stock update");
            storageBus.onUseWithoutItem(player, Vec3.ZERO);
        } else if (phase == 3) {
            if (!"minecraft:planks".equals(storageBus.getTagFilter(true)))
                throw new IllegalStateException("Tag storage bus lost its item allow filter");
            exportBus.onUseWithoutItem(player, Vec3.ZERO);
        } else if (phase == 4) {
            if (!"minecraft:water".equals(exportBus.getTagFilter(false)))
                throw new IllegalStateException("Tag export bus lost its fluid deny filter");
            if (!monitor.getRateText().getString().equals("+20/s"))
                throw new IllegalStateException("Live monitor rate " + monitor.getRateText().getString());
            GtoceumCore.LOGGER.info("Pattern, cable stock, tag buses and monitor passed for {}", player.getGameProfile().name());
        } else if (phase == 5) {
            if (!manaMenus.tick(player)) return false;
            if (!done(player, 1)) return false;
            if (done(player, 2) || done(player, 3) || done(player, 7) || count(emerald) != 16 || count(water) != 3000)
                throw new IllegalStateException("Detector consumed resources without consent");
            toggle(player, 4);
        } else if (phase == 6) {
            if (!done(player, 2) || !done(player, 7)) return false;
            if (done(player, 3) || count(emerald) != 10 || count(water) != 1000)
                throw new IllegalStateException("Invalid one-time item/fluid turn-in");
            toggle(player, 7);
        } else if (phase == 7) {
            if (count(emerald) != 7) return false;
            toggle(player, 7);
            if (done(player, 4) || done(player, 5) || done(player, 6) || count(water) != 1000)
                throw new IllegalStateException("Detector bypassed stock or task restrictions");
            GtoceumCore.LOGGER.info("ME detector consent checks passed for {}", player.getGameProfile().name());
            if (tunnels == null) return true;
            tunnels.open(player);
        } else {
            tunnels.verify(player);
            return true;
        }
        // Bound a stalled phase. Time spent rendering the previous menus must not eat the next detector scan.
        GtoceumCore.LOGGER.info("Automation phase {} passed for {} in {} ticks", phase, player.getGameProfile().name(), ticks);
        ticks = 0;
        phase++;
        return false;
    }

    private long count(appeng.api.stacks.AEKey key) {
        return store.extract(key, 10000, Actionable.SIMULATE, IActionSource.empty());
    }

    private static boolean done(ServerPlayer owner, int index) {
        var file = ServerQuestFile.getInstance();
        var task = file.getTask(0x4800000000000200L + index);
        if (task == null) throw new IllegalStateException("Missing disposable detector task " + index);
        return file.getTeamData(owner).orElseThrow().isCompleted(task);
    }

    private void toggle(ServerPlayer player, int slot) {
        detector.interact(player, ItemStack.EMPTY);
        if (player.containerMenu.getType() != MenuType.GENERIC_9x1) throw new IllegalStateException("Detector controls");
        player.containerMenu.clicked(slot, 0, ContainerInput.PICKUP, player);
        player.closeContainer();
    }
}
