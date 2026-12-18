// SPDX-License-Identifier: MIT
package dev.gtoceum.core.integration.magic;

import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableManaContainer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import velrondevs.botania.api.BotaniaAPI;
import velrondevs.botania.api.mana.ManaBlockType;
import velrondevs.botania.api.mana.ManaNetworkAction;
import velrondevs.botania.api.mana.ManaPool;
import velrondevs.botania.api.mana.spark.ManaSpark;
import velrondevs.botania.api.mana.spark.SparkAttachable;

import java.util.Optional;

/** An integer Botania view of a single 64-bit recipe buffer. Reuse it for the pool and spark capabilities. */
public final class BotaniaManaPort implements ManaPool, SparkAttachable {
    private final NotifiableManaContainer mana;
    private final Level level;
    private final BlockPos pos;
    private Optional<DyeColor> color = Optional.empty();

    public BotaniaManaPort(NotifiableManaContainer mana, Level level, BlockPos pos) {
        this.mana = mana;
        this.level = level;
        this.pos = pos.immutable();
    }

    public void addToNetwork() { network(ManaNetworkAction.ADD); }
    public void removeFromNetwork() { network(ManaNetworkAction.REMOVE); }

    private void network(ManaNetworkAction action) {
        if (!level.isClientSide()) {
            BotaniaAPI.instance().getManaNetworkInstance().fireManaNetworkEvent(this, ManaBlockType.POOL, action);
        }
    }

    @Override public Level getManaReceiverLevel() { return level; }
    @Override public BlockPos getManaReceiverPos() { return pos; }
    // Botania sparks and spreaders treat this as withdrawable mana. They credit the recipient even
    // if the donor ignores receiveMana(-amount), so an insert-only hatch must advertise zero here.
    @Override public int getCurrentMana() { return isOutputtingPower() ? clamp(mana.getStored()) : 0; }
    @Override public int getMaxMana() { return clamp(mana.getCapacity()); }
    @Override public boolean isOutputtingPower() { return mana.getHandlerIO() == IO.OUT; }
    @Override public boolean canReceiveManaFromBursts() { return !isOutputtingPower(); }
    @Override public boolean isFull() { return getAvailableSpaceForMana() == 0; }
    @Override public Optional<DyeColor> getColor() { return color; }
    @Override public void setColor(Optional<DyeColor> color) { this.color = color; }
    @Override public boolean canAttachSpark(ItemStack stack) { return getAttachedSpark() == null; }
    @Override public boolean areIncomingTranfersDone() { return isFull(); }

    @Override
    public void receiveMana(int amount) {
        if (level.isClientSide()) return;
        if (amount > 0 && !isOutputtingPower()) mana.insert(amount, false);
        else if (amount < 0 && isOutputtingPower()) mana.extract(-(long) amount, false);
    }

    @Override
    public int getAvailableSpaceForMana() {
        return isOutputtingPower() ? 0 : clamp(mana.getCapacity() - mana.getStored());
    }

    @Override
    public ManaSpark getAttachedSpark() {
        var sparks = level.getEntitiesOfClass(Entity.class, new AABB(pos.above()), e -> e instanceof ManaSpark);
        return sparks.size() == 1 ? (ManaSpark) sparks.getFirst() : null;
    }

    /** Directional, simulated 64-bit access for automation. Botania itself still sees the int view. */
    public long insertMana(long amount, boolean simulate) {
        return isOutputtingPower() ? 0 : mana.insert(amount, simulate);
    }

    public long extractMana(long amount, boolean simulate) {
        return isOutputtingPower() ? mana.extract(amount, simulate) : 0;
    }

    /** Undo a debit that the destination could not commit. Not an insertion path for automation. */
    public void refundMana(long amount) {
        if (isOutputtingPower()) mana.insert(amount, false);
    }

    private static int clamp(long amount) {
        return (int) Math.min(Integer.MAX_VALUE, amount);
    }
}
