// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/part/research/computer/ComputationalDataHolderMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: GregTech HPCA component trait and item part. Sample active capacity without the legacy cached load bonus.
package dev.gtoceum.core.common.machine.multiblock.part.research.computer;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.common.machine.multiblock.electric.research.HPCAMachine;
import com.gregtechceu.gtceu.common.machine.trait.hpca.HPCAComponentTrait;
import dev.gtoceum.core.api.machine.part.ItemPartMachine;
import dev.gtoceum.core.api.research.DataCrystal;
import dev.gtoceum.core.api.research.ResearchPoints;
import dev.gtoceum.core.api.research.ResearchTag;
import dev.gtoceum.core.api.research.TeamResearch;

public final class ComputationalDataHolderMachine extends ItemPartMachine {
    private static final int UPKEEP = 2 * GTValues.VA[GTValues.EV];
    @SaveField
    private final HPCAComponentTrait component = attachTrait(new HPCAComponentTrait(UPKEEP, UPKEEP, true, false));
    @SaveField
    private int buffered;

    public ComputationalDataHolderMachine(BlockEntityCreationInfo info) {
        super(info, 1, stack -> DataCrystal.capacity(stack) > 0);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (!isRemote()) subscribeServerTick(this::sample);
    }

    private void sample() {
        if (getOffsetTimer() % 100 != 0 || component.isDamaged() || !isFormed()) return;
        for (var controller : getControllers()) {
            if (!(controller instanceof HPCAMachine array)) continue;
            var team = TeamResearch.team(getOwnerUUID());
            if (team == null || !team.equals(TeamResearch.team(array.getOwnerUUID()))) return;
            int available = buffered + (int) Math.sqrt(array.getMaxCWUt());
            var stack = getInventory().getStackInSlot(0);
            var crystal = DataCrystal.read(stack);
            if (crystal == null) crystal = new DataCrystal(team, ResearchPoints.EMPTY);
            if (available > 0 && team.equals(crystal.team()) && crystal.fits(stack)) {
                long room = (DataCrystal.capacity(stack) - crystal.points().bytes()) / ResearchTag.COMPUTATION.bytes;
                int added = (int) Math.min(room, available);
                if (added > 0) {
                    var next = crystal.points().plus(ResearchPoints.of(ResearchTag.COMPUTATION, added));
                    getInventory().setStackInSlot(0, new DataCrystal(team, next).write(stack));
                    available -= added;
                }
            }
            buffered = Math.min(1024, available);
            return;
        }
    }
}
