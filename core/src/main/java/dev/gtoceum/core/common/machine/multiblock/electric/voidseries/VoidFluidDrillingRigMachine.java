// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 66e57625.
// Source: src/main/java/com/gtocore/common/machine/multiblock/electric/voidseries/VoidFluidDrillingRigMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Select a registered bedrock deposit by stable ID order and a reusable circuit.
// Includes the dimension survey and fluid job setup formerly shared with VoidMinerMachine.
package dev.gtoceum.core.common.machine.multiblock.electric.voidseries;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.common.item.behavior.IntCircuitBehaviour;
import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import dev.gtoceum.core.api.machine.trait.CustomRecipeLogic;
import dev.gtoceum.core.api.recipe.DimensionRecords;
import dev.gtoceum.core.common.data.GTOItems;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import java.util.Comparator;

public final class VoidFluidDrillingRigMachine extends ElectricMultiblockMachine implements CustomRecipeLogic.Holder {
    public VoidFluidDrillingRigMachine(BlockEntityCreationInfo info) {
        super(info, new CustomRecipeLogic(), m -> 1);
        getRecipeLogic().setKeepSubscribing(true);
    }

    private ServerLevel survey() {
        if (!(getLevel() instanceof ServerLevel level)) return null;
        var record = new ItemStack[]{ItemStack.EMPTY};
        forEachInputItem(stack -> {
            if (stack.is(GTOItems.DIMENSION_DATA.get()) && record[0].isEmpty()) record[0] = stack;
        });
        return DimensionRecords.resolve(level, record[0]);
    }

    private GTRecipeBuilder job(ServerLevel survey) {
        return dev.gtoceum.core.common.data.GTORecipeTypes.EXTRACTION_JOB.recipeBuilder("void_extraction")
                .duration(20).EUt(GTValues.VA[getTier()])
                .notConsumable(DataComponentIngredient.of(true, DimensionRecords.stack(survey.dimension())));
    }

    @Override public GTRecipe createCustomRecipe() {
        if (getTier() < GTValues.ZPM) return null;
        var target = survey();
        if (target == null) return null;
        int[] circuit = {-1};
        forEachInputItem(stack -> {
            if (IntCircuitBehaviour.isIntegratedCircuit(stack) && circuit[0] < 0)
                circuit[0] = IntCircuitBehaviour.getCircuitConfiguration(stack);
        });
        if (circuit[0] < 0) return null;
        var deposits = target.registryAccess().lookupOrThrow(GTRegistries.Keys.BEDROCK_FLUID).listElements()
                .filter(entry -> entry.value().dimensionFilter.contains(target.dimension()) && entry.value().getWeight() > 0)
                .sorted(Comparator.comparing(entry -> entry.key().identifier())).toList();
        if (deposits.isEmpty()) return null;
        var deposit = deposits.get(Math.min(circuit[0], deposits.size() - 1)).value();
        long base = (deposit.getMinimumYield() + (long) deposit.getMaximumYield()) / 2;
        int amount = (int) Math.min(Integer.MAX_VALUE, base << (getTier() - 2));
        if (amount <= 0) return null;
        return job(target).circuitMeta(circuit[0]).outputFluids(new FluidStack(deposit.getStoredFluid(), amount)).build();
    }
}
