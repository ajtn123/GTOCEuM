// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 66e57625.
// Source: src/main/java/com/gtocore/common/machine/multiblock/electric/voidseries/INFFluidDrillMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Read native bedrock deposits without depletion and route output through GregTech recipe logic.
package dev.gtoceum.core.common.machine.multiblock.electric.voidseries;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import cc.aoii.mineralogy.Reservoirs;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import dev.gtoceum.core.api.machine.trait.CustomRecipeLogic;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.fluids.FluidStack;

public class INFFluidDrillMachine extends ElectricMultiblockMachine implements CustomRecipeLogic.Holder {
    private final int minimumTier;
    private final int multiplier;

    public INFFluidDrillMachine(BlockEntityCreationInfo info, int tier, int basis) {
        super(info, new CustomRecipeLogic(), m -> 1);
        minimumTier = tier;
        multiplier = basis;
        getRecipeLogic().setKeepSubscribing(true);
    }

    @Override public GTRecipe createCustomRecipe() {
        if (!(getLevel() instanceof ServerLevel level) || getTier() < minimumTier) return null;
        var field = Reservoirs.sample(level, getBlockPos()).orElse(null);
        if (field == null) return null;
        int tier = Math.min(minimumTier + 1, getTier());
        long amount = field.yieldPerOperation() * multiplier * (tier > minimumTier ? 3 : 2) / 2;
        amount = (long) (amount * dev.gtoceum.core.api.machine.multiblock.DrillingControlCenterMachine.multiplier(this));
        if (amount <= 0 || amount > Integer.MAX_VALUE) return null;
        return GTRecipeBuilder.ofRaw().duration(20).EUt(GTValues.VA[tier])
                .outputFluids(new FluidStack(field.fluid(), (int) amount)).build();
    }
}
