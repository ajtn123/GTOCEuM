// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import java.util.Set;

import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import dev.gtoceum.core.GtoceumCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;

/** The Ancient World dimension and its two-way reactor. */
public final class AncientWorld {
    public static final ResourceKey<Level> DIMENSION = ResourceKey.create(Registries.DIMENSION, GtoceumCore.id("ancient_world"));

    private AncientWorld() {}

    static final class Reactor extends Block {
        Reactor(Properties properties) {
            super(properties);
        }

        static boolean formed(Level level, BlockPos center) {
            var steel = ChemicalHelper.getBlockOrThrow(TagPrefix.block, GTMaterials.Steel);
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dz == 0) continue;
                    if (!level.getBlockState(center.offset(dx, 0, dz)).is(dx * dz == 0 ? steel : Blocks.DIAMOND_BLOCK)) {
                        return false;
                    }
                }
            }
            return true;
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                BlockHitResult hit) {
            if (!(player instanceof ServerPlayer serverPlayer)) return InteractionResult.SUCCESS;
            boolean returning = state.is(CoreAE.RETURN.get());
            if (returning ? !level.dimension().equals(DIMENSION)
                    : !level.dimension().equals(Level.OVERWORLD) || !formed(level, pos)) {
                player.sendSystemMessage(Component.translatable("gtoceum_core.ae.reactor"));
                return InteractionResult.FAIL;
            }
            var target = serverPlayer.level().getServer().getLevel(returning ? Level.OVERWORLD : DIMENSION);
            if (target == null || !target.getWorldBorder().isWithinBounds(pos)) return InteractionResult.FAIL;
            // Use the same column in both dimensions. Never clear terrain or replace a player's blocks.
            // Level.getHeight returns min Y for an unloaded destination.
            var chunk = target.getChunk(pos);
            var top = pos.atY(chunk.getHeight(Heightmap.Types.WORLD_SURFACE, pos.getX() & 15, pos.getZ() & 15) + 1);
            var landing = top.below();
            if (returning) {
                for (int y = landing.getY(); y >= target.getMinY(); y--) {
                    var candidate = landing.atY(y);
                    if (target.getBlockState(candidate).is(CoreAE.REACTOR.get())
                            && target.isEmptyBlock(candidate.above()) && target.isEmptyBlock(candidate.above(2))) {
                        landing = candidate;
                        break;
                    }
                }
            } else if (!target.getBlockState(landing).is(CoreAE.RETURN.get())) {
                if (target.isOutsideBuildHeight(top.above(2)) || !target.isEmptyBlock(top)
                        || !target.setBlockAndUpdate(top, CoreAE.RETURN.get().defaultBlockState())) return InteractionResult.FAIL;
                landing = top;
            }
            if (!target.getBlockState(landing).isSolidRender() || !target.isEmptyBlock(landing.above())
                    || !target.isEmptyBlock(landing.above(2)) || target.isOutsideBuildHeight(landing.above(2))) {
                player.sendSystemMessage(Component.translatable("gtoceum_core.ae.no_landing"));
                return InteractionResult.FAIL;
            }
            return serverPlayer.teleportTo(target, landing.getX() + 0.5, landing.getY() + 1, landing.getZ() + 0.5,
                    Set.of(), player.getYRot(), player.getXRot(), true) ? InteractionResult.SUCCESS : InteractionResult.FAIL;
        }
    }
}
