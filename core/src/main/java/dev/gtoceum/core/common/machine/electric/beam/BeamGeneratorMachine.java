// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70.
// Source: src/main/java/com/gtocore/common/machine/electric/beam/BeamGeneratorMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Emit along the block facing and double usable optical intensity per voltage overclock.
package dev.gtoceum.core.common.machine.electric.beam;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.SimpleTieredMachine;
import com.gregtechceu.gtceu.api.recipe.modifier.ModifierFunction;
import com.gregtechceu.gtceu.api.recipe.modifier.RecipeModifier;
import com.gregtechceu.gtceu.common.data.machines.GTMachineUtils;
import com.gregtechceu.gtceu.utils.GTUtil;
import dev.gtoceum.core.common.data.GTORecipeDataKeys;

public final class BeamGeneratorMachine extends SimpleTieredMachine {
    public BeamGeneratorMachine(BlockEntityCreationInfo info, int tier) {
        super(info, tier, GTMachineUtils.defaultTankSizeFunction);
    }

    public static final RecipeModifier BEAM_OVERCLOCK = (machine, recipe) -> {
        if (!(machine instanceof BeamGeneratorMachine source)) return ModifierFunction.NULL;
        int extra = source.getTier() - GTUtil.getTierByVoltage(recipe.getInputEUt().getTotalEU());
        if (extra < 0) return ModifierFunction.NULL;
        return ModifierFunction.builder().eutMultiplier(1L << (2 * extra)).addOCs(extra).build();
    };

    public long intensity(int min, int max) {
        var recipe = getRecipeLogic().getLastRecipe();
        if (recipe == null || !getRecipeLogic().isWorking()) return 0;
        int wavelength = recipe.data.getIntOr(GTORecipeDataKeys.RAY_WAVELENGTH, 0);
        if (wavelength < min || wavelength > max) return 0;
        return (long) recipe.data.getIntOr(GTORecipeDataKeys.RAY_INTENSITY, 0) << recipe.ocLevel;
    }
}
