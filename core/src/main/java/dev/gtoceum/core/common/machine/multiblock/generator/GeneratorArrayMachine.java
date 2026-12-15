// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 66e57625.
// Source: src/main/java/com/gtocore/common/machine/multiblock/generator/GeneratorArrayMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use the normal four-machine limit, native fuel handling and the installed output hatch.
package dev.gtoceum.core.common.machine.multiblock.generator;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.api.recipe.content.ContentModifier;
import com.gregtechceu.gtceu.api.recipe.modifier.ModifierFunction;
import com.gregtechceu.gtceu.api.recipe.modifier.ParallelLogic;
import dev.gtoceum.core.api.machine.multiblock.IOwnRecipeModifier;
import dev.gtoceum.core.api.machine.multiblock.MachineArray;

import static dev.gtoceum.core.common.data.GTORecipeTypes.*;

public final class GeneratorArrayMachine extends MachineArray implements IOwnRecipeModifier {
    public GeneratorArrayMachine(BlockEntityCreationInfo info) { super(info, 4); }

    @Override protected boolean eligible(GTRecipeType type) {
        return type == STEAM_TURBINE_FUELS.get() || type == GAS_TURBINE_FUELS.get() ||
                type == COMBUSTION_GENERATOR_FUELS.get() || type == SEMI_FLUID_GENERATOR_FUELS.get() ||
                type == ROCKET_ENGINE_FUELS.get() || type == NAQUADAH_REACTOR.get();
    }

    @Override public ModifierFunction getOwnModifier(GTRecipe recipe) {
        var generator = definition(installed);
        long rate = recipe.getOutputEUt().getTotalEU();
        if (generator == null || recipe.recipeType != getRecipeType() || rate <= 0) return ModifierFunction.NULL;
        long voltage = Math.min(GTValues.V[generator.getTier()], getOverclockVoltage());
        long capacity = Math.min(getMaxVoltage(), voltage * getParallelLimit() * 13 / 10);
        if (capacity < rate) return ModifierFunction.NULL;
        // An array has no product hatches. Retain tick outputs (EU), discard the spent fuel byproducts.
        var fuel = recipe.copy();
        fuel.outputs.clear();
        int runs = ParallelLogic.getParallelAmount(this, fuel, (int) Math.min(Integer.MAX_VALUE, capacity / rate));
        if (runs < 1) return ModifierFunction.NULL;
        var scale = ModifierFunction.builder().modifyAllContents(ContentModifier.multiplier(runs))
                .eutMultiplier(runs).parallels(runs).build();
        return ignored -> scale.apply(fuel);
    }
}
