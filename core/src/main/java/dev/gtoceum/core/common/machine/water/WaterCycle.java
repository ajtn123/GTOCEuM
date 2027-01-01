// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.machine.water;

import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.ingredient.SizedIngredientExtensions;
import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;
import com.gregtechceu.gtceu.utils.GTUtil;
import dev.gtoceum.core.api.machine.trait.CustomRecipeLogic;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Recheck climate and available output between batches, without an idle tick between successful runs. */
final class WaterCycle extends CustomRecipeLogic {
    @Override public void onRecipeFinish() {
        super.onRecipeFinish();
        if (isIdle()) findAndHandleRecipe();
    }

    static @Nullable GTRecipe collect(Holder machine, int bucketsPerSecond, int ticks, int fixedPower) {
        int rated = GTUtil.getPumpWaterProduction(machine.self().getLevel(), machine.self().getBlockPos(), bucketsPerSecond);
        if (rated == 0) {
            machine.idle(Component.translatable("gtoceum_core.issue.biome_unsuitable"));
            return null;
        }
        int target = (int) ((long) rated * ticks / 20);
        int amount = target;
        // Use recipe simulation even for ME hatches, whose tanks are hidden from external fluid handlers.
        for (var handler : machine.getCapabilitiesFlat(IO.OUT, FluidRecipeCapability.CAP)) {
            var offer = SizedIngredientExtensions.sizedOf(new FluidStack(Fluids.WATER, amount));
            var rest = handler.handleRecipe(IO.OUT, null, List.of(offer), true);
            amount = rest.isEmpty() ? 0 : ((SizedFluidIngredient) rest.getFirst()).amount();
            if (amount == 0) break;
        }
        int accepted = target - amount;
        if (accepted <= 0) {
            machine.idle(Component.translatable("gtoceum_core.machine.water.full"));
            return null;
        }
        // 10 EU per bucket, rounded up to a whole EU/t for this delivery.
        int power = fixedPower > 0 ? fixedPower : Math.ceilDiv(accepted, 100 * ticks);
        return GTRecipeBuilder.ofRaw().duration(ticks).EUt(power)
                .outputFluids(new FluidStack(Fluids.WATER, accepted)).build();
    }
}
