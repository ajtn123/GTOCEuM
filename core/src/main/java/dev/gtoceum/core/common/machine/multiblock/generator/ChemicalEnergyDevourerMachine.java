// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/generator/ChemicalEnergyDevourerMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use Modern's energy and fluid handlers, dimension air map and standard recipe type selector.
package dev.gtoceum.core.common.machine.multiblock.generator;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.fluids.store.FluidStorageKeys;
import com.gregtechceu.gtceu.api.machine.TickableSubscription;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableFluidTank;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.ActionResult;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.api.recipe.content.ContentModifier;
import com.gregtechceu.gtceu.api.recipe.modifier.ModifierFunction;
import com.gregtechceu.gtceu.api.recipe.modifier.ParallelLogic;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import dev.gtoceum.core.api.machine.multiblock.IOwnRecipeModifier;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

public final class ChemicalEnergyDevourerMachine extends ElectricMultiblockMachine implements IOwnRecipeModifier {
    @SaveField
    private final NotifiableFluidTank intake = attachTrait(new NotifiableFluidTank(1, 512000, IO.IN, IO.NONE));
    private TickableSubscription intakeTicks;
    private int boost = 1;

    public ChemicalEnergyDevourerMachine(BlockEntityCreationInfo info) {
        super(info, new GeneratorLogic(), machine -> 1);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (!isRemote()) intakeTicks = subscribeServerTick(this::collectAir);
    }

    @Override
    public void onUnload() {
        unsubscribe(intakeTicks);
        intakeTicks = null;
        super.onUnload();
    }

    @SuppressWarnings("removal")
    private void collectAir() {
        if (getOffsetTimer() % 20 != 0 || !isFormed() || !isWorkingEnabled() ||
                !(getLevel() instanceof ServerLevel level) || obstructed()) return;
        var air = AirIntake.air(level);
        if (air != null) intake.fillInternal(new FluidStack(air, 64000), IFluidHandler.FluidAction.EXECUTE);
    }

    private boolean obstructed() {
        var facing = getFrontFacing();
        int step = facing.getAxisDirection().getStep();
        boolean alongZ = facing.getAxis() == Direction.Axis.Z;
        int side = (isFlipped() ? 22 : -22) * step;
        var origin = getBlockPos().relative(facing);
        for (int z = -11; z < 0; z++) {
            for (int y = 0; y < 9; y++) {
                if (!getLevel().getBlockState(origin.offset(alongZ ? side : z * step, y,
                        alongZ ? z * step : side)).isAir()) return true;
            }
        }
        return false;
    }

    private boolean upkeep(FluidStack fluid, boolean simulate) {
        var request = GTRecipeBuilder.ofRaw().inputFluids(fluid).build();
        return RecipeHelper.matchRecipe(this, request).isSuccess() && (simulate ||
                RecipeHelper.handleRecipeIO(this, request, IO.IN, getRecipeLogic().getChanceCaches()).isSuccess());
    }

    @Override
    public long getOverclockVoltage() {
        return GTValues.V[GTValues.IV] * 16 * boost;
    }

    @Override
    public ModifierFunction getOwnModifier(GTRecipe recipe) {
        long rate = recipe.getOutputEUt().getTotalEU();
        long ticks = getRecipeLogic().getTotalContinuousRunningTime();
        if (ticks == 0) boost = 1;
        if (rate <= 0) return ModifierFunction.cancel(Component.translatable("gtceu.recipe_logic.insufficient_fuel"));
        if (obstructed()) {
            return ModifierFunction.cancel(Component.translatable("gtceu.multiblock.large_combustion_engine.obstructed"));
        }
        if (ticks % 72 == 0 && !upkeep(GTMaterials.Lubricant.getFluid(10), true)) {
            return ModifierFunction.cancel(Component.translatable("gtceu.multiblock.large_combustion_engine.no_lubricant"));
        }
        long cap = Math.min(getOverclockVoltage(), getMaxVoltage() / boost) / rate;
        if (cap < 1) return ModifierFunction.cancel(Component.translatable("gtceu.recipe_modifier.insufficient_voltage"));
        int runs = ParallelLogic.getParallelAmount(this, recipe, (int) cap);
        if (runs < 1) return ModifierFunction.cancel(Component.translatable("gtceu.recipe_logic.insufficient_in"));
        return ModifierFunction.builder().modifyAllContents(ContentModifier.multiplier(runs))
                .eutMultiplier((long) runs * boost).parallels(runs).build();
    }

    private static final class GeneratorLogic extends RecipeLogic {
        @Override
        public ActionResult handleTickRecipe(GTRecipe recipe) {
            var machine = (ChemicalEnergyDevourerMachine) getMachine();
            long ticks = getTotalContinuousRunningTime();
            boolean lubricate = ticks % 72 == 0;
            if (lubricate && !machine.upkeep(GTMaterials.Lubricant.getFluid(10), true)) return ActionResult.FAIL_NO_REASON;
            var result = super.handleTickRecipe(recipe);
            if (!result.isSuccess()) return result;
            if (lubricate) machine.upkeep(GTMaterials.Lubricant.getFluid(10), false);
            if (ticks % 20 == 0) {
                machine.boost = 1;
                if (machine.getMaxVoltage() >= GTValues.V[GTValues.UV] &&
                        machine.upkeep(GTMaterials.Oxygen.getFluid(FluidStorageKeys.LIQUID, 320), false)) {
                    machine.boost = machine.upkeep(GTMaterials.DinitrogenTetroxide.getFluid(480), false) ? 4 : 2;
                }
            }
            return result;
        }
    }
}
