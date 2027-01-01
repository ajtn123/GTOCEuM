// SPDX-License-Identifier: MIT
package dev.gtoceum.core.integration.magic;

import com.gregtechceu.gtceu.api.capability.IControllable;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.trait.MachineTrait;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableManaContainer;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.tags.TagKey;
import net.minecraft.world.phys.AABB;
import velrondevs.botania.api.BotaniaCapabilities;
import velrondevs.botania.api.mana.ManaPool;
import velrondevs.botania.registry.BotaniaBlocks;
import velrondevs.botania.common.lib.BotaniaTags;
import velrondevs.masterfulbotany.common.world.alfheim.Alfheim;
import velrondevs.masterfulbotany.common.world.alfheim.AlfheimPortalHandler;
import velrondevs.masterfulbotany.common.world.alfheim.AlfheimTeleporter;
import velrondevs.masterfulbotany.config.MasterfulConfig;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static com.gregtechceu.gtceu.utils.FormattingUtil.formatNumbers;

/**
 * Opens a gate to Alfheim when a machine stands where the Alfheim Portal block does in Botania's frame. It draws on
 * the machine's mana and on the pools under nearby Natura Pylons. Loaded only with Masterful Botany installed.
 */
public final class AlfheimGate extends MachineTrait {
    public static final int OPENING = 200_000, UPKEEP = 500;
    private static final int PYLON_RANGE = 5;

    public enum State {
        OFF, WRONG_WORLD, DISABLED, NO_FRAME, NO_MANA, OPEN;

        public Component text(long available) {
            return Component.translatable("gtoceum_core.alfheim.gate." + name().toLowerCase(Locale.ROOT),
                    formatNumbers(available), formatNumbers(OPENING));
        }
    }

    private final NotifiableManaContainer buffer;
    @SaveField private boolean open;
    private State state = State.NO_FRAME;
    private Direction.Axis plane;
    private List<BlockPos> pools = List.of();
    private boolean scanned;

    private AlfheimGate(NotifiableManaContainer buffer) { this.buffer = buffer; }

    public static void attach(MetaMachine machine, NotifiableManaContainer buffer) {
        machine.attachPersistentTrait("alfheimGate", new AlfheimGate(buffer));
    }

    public boolean isOpen() { return open; }
    public Component status() { return state.text(available(donors())); }

    @Override
    public void onMachineLoad() {
        if (!isRemote()) subscribeServerTick(null, this::tick);
    }

    private void tick() { tick(!scanned || getMachine().getOffsetTimer() % 20 == 0); }

    /** A scan looks for the frame and the pools again, and is the only time a closed gate tries to open. */
    void tick(boolean scan) {
        var level = (ServerLevel) getLevel();
        if (!open && !scan) return;
        // A gate at a chunk border waits for its whole frame instead of closing and paying to open again.
        var base = getBlockPos();
        // The 5x5 footprint spans at most two chunks on each axis.
        if (!level.isLoaded(base.offset(-2, 0, -2)) || !level.isLoaded(base.offset(-2, 0, 2)) ||
                !level.isLoaded(base.offset(2, 0, -2)) || !level.isLoaded(base.offset(2, 0, 2))) return;
        if (scan) {
            scanned = true;
            plane = framed(level, plane) ? plane : framed(level, Direction.Axis.X) ? Direction.Axis.X :
                    framed(level, Direction.Axis.Z) ? Direction.Axis.Z : null;
            pools = findPools(level);
        }
        state = closedBy(level);
        if (state == State.OPEN && !spend(open ? UPKEEP : OPENING)) state = State.NO_MANA;
        boolean now = state == State.OPEN;
        if (now != open) {
            open = now;
            markAsChanged();
        }
        if (!open) return;
        var area = area();
        if (level.getGameTime() % 2 == 0) {
            var center = area.getCenter();
            level.sendParticles(new DustParticleOptions(0x3CE65A, 1), center.x, center.y, center.z, 3,
                    area.getXsize() / 5, area.getYsize() / 5, area.getZsize() / 5, 0);
        }
        for (var player : level.getEntitiesOfClass(ServerPlayer.class, area, ServerPlayer::isAlive)) admit(level, player);
    }

    private State closedBy(ServerLevel level) {
        if (getMachine() instanceof IControllable control && !control.isWorkingEnabled()) return State.OFF;
        if (!level.dimension().equals(Level.OVERWORLD)) return State.WRONG_WORLD;
        if (!MasterfulConfig.enableAlfheim) return State.DISABLED;
        return plane == null ? State.NO_FRAME : State.OPEN;
    }

    /** Masterful Botany counts the ticks a player stands in any gate, and lets each pass once until they step out. */
    void admit(ServerLevel level, ServerPlayer player) {
        var refusal = AlfheimEntry.refusal(player);
        if (refusal != null) {
            if (level.getGameTime() % 20 == 0) player.sendOverlayMessage(refusal);
            return;
        }
        if (!AlfheimPortalHandler.shouldCheck(level) || !AlfheimPortalHandler.setInPortal(level, player)) return;
        var stood = player.position();
        float yaw = player.getYRot();
        if (!AlfheimTeleporter.teleportToAlfheim(player, getBlockPos())) {
            player.sendSystemMessage(Component.translatable("message.masterfulbotany.alfheim_not_loaded"));
        } else if (player.level().dimension().equals(Alfheim.DIMENSION)) {
            AlfheimEntry.remember(player, getBlockPos(), stood, yaw);
        }
    }

    private AABB area() {
        var base = new AABB(getBlockPos().above()).expandTowards(0, 2, 0);
        return plane == Direction.Axis.X ? base.inflate(1, 0, 0) : base.inflate(0, 0, 1);
    }

    /** Botania's portal frame, spanning the axis, with this machine in place of the portal block. */
    private boolean framed(ServerLevel level, Direction.Axis axis) {
        if (axis == null) return false;
        for (int side = -2; side <= 2; side++) {
            for (int y = 0; y <= 4; y++) {
                boolean edge = Math.abs(side) == 2, end = y == 0 || y == 4;
                if (side == 0 && y == 0 || edge && end) continue; // The machine, and the corners
                var pos = getBlockPos().relative(axis, side).above(y);
                var block = level.getBlockState(pos);
                if (edge || end) {
                    TagKey<Block> wood = side == 0 || y == 2 ? BotaniaTags.Blocks.LIVINGWOOD_LOGS_GLIMMERING
                            : BotaniaTags.Blocks.LIVINGWOOD_LOGS;
                    if (!block.is(wood)) return false;
                } else if (!block.isAir()) return false;
            }
        }
        return true;
    }

    private List<BlockPos> findPools(ServerLevel level) {
        var found = new ArrayList<BlockPos>();
        for (var pos : BlockPos.withinManhattan(getBlockPos(), PYLON_RANGE, PYLON_RANGE, PYLON_RANGE)) {
            if (level.isLoaded(pos) && level.getBlockState(pos).is(BotaniaBlocks.naturaPylon)) found.add(pos.below());
        }
        return found;
    }

    private List<ManaPool> donors() {
        var donors = new ArrayList<ManaPool>();
        for (var pos : pools) {
            if (getLevel().isLoaded(pos) && getLevel().getCapability(BotaniaCapabilities.MANA_RECEIVER, pos,
                    Direction.UP) instanceof ManaPool pool && pool.getCurrentMana() > 0) donors.add(pool);
        }
        return donors;
    }

    private long available(List<ManaPool> donors) {
        return buffer.getStored() + donors.stream().mapToLong(ManaPool::getCurrentMana).sum();
    }

    /** Takes the whole cost, the machine's own mana first, or nothing if its suppliers do not have it between them. */
    private boolean spend(long cost) {
        var donors = donors();
        if (available(donors) < cost) return false;
        long left = cost - buffer.extract(cost, false);
        for (var pool : donors) {
            if (left <= 0) break;
            int share = (int) Math.min(left, pool.getCurrentMana());
            pool.receiveMana(-share);
            left -= share;
        }
        return true;
    }
}
