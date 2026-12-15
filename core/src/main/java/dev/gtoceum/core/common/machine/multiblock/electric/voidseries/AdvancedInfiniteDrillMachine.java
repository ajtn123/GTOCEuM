// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 66e57625.
// Source: src/main/java/com/gtocore/common/machine/multiblock/electric/voidseries/AdvancedInfiniteDrillMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use a reusable bus drill head, native fluid transfers and persisted heat. Merge yields across 25 chunks.
package dev.gtoceum.core.common.machine.multiblock.electric.voidseries;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.data.worldgen.bedrockfluid.BedrockFluidVeinSavedData;
import com.gregtechceu.gtceu.api.fluids.store.FluidStorageKeys;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;
import dev.gtoceum.core.common.data.GTOMaterials;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import java.util.LinkedHashMap;

public final class AdvancedInfiniteDrillMachine extends INFFluidDrillMachine {
    @SaveField private int heat = 300;

    public AdvancedInfiniteDrillMachine(BlockEntityCreationInfo info) { super(info, 0, 1); }

    private ItemStack head() {
        var head = new ItemStack[]{ItemStack.EMPTY};
        forEachInputItem(stack -> {
            if (head[0].isEmpty() && ChemicalHelper.getPrefix(stack.getItem()) == TagPrefix.toolHeadDrill.value())
                head[0] = stack;
        });
        return head[0];
    }

    private boolean drain(FluidStack fluid) {
        var cycle = GTRecipeBuilder.ofRaw().inputFluids(fluid).build();
        return RecipeHelper.matchContents(this, cycle).isSuccess() &&
                RecipeHelper.handleRecipeIO(this, cycle, IO.IN, getRecipeLogic().getChanceCaches()).isSuccess();
    }

    @Override public void onLoad() {
        super.onLoad();
        if (!isRemote()) subscribeServerTick(() -> {
            if (getOffsetTimer() % 5 == 0 && isFormed() && isWorkingEnabled()) updateHeat();
        });
    }

    public int temperature() { return heat; }

    public void updateHeat() {
        int added = 0;
        if (heat < 10000 && !head().isEmpty()) {
            int cost = (int) Math.pow(heat, 1.3);
            if (drain(GTMaterials.Blaze.getFluid(cost))) added = 1;
            else if (drain(GTOMaterials.BlazeCube.getFluid(cost))) added = 1000;
            heat = Math.min(10000, heat + added);
        }
        if (getRecipeLogic().isWorking()) {
            if (getRecipeLogic().getProgress() <= 0) heat += Math.abs(heat - 2000) / 2000;
            if (drain(GTMaterials.DistilledWater.getFluid(20000))) heat--;
            else if (drain(GTMaterials.Oxygen.getFluid(FluidStorageKeys.LIQUID, 20000))) heat -= 2;
            else if (drain(GTMaterials.Helium.getFluid(FluidStorageKeys.LIQUID, 20000))) heat -= 4;
        } else if (added == 0) heat = Math.max(300, heat - 1);
        if (heat > 10000) {
            heat = 300;
            setWorkingEnabled(false);
        }
    }

    private static int efficiency(int temperature) {
        return temperature < 6000 ? 2 : temperature < 8000 ? 4 : 8;
    }

    @Override public GTRecipe createCustomRecipe() {
        if (heat < 2000 || !(getLevel() instanceof ServerLevel level)) return null;
        var head = head();
        if (head.isEmpty()) return null;
        int rate = ChemicalHelper.getMaterialStack(head).material() == GTOMaterials.Neutron.value()
                ? Math.max(1, (heat - 2000) * 3 / 4) : 1;
        long boost = 10L * rate * efficiency(heat) * efficiency(rate * 500);
        boost = (long) (boost * dev.gtoceum.core.api.machine.multiblock.DrillingControlCenterMachine.multiplier(this));
        var data = BedrockFluidVeinSavedData.getOrCreate(level);
        var deposits = new LinkedHashMap<Fluid, Long>();
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
            var entry = data.getFluidVeinWorldEntry((getBlockPos().getX() >> 4) + dx, (getBlockPos().getZ() >> 4) + dz);
            if (entry != null && entry.getDefinition() != null && entry.getFluidYield() > 0)
                deposits.merge(entry.getDefinition().value().getStoredFluid(), boost * entry.getFluidYield(), Long::sum);
        }
        if (deposits.isEmpty()) return null;
        var job = dev.gtoceum.core.common.data.GTORecipeTypes.EXTRACTION_JOB.recipeBuilder("advanced_drill")
                .duration(20).EUt(20000).notConsumable(head.copyWithCount(1));
        deposits.forEach((fluid, amount) -> job.outputFluids(new FluidStack(fluid, (int) Math.min(Integer.MAX_VALUE, amount))));
        return job.build();
    }
}
