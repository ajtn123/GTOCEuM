// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/part/SemipermeableMembraneHatch.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Charge wear immediately when the bath takes inputs. Use the shared Modern item part.
package dev.gtoceum.core.common.machine.multiblock.part;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;
import dev.gtoceum.core.api.electrochemistry.IonMembrane;
import dev.gtoceum.core.api.electrochemistry.MembraneType;
import dev.gtoceum.core.api.machine.part.ItemPartMachine;
import net.minecraft.world.item.ItemStack;

public class SemipermeableMembraneHatch extends ItemPartMachine {
    public SemipermeableMembraneHatch(BlockEntityCreationInfo info) {
        this(info, 1);
    }

    protected SemipermeableMembraneHatch(BlockEntityCreationInfo info, int slots) {
        super(info, slots, stack -> IonMembrane.of(stack) != null);
        getInventory().addChangedListener(() -> {
            for (var controller : getControllers()) {
                if (controller instanceof IRecipeLogicMachine machine) {
                    machine.getRecipeLogic().markLastRecipeDirty();
                    machine.getRecipeLogic().updateTickSubscription();
                }
            }
        });
    }

    private int slot(MembraneType type) {
        for (int i = 0; i < getInventory().getSlots(); i++) {
            var stack = getInventory().getStackInSlot(i);
            var membrane = IonMembrane.of(stack);
            if (membrane != null && membrane.type() == type && stack.getDamageValue() < stack.getMaxDamage()) return i;
        }
        return -1;
    }

    public IonMembrane membrane(MembraneType type) {
        int index = slot(type);
        return index < 0 ? null : IonMembrane.of(getInventory().getStackInSlot(index));
    }

    public void consumeUse(IonMembrane membrane) {
        int index = slot(membrane.type());
        var stack = getInventory().getStackInSlot(index).copy();
        stack.setDamageValue(stack.getDamageValue() + 1);
        getInventory().setStackInSlot(index, stack.getDamageValue() >= stack.getMaxDamage() ? ItemStack.EMPTY : stack);
    }
}
