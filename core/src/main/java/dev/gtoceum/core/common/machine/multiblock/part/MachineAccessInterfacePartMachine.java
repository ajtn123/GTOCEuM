// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 66e57625.
// Source: src/main/java/com/gtocore/common/machine/multiblock/part/MachineAccessInterfacePartMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Forward installation and removal to the processing array's single persisted stack.
package dev.gtoceum.core.common.machine.multiblock.part;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.part.TieredPartMachine;
import com.gregtechceu.gtceu.common.machine.trait.ItemHandlerProxyTrait;
import com.gregtechceu.gtceu.utils.ExtendedUseOnContext;
import dev.gtoceum.core.common.machine.multiblock.electric.processing.ProcessingArrayMachine;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

public final class MachineAccessInterfacePartMachine extends TieredPartMachine {
    public MachineAccessInterfacePartMachine(BlockEntityCreationInfo info) {
        super(info, GTValues.IV);
        attachTrait(new MachineSlot());
    }

    @Override public boolean canShared(MultiblockControllerMachine controller, String name) { return false; }

    private @Nullable ProcessingArrayMachine array() {
        for (var controller : getControllers())
            if (controller instanceof ProcessingArrayMachine array && array.isFormed()) return array;
        return null;
    }

    // Pipes can retain the capability after a repair. Always resolve the current controller.
    private final class MachineSlot extends ItemHandlerProxyTrait {
        MachineSlot() { super(IO.BOTH); }

        @Override public int getSlots() { return 1; }

        @Override public int getSlotLimit(int slot) {
            var owner = array();
            return slot == 0 && owner != null ? owner.machineLimit() : 0;
        }

        @Override public ItemStack getStackInSlot(int slot) {
            var owner = array();
            return slot == 0 && owner != null ? owner.machines() : ItemStack.EMPTY;
        }

        @Override public boolean isItemValid(int slot, ItemStack stack) {
            var owner = array();
            return slot == 0 && owner != null && owner.accepts(stack.copyWithCount(1));
        }

        @Override public void setStackInSlot(int slot, ItemStack stack) {
            var owner = array();
            if (slot == 0 && owner != null) owner.setMachines(stack);
        }

        @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            var owner = array();
            if (owner == null || !owner.canChangeMachines() || stack.isEmpty() || !isItemValid(slot, stack)) return stack;
            var old = owner.machines();
            if (!old.isEmpty() && !ItemStack.isSameItemSameComponents(old, stack)) return stack;
            int space = Math.min(owner.machineLimit(), stack.getMaxStackSize()) - old.getCount();
            if (space <= 0) return stack;
            int count = Math.min(stack.getCount(), space);
            if (!simulate) owner.setMachines(stack.copyWithCount(old.getCount() + count));
            return stack.copyWithCount(stack.getCount() - count);
        }

        @Override public ItemStack extractItem(int slot, int amount, boolean simulate) {
            var owner = array();
            if (slot != 0 || amount <= 0 || owner == null || !owner.canChangeMachines()) return ItemStack.EMPTY;
            var old = owner.machines();
            var result = old.split(amount);
            if (!simulate && !result.isEmpty()) owner.setMachines(old);
            return result;
        }

        @Override public boolean isEmpty() { return getStackInSlot(0).isEmpty(); }

        @Override public ItemStack insertItemInternal(int slot, ItemStack stack, boolean simulate) {
            return insertItem(slot, stack, simulate);
        }

        @Override public ItemStack extractItemInternal(int slot, int amount, boolean simulate) {
            return extractItem(slot, amount, simulate);
        }
    }

    @Override public InteractionResult onUse(ExtendedUseOnContext context) {
        var array = array();
        if (array != null) {
            var result = array.exchange(context);
            if (result != InteractionResult.PASS) return result;
        }
        return super.onUse(context);
    }
}
