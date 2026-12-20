// SPDX-License-Identifier: MIT
package dev.gtoceum.core.integration.magic;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import velrondevs.botania.api.BotaniaCapabilities;
import velrondevs.botania.api.mana.ManaCollector;
import velrondevs.botania.api.mana.ManaPool;
import velrondevs.botania.api.mana.ManaReceiver;

/** Botania's receivers drop what does not fit, so automation asks for the free space first. */
public final class ManaRoom {
    private ManaRoom() {}

    /** The mana a receiver has room for, or 0 when it does not say. */
    public static long in(Level level, BlockPos pos, ManaReceiver receiver) {
        // Cells of a large pool and recipe buffers know their space better than their clamped int view.
        var spark = level.getCapability(BotaniaCapabilities.SPARK_ATTACHABLE, pos, Direction.UP);
        if (spark != null) return Math.max(0, spark.getAvailableSpaceForMana());
        return switch (receiver) {
            case ManaPool pool -> Math.max(0L, (long) pool.getMaxMana() - pool.getCurrentMana());
            case ManaCollector collector -> Math.max(0L, (long) collector.getMaxMana() - collector.getCurrentMana());
            default -> 0;
        };
    }
}
