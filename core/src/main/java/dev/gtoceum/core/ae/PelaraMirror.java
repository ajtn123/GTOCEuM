// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;

import dev.gtoceum.core.GtoceumCore;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** The Pelara Mirror dimension, a copy of Pelara's land, and the issued cell that leads there and back. */
public final class PelaraMirror {
    public static final ResourceKey<Level> DIMENSION = ResourceKey.create(Registries.DIMENSION, GtoceumCore.id("pelara_mirror"));
    /** Where the player stood on Pelara when they went in. */
    private static final String ENTRY = "gtoceum_core:mirror_entry";

    private PelaraMirror() {}

    /** The other side of the Mirror, or null in every other world. */
    private static @Nullable ResourceKey<Level> otherSide(Level level) {
        return level.dimension() == Level.OVERWORLD ? DIMENSION : level.dimension() == DIMENSION ? Level.OVERWORLD : null;
    }

    /** The way back: where the player stood when they went in. Empty on the way in, or if they came without a cell. */
    private static Optional<Vec3> entry(ServerPlayer player) {
        return player.level().dimension() == DIMENSION ? player.getPersistentData().read(ENTRY, Vec3.CODEC) : Optional.empty();
    }

    /**
     * Takes the player into the Mirror, to the surface at the same X and Z, or back to where they went in. If someone
     * has built there or dug the floor away, they arrive on the surface above. Never changes a block on either side.
     */
    static boolean travel(ServerPlayer player) {
        var other = otherSide(player.level());
        var target = other == null ? null : player.level().getServer().getLevel(other);
        if (target == null) return false;
        var stood = player.position();
        var entry = entry(player);
        var spot = entry.filter(saved -> safe(target, player, saved)).orElseGet(() -> surface(target, entry.orElse(stood)));
        if (!safe(target, player, spot)) {
            player.sendOverlayMessage(Component.translatable("gtoceum_core.ae.mirror_cell.no_landing"));
            return false;
        }
        if (!player.teleportTo(target, spot.x, spot.y, spot.z, Set.of(), player.getYRot(), player.getXRot(), true)) return false;
        player.resetFallDistance();
        if (other == DIMENSION) player.getPersistentData().store(ENTRY, Vec3.CODEC, stood);
        else player.getPersistentData().remove(ENTRY);
        target.playSound(null, player.blockPosition(), SoundEvents.PLAYER_TELEPORT, SoundSource.PLAYERS, 1, 1);
        return true;
    }

    /** On top of the column. Leaves and water count as surface, grass does not. */
    private static Vec3 surface(ServerLevel level, Vec3 spot) {
        var pos = BlockPos.containing(spot);
        level.getChunk(pos); // An unloaded column has no height.
        return Vec3.atBottomCenterOf(level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, pos));
    }

    /** Room to stand inside the border, and ground or water at most three blocks below. */
    private static boolean safe(ServerLevel level, ServerPlayer player, Vec3 spot) {
        var body = player.getDimensions(Pose.STANDING).makeBoundingBox(spot);
        // Looking for lava loads the chunks. The collision check takes an unloaded one for empty.
        if (!level.getWorldBorder().isWithinBounds(BlockPos.containing(spot)) || lava(level, body)
                || !level.noBlockCollision(player, body)) return false;
        for (int drop = 1; drop <= 3; drop++) {
            var below = body.move(0, -drop, 0);
            if (level.containsAnyLiquid(below) || !level.noBlockCollision(player, below)) return !lava(level, below);
        }
        return false;
    }

    private static boolean lava(ServerLevel level, AABB space) {
        return level.getBlockStates(space).anyMatch(state -> state.getFluidState().is(FluidTags.LAVA));
    }

    /** Standard issue equipment, one per player. Hold it for three seconds to change sides. */
    public static final class Cell extends Item {
        static final int TICKS = 60;

        Cell(Properties properties) {
            super(properties);
        }

        @Override public int getUseDuration(ItemStack stack, LivingEntity user) { return TICKS; }

        @Override public ItemUseAnimation getUseAnimation(ItemStack stack) { return ItemUseAnimation.BOW; }

        @Override public InteractionResult use(Level level, Player player, InteractionHand hand) {
            var other = otherSide(level);
            if (other == null) {
                if (!level.isClientSide()) {
                    player.sendOverlayMessage(Component.translatable("gtoceum_core.ae.mirror_cell.elsewhere"));
                }
                return InteractionResult.FAIL;
            }
            if (player instanceof ServerPlayer traveler) {
                // Load or generate the land on the other side while the player holds the button, as portals do.
                var target = traveler.level().getServer().getLevel(other);
                if (target != null) target.getChunkSource().addTicketWithRadius(TicketType.PORTAL,
                        ChunkPos.containing(BlockPos.containing(entry(traveler).orElse(traveler.position()))), 3);
                level.playSound(null, player.blockPosition(), SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.PLAYERS, 0.6F, 1.4F);
            }
            return ItemUtils.startUsingInstantly(level, player, hand);
        }

        @Override public void onUseTick(Level level, LivingEntity user, ItemStack stack, int remaining) {
            if (!level.isClientSide()) return;
            // Two sparks circle the player and close in.
            double radius = 0.5 + 1.5 * remaining / TICKS, height = user.getBbHeight() * (TICKS - remaining) / TICKS;
            for (int i = 0; i < 2; i++) {
                double angle = remaining * 0.35 + i * Math.PI;
                level.addParticle(ParticleTypes.REVERSE_PORTAL, user.getX() + radius * Math.cos(angle), user.getY() + height,
                        user.getZ() + radius * Math.sin(angle), 0, 0.01, 0);
            }
        }

        @Override public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
            if (user instanceof ServerPlayer player) travel(player);
            return stack;
        }

        @Override public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                              Consumer<Component> lines, TooltipFlag flags) {
            lines.accept(Component.translatable("gtoceum_core.ae.mirror_cell.use"));
            lines.accept(Component.translatable("gtoceum_core.ae.mirror_cell.contents")
                    .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
            super.appendHoverText(stack, context, display, lines, flags);
        }
    }
}
