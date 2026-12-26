// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.mining;

import com.gregtechceu.gtceu.api.data.worldgen.ores.OreGenerationProvider;
import com.mojang.authlib.GameProfile;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.api.research.TeamResearch;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;

import java.util.UUID;

final class MineAccess {
    static final TagKey<Block> OVERBURDEN = TagKey.create(Registries.BLOCK, GtoceumCore.id("overburden"));
    private static final boolean CLAIMS = ModList.get().isLoaded("openpartiesandclaims");
    final ServerLevel level;
    final UUID operator;
    final FakePlayer player;

    MineAccess(ServerLevel level, UUID operator) {
        this.level = level;
        this.operator = operator;
        this.player = FakePlayerFactory.get(level, new GameProfile(operator, "[MiningRig]"));
    }

    static boolean sameTeam(UUID operator, UUID owner) {
        if (operator == null || owner == null) return false;
        if (owner.equals(operator)) return true;
        var team = TeamResearch.team(operator);
        return team != null && team.equals(TeamResearch.team(owner));
    }

    boolean permitted(BlockPos pos) {
        return level.isInWorldBounds(pos) && level.mayInteract(player, pos) &&
                (!CLAIMS || Claims.allowed(level, pos, operator));
    }

    static boolean meteorite(ServerLevel level, BlockPos brazier, BlockPos target, UUID initiator) {
        if (initiator != null) return new MineAccess(level, initiator).permitted(target);
        // Redstone has no player identity. It cannot cross into somebody else's claim.
        return level.mayInteract(FakePlayerFactory.getMinecraft(level), target) &&
                (!CLAIMS || Claims.redstone(level, brazier, target));
    }

    private static final class Claims {
        static boolean redstone(ServerLevel level, BlockPos brazier, BlockPos target) {
            var claims = xaero.pac.common.server.api.OpenPACServerAPI.get(level.getServer()).getServerClaimsManager();
            var world = level.dimension().identifier();
            var end = claims.get(world, target);
            if (end == null) return true;
            var origin = claims.get(world, brazier);
            return origin != null && sameTeam(origin.getPlayerId(), end.getPlayerId());
        }

        static boolean allowed(ServerLevel level, BlockPos pos, UUID operator) {
            var claims = xaero.pac.common.server.api.OpenPACServerAPI.get(level.getServer()).getServerClaimsManager();
            var claim = claims.get(level.dimension().identifier(), pos);
            return claim == null || sameTeam(operator, claim.getPlayerId());
        }
    }

    /** Buildings, block entities and unknown decorative blocks require manual intervention. */
    static boolean terrain(BlockState state) {
        return state.is(Tags.Blocks.ORES) || state.is(OVERBURDEN) ||
                OreGenerationProvider.get().extraHost(state).isPresent() ||
                state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(BlockTags.BASE_STONE_NETHER) ||
                state.is(BlockTags.DIRT) || state.is(BlockTags.SAND) || state.is(BlockTags.NYLIUM) ||
                state.is(BlockTags.TERRACOTTA) || state.is(BlockTags.ICE) || state.is(BlockTags.SOUL_FIRE_BASE_BLOCKS) ||
                state.is(Tags.Blocks.STONES) || state.is(Tags.Blocks.GRAVELS) || state.is(Tags.Blocks.END_STONES) ||
                state.is(Tags.Blocks.SANDSTONE_BLOCKS);
    }

    boolean allowBreak(BlockPos pos, BlockState state) {
        if (!permitted(pos) || state.hasBlockEntity() || state.getDestroySpeed(level, pos) < 0) return false;
        var event = new BreakBlockEvent(level, pos, state, player);
        event.setNotifyClient(false);
        return !NeoForge.EVENT_BUS.post(event).isCanceled() && level.getBlockState(pos) == state;
    }
}
