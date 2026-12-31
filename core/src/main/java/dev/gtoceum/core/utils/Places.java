// SPDX-License-Identifier: MIT
package dev.gtoceum.core.utils;

import com.gregtechceu.gtceu.common.recipe.condition.DimensionCondition;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** Worlds and positions as players read them. */
public final class Places {
    private Places() {}

    /** Such as "Overworld [12, 64, -8]" */
    public static Component text(GlobalPos place) {
        return text(place.dimension().identifier(), place.pos());
    }

    public static Component text(Identifier world, BlockPos pos) {
        return Component.translatable("gtoceum_core.place", DimensionCondition.getDimensionName(world), pos.toShortString());
    }
}
