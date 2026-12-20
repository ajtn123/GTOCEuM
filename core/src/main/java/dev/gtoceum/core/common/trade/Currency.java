// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.trade;

import com.mojang.serialization.Codec;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/** What a wallet can hold. Only the first two have coins that can be held in the hand. */
public enum Currency implements StringRepresentable {
    TECH, GAME, ENERGY, COMPACT_ENERGY;

    public static final Codec<Currency> CODEC = StringRepresentable.fromEnum(Currency::values);

    @Override public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }

    public Component title() { return Component.translatable("gtoceum_core.trade.currency." + getSerializedName()); }
}
