// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.machine.mana;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableManaContainer;
import dev.gtoceum.core.api.machine.multiblock.NoEnergyMultiblockMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Fills the mana inputs of nearby machines from its own hatches: the nearest mana hatches and stations in range, up to
 * a number of them. GTOCore uses GTOLib's distributor, which is not available, so this is written from its tooltips.
 */
public final class ManaDistributorMachine extends NoEnergyMultiblockMachine {
    private static final int SCAN_INTERVAL = 200;
    private static final int TRANSFER_INTERVAL = 20;

    private final int machines;
    private final int range;
    private List<BlockPos> targets = List.of();
    private long nextScan;

    public ManaDistributorMachine(BlockEntityCreationInfo info, int machines, int range) {
        super(info);
        this.machines = machines;
        this.range = range;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (!isRemote()) subscribeServerTick(() -> {
            if (getOffsetTimer() % TRANSFER_INTERVAL == 0) distribute();
        });
    }

    @Override
    public void formStructure(String name) {
        super.formStructure(name);
        nextScan = 0;
    }

    private void distribute() {
        if (!isFormed() || !getRecipeLogic().isWorkingEnabled() || !(getLevel() instanceof ServerLevel level)) return;
        var sources = ManaHatches.inputs(this);
        if (level.getGameTime() >= nextScan) {
            nextScan = level.getGameTime() + SCAN_INTERVAL;
            targets = scan(level);
        }
        long available = ManaHatches.stored(sources);
        for (var pos : targets) {
            if (available <= 0) return;
            if (!level.hasChunkAt(pos)) continue;
            var target = acceptor(MetaMachine.getMachine(level, pos));
            if (target == null) continue;
            long moved = target.insert(available, true);
            if (moved > 0 && ManaHatches.drain(sources, moved)) available -= target.insert(moved, false);
        }
    }

    /** Looks only at loaded chunks, and leaves the chunks around it as they are. */
    private List<BlockPos> scan(ServerLevel level) {
        var center = getBlockPos();
        var found = new ArrayList<BlockPos>();
        for (int x = (center.getX() - range) >> 4; x <= (center.getX() + range) >> 4; x++) {
            for (int z = (center.getZ() - range) >> 4; z <= (center.getZ() + range) >> 4; z++) {
                var chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) continue;
                for (var entity : chunk.getBlockEntities().values()) {
                    if (entity instanceof MetaMachine machine && machine.getBlockPos().closerThan(center, range) &&
                            acceptor(machine) != null) {
                        found.add(machine.getBlockPos());
                    }
                }
            }
        }
        found.sort(Comparator.comparingDouble(pos -> pos.distSqr(center)));
        return List.copyOf(found.subList(0, Math.min(machines, found.size())));
    }

    /** The mana input of a machine a distributor serves. Distributors do not serve each other. */
    private static NotifiableManaContainer acceptor(MetaMachine machine) {
        if (machine instanceof ManaHatchPartMachine hatch) {
            if (hatch.getControllers().stream().anyMatch(ManaDistributorMachine.class::isInstance)) return null;
        } else if (!(machine instanceof ManaStationMachine)) {
            return null;
        }
        return machine.getTraits(NotifiableManaContainer.class).stream()
                .filter(mana -> mana.getHandlerIO() == IO.IN).findFirst().orElse(null);
    }

    List<BlockPos> targets() {
        return targets;
    }
}
