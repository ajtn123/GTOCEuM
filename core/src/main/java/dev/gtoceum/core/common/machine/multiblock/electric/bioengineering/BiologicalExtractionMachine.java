// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 66e57625.
// Source: src/main/java/com/gtocore/common/machine/multiblock/electric/bioengineering/BiologicalExtractionMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use one recoverable job, check the ME startup delay and preflight upkeep through native recipe IO.
package dev.gtoceum.core.common.machine.multiblock.electric.bioengineering;

import cc.aoii.chemistry.material.ChemicalMaterials;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.recipe.ActionResult;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;
import com.gregtechceu.gtceu.integration.ae2.machine.feature.IGridConnectedMachine;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import dev.gtoceum.core.api.machine.multiblock.RecoverableRecipeLogic;
import dev.gtoceum.core.common.data.GTOFluids;
import net.minecraft.core.Direction;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;

public final class BiologicalExtractionMachine extends ElectricMultiblockMachine {
    private int bootTicks;
    private int signal;

    public BiologicalExtractionMachine(BlockEntityCreationInfo info) {
        super(info, new ExtractionLogic(), ElectricMultiblockMachine::getHatchParallel);
    }

    @Override public void formStructure(String name) {
        super.formStructure(name);
        signal = 0;
        if (!isRemote()) bootTicks = 100;
    }

    private boolean offline() {
        return getParts().stream().anyMatch(p -> p instanceof IGridConnectedMachine me && !me.isOnline());
    }

    @Override public GTRecipe doModifyRecipe(GTRecipe recipe) {
        var job = super.doModifyRecipe(recipe);
        if (job == null || getRecipeLogic().getTotalContinuousRunningTime() >= 400) return job;
        var warming = job.copy();
        warming.outputs.clear();
        return warming;
    }

    public static Fluid stage(long tick) {
        if (tick == 100) return ChemicalMaterials.CLOUD_SEED_CONCENTRATED.getFluid();
        if (tick == 300) return ChemicalMaterials.FIRE_WATER.getFluid();
        if (tick == 400) return GTOFluids.VAPOR_OF_LEVITY.getFluid();
        return null;
    }

    private boolean mixed(Fluid expected) {
        for (var handler : getCapabilitiesFlat(IO.IN, FluidRecipeCapability.CAP)) {
            for (var entry : handler.getContents()) {
                if (!(entry instanceof FluidStack stack) || stack.isEmpty()) continue;
                var fluid = stack.getFluid();
                if (fluid != expected && (fluid == stage(100) || fluid == stage(300) || fluid == stage(400)))
                    return true;
            }
        }
        return false;
    }

    @Override public int getOutputSignal(Direction side) {
        return isFormed() && side == getFrontFacing().getOpposite() ? signal : 0;
    }

    @Override public boolean canConnectRedstone(Direction side) { return side == getFrontFacing(); }

    private static final class ExtractionLogic extends RecoverableRecipeLogic {
        @Override public void serverTick() {
            var machine = (BiologicalExtractionMachine) getMachine();
            if (machine.bootTicks > 0) {
                machine.bootTicks--;
                if (machine.offline()) return;
                machine.bootTicks = 0;
            }
            super.serverTick();
            if (!machine.isActive() && machine.signal != 0) {
                machine.signal = 0;
                machine.notifyBlockUpdate();
            }
        }

        @Override public ActionResult handleTickRecipe(GTRecipe recipe) {
            var machine = (BiologicalExtractionMachine) getMachine();
            Fluid extra = stage(getTotalContinuousRunningTime());
            boolean pulse = getProgress() % 20 == 0;
            GTRecipe upkeep = null;
            if (pulse || extra != null) {
                var builder = GTRecipeBuilder.ofRaw();
                if (pulse) builder.inputFluids(new FluidStack(ChemicalMaterials.NUTRIENT_DISTILLATION.getFluid(), 1000));
                if (extra != null) {
                    if (machine.mixed(extra)) return ActionResult.FAIL_NO_REASON;
                    builder.inputFluids(new FluidStack(extra, 1000));
                }
                upkeep = builder.build();
                var check = RecipeHelper.matchRecipe(machine, upkeep);
                if (!check.isSuccess()) return check;
            }
            var result = super.handleTickRecipe(recipe);
            if (!result.isSuccess()) return result;
            if (upkeep != null) {
                var paid = RecipeHelper.handleRecipeIO(machine, upkeep, IO.IN, getChanceCaches());
                if (!paid.isSuccess()) return paid;
            }
            int previous = machine.signal;
            machine.signal = pulse ? 15 : previous > 10 ? previous - 1 : 0;
            if (machine.signal != previous) machine.notifyBlockUpdate();
            return result;
        }
    }
}
