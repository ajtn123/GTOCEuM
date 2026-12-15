// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 66e57625.
// Source: src/main/java/com/gtocore/common/machine/multiblock/electric/SupercomputingCenterMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use GregTech's powered HPCA grid and cooling. Scale its optical allocations with consumed conductors.
package dev.gtoceum.core.common.machine.multiblock.electric;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.IOpticalComputationProvider;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.common.machine.multiblock.electric.research.HPCAMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.hpca.HPCAComponentPartMachine;
import dev.gtoceum.core.api.machine.multiblock.TierCasings;
import dev.gtoceum.core.common.machine.multiblock.part.ThermalConductorHatchPartMachine;
import java.util.Collection;

import static dev.gtoceum.core.common.data.GTORecipeDataKeys.*;

public final class SupercomputingCenterMachine extends HPCAMachine {
    private final TierCasings tiers = new TierCasings(COMPUTER_CASING_TIER, COMPUTER_HEAT_TIER, GLASS_TIER);
    private ThermalConductorHatchPartMachine conductor;
    private int grade;
    @SaveField private int boost = 10000;
    private int credit;

    public SupercomputingCenterMachine(BlockEntityCreationInfo info) { super(info); }

    @Override public void formStructure(String name) {
        super.formStructure(name);
        if (!isFormed() || isRemote()) return;
        tiers.read(getPatternState(name));
        grade = tiers.getTier(COMPUTER_CASING_TIER);
        int glass = switch (grade) {
            case 1 -> GTValues.IV;
            case 2 -> GTValues.UHV;
            case 3 -> GTValues.UIV;
            default -> Integer.MAX_VALUE;
        };
        if (tiers.getTier(COMPUTER_HEAT_TIER) != grade || tiers.getTier(GLASS_TIER) < glass) {
            invalidateStructure(name);
            return;
        }
        for (var part : getParts()) {
            if (part instanceof ThermalConductorHatchPartMachine hatch) conductor = hatch;
            if (!(part instanceof HPCAComponentPartMachine)) continue;
            String id = part.getDefinition().getId().getPath();
            int required = id.startsWith("nich_") ? 2 : id.startsWith("gwca_") ? 3 :
                    id.startsWith("hpca_") ? 1 : 0;
            if (required != grade) {
                invalidateStructure(name);
                return;
            }
        }
        boost = grade == 1 ? 10000 : Math.clamp(boost, 8000, limit());
    }

    @Override public void invalidateStructure(String name) {
        grade = credit = 0;
        conductor = null;
        super.invalidateStructure(name);
    }

    private int limit() { return grade == 3 ? 160000 : 40000; }

    @Override public void tick() {
        super.tick();
        credit = 0;
        if (grade < 2 || !isActive() || getOffsetTimer() % 10 != 0) return;
        int decay = (int) (Math.pow(boost - 4000, 2) / 500000 * 0.8 / Math.log((boost + 600000) / 10000.0));
        boost = Math.max(8000, boost - decay);
        if (conductor != null) boost += conductor.consume(limit() - boost);
        setChanged();
    }

    @Override public boolean canBridge(Collection<IOpticalComputationProvider> seen) {
        return super.canBridge(seen) || grade == 3;
    }

    @Override public int getMaxCWUt(Collection<IOpticalComputationProvider> seen) {
        return (int) Math.min(Integer.MAX_VALUE, (long) super.getMaxCWUt(seen) * boost / 10000);
    }

    @Override public int requestCWUt(int demand, boolean simulate, Collection<IOpticalComputationProvider> seen) {
        if (demand <= 0 || grade == 0 || !isActive() || !isWorkingEnabled()) return 0;
        long due = Math.max(0, demand * 10000L - credit);
        int units = (int) Math.min(Integer.MAX_VALUE, Math.ceilDiv(due, boost));
        int granted = units == 0 ? 0 : super.requestCWUt(units, simulate, seen);
        if (units == 0) seen.add(this);
        long available = credit + (long) granted * boost;
        int result = (int) Math.min(demand, available / 10000);
        if (!simulate) credit = (int) (available - result * 10000L);
        return result;
    }
}
