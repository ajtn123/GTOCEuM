// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 66e57625.
// Source: src/main/java/com/gtocore/common/machine/multiblock/part/ThermalConductorHatchPartMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use a 25-slot machine inventory and reserve space for spent conductors before consumption.
package dev.gtoceum.core.common.machine.multiblock.part;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import dev.gtoceum.core.api.machine.part.ItemPartMachine;
import dev.gtoceum.core.common.data.GTOMaterials;

public final class ThermalConductorHatchPartMachine extends ItemPartMachine {
    public ThermalConductorHatchPartMachine(BlockEntityCreationInfo info) { super(info, 25, stack -> true); }

    public int consume(int space) {
        var inventory = getInventory().storage;
        int gained = 0;
        for (int slot = 0; slot < inventory.getSlots() && gained < space; slot++) {
            var input = inventory.getStackInSlot(slot);
            if (input.isEmpty()) continue;
            var entry = ChemicalHelper.getMaterialEntry(input.getItem());
            if (entry == null) continue;
            boolean cascade = entry.material() == GTOMaterials.CascadeMFPC.get();
            if (!cascade && entry.material() != GTOMaterials.BasicMFPC.get()) continue;
            var prefix = entry.tagPrefix();
            int value = prefix == TagPrefix.block.get() ? 1800 : prefix == TagPrefix.ingot.get() ? 200 :
                    prefix == TagPrefix.nugget.get() ? 22 : 0;
            if (value == 0) continue;
            if (cascade) value *= 3;
            var spent = ChemicalHelper.get(prefix, cascade ? GTOMaterials.InvalidationCascadeMFPC.get()
                    : GTOMaterials.InvalidationBasicMFPC.get());
            if (spent.isEmpty()) continue;
            int count = Math.min(input.getCount(), Math.ceilDiv(space - gained, value));
            for (int dest = 0; dest < inventory.getSlots(); dest++) {
                if (dest == slot) continue;
                var remainder = inventory.insertItem(dest, spent.copyWithCount(count), true);
                int accepted = count - remainder.getCount();
                if (accepted <= 0) continue;
                inventory.extractItem(slot, accepted, false);
                inventory.insertItem(dest, spent.copyWithCount(accepted), false);
                gained += accepted * value;
                break;
            }
        }
        return Math.min(gained, space);
    }
}
