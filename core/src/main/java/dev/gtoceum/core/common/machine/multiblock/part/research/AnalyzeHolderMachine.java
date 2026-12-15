// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 66e57625.
// Source: src/main/java/com/gtocore/common/machine/multiblock/part/research/AnalyzeHolderMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use GregTech inventory slots with distinct catalyst, blank and recorded crystal roles.
package dev.gtoceum.core.common.machine.multiblock.part.research;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableItemStackHandler;
import com.gregtechceu.gtceu.api.transfer.item.CustomItemStackHandler;
import dev.gtoceum.core.api.machine.part.ItemPartMachine;
import dev.gtoceum.core.api.research.DataCrystal;
import net.minecraft.world.item.ItemStack;

public class AnalyzeHolderMachine extends ItemPartMachine {
    public AnalyzeHolderMachine(BlockEntityCreationInfo info) { this(info, 1, 1); }

    protected AnalyzeHolderMachine(BlockEntityCreationInfo info, int catalysts, int samples) {
        super(info, new NotifiableItemStackHandler(catalysts + 1 + samples, IO.IN, IO.BOTH,
                size -> new CustomItemStackHandler(size) {
                    @Override public boolean isItemValid(int slot, ItemStack stack) {
                        if (slot < 0 || slot >= size) return false;
                        if (stack.isEmpty()) return true;
                        if (slot < catalysts) return DataCrystal.capacity(stack) == 0;
                        if (DataCrystal.capacity(stack) == 0) return false;
                        var data = DataCrystal.read(stack);
                        return slot == catalysts ? data == null :
                                data != null && data.fits(stack) && !data.points().values().isEmpty();
                    }
                }));
    }
}
