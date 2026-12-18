// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import appeng.api.stacks.AEKey;
import appeng.api.stacks.AEKeyType;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.List;

/** A single, componentless key: the stored amount is the number of mana units. */
public final class ManaKey extends AEKey {
    public static final Identifier ID = CoreAE.id("mana");
    public static final Component NAME = Component.translatable("gtoceum_core.ae.mana");
    public static final ManaKey INSTANCE = new ManaKey();
    public static final AEKeyType TYPE = new AEKeyType(ID, ManaKey.class, NAME) {
        @Override public MapCodec<ManaKey> codec() { return MapCodec.unit(INSTANCE); }
        @Override public AEKey readFromPacket(RegistryFriendlyByteBuf buffer) { return INSTANCE; }
        @Override public int getAmountPerByte() { return 500; }
        @Override public int getAmountPerOperation() { return 500; }
    };

    private ManaKey() {}

    @Override public AEKeyType getType() { return TYPE; }
    @Override public AEKey dropSecondary() { return this; }
    @Override public Object getPrimaryKey() { return this; }
    @Override public Identifier getId() { return ID; }
    @Override public boolean hasComponents() { return false; }
    @Override protected Component computeDisplayName() { return NAME; }
    @Override public void toTag(ValueOutput output) {}
    @Override public void writeToPacket(RegistryFriendlyByteBuf buffer) {}
    @Override public void addDrops(long amount, List<ItemStack> drops, Level level, BlockPos pos) {}
}
