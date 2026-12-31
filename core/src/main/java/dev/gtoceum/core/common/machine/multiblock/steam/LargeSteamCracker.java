// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/machine/multiblock/steam/LargeSteamCracker.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Quote fresh fluid outputs before parallel checks and warm up across uninterrupted paid batches.
// Hold the paid split and progress if the installed thermal bath falls below its quoted temperature.
// Preserve paid steam requirements on repair and describe an inadequate bath in the machine window.
// Pass blocked split diagnostics back to GT8 when quoting a parallel charge.
package dev.gtoceum.core.common.machine.multiblock.steam;

import cc.aoii.chemistry.machine.CrackerController;
import cc.aoii.chemistry.machine.PaidProcessLogic;
import cc.aoii.chemistry.machine.Refinery;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.modifier.ModifierFunction;
import dev.gtoceum.core.common.machine.multiblock.part.HeatHatchPartMachine;
import dev.gtoceum.core.common.recipe.condition.HeatCondition;
import net.minecraft.network.chat.Component;

import static com.gregtechceu.gtceu.utils.FormattingUtil.formatNumbers;

public final class LargeSteamCracker extends BaseSteamMultiblockMachine {
    private static final String OVERCLOCK_COUNT = "cracker_overclocks";
    private static final String BASE_VOLTAGE = "cracker_voltage";
    private final CrackerController controller = new CrackerController();

    public LargeSteamCracker(BlockEntityCreationInfo info) { super(info, 16, 32, 1, new CrackerLogic()); }

    private static final class CrackerLogic extends PaidProcessLogic {
        @Override public void handleRecipeWorking() {
            var host = (LargeSteamCracker) getMachine();
            if (lastRecipe.data.getIntOr(OVERCLOCK_COUNT, 0) > host.getMaxOverclocks() ||
                    lastRecipe.data.getLongOr(BASE_VOLTAGE, 0) > host.getMaxRecipeVoltage()) {
                setWaiting(Component.translatable(OVERCLOCKS_UNAVAILABLE));
                return;
            }
            super.handleRecipeWorking();
        }
    }

    @Override protected boolean canOverclock() { return true; }

    @Override public void formStructure(String name) {
        super.formStructure(name);
        if (isFormed()) getRecipeLogic().setRegressWhenWaiting(false);
    }

    public int temperature() {
        for (var part : getParts()) if (part instanceof HeatHatchPartMachine heat) return heat.temperature();
        return 0;
    }

    public static int limit(int kelvin) {
        return CrackerController.CURVE.parallelLimit(kelvin);
    }

    @Override public int getMaxParallels() { return limit(temperature()); }

    public static GTRecipe split(GTRecipe source, int kelvin, int batches) {
        return Refinery.crack(CrackerController.CURVE, source, kelvin, batches);
    }

    @Override public ModifierFunction getOwnModifier(GTRecipe recipe) {
        int kelvin = temperature();
        if (kelvin < CrackerController.CURVE.minimum()) {
            return ModifierFunction.cancel(Component.translatable("gtoceum_core.heat.cracker",
                    formatNumbers(CrackerController.CURVE.minimum())));
        }
        if (recipe.getInputEUt().getTotalEU() > getMaxRecipeVoltage()) {
            return ModifierFunction.cancel(Component.translatable(OVERCLOCKS_UNAVAILABLE));
        }
        var logic = getRecipeLogic();
        long running = logic.getTotalContinuousRunningTime();
        var split = controller.prepare(recipe, kelvin, running);
        if (split == null) return ModifierFunction.NULL;
        // Quote the two current grades before selecting parallels. ParallelLogic reports
        // shortages on the split, which is a copy of the original catalog recipe.
        var scale = super.getOwnModifier(split);
        if (scale == ModifierFunction.NULL) {
            var reason = logic.getBestFailureReason();
            return reason != null && logic.getBestFailureRecipe() == split ? ModifierFunction.cancel(reason) : scale;
        }
        return source -> {
            var charge = source == recipe ? split : controller.prepare(source, kelvin, running);
            if (charge == null) return null;
            var job = scale.apply(charge);
            if (job == null) return null;
            // GT recipe copies share data. Save the paid rating on this charge alone.
            job.data = job.data.copy();
            job.data.putInt(OVERCLOCK_COUNT, getOverclocks());
            job.data.putLong(BASE_VOLTAGE, source.getInputEUt().getTotalEU());
            // The curve saturates here. A different bath above the cap still supports the same split.
            job.conditions.add(new HeatCondition(false, Math.min(kelvin, CrackerController.CURVE.maximum())));
            return job;
        };
    }

    @Override public void afterWorking() {
        super.afterWorking();
        controller.finish(getRecipeLogic());
    }

    @Override public void recipeLogicStatusChanged(RecipeLogic.Status oldStatus, RecipeLogic.Status newStatus) {
        super.recipeLogicStatusChanged(oldStatus, newStatus);
        // GT8 requotes uninterrupted jobs itself. Dirtying each completion would force an idle tick.
        if (oldStatus == RecipeLogic.Status.WORKING) controller.stop(getRecipeLogic());
    }

    @Override public void invalidateStructure(String name) {
        controller.reset();
        super.invalidateStructure(name);
    }
}
