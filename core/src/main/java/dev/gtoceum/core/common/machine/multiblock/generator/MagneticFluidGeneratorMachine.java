// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 66e57625.
// Source: src/main/java/com/gtocore/common/machine/multiblock/generator/MagneticFluidGeneratorMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Limit plasma throughput by the output laser, glass, hermetic casing and optional accelerator.
package dev.gtoceum.core.common.machine.multiblock.generator;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.modifier.ModifierFunction;
import com.gregtechceu.gtceu.common.machine.multiblock.part.LaserHatchPartMachine;
import dev.gtoceum.core.api.machine.multiblock.IOwnRecipeModifier;
import dev.gtoceum.core.api.machine.multiblock.IParallelMachine;
import dev.gtoceum.core.api.machine.multiblock.TierCasingMultiblockMachine;
import dev.gtoceum.core.api.pattern.ParamKey;
import dev.gtoceum.core.api.pattern.StructureModules;
import dev.gtoceum.core.common.data.GTORecipeDataKeys;

public final class MagneticFluidGeneratorMachine extends TierCasingMultiblockMachine implements IOwnRecipeModifier {
    public static final String EXTENSION_NAME = "gtoceum_core.multiblock.magnetic_fluid_generator.extension";
    public static final String EXTENSION_DESC = EXTENSION_NAME + ".desc";
    public static final ParamKey EXTENSION = ParamKey.of(EXTENSION_NAME, EXTENSION_DESC);

    public MagneticFluidGeneratorMachine(BlockEntityCreationInfo info) {
        super(info, GTORecipeDataKeys.GLASS_TIER, GTORecipeDataKeys.HERMETIC_CASING_TIER);
    }

    @Override public long getParallelLimit() {
        if (!isFormed()) return 0;
        int tier = getParts().stream().filter(LaserHatchPartMachine.class::isInstance)
                .map(LaserHatchPartMachine.class::cast).mapToInt(LaserHatchPartMachine::getTier).max().orElse(0);
        if (tier < 1 || getCasingTier(GTORecipeDataKeys.GLASS_TIER) < tier) return 0;
        boolean extended = StructureModules.has(this, EXTENSION_NAME);
        return (extended ? 64L : 16L) * (long) Math.pow(extended ? 3 : 2, tier - 1);
    }

    @Override public ModifierFunction getOwnModifier(GTRecipe recipe) {
        long rate = recipe.getOutputEUt().getTotalEU();
        long cap = rate <= 0 ? 0 : Math.min(getParallelLimit(), getMaxVoltage() / rate);
        if (cap < 1) return ModifierFunction.NULL;
        int casing = getCasingTier(GTORecipeDataKeys.HERMETIC_CASING_TIER);
        double efficiency = (casing > GTValues.LuV ? casing / 4.0 : 1) *
                (StructureModules.has(this, EXTENSION_NAME) ? 2 : 1);
        return job -> {
            var scaled = IParallelMachine.accurateParallel(cap).getModifier(this, job).apply(job);
            return scaled == null ? null : ModifierFunction.builder().durationMultiplier(efficiency).build().apply(scaled.copy());
        };
    }
}
