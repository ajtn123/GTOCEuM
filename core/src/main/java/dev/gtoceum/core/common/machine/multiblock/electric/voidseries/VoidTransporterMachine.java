// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/machine/multiblock/electric/voidseries/VoidTransporterMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Charge from Modern hatches and keep per-player return anchors without clearing terrain. Includes ForgeCommonEvent portal selection.
package dev.gtoceum.core.common.machine.multiblock.electric.voidseries;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.MachineInstanceFactory;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.utils.ExtendedUseOnContext;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import net.minecraft.core.BlockPos;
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

@EventBusSubscriber(modid = GtoceumCore.ID)
public final class VoidTransporterMachine extends ElectricMultiblockMachine {
    public static final ResourceKey<Level> VOID = ResourceKey.create(Registries.DIMENSION, GtoceumCore.id("void"));
    public static final ResourceKey<Level> FLAT = ResourceKey.create(Registries.DIMENSION, GtoceumCore.id("flat"));
    public static final int COST = 409600;
    private static final String RETURN = "gtoceum_transport_";
    private final int id;
    private final int threshold;
    @SaveField private long charge;

    public static MachineInstanceFactory<VoidTransporterMachine> create(int id, int eu) {
        return info -> new VoidTransporterMachine(info, id, eu);
    }

    private VoidTransporterMachine(BlockEntityCreationInfo info, int id, int threshold) {
        super(info);
        this.id = id;
        this.threshold = threshold;
    }

    @Override public void onLoad() {
        super.onLoad();
        if (!isRemote()) subscribeServerTick(this::chargeTick);
    }

    public long stored() { return charge; }

    public void chargeTick() {
        if (!isFormed() || !isWorkingEnabled() || charge >= COST) return;
        long voltage = getOverclockVoltage();
        if (voltage <= threshold) return;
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
        if (id != 2 || !context.getItemInHand().isEmpty()) return super.onUse(context);
        if (context.getPlayer() instanceof ServerPlayer player) travel(player, Level.NETHER);
        return InteractionResult.SUCCESS;
    }

    @SubscribeEvent
    public static void onPortal(PlayerInteractEvent.RightClickBlock event) {
        var player = event.getEntity();
        if (!player.getMainHandItem().isEmpty() || !player.getOffhandItem().isEmpty()) return;
        var level = event.getLevel();
        var pos = event.getPos();
        var state = level.getBlockState(pos);
        if (!state.is(Blocks.OBSIDIAN) && !state.is(Blocks.CRYING_OBSIDIAN)) return;
        boolean returning = level.dimension().identifier().toString().equals(
                player.getPersistentData().getStringOr(RETURN + "destination", "")) &&
                player.getPersistentData().getLongOr(RETURN + "anchor", Long.MIN_VALUE) == pos.asLong();
        if (returning) {
            if (player instanceof ServerPlayer serverPlayer) returnTrip(serverPlayer);
        } else if (MetaMachine.getMachine(level, pos.below()) instanceof VoidTransporterMachine machine && machine.id == 0) {
            if (player instanceof ServerPlayer serverPlayer) machine.travel(serverPlayer, state.is(Blocks.OBSIDIAN) ? VOID : FLAT);
        } else return;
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
        var at = player.getPersistentData();
        if (!player.level().dimension().identifier().toString().equals(at.getStringOr(RETURN + "destination", ""))) return;
        var anchor = BlockPos.of(at.getLongOr(RETURN + "anchor", Long.MIN_VALUE));
        if (player.blockPosition().distSqr(anchor) > 36) return;
        if (!player.level().getBlockState(anchor).is(player.level().dimension() == FLAT ? Blocks.CRYING_OBSIDIAN : Blocks.OBSIDIAN)) return;
        var tag = player.getPersistentData();
        var id = Identifier.tryParse(tag.getStringOr(RETURN + "source", ""));
        if (id == null) return;
        var target = player.level().getServer().getLevel(ResourceKey.create(Registries.DIMENSION, id));
        var feet = BlockPos.of(tag.getLongOr(RETURN + "feet", 0));
        if (target == null || !safe(target, feet) || !target.getBlockState(feet.below()).isSolidRender() ||
                !move(player, target, feet)) {
            player.sendOverlayMessage(Component.translatable("gtoceum_core.ae.no_landing"));
            return;
        }
        tag.remove(RETURN + "destination");
        tag.remove(RETURN + "anchor");
    }

    private static BlockPos landing(ServerLevel level, BlockPos column, net.minecraft.world.level.block.Block material) {
        if (!level.getWorldBorder().isWithinBounds(column)) return null;
        for (int offset = 0; offset <= 48; ++offset) {
            var feet = column.above(offset).immutable();
            if (safe(level, feet) && (level.isEmptyBlock(feet.below()) || level.getBlockState(feet.below()).is(material)))
                return feet;
        }
        return null;
    }

    public boolean travel(ServerPlayer player, ResourceKey<Level> dimension) {
        if (!isFormed() || player.level() != getLevel() || dimension == getLevel().dimension() ||
                (id == 2 ? dimension != Level.NETHER : dimension != VOID && dimension != FLAT)) return false;
        if (charge < COST) {
            player.sendOverlayMessage(Component.translatable("gtoceum_core.transport.charge", formatNumbers(charge),
                    formatNumbers(COST)));
            return false;
        }
        var target = player.level().getServer().getLevel(dimension);
        if (target == null) return false;
        var source = player.blockPosition();
        if (!safe(player.level(), source) || !player.level().getBlockState(source.below()).isSolidRender()) {
            player.sendOverlayMessage(Component.translatable("gtoceum_core.ae.no_landing"));
            return false;
        }
        var origin = getBlockPos();
        int scale = getLevel().dimension() == VOID || getLevel().dimension() == FLAT ? 1 : 10;
        var column = id == 2 ? new BlockPos(0, 63, 0) : new BlockPos(origin.getX() * scale, 64, origin.getZ() * scale);
        var material = dimension == FLAT ? Blocks.CRYING_OBSIDIAN : Blocks.OBSIDIAN;
        // Never excavate a landing room or replace blocks in an existing base.
        int radius = id == 2 ? 32 : 0;
        for (var candidate : BlockPos.spiralAround(column, radius, net.minecraft.core.Direction.EAST, net.minecraft.core.Direction.SOUTH)) {
            var feet = landing(target, candidate, material);
            if (feet == null) continue;
            var anchor = feet.below();
            if (!target.getBlockState(anchor).is(material) &&
                    !target.setBlockAndUpdate(anchor, material.defaultBlockState())) continue;
            if (!move(player, target, feet)) return false;
            var tag = player.getPersistentData();
            tag.putLong(RETURN + "feet", source.asLong());
            tag.putString(RETURN + "source", getLevel().dimension().identifier().toString());
            tag.putString(RETURN + "destination", dimension.identifier().toString());
            tag.putLong(RETURN + "anchor", anchor.asLong());
            charge -= COST;
            setChanged();
            return true;
        }
        player.sendOverlayMessage(Component.translatable("gtoceum_core.ae.no_landing"));
        return false;
    }
}
