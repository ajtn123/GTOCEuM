// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 66e57625.
// Source: src/main/java/com/gtocore/common/machine/multiblock/part/SpoolHatchPartMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Filter one native item slot by spool tier.
package dev.gtoceum.core.common.machine.multiblock.part;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import dev.gtoceum.core.api.machine.part.ItemPartMachine;
import dev.gtoceum.core.common.data.GTOItems;
import net.minecraft.world.item.ItemStack;

public final class SpoolHatchPartMachine extends ItemPartMachine {
    public SpoolHatchPartMachine(BlockEntityCreationInfo info) {
        super(info, 1, stack -> tier(stack) > 0);
    }

    public static int tier(ItemStack stack) {
        if (stack.is(GTOItems.SPOOLS_MICRO.get())) return 1;
        if (stack.is(GTOItems.SPOOLS_SMALL.get())) return 2;
        if (stack.is(GTOItems.SPOOLS_MEDIUM.get())) return 3;
        if (stack.is(GTOItems.SPOOLS_LARGE.get())) return 4;
        if (stack.is(GTOItems.SPOOLS_JUMBO.get())) return 5;
        return 0;
    }
}
