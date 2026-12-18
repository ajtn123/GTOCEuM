// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import java.util.Set;

import appeng.core.definitions.AEBlocks;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.data.worldgen.SimpleWorldGenLayer;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import dev.gtoceum.core.CoreRegistration;
import dev.gtoceum.core.GtoceumCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.structure.templatesystem.TagMatchTest;
import net.minecraft.world.phys.BlockHitResult;

/** Ancient World deposits. Keep the placement frequency and height in the placed features. */
public final class AncientWorld extends Feature<NoneFeatureConfiguration> {
    public static final ResourceKey<Level> DIMENSION = ResourceKey.create(Registries.DIMENSION, GtoceumCore.id("ancient_world"));
    public static void registerOreLayer() {
        var id = DIMENSION.identifier();
        CoreRegistration.REGISTRATE.simple(id.getPath(), GTRegistries.Keys.WORLD_GEN_LAYER,
                () -> new SimpleWorldGenLayer(id, () -> new TagMatchTest(TagKey.create(Registries.BLOCK,
                        GtoceumCore.id("ancient_ore_replaceables"))), Set.of(DIMENSION)));
    }

    private final boolean certus;

    public AncientWorld(boolean certus) {
        super(NoneFeatureConfiguration.CODEC);
        this.certus = certus;
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        var level = context.level();
        var origin = context.origin();
        var random = context.random();
        if (!level.getLevel().dimension().equals(DIMENSION)) return false;
        int radius = certus ? 4 : 5;
        var sky = AEBlocks.SKY_STONE_BLOCK.block();
        var quartz = ChemicalHelper.getBlockOrThrow(TagPrefix.ore, GTMaterials.CertusQuartz);
        var quartzite = ChemicalHelper.getBlockOrThrow(TagPrefix.ore, GTMaterials.Quartzite);
        var barite = ChemicalHelper.getBlockOrThrow(TagPrefix.ore, GTMaterials.Barite);
        boolean placed = false;
        for (var pos : BlockPos.betweenClosed(origin.offset(-radius, -2, -radius), origin.offset(radius, 2, radius))) {
            var dy = pos.getY() - origin.getY();
            if (pos.distSqr(origin) + 3 * dy * dy > radius * radius) continue;
            if (random.nextFloat() >= (certus ? 0.25f : 0.8f)) continue;
            var state = level.getBlockState(pos);
            if (!state.is(BlockTags.STONE_ORE_REPLACEABLES) && !state.is(BlockTags.DEEPSLATE_ORE_REPLACEABLES)) continue;
            Block block = sky;
            if (certus) {
                block = dy < 0 ? quartzite : dy == 0 ? quartz : barite;
                if (random.nextInt(12) == 0) block = AEBlocks.SUSPICIOUS_SKY_STONE.block();
            }
            // Use the worldgen writer so brushable blocks receive a block entity and loot on chunk promotion.
            placed |= level.setBlock(pos.immutable(), block.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        return placed;
    }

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
