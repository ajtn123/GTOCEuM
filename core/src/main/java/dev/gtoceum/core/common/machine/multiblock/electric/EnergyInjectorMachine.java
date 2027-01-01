// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/machine/multiblock/electric/EnergyInjectorMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Charge one component-exact item through the input hatches, including AE-managed EU. Honor the FE ratio and tier cap.
package dev.gtoceum.core.common.machine.multiblock.electric;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.GTCapabilityHelper;
import com.gregtechceu.gtceu.api.capability.compat.FeCompat;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.modifier.ModifierFunction;
import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import dev.gtoceum.core.api.machine.multiblock.IOwnRecipeModifier;
import dev.gtoceum.core.api.machine.trait.CustomRecipeLogic;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;

public final class EnergyInjectorMachine extends ElectricMultiblockMachine implements CustomRecipeLogic.Holder, IOwnRecipeModifier {
    public EnergyInjectorMachine(BlockEntityCreationInfo info) {
        super(info, new CustomRecipeLogic(), machine -> 1);
    }

    public static GTRecipe charge(ItemStack stack, int tier, long voltage) {
        if (stack.isEmpty() || voltage < 1) return null;
        var input = stack.copyWithCount(1);
        var output = input.copy();
        var battery = GTCapabilityHelper.getElectricItem(output);
        // Limit a single job to the duration representable by the recipe engine.
        long budget = Math.min(Long.MAX_VALUE / Integer.MAX_VALUE, voltage) * Integer.MAX_VALUE;
        long cost;
        if (battery != null) {
            if (battery.getTier() > tier) return null;
            cost = battery.charge(Math.min(budget, battery.getMaxCharge() - battery.getCharge()), tier, true, false);
        } else {
            var storage = GTCapabilityHelper.getForgeEnergyItem(output);
            if (storage == null) return null;
            // FeCompat first simulates the transfer and only inserts whole EU equivalents.
            cost = FeCompat.insertEu(storage, Math.min(budget, Integer.MAX_VALUE / FeCompat.ratio(false)), false);
        }
        if (cost <= 0 || ItemStack.isSameItemSameComponents(input, output)) return null;
        int ticks = (int) Math.ceilDiv(cost, voltage);
        return GTRecipeBuilder.ofRaw().inputItems(DataComponentIngredient.of(true, input)).outputItems(output)
                .duration(ticks).EUt(Math.ceilDiv(cost, ticks)).build();
    }

    @Override public GTRecipe createCustomRecipe() {
        GTRecipe[] next = {null};
        forEachInputItem(stack -> {
            if (next[0] == null) next[0] = charge(stack, getTier(), getMaxVoltage());
        });
        return next[0];
    }

    @Override public ModifierFunction getOwnModifier(GTRecipe recipe) { return ModifierFunction.IDENTITY; }
}
