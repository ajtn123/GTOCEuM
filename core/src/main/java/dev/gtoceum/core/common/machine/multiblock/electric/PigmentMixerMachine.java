// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/machine/multiblock/electric/PigmentMixer.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Read the dye cells from the recorded structure positions. client.effect.MachineEffect draws them.
package dev.gtoceum.core.common.machine.multiblock.electric;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.sync_system.annotations.SyncToClient;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import dev.gtoceum.core.api.pattern.GTOPredicates;
import net.minecraft.core.BlockPos;

import java.util.HashSet;
import java.util.Set;

/** Five pools of dye are visible while the mixer works. */
public final class PigmentMixerMachine extends ElectricMultiblockMachine {

    @SyncToClient private Set<BlockPos> cyan = new HashSet<>();
    @SyncToClient private Set<BlockPos> magenta = new HashSet<>();
    @SyncToClient private Set<BlockPos> yellow = new HashSet<>();
    @SyncToClient private Set<BlockPos> black = new HashSet<>();
    @SyncToClient private Set<BlockPos> white = new HashSet<>();

    public PigmentMixerMachine(BlockEntityCreationInfo info) { super(info); }

    /** The offsets of a dye's cells from the controller. */
    public Set<BlockPos> cyan() { return cyan; }
    public Set<BlockPos> magenta() { return magenta; }
    public Set<BlockPos> yellow() { return yellow; }
    public Set<BlockPos> black() { return black; }
    public Set<BlockPos> white() { return white; }

    @Override public void formStructure(String name) {
        super.formStructure(name);
        cyan = cells(name, GTOPredicates.DataKeys.CYAN);
        magenta = cells(name, GTOPredicates.DataKeys.MAGENTA);
        yellow = cells(name, GTOPredicates.DataKeys.YELLOW);
        black = cells(name, GTOPredicates.DataKeys.BLACK);
        white = cells(name, GTOPredicates.DataKeys.WHITE);
        for (var field : new String[] { "cyan", "magenta", "yellow", "black", "white" })
            getSyncDataHolder().markClientSyncFieldDirty(field);
    }

    private Set<BlockPos> cells(String name, String key) {
        Set<BlockPos> offsets = new HashSet<>();
        for (var pos : GTOPredicates.recordedPositions(getPatternState(name), key))
            offsets.add(pos.subtract(getBlockPos()));
        return offsets;
    }
}
