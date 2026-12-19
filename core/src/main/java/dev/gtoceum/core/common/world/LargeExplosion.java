// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.world;

import com.gregtechceu.gtceu.config.ConfigHolder;

import dev.gtoceum.core.GtoceumCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerExplosion;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;

/**
 * An explosion too large for one tick, written from GTOCore's usage of GTOLib's, which is not public. Entities are
 * hurt at once, less the farther away they are. The blocks then go from the center outward, as many each tick as the
 * time allows, and drop nothing. Claim mods can protect blocks and entities as they do from any explosion, and
 * GregTech's setting for explosions and terrain applies. Blocks in unloaded chunks stay, and a server that stops
 * loses the rest of the explosion.
 */
public final class LargeExplosion {

    private static final long NANOS_PER_TICK = 15_000_000;
    private static final float CENTER_DAMAGE = 400;
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS |
            Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS;
    private static final List<LargeExplosion> RUNNING = new ArrayList<>();

    private final ServerLevel level;
    private final BlockPos center;
    private final int radius;
    private final boolean breakBedrock;
    private final ServerExplosion explosion;
    private final Iterator<SectionPos> sections;

    private LargeExplosion(ServerLevel level, BlockPos center, int radius, boolean breakBedrock,
                           ServerExplosion explosion) {
        this.level = level;
        this.center = center;
        this.radius = radius;
        this.breakBedrock = breakBedrock;
        this.explosion = explosion;
        var middle = Vec3.atCenterOf(center);
        this.sections = SectionPos.betweenClosedStream(
                SectionPos.blockToSectionCoord(center.getX() - radius),
                Math.max(level.getMinSectionY(), SectionPos.blockToSectionCoord(center.getY() - radius)),
                SectionPos.blockToSectionCoord(center.getZ() - radius),
                SectionPos.blockToSectionCoord(center.getX() + radius),
                Math.min(level.getMaxSectionY(), SectionPos.blockToSectionCoord(center.getY() + radius)),
                SectionPos.blockToSectionCoord(center.getZ() + radius))
                .sorted(Comparator.comparingDouble(section -> Vec3.atCenterOf(section.center()).distanceToSqr(middle)))
                .toList().iterator();
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> {
            if (!RUNNING.isEmpty()) tick();
        });
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> RUNNING.clear());
    }

    /** Removes every block in a sphere. Unbreakable blocks stay unless {@code breakBedrock} is set. */
    public static void sphere(ServerLevel level, BlockPos center, int radius, boolean breakBedrock) {
        var middle = Vec3.atCenterOf(center);
        var explosion = new ServerExplosion(level, null, null, null, middle, radius, false,
                Explosion.BlockInteraction.DESTROY);
        if (EventHooks.onExplosionStart(level, explosion)) return;
        GtoceumCore.LOGGER.info("Explosion of radius {} at {} in {}", radius, center.toShortString(),
                level.dimension().identifier());
        // The sound and the particles.
        level.explode(null, middle.x, middle.y, middle.z, Math.min(radius, 8), Level.ExplosionInteraction.NONE);

        List<Entity> entities = new ArrayList<>(level.getEntitiesOfClass(LivingEntity.class,
                new AABB(center).inflate(radius), entity -> entity.distanceToSqr(middle) < (double) radius * radius));
        EventHooks.onExplosionDetonate(level, explosion, entities, new ArrayList<>());
        for (var entity : entities) {
            double distance = Math.sqrt(entity.distanceToSqr(middle)) / radius;
            entity.hurtServer(level, explosion.getDamageSource(), (float) (CENTER_DAMAGE * Math.max(0, 1 - distance)));
        }
        if (!ConfigHolder.INSTANCE.machines.doesExplosionDamagesTerrain) return;
        RUNNING.add(new LargeExplosion(level, center.immutable(), radius, breakBedrock, explosion));
    }

    private static void tick() {
        long end = System.nanoTime() + NANOS_PER_TICK;
        do {
            var running = RUNNING.getFirst();
            if (running.sections.hasNext()) running.clear(running.sections.next());
            else RUNNING.removeFirst();
        } while (!RUNNING.isEmpty() && System.nanoTime() < end);
    }

    private void clear(SectionPos section) {
        var chunk = level.getChunkSource().getChunkNow(section.x(), section.z());
        if (chunk == null) return;
        var blocks = chunk.getSection(chunk.getSectionIndexFromSectionY(section.y()));
        if (blocks.hasOnlyAir()) return;
        List<BlockPos> hit = new ArrayList<>();
        long reach = (long) radius * radius;
        for (int x = 0; x < 16; x++) {
            for (int y = 0; y < 16; y++) {
                for (int z = 0; z < 16; z++) {
                    var state = blocks.getBlockState(x, y, z);
                    if (state.isAir()) continue;
                    var pos = new BlockPos(section.minBlockX() + x, section.minBlockY() + y, section.minBlockZ() + z);
                    long dx = pos.getX() - center.getX(), dy = pos.getY() - center.getY();
                    long dz = pos.getZ() - center.getZ();
                    if (dx * dx + dy * dy + dz * dz > reach) continue;
                    if (!breakBedrock && state.getDestroySpeed(level, pos) < 0) continue;
                    hit.add(pos);
                }
            }
        }
        if (hit.isEmpty()) return;
        EventHooks.onExplosionDetonate(level, explosion, new ArrayList<>(), hit);
        for (var pos : hit) level.setBlock(pos, Blocks.AIR.defaultBlockState(), FLAGS);
    }
}
