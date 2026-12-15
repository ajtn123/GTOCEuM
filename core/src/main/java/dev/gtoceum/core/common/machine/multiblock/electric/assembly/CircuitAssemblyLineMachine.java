// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70.
// Source: src/main/java/com/gtocore/common/machine/multiblock/electric/assembly/CircuitAssemblyLineMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Exchange a single robot stack on use and apply accurate parallel before Modern overclocking.
package dev.gtoceum.core.common.machine.multiblock.electric.assembly;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.modifier.ModifierFunction;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.common.data.GTRecipeModifiers;
import com.gregtechceu.gtceu.utils.ExtendedUseOnContext;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import dev.gtoceum.core.api.machine.multiblock.IOwnRecipeModifier;
import dev.gtoceum.core.api.machine.multiblock.IParallelMachine;
import dev.gtoceum.core.common.data.GTOItems;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;

import java.util.List;

public final class CircuitAssemblyLineMachine extends ElectricMultiblockMachine implements IOwnRecipeModifier {
    @SaveField private ItemStack robots = ItemStack.EMPTY;

    public CircuitAssemblyLineMachine(BlockEntityCreationInfo info) { super(info); }

    private static int grade(ItemStack stack) {
        if (stack.isEmpty()) return -1;
        return List.of(GTOItems.PRECISION_CIRCUIT_ASSEMBLY_ROBOT_MK1.get(),
                GTOItems.PRECISION_CIRCUIT_ASSEMBLY_ROBOT_MK2.get(), GTOItems.PRECISION_CIRCUIT_ASSEMBLY_ROBOT_MK3.get(),
                GTOItems.PRECISION_CIRCUIT_ASSEMBLY_ROBOT_MK4.get(), GTOItems.PRECISION_CIRCUIT_ASSEMBLY_ROBOT_MK5.get())
                .indexOf(stack.getItem());
    }

    public static int robotParallel(ItemStack stack, long eut) {
        int index = grade(stack);
        return index >= 0 && GTValues.VA[GTValues.UV + index] == eut ? 2 * stack.getCount() : 1;
    }

    @Override
    public ModifierFunction getOwnModifier(GTRecipe recipe) {
        return r -> {
            int limit = robotParallel(robots, r.getInputEUt().getTotalEU());
            var result = limit > 1 ? IParallelMachine.accurateParallel(limit).getModifier(this, r).apply(r) : r;
            if (result == null) return null;
            return GTRecipeModifiers.OC_NON_PERFECT_SUBTICK.getModifier(this, result).apply(result);
        };
    }

    @Override
    public InteractionResult onUse(ExtendedUseOnContext context) {
        var player = context.getPlayer();
        var held = context.getItemInHand();
        if (player == null || (held.isEmpty() ? !player.isShiftKeyDown() || robots.isEmpty() : grade(held) < 0))
            return super.onUse(context);
        if (!isRemote()) {
            var old = robots;
            robots = held.copy();
            player.setItemInHand(context.getHand(), old);
            getRecipeLogic().markLastRecipeDirty();
            setChanged();
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void modifyDrops(List<ItemStack> drops) {
        super.modifyDrops(drops);
        if (!robots.isEmpty()) drops.add(robots.copy());
    }
}
