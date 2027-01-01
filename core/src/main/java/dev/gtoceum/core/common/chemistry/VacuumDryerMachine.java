// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.chemistry;

import brachy.modularui.api.widget.IWidget;
import brachy.modularui.value.sync.PanelSyncManager;
import cc.aoii.chemistry.machine.DryingChamber;
import cc.aoii.chemistry.machine.DryingChamber.Charge;
import cc.aoii.chemistry.machine.DryingChamber.Mode;
import cc.aoii.chemistry.machine.structure.PlantParts.Hatch;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.multiblock.PartAbility;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import dev.gtoceum.core.api.machine.multiblock.CoilCrossRecipeMultiblockMachine;
import dev.gtoceum.core.api.machine.multiblock.FittedRecipeLogic;
import dev.gtoceum.core.api.machine.multiblock.SyncedText;
import dev.gtoceum.core.api.machine.part.GTOPartAbility;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import dev.gtoceum.core.common.machine.multiblock.part.ThreadPartMachine;
import dev.gtoceum.core.common.recipe.condition.VacuumCondition;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

import java.util.List;

import static com.gregtechceu.gtceu.utils.FormattingUtil.formatNumbers;

/** The two modes share heat and utilities. Each paid recipe records only the fittings it used. */
public final class VacuumDryerMachine extends CoilCrossRecipeMultiblockMachine {
    private static final String TRAYS = "gtoceum_drying_trays";
    private static final String VIBRATION = "gtoceum_drying_vibration";
    private static final String HEAT = "gtoceum_drying_heat";
    private DryingChamber chamber = DryingChamber.BARE;
    private long sampledAt = Long.MIN_VALUE;
    private int vacuum;

    public VacuumDryerMachine(BlockEntityCreationInfo info) {
        super(info, new DryerLogic(), machine -> ((VacuumDryerMachine) machine).parallelLimit());
        checkTemperature(true);
    }

    public DryingChamber equipment() {
        return chamber;
    }

    private Mode selected() {
        return getRecipeType() == GTORecipeTypes.DEHYDRATOR_RECIPES.get() ? Mode.DEHYDRATION : Mode.VACUUM;
    }

    /** The voltage bonus lets the dryer run hotter recipes. Only its coils raise the parallels, as in GTOCore. */
    private long parallelLimit() {
        return chamber.parallels(selected(), coilParallel(getCoilType().getCoilTemperature()));
    }

    @Override
    public void formStructure(String name) {
        super.formStructure(name);
        if (!isFormed() || isRemote()) return;
        int banks = 0;
        boolean vibration = false;
        boolean advanced = false;
        for (var part : getParts()) {
            if (part instanceof ProcessFitting fitting) {
                if (fitting.type() == Hatch.DRYING_TRAYS) banks++;
                if (fitting.type() == Hatch.VIBRATION_UNIT) vibration = true;
            } else if (part instanceof ThreadPartMachine ||
                    PartAbility.INPUT_LASER.isApplicable(part.getBlockState().getBlock()) ||
                    GTOPartAbility.OVERCLOCK_HATCH.isApplicable(part.getBlockState().getBlock())) {
                advanced = true;
            }
        }
        chamber = new DryingChamber(banks, vibration, advanced);
        sampledAt = Long.MIN_VALUE;
    }

    @Override
    public void invalidateStructure(String name) {
        chamber = DryingChamber.BARE;
        sampledAt = Long.MIN_VALUE;
        super.invalidateStructure(name);
    }

    /** All lanes see the same supply. Sample the local hatches and loaded neighbors at most once per tick. */
    private int vacuumTier() {
        long tick = getLevel().getGameTime();
        if (sampledAt != tick) {
            vacuum = VacuumCondition.suppliedTier(this);
            sampledAt = tick;
        }
        return vacuum;
    }

    private static Mode mode(GTRecipe recipe) {
        return recipe.recipeType == GTORecipeTypes.DEHYDRATOR_RECIPES.get() ? Mode.DEHYDRATION : Mode.VACUUM;
    }

    private Charge requirement(GTRecipe recipe) {
        if (!recipe.data.contains(HEAT)) return chamber.charge(mode(recipe), recipe.data.getIntOr("ebf_temp", 0));
        return new Charge(mode(recipe), recipe.data.getIntOr(TRAYS, 0),
                recipe.data.getBooleanOr(VIBRATION, false), recipe.data.getIntOr(HEAT, 0));
    }

    public boolean hasVacuum(GTRecipe recipe) {
        return isFormed() && vacuumTier() >= requirement(recipe).vacuum();
    }

    private DryingChamber.Missing missing(Charge charge) {
        return chamber.missing(charge, getTemperature(), charge.vacuum() == 0 ? 0 : vacuumTier());
    }

    @Override
    public @Nullable Component rejectRecipe(GTRecipe recipe) {
        if (recipe.recipeType != GTORecipeTypes.DEHYDRATOR_RECIPES.get() &&
                recipe.recipeType != GTORecipeTypes.VACUUM_DRYING_RECIPES.get()) return super.rejectRecipe(recipe);
        var charge = requirement(recipe);
        return switch (missing(charge)) {
            case NONE -> super.rejectRecipe(recipe);
            case HEAT -> Component.translatable("gtceu.recipe_modifier.coil_temperature_too_low");
            case PUMP -> Component.translatable(VacuumCondition.TIER_TEXT, charge.vacuum());
            case TRAYS -> Component.translatable("gtoceum_core.dryer.need.trays", Math.max(1, charge.trays()));
            case VIBRATION -> Component.translatable("gtoceum_core.dryer.need.unit");
        };
    }

    @Override
    public @Nullable GTRecipe doModifyRecipe(GTRecipe source) {
        var job = super.doModifyRecipe(source);
        if (job == null) return null;
        var charge = chamber.charge(mode(job), getTemperature());
        job = FittedRecipeLogic.privateData(source, job);
        job.data.putInt(HEAT, charge.kelvin());
        job.data.putInt(TRAYS, charge.trays());
        job.data.putBoolean(VIBRATION, charge.vibrationUnit());
        return job;
    }

    @Override
    public List<IWidget> getWidgetsForDisplay(PanelSyncManager sync) {
        var lines = super.getWidgetsForDisplay(sync);
        lines.add(0, SyncedText.line(sync, "dryer_fittings", () -> !isFormed() ? null : Component.translatable(
                chamber.vibrationUnit() ? "gtoceum_core.dryer.installed" : "gtoceum_core.dryer.banks",
                chamber.trays(), DryingChamber.MAX_TRAYS)));
        lines.add(1, SyncedText.line(sync, "dryer_pump", () -> {
            if (!isFormed()) return null;
            var logic = getRecipeLogic();
            var job = logic.isActive() ? logic.getLastRecipe() : null;
            int required = (job == null ? chamber.charge(selected(), getTemperature()) : requirement(job)).vacuum();
            return Component.translatable("gtoceum_core.dryer.vacuum", vacuumTier(), required);
        }));
        lines.add(2, SyncedText.line(sync, "dryer_capacity", () -> !isFormed() ? null :
                Component.translatable("gtoceum_core.dryer.capacity", formatNumbers(getTemperature()),
                        formatNumbers(getParallelLimit()), threadLimit())));
        return lines;
    }

    private static final class DryerLogic extends FittedRecipeLogic {
        @Override
        public int threadLimit() {
            if (!(getMachine() instanceof VacuumDryerMachine dryer) || dryer.chamber == null || !dryer.isFormed()) return 1;
            return dryer.chamber.threads(dryer.selected(), super.threadLimit());
        }

        @Override
        public void findAndHandleRecipe() {
            // A pump starting beside the vessel does not change any of its input handlers.
            keepSubscribing = false;
            super.findAndHandleRecipe();
            if (isActive()) keepSubscribing = false;
        }

        @Override
        public boolean checkMatchedRecipeAvailable(GTRecipe candidate) {
            boolean started = super.checkMatchedRecipeAvailable(candidate);
            if (!started && isIdle() && getMachine() instanceof VacuumDryerMachine dryer &&
                    dryer.missing(dryer.requirement(candidate)) == DryingChamber.Missing.PUMP) {
                keepSubscribing = true;
            }
            return started;
        }
    }
}
