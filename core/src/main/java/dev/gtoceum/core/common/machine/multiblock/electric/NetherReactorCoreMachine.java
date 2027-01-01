// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/machine/multiblock/electric/voidseries/VoidTransporterMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Only travel to the Nether. Charge from Modern hatches and keep per-player return anchors without clearing terrain.
package dev.gtoceum.core.common.machine.multiblock.electric;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.utils.ExtendedUseOnContext;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.Set;

import static com.gregtechceu.gtceu.utils.FormattingUtil.formatNumbers;

/** Charges for a trip to the Nether. The obsidian under the landing leads the same player back. */
@EventBusSubscriber(modid = GtoceumCore.ID)
public final class NetherReactorCoreMachine extends ElectricMultiblockMachine {
    public static final int COST = 409600;
    private static final String RETURN = "gtoceum_transport_";
    @SaveField private long charge;

    public NetherReactorCoreMachine(BlockEntityCreationInfo info) {
        super(info);
    }

    @Override public void onLoad() {
        super.onLoad();
        if (!isRemote()) subscribeServerTick(this::chargeTick);
    }

    public long stored() { return charge; }

    public void chargeTick() {
        if (!isFormed() || !isWorkingEnabled() || charge >= COST) return;
        long voltage = getOverclockVoltage();
        if (voltage <= GTValues.VA[GTValues.EV]) return;
        long accepted = getEnergyContainer().removeEnergy(Math.min(voltage, COST - charge));
        if (accepted > 0) {
            charge += accepted;
            setChanged();
        }
    }

    @Override public void invalidateStructure(String name) {
        super.invalidateStructure(name);
        charge = 0;
    }

    @Override public InteractionResult onUse(ExtendedUseOnContext context) {
        if (!context.getItemInHand().isEmpty()) return super.onUse(context);
        if (context.getPlayer() instanceof ServerPlayer player) travel(player);
        return InteractionResult.SUCCESS;
    }

    @SubscribeEvent
    public static void onAnchor(PlayerInteractEvent.RightClickBlock event) {
        var player = event.getEntity();
        if (!player.getMainHandItem().isEmpty() || !player.getOffhandItem().isEmpty()) return;
        var level = event.getLevel();
        var pos = event.getPos();
        if (level.dimension() != Level.NETHER || !level.getBlockState(pos).is(Blocks.OBSIDIAN) ||
                player.getPersistentData().getLongOr(RETURN + "anchor", Long.MIN_VALUE) != pos.asLong()) return;
        if (player instanceof ServerPlayer serverPlayer) returnTrip(serverPlayer);
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }

    private static boolean move(ServerPlayer player, ServerLevel target, BlockPos feet) {
        return player.teleportTo(target, feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5,
                Set.of(), player.getYRot(), player.getXRot(), true);
    }

    private static boolean safe(ServerLevel level, BlockPos feet) {
        return level.getWorldBorder().isWithinBounds(feet) && !level.isOutsideBuildHeight(feet.above()) &&
                !level.isOutsideBuildHeight(feet.below()) && level.isEmptyBlock(feet) && level.isEmptyBlock(feet.above());
    }

    public static void returnTrip(ServerPlayer player) {
        var tag = player.getPersistentData();
        var anchor = BlockPos.of(tag.getLongOr(RETURN + "anchor", Long.MIN_VALUE));
        if (player.level().dimension() != Level.NETHER || player.blockPosition().distSqr(anchor) > 36 ||
                !player.level().getBlockState(anchor).is(Blocks.OBSIDIAN)) return;
        var id = Identifier.tryParse(tag.getStringOr(RETURN + "source", ""));
        if (id == null) return;
        var target = player.level().getServer().getLevel(ResourceKey.create(Registries.DIMENSION, id));
        var feet = BlockPos.of(tag.getLongOr(RETURN + "feet", 0));
        if (target == null || !safe(target, feet) || !target.getBlockState(feet.below()).isSolidRender() ||
                !move(player, target, feet)) {
            player.sendOverlayMessage(Component.translatable("gtoceum_core.ae.no_landing"));
            return;
        }
        tag.remove(RETURN + "anchor");
    }

    private static BlockPos landing(ServerLevel level, BlockPos column) {
        if (!level.getWorldBorder().isWithinBounds(column)) return null;
        for (int offset = 0; offset <= 48; ++offset) {
            var feet = column.above(offset).immutable();
            if (safe(level, feet) && (level.isEmptyBlock(feet.below()) || level.getBlockState(feet.below()).is(Blocks.OBSIDIAN)))
                return feet;
        }
        return null;
    }

    public boolean travel(ServerPlayer player) {
        if (!isFormed() || player.level() != getLevel() || getLevel().dimension() == Level.NETHER) return false;
        if (charge < COST) {
            player.sendOverlayMessage(Component.translatable("gtoceum_core.transport.charge", formatNumbers(charge),
                    formatNumbers(COST)));
            return false;
        }
        var target = player.level().getServer().getLevel(Level.NETHER);
        if (target == null) return false;
        var source = player.blockPosition();
        if (!safe(player.level(), source) || !player.level().getBlockState(source.below()).isSolidRender()) {
            player.sendOverlayMessage(Component.translatable("gtoceum_core.ae.no_landing"));
            return false;
        }
        // Never excavate a landing room or replace blocks in an existing base.
        for (var column : BlockPos.spiralAround(new BlockPos(0, 63, 0), 32, Direction.EAST, Direction.SOUTH)) {
            var feet = landing(target, column);
            if (feet == null) continue;
            var anchor = feet.below();
            if (!target.getBlockState(anchor).is(Blocks.OBSIDIAN) &&
                    !target.setBlockAndUpdate(anchor, Blocks.OBSIDIAN.defaultBlockState())) continue;
            if (!move(player, target, feet)) return false;
            var tag = player.getPersistentData();
            tag.putLong(RETURN + "feet", source.asLong());
            tag.putString(RETURN + "source", getLevel().dimension().identifier().toString());
            tag.putLong(RETURN + "anchor", anchor.asLong());
            charge -= COST;
            setChanged();
            return true;
        }
        player.sendOverlayMessage(Component.translatable("gtoceum_core.ae.no_landing"));
        return false;
    }
}
