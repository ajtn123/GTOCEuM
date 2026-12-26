// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 66e57625.
// Source: src/main/java/com/gtocore/common/machine/multiblock/part/SpoolHatchPartMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Share the spool tiers between the native item slot filter and the drawing recipe viewer.
package dev.gtoceum.core.common.machine.multiblock.part;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import dev.gtoceum.core.api.machine.part.ItemPartMachine;
import dev.gtoceum.core.common.data.GTOItems;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;

public final class SpoolHatchPartMachine extends ItemPartMachine {
    public SpoolHatchPartMachine(BlockEntityCreationInfo info) {
        super(info, 1, stack -> tier(stack) > 0);
    }

    private static final ItemLike[] SPOOLS = { GTOItems.SPOOLS_MICRO, GTOItems.SPOOLS_SMALL, GTOItems.SPOOLS_MEDIUM,
            GTOItems.SPOOLS_LARGE, GTOItems.SPOOLS_JUMBO };

    public static ItemStack spool(int tier) {
        return tier > 0 && tier <= SPOOLS.length ? new ItemStack(SPOOLS[tier - 1]) : ItemStack.EMPTY;
    }

    public static int tier(ItemStack stack) {
        for (int i = 0; i < SPOOLS.length; i++) if (stack.is(SPOOLS[i].asItem())) return i + 1;
        return 0;
    }
}
