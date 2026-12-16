// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/machine/multiblock/part/ConnectingRodHatch.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use a filtered Modern item part and charge one durability per accepted generation cycle.
package dev.gtoceum.core.common.machine.multiblock.part;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.data.chemical.material.Material;
import com.gregtechceu.gtceu.api.item.TagPrefixItem;
import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import dev.gtoceum.core.api.data.tag.GTOTagPrefix;
import dev.gtoceum.core.api.machine.part.ItemPartMachine;
import dev.gtoceum.core.common.data.GTOMaterials;
import net.minecraft.world.item.ItemStack;

public final class ConnectingRodHatch extends ItemPartMachine {
    public ConnectingRodHatch(BlockEntityCreationInfo info) {
        super(info, 1, stack -> grade(stack) > 0);
        getInventory().addChangedListener(() -> {
            for (var controller : getControllers()) if (controller instanceof IRecipeLogicMachine machine) {
                machine.getRecipeLogic().markLastRecipeDirty();
                machine.getRecipeLogic().updateTickSubscription();
            }
        });
    }

    public static int grade(Material material) {
        if (material == GTMaterials.SamariumMagnetic.get()) return 1;
        if (material == GTOMaterials.EnergeticNetherite.get()) return 2;
        if (material == GTOMaterials.AttunedTengam.get()) return 3;
        if (material == GTOMaterials.Magmatter.get()) return 4;
        return 0;
    }

    public static int durability(Material material) {
        int grade = grade(material);
        return grade == 0 ? 0 : 1350 << (2 * (grade - 1));
    }

    private static int grade(ItemStack stack) {
        return stack.getItem() instanceof TagPrefixItem item && item.tagPrefix == GTOTagPrefix.CONNECTING_ROD.get()
                && stack.getDamageValue() < stack.getMaxDamage() ? grade(item.material) : 0;
    }

    public int grade() { return grade(getInventory().getStackInSlot(0)); }

    public void spend() {
        var stack = getInventory().getStackInSlot(0).copy();
        stack.setDamageValue(stack.getDamageValue() + 1);
        getInventory().setStackInSlot(0, stack.getDamageValue() >= stack.getMaxDamage() ? ItemStack.EMPTY : stack);
    }
}
