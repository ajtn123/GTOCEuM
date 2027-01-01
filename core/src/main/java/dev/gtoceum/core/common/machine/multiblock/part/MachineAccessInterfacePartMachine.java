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
import com.gregtechceu.gtceu.api.machine.trait.ICapabilityTrait;
import com.gregtechceu.gtceu.api.machine.trait.MachineTrait;
import com.gregtechceu.gtceu.api.transfer.item.ItemInventory;
import com.gregtechceu.gtceu.utils.ExtendedUseOnContext;
import dev.gtoceum.core.common.machine.multiblock.electric.processing.ProcessingArrayMachine;
import net.minecraft.world.InteractionResult;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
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
    private final class MachineSlot extends MachineTrait implements ItemInventory, ICapabilityTrait {
        @Override public IO getCapabilityIO() { return IO.BOTH; }
        @Override public int size() { return 1; }

        @Override public ItemResource getResource(int slot) {
            var owner = array();
            return slot == 0 && owner != null ? ItemResource.of(owner.machines()) : ItemResource.EMPTY;
        }

        @Override public long getAmountAsLong(int slot) {
            var owner = array();
            return slot == 0 && owner != null ? owner.machines().getCount() : 0;
        }

        @Override public long getCapacityAsLong(int slot, ItemResource item) {
            var owner = array();
            if (slot != 0 || owner == null) return 0;
            if (item.isEmpty()) return owner.machineLimit();
            return owner.accepts(item.toStack()) ? Math.min(owner.machineLimit(), item.getMaxStackSize()) : 0;
        }

        @Override public boolean isValid(int slot, ItemResource item) {
            var owner = array();
            return slot == 0 && owner != null && (item.isEmpty() || owner.accepts(item.toStack()));
        }

        @Override public void set(int slot, ItemResource item, int amount) {
            var owner = array();
            if (slot == 0 && owner != null) owner.setMachines(item.toStack(amount));
        }

        @Override public int insert(int slot, ItemResource item, int amount, TransactionContext tx) {
            var owner = array();
            if (slot != 0 || amount <= 0 || owner == null || item.isEmpty()) return 0;
            var old = owner.machines();
            if (!old.isEmpty() && !item.matches(old)) return 0;
            int space = Math.min(owner.machineLimit(), item.getMaxStackSize()) - old.getCount();
            int count = Math.min(amount, space);
            return count > 0 && owner.setMachines(item.toStack(old.getCount() + count), tx) ? count : 0;
        }

        @Override public int extract(int slot, ItemResource item, int amount, TransactionContext tx) {
            var owner = array();
            if (slot != 0 || amount <= 0 || owner == null || item.isEmpty()) return 0;
            var old = owner.machines();
            if (!item.matches(old)) return 0;
            int count = Math.min(amount, old.getCount());
            old.shrink(count);
            return owner.setMachines(old, tx) ? count : 0;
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
