// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 66e57625.
// Source: src/main/java/com/gtocore/common/machine/multiblock/electric/voidseries/VoidFluidDrillingRigMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Select a registered bedrock deposit by stable ID order and a reusable circuit.
package dev.gtoceum.core.common.machine.multiblock.electric.voidseries;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.common.item.behavior.IntCircuitBehaviour;
import net.neoforged.neoforge.fluids.FluidStack;
import java.util.Comparator;

public final class VoidFluidDrillingRigMachine extends VoidMinerMachine {
    public VoidFluidDrillingRigMachine(BlockEntityCreationInfo info) { super(info); }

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
