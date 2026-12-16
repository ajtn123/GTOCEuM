// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/machine/noenergy/TravelAnchorMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Replace the global anchor HUD with saved same-dimension data stick links, loaded destinations and team checks.
package dev.gtoceum.core.common.machine.noenergy;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.utils.ExtendedUseOnContext;
import dev.gtoceum.core.api.research.TeamResearch;
import dev.gtoceum.core.common.data.GTOItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

import java.util.Set;

public final class TravelAnchorMachine extends MetaMachine {
    private static final String TARGET = "gtoceum_anchor";
    private static final String WORLD = "gtoceum_anchor_dimension";
    @SaveField private long target;
    @SaveField private boolean linked;

    public TravelAnchorMachine(BlockEntityCreationInfo info) { super(info); }

    private boolean accessible(ServerPlayer player) {
        var owner = TeamResearch.team(getOwnerUUID());
        return owner != null && owner.equals(TeamResearch.team(player.getUUID())) && player.level() == getLevel()
                && player.level().mayInteract(player, getBlockPos());
    }

    public static boolean save(ServerPlayer player, ItemStack stack, TravelAnchorMachine anchor) {
        if (!anchor.accessible(player) || stack.getCount() != 1) return false;
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            tag.putString(WORLD, player.level().dimension().identifier().toString());
            tag.putLong(TARGET, anchor.getBlockPos().asLong());
        });
        return true;
    }

    public static BlockPos read(ServerPlayer player, ItemStack stack) {
        var data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if (!data.contains(TARGET) || !player.level().dimension().identifier().toString().equals(
                data.getStringOr(WORLD, ""))) return null;
        return BlockPos.of(data.getLongOr(TARGET, 0L));
    }

    private static boolean valid(ServerPlayer player, BlockPos origin, BlockPos target, int radius) {
        var level = player.level();
        return target != null && !origin.equals(target) && origin.distSqr(target) <= radius * radius
                && level.hasChunkAt(target) && MetaMachine.getMachine(level, target) instanceof TravelAnchorMachine dest
                && dest.accessible(player);
    }

    public boolean link(ServerPlayer player, BlockPos pos) {
        if (!accessible(player) || !valid(player, getBlockPos(), pos, 96)) return false;
        target = pos.asLong();
        linked = true;
        setChanged();
        return true;
    }

    public static boolean land(ServerPlayer player, BlockPos feet) {
        var level = player.level();
        if (player.isPassenger() || !player.isAlive() || !level.hasChunkAt(feet)
                || !level.isInWorldBounds(feet.above()) || !level.getWorldBorder().isWithinBounds(feet)
                || !level.mayInteract(player, feet) || !level.isEmptyBlock(feet) || !level.isEmptyBlock(feet.above())
                || !level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), net.minecraft.core.Direction.UP)) return false;
        if (!player.teleportTo(level, feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5, Set.of(),
                player.getYRot(), player.getXRot(), true)) return false;
        player.resetFallDistance();
        return true;
    }

    public static boolean staffTrip(ServerPlayer player, ItemStack staff) {
        var target = read(player, staff);
        return valid(player, player.blockPosition(), target, 192) && land(player, target.above());
    }

    public boolean travel(ServerPlayer player) {
        if (!accessible(player) || getBlockPos().distSqr(player.blockPosition()) > 36) return false;
        var pos = BlockPos.of(target);
        return linked && valid(player, getBlockPos(), pos, 96) && land(player, pos.above());
    }

    @Override public InteractionResult onUseWithItem(ExtendedUseOnContext context) {
        var stack = context.getItemInHand();
        boolean stick = stack.is(GTItems.TOOL_DATA_STICK.asItem());
        boolean record = context.getPlayer().isShiftKeyDown();
        if (!stick && !(record && stack.is(GTOItems.TRAVEL_STAFF.asItem()))) return super.onUseWithItem(context);
        if (context.getPlayer() instanceof ServerPlayer player) {
            boolean ok = record ? save(player, stack, this) : link(player, read(player, stack));
            player.sendOverlayMessage(Component.translatable("gtoceum_core.anchor." +
                    (ok ? record ? "recorded" : "linked" : "failed")));
        }
        return InteractionResult.SUCCESS;
    }

    @Override public InteractionResult onUse(ExtendedUseOnContext context) {
        if (!context.getItemInHand().isEmpty()) return super.onUse(context);
        if (context.getPlayer() instanceof ServerPlayer player) {
            if (player.isShiftKeyDown() && accessible(player)) {
                linked = false;
                setChanged();
                player.sendOverlayMessage(Component.translatable("gtoceum_core.anchor.cleared"));
            } else if (!travel(player)) player.sendOverlayMessage(Component.translatable("gtoceum_core.anchor.failed"));
        }
        return InteractionResult.SUCCESS;
    }
}
