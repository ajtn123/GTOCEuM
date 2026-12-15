// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.machine.multiblock.part;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.common.machine.multiblock.part.ItemBusPartMachine;
import dev.gtoceum.core.common.data.GTOItems;
import net.minecraft.world.item.ItemStack;

/** A tiered drone inventory with the same transfer rules as an import bus. */
public final class DroneHatchPartMachine extends ItemBusPartMachine {
    public DroneHatchPartMachine(BlockEntityCreationInfo info, int tier) { super(info, tier, IO.IN); }

    @Override protected boolean matchesFilter(ItemStack stack) {
        return super.matchesFilter(stack) && (stack.is(GTOItems.HV_DRONE.get()) || stack.is(GTOItems.EV_DRONE.get()) ||
                stack.is(GTOItems.IV_DRONE.get()) || stack.is(GTOItems.SPACE_DRONE_MK1.get()) ||
                stack.is(GTOItems.SPACE_DRONE_MK2.get()) || stack.is(GTOItems.SPACE_DRONE_MK3.get()) ||
                stack.is(GTOItems.SPACE_DRONE_MK4.get()) || stack.is(GTOItems.SPACE_DRONE_MK5.get()) ||
                stack.is(GTOItems.SPACE_DRONE_MK6.get()) || stack.is(GTOItems.DRONE_ULTIMATE_BATTERY.get()));
    }
}
