// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/machine/noenergy/PerformanceMonitorMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use temporary GregTech and AE2 timing windows. Exclude other teams and never force-load chunks.
package dev.gtoceum.core.common.machine.noenergy;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import appeng.api.networking.GridHelper;
import appeng.me.service.TickManagerService;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.TickableSubscription;
import com.gregtechceu.gtceu.api.misc.MachineTickTimer;
import com.gregtechceu.gtceu.utils.ExtendedUseOnContext;
import dev.gtoceum.core.api.research.TeamResearch;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import static com.gregtechceu.gtceu.utils.FormattingUtil.formatNumbers;

/** Samples loaded machines within one chunk in each direction, or the ME grid on the rear face. */
public final class PerformanceMonitorMachine extends MetaMachine {
    private static final int WINDOW = 40;
    private record Sample(MetaMachine machine, MachineTickTimer timer) {}
    private final List<Sample> samples = new ArrayList<>();
    private TickableSubscription subscription;
    private TickManagerService grid;
    private long baseline;
    private long started;
    private UUID viewer;
    private int results;

    public PerformanceMonitorMachine(BlockEntityCreationInfo info) { super(info); }
    public boolean sampling() { return subscription != null; }
    public int results() { return results; }

    @Override public InteractionResult onUse(ExtendedUseOnContext context) {
        if (!context.getItemInHand().isEmpty()) return super.onUse(context);
        if (context.getPlayer() instanceof ServerPlayer player) start(player, player.isShiftKeyDown());
        return InteractionResult.SUCCESS;
    }

    private TickManagerService attachedGrid(ServerLevel level) {
        Direction front = getFrontFacing();
        var rear = getBlockPos().relative(front.getOpposite());
        if (!level.hasChunkAt(rear)) return null;
        var node = GridHelper.getExposedNode(level, rear, front);
        return node != null && node.getGrid().getTickManager() instanceof TickManagerService service ? service : null;
    }

    public void start(ServerPlayer player, boolean network) {
        if (!(getLevel() instanceof ServerLevel level) || player.level() != level) return;
        if (sampling()) {
            player.sendOverlayMessage(Component.translatable("gtoceum_core.monitor.busy"));
            return;
        }
        results = 0;
        started = level.getGameTime();
        viewer = player.getUUID();
        if (network) {
            grid = attachedGrid(level);
            if (grid == null) {
                player.sendOverlayMessage(Component.translatable("gtoceum_core.monitor.disconnected"));
                return;
            }
            baseline = grid.watchTickTime();
        } else {
            var team = TeamResearch.team(viewer);
            int x = getBlockPos().getX() >> 4;
            int z = getBlockPos().getZ() >> 4;
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                var chunk = level.getChunkSource().getChunkNow(x + dx, z + dz);
                if (chunk == null) continue;
                for (var entity : chunk.getBlockEntities().values()) {
                    if (!(entity instanceof MetaMachine machine) || machine == this || machine.isRemoved()) continue;
                    var owner = TeamResearch.team(machine.getOwnerUUID());
                    if (owner != null && !owner.equals(team)) continue;
                    samples.add(new Sample(machine, machine.watchTickTime()));
                }
            }
        }
        player.sendOverlayMessage(Component.translatable("gtoceum_core.monitor.busy"));
        subscription = subscribeServerTick(() -> finish(level));
    }

    private void finish(ServerLevel level) {
        long now = level.getGameTime();
        if (now - started < WINDOW) return;
        var player = level.getServer().getPlayerList().getPlayer(viewer);
        if (player != null && player.level() != level) player = null;
        if (grid != null) {
            if (grid != attachedGrid(level)) {
                if (player != null) player.sendSystemMessage(Component.translatable("gtoceum_core.monitor.disconnected"));
            } else {
                results = 1;
                double elapsed = (grid.watchTickTime() - baseline) / (double) (now - started);
                if (player != null) player.sendSystemMessage(Component.translatable("gtoceum_core.monitor.grid", micros(elapsed)));
            }
        } else {
            samples.removeIf(sample -> sample.machine.isRemoved());
            results = samples.size();
            if (player != null) {
                player.sendSystemMessage(Component.translatable("gtoceum_core.monitor.count", formatNumbers(results)));
                samples.sort(Comparator.comparingDouble((Sample s) -> s.timer.averageNanos(now)).reversed());
                for (var s : samples.subList(0, Math.min(results, 8))) {
                    player.sendSystemMessage(Component.translatable("gtoceum_core.monitor.entry",
                            Component.translatable(s.machine.getDefinition().getDescriptionId()),
                            s.machine.getBlockPos().toShortString(), micros(s.timer.averageNanos(now))));
                }
            }
        }
        reset();
    }

    private static String micros(double nanos) { return String.format(Locale.ROOT, "%.2f", nanos / 1000); }

    private void reset() {
        unsubscribe(subscription);
        subscription = null;
        samples.clear();
        grid = null;
        viewer = null;
    }

    @Override public void onUnload() {
        reset();
        super.onUnload();
    }
}
