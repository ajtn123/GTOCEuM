// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 66e57625.
// Source: src/main/java/com/gtocore/common/machine/multiblock/electric/DissolvingTankMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Compare aggregate hatch contents before parallel execution. Keep inputs paid on a bad ratio.
package dev.gtoceum.core.common.machine.multiblock.electric;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import dev.gtoceum.core.api.machine.multiblock.RecordedFluid;
import dev.gtoceum.core.api.pattern.GTOPredicates;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import dev.gtoceum.core.api.pattern.StructureModuleKeys;
import dev.gtoceum.core.api.pattern.StructureModules;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

import java.math.BigInteger;

public final class DissolvingTankMachine extends ElectricMultiblockMachine {
    public DissolvingTankMachine(BlockEntityCreationInfo info) {
        super(info, ElectricMultiblockMachine::getHatchParallel);
    }

    private final RecordedFluid fluid = RecordedFluid.attach(this, GTOPredicates.DataKeys.A);

    @Override
    public void formStructure(String name) {
        super.formStructure(name);
        fluid.record(name);
    }

    private long available(SizedFluidIngredient ingredient) {
        long total = 0;
        for (var handler : getCapabilitiesFlat(IO.IN, FluidRecipeCapability.CAP)) {
            for (var value : handler.getContents()) {
                if (value instanceof FluidStack stack && ingredient.ingredient().test(stack))
                    total += stack.getAmount();
            }
        }
        return total;
    }

    public static boolean balanced(long a, long b, int first, int second) {
        return a > 0 && b > 0 && BigInteger.valueOf(a).multiply(BigInteger.valueOf(second))
                .equals(BigInteger.valueOf(b).multiply(BigInteger.valueOf(first)));
    }

    @Override public GTRecipe doModifyRecipe(GTRecipe recipe) {
        if (StructureModules.has(this, StructureModuleKeys.DISSOLVING_TANK_EXTENSION.nameKey()))
            return super.doModifyRecipe(recipe);
        var feeds = recipe.getInputContents(FluidRecipeCapability.CAP);
        if (feeds.size() < 2) return null;
        var first = FluidRecipeCapability.CAP.of(feeds.get(0).content());
        var second = FluidRecipeCapability.CAP.of(feeds.get(1).content());
        long a = available(first), b = available(second);
        if (a < first.amount() || b < second.amount()) return null;
        if (balanced(a, b, first.amount(), second.amount())) return super.doModifyRecipe(recipe);
        var spoiled = recipe.copy();
        spoiled.outputs.clear();
        return super.doModifyRecipe(spoiled);
    }
}
