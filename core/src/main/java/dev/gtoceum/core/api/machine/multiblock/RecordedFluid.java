// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.machine.multiblock;

import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.common.machine.trait.multiblock.MultiblockFluidRendererTrait;
import dev.gtoceum.core.api.pattern.GTOPredicates;
import net.minecraft.core.BlockPos;

import java.util.HashSet;
import java.util.Set;

/**
 * Shows a machine's recipe fluid in the structure cells marked with
 * {@link GTOPredicates#recordPosition}. The server knows the cells from its structure check and sends them.
 */
public final class RecordedFluid extends MultiblockFluidRendererTrait {

    private final Set<BlockPos> cells;

    /** Gives a machine the trait. Only traits with a name reach the client. */
    public static RecordedFluid attach(MetaMachine machine, String key) {
        var fluid = new RecordedFluid(key, new HashSet<>());
        machine.attachPersistentTrait("recorded_fluid", fluid);
        return fluid;
    }

    private RecordedFluid(String key, Set<BlockPos> cells) {
        super(() -> new HashSet<>(cells));
        this.key = key;
        this.cells = cells;
    }

    private final String key;

    /** Call when the structure forms, on the server. */
    public void record(String structure) {
        var machine = getMachine();
        cells.clear();
        for (var pos : GTOPredicates.recordedPositions(machine.getPatternState(structure), key)) {
            cells.add(pos.subtract(machine.getBlockPos()));
        }
        // The first read of a formed structure sends them.
        getFluidOffsets();
    }
}
