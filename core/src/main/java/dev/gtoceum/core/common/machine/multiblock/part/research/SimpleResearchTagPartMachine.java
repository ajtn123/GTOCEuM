// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/part/research/SimpleResearchTagPartMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use a filtered item part and persist fractional points with their effective team.
package dev.gtoceum.core.common.machine.multiblock.part.research;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.MachineInstanceFactory;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import dev.gtoceum.core.api.machine.part.ItemPartMachine;
import dev.gtoceum.core.api.research.DataCrystal;
import dev.gtoceum.core.api.research.ResearchPoints;
import dev.gtoceum.core.api.research.ResearchTag;
import dev.gtoceum.core.api.research.TeamResearch;

import java.util.UUID;

/** Each holder accepts only its controller's team's samples and never relabels a filled crystal. */
public class SimpleResearchTagPartMachine extends ItemPartMachine {
    private final ResearchTag domain;
    private final int capacity;
    @SaveField
    private double buffered;
    @SaveField
    private UUID bufferTeam;

    protected SimpleResearchTagPartMachine(BlockEntityCreationInfo info, ResearchTag domain, int capacity) {
        super(info, 1, stack -> DataCrystal.capacity(stack) > 0);
        this.domain = domain;
        this.capacity = capacity;
    }

    public static MachineInstanceFactory<SimpleResearchTagPartMachine> create(ResearchTag domain, int capacity) {
        return info -> new SimpleResearchTagPartMachine(info, domain, capacity);
    }

    public static void collect(MultiblockControllerMachine controller, ResearchTag domain, double amount) {
        if (!controller.isFormed() || controller.isRemote()) return;
        for (var part : controller.getParts()) {
            if (part instanceof SimpleResearchTagPartMachine holder && holder.domain == domain) {
                holder.addData(controller, amount);
            }
        }
    }

    protected void addData(MultiblockControllerMachine controller, double amount) {
        if (amount < 0 || !Double.isFinite(amount)) return;
        var team = TeamResearch.team(getOwnerUUID());
        if (team == null || !team.equals(TeamResearch.team(controller.getOwnerUUID()))) return;
        if (!team.equals(bufferTeam)) {
            bufferTeam = team;
            buffered = 0;
        }
        double available = buffered + amount;
        var stack = getInventory().getStackInSlot(0);
        if (available >= 1 && !stack.isEmpty()) {
            var crystal = DataCrystal.read(stack);
            if (crystal == null) crystal = new DataCrystal(team, ResearchPoints.EMPTY);
            if (team.equals(crystal.team()) && crystal.fits(stack)) {
                long room = (DataCrystal.capacity(stack) - crystal.points().bytes()) / domain.bytes;
                long added = Math.min(room, (long) available);
                if (added > 0) {
                    var next = crystal.points().plus(ResearchPoints.of(domain, added));
                    getInventory().setStackInSlot(0, new DataCrystal(team, next).write(stack));
                    available -= added;
                }
            }
        }
        buffered = Math.min(capacity, available);
    }
}
