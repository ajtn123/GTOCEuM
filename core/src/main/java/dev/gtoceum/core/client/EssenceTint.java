// SPDX-License-Identifier: MIT
package dev.gtoceum.core.client;

import com.mojang.serialization.MapCodec;
import dev.gtoceum.core.common.item.EssenceItem;
import net.minecraft.client.color.item.ItemTintSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** Colors an essence by the affix or enchantment it holds. */
public record EssenceTint() implements ItemTintSource {
    public static final MapCodec<EssenceTint> CODEC = MapCodec.unit(new EssenceTint());

    @Override
    public int calculate(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity owner) {
        return EssenceItem.color(stack);
    }

    @Override
    public MapCodec<EssenceTint> type() { return CODEC; }
}
