// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import appeng.api.behaviors.GenericInternalInventory;
import appeng.api.config.Actionable;
import appeng.api.parts.RegisterPartCapabilitiesEvent;
import appeng.core.definitions.AEBlockEntities;
import appeng.parts.misc.InterfacePart;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import velrondevs.botania.api.BotaniaCapabilities;
import velrondevs.botania.api.mana.ManaPool;

import java.util.Optional;

/** Presents interface slots to Botania without mounting the underlying grid as a second mana store. */
record ManaInterfacePort(BlockEntity host, GenericInternalInventory slots) implements ManaPool {
    static void register(IEventBus bus) {
        bus.addListener((RegisterCapabilitiesEvent event) -> {
            event.registerBlockEntity(BotaniaCapabilities.MANA_RECEIVER, AEBlockEntities.INTERFACE.get(),
                    (tile, side) -> new ManaInterfacePort(tile, tile.getInterfaceLogic().getStorage()));
            for (var entry : CoreAE.INTERFACE_TYPES) {
                event.registerBlockEntity(BotaniaCapabilities.MANA_RECEIVER, entry.get(),
                        (tile, side) -> new ManaInterfacePort(tile, tile.getInterfaceLogic().getStorage()));
            }
        });
        bus.addListener((RegisterPartCapabilitiesEvent event) -> {
            event.registerContext(BotaniaCapabilities.MANA_RECEIVER, side -> side);
            event.register(BotaniaCapabilities.MANA_RECEIVER,
                    (part, side) -> new ManaInterfacePort(part.getHost().getBlockEntity(), part.getInterfaceLogic().getStorage()),
                    InterfacePart.class);
            event.register(BotaniaCapabilities.MANA_RECEIVER,
                    (part, side) -> new ManaInterfacePort(part.getHost().getBlockEntity(), part.getInterfaceLogic().getStorage()),
                    TieredInterface.Part.class);
        });
    }

    @Override public Level getManaReceiverLevel() { return host.getLevel(); }
    @Override public BlockPos getManaReceiverPos() { return host.getBlockPos(); }
    @Override public int getCurrentMana() { return (int) move(Integer.MAX_VALUE, false, Actionable.SIMULATE); }
    @Override public int getMaxMana() {
        return (int) Math.min(Integer.MAX_VALUE, getCurrentMana() + move(Integer.MAX_VALUE, true, Actionable.SIMULATE));
    }
    @Override public boolean isFull() { return move(1, true, Actionable.SIMULATE) == 0; }
    @Override public boolean canReceiveManaFromBursts() { return !isFull(); }
    @Override public boolean isOutputtingPower() { return false; }
    @Override public Optional<DyeColor> getColor() { return Optional.empty(); }
    @Override public void setColor(Optional<DyeColor> color) {}

    @Override public void receiveMana(int amount) {
        if (host.getLevel() == null || host.getLevel().isClientSide() || amount == 0) return;
        move(Math.abs((long) amount), amount > 0, Actionable.MODULATE);
    }

    private long move(long amount, boolean insert, Actionable mode) {
        if (insert ? !slots.canInsert() : !slots.canExtract()) return 0;
        long remaining = amount;
        for (int i = 0; i < slots.size() && remaining > 0; i++) {
            remaining -= insert ? slots.insert(i, ManaKey.INSTANCE, remaining, mode)
                    : slots.extract(i, ManaKey.INSTANCE, remaining, mode);
        }
        return amount - remaining;
    }
}
