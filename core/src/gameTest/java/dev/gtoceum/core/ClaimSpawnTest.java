// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.event.EventHooks;
import xaero.pac.common.server.api.OpenPACServerAPI;

final class ClaimSpawnTest {
    private ClaimSpawnTest() {}

    static void check(GameTestHelper helper) {
        var level = helper.getLevel();
        var claims = OpenPACServerAPI.get(level.getServer()).getServerClaimsManager();
        var dimension = level.dimension().identifier();
        var chunk = level.getChunkAt(helper.absolutePos(BlockPos.ZERO)).getPos();
        var edge = new BlockPos(chunk.getMaxBlockX(), helper.absolutePos(BlockPos.ZERO).getY(), chunk.getMinBlockZ());
        helper.assertTrue(claims.get(dimension, edge) == null, "Expected unclaimed test chunk");
        claims.claim(dimension, UUID.randomUUID(), 0, chunk.x(), chunk.z(), false);
        try {
            checkSpawn(helper, edge, EntityType.ZOMBIE, EntitySpawnReason.NATURAL, true);
            checkSpawn(helper, edge.above(50), EntityType.PHANTOM, EntitySpawnReason.NATURAL, true);
            checkSpawn(helper, edge, EntityType.PILLAGER, EntitySpawnReason.PATROL, true);
            checkSpawn(helper, edge.east(), EntityType.ZOMBIE, EntitySpawnReason.NATURAL, false);
            checkSpawn(helper, edge, EntityType.PIG, EntitySpawnReason.NATURAL, false);
            checkSpawn(helper, edge, EntityType.ZOMBIE, EntitySpawnReason.SPAWNER, false);
            checkSpawn(helper, edge, EntityType.PILLAGER, EntitySpawnReason.EVENT, false);
            checkSpawn(helper, edge, EntityType.ZOMBIE, EntitySpawnReason.MOB_SUMMONED, false);
        } finally {
            claims.unclaim(dimension, chunk.x(), chunk.z());
        }
        checkSpawn(helper, edge, EntityType.ZOMBIE, EntitySpawnReason.NATURAL, false);
    }

    private static void checkSpawn(GameTestHelper helper, BlockPos pos, EntityType<? extends Mob> type,
                                   EntitySpawnReason reason, boolean blocked) {
        var level = helper.getLevel();
        var mob = type.create(level, reason);
        mob.snapTo(pos, 0, 0);
        EventHooks.finalizeMobSpawn(mob, level, level.getCurrentDifficultyAt(pos), reason, null);
        helper.assertTrue(mob.isSpawnCancelled() == blocked, "Unexpected claim spawn result for " + type + " " + reason + " at " + pos);
    }
}
