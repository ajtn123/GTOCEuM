// SPDX-License-Identifier: MIT
package dev.gtoceum.core.integration.magic;

import com.gregtechceu.gtceu.api.multiblock.MultiblockWorldSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

/** When Botania's flowers work inside multiblocks. */
public final class FlowerTicking {
    public static final int INTERVAL = 20;

    private FlowerTicking() {}

    /** Whether this is the flower's tick of the interval. Positions spread over it. */
    public static boolean isDue(ServerLevel level, BlockPos pos) {
        return Math.floorMod(level.getGameTime() + pos.hashCode(), INTERVAL) == 0;
    }

    /** Whether the position is part of a formed multiblock. */
    public static boolean isBuiltIn(ServerLevel level, BlockPos pos) {
        long key = pos.asLong();
        for (var pattern : MultiblockWorldSavedData.getOrCreate(level).getPatternsInChunk(ChunkPos.containing(pos))) {
            if (pattern.getCache().containsKey(key)) return true;
        }
        return false;
    }
}
