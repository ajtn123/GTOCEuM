// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 66e57625.
// Source: src/main/java/com/gtocore/common/machine/multiblock/electric/DissolvingTankMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Source: src/main/java/com/gtocore/common/machine/multiblock/electric/DigestionTankMachine.java
// Changes: Combine both tank modes on one fitted vessel. Let GT meter recipe amounts, gate heating
// and distribution by removable parts, and retain paid jobs and the active vent across repairs.
package dev.gtoceum.core.common.machine.multiblock.electric;

import brachy.modularui.api.widget.IWidget;
import brachy.modularui.value.sync.PanelSyncManager;
import cc.aoii.chemistry.machine.LeachingTank;
import cc.aoii.chemistry.machine.ProcessTanks;
import cc.aoii.chemistry.machine.structure.PlantParts.Hatch;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.multiblock.PartAbility;
import com.gregtechceu.gtceu.api.multiblock.util.RelativeDirection;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.common.block.CoilBlock;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import dev.gtoceum.core.api.machine.multiblock.CoilCrossRecipeMultiblockMachine;
import dev.gtoceum.core.api.machine.multiblock.RecordedFluid;
import dev.gtoceum.core.api.machine.multiblock.SyncedText;
import dev.gtoceum.core.api.machine.multiblock.ThreadedRecipeLogic;
import dev.gtoceum.core.api.machine.part.GTOPartAbility;
import dev.gtoceum.core.api.pattern.GTOPredicates;
import dev.gtoceum.core.api.pattern.StructureModuleKeys;
import dev.gtoceum.core.api.pattern.StructureModules;
import dev.gtoceum.core.common.chemistry.ProcessFitting;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import dev.gtoceum.core.common.machine.multiblock.part.ProgrammableHatchPartMachine;
import dev.gtoceum.core.common.machine.multiblock.part.ThreadPartMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public final class DissolvingTankMachine extends CoilCrossRecipeMultiblockMachine {
    private static final String MANIFOLD = "gtoceum_leaching_manifold";
    private static final String EXTENSION = "gtoceum_leaching_extension";
    private static final String HEAT = "gtoceum_leaching_heat";
    private final RecordedFluid fluid = RecordedFluid.attach(this, GTOPredicates.DataKeys.A);
    private LeachingTank tank = LeachingTank.BARE;
    private long lastVent = Long.MIN_VALUE;

    public DissolvingTankMachine(BlockEntityCreationInfo info) {
        super(info, new TankLogic(), machine -> ((DissolvingTankMachine) machine).parallelLimit());
        checkTemperature(true);
    }

    public LeachingTank equipment() { return tank; }

    @Override
    public List<IWidget> getWidgetsForDisplay(PanelSyncManager sync) {
        var lines = super.getWidgetsForDisplay(sync);
        lines.add(0, SyncedText.line(sync, "leaching_vessel", () -> !isFormed() ? null :
                Component.translatable("gtoceum_core.leaching.vessel", tank.coils(), tank.lining())));
        lines.add(1, SyncedText.line(sync, "leaching_heat", () -> {
            if (!isFormed()) return null;
            if (!tank.lid()) return Component.translatable("gtoceum_core.leaching.open");
            if (tank.missing(true, false, false) != LeachingTank.Missing.NONE) {
                return Component.translatable("gtoceum_core.leaching.incomplete");
            }
            return Component.translatable("gtoceum_core.leaching.heat", getTemperature());
        }));
        lines.add(2, SyncedText.line(sync, "leaching_capacity", () -> !isFormed() ? null : tank.manifold()
                ? Component.translatable("gtoceum_core.leaching.distributed", getParallelLimit(), threadLimit())
                : Component.translatable("gtoceum_core.leaching.single", getParallelLimit())));
        return lines;
    }

    private long parallelLimit() {
        return tank.parallels(getHatchParallel(), tank.distributedHeat() ? getCoilParallel() : 1);
    }

    @Override
    public int getTemperature() {
        if (tank == null || tank.coils() != LeachingTank.COILS) return 0;
        return tank.distributedHeat() ? super.getTemperature() : getCoilType().getCoilTemperature();
    }

    private BlockPos offset(int above, int left, int behind) {
        return RelativeDirection.offsetPos(getBlockPos(), getFrontFacing(), getUpwardsFacing(),
                isFlipped(), above, left, -behind);
    }

    @Override
    public void formStructure(String name) {
        super.formStructure(name);
        if (!isFormed()) return;
        fluid.record(name);
        if (isRemote()) return;
        int lining = 0;
        int coils = 0;
        for (int left = -2; left <= 2; left += 4) {
            for (int back = 0; back <= 4; back += 4) {
                if (getLevel().getBlockState(offset(1, left, back)).is(GTBlocks.CASING_TUNGSTENSTEEL_ROBUST.get())) {
                    lining++;
                }
            }
        }
        for (int left = -1; left <= 1; left++) {
            for (int back = 1; back <= 3; back++) {
                if (left == 0 && back == 2) continue;
                if (getLevel().getBlockState(offset(0, left, back)).getBlock() instanceof CoilBlock) coils++;
            }
        }

        boolean lid = false;
        boolean manifold = false;
        boolean advanced = false;
        for (var part : getParts()) {
            if (part instanceof ProcessFitting fitting) {
                if (fitting.type() == Hatch.DIGESTION_LID) lid = true;
                if (fitting.type() == Hatch.LEACHING_MANIFOLD) manifold = true;
            } else if (part instanceof ProgrammableHatchPartMachine || part instanceof ThreadPartMachine
                    || PartAbility.INPUT_LASER.isApplicable(part.getBlockState().getBlock())
                    || GTOPartAbility.OVERCLOCK_HATCH.isApplicable(part.getBlockState().getBlock())) {
                advanced = true;
            }
        }
        tank = new LeachingTank(lid, lining, coils, manifold, advanced,
                StructureModules.has(this, StructureModuleKeys.DISSOLVING_TANK_EXTENSION.nameKey()));
    }

    @Override
    public void invalidateStructure(String name) {
        tank = LeachingTank.BARE;
        super.invalidateStructure(name);
    }

    private static boolean digesting(GTRecipe recipe) {
        return recipe.recipeType == GTORecipeTypes.DIGESTION_TREATMENT_RECIPES.get();
    }

    @Override
    public @Nullable Component rejectRecipe(GTRecipe recipe) {
        var missing = tank.missing(digesting(recipe), recipe.data.getBooleanOr(MANIFOLD, false),
                recipe.data.getBooleanOr(EXTENSION, false));
        if (missing != LeachingTank.Missing.NONE) {
            return Component.translatable("gtoceum_core.leaching.need." +
                    missing.name().toLowerCase(java.util.Locale.ROOT));
        }
        if (recipe.data.getIntOr(HEAT, 0) > getTemperature()) {
            return Component.translatable("gtceu.recipe_modifier.coil_temperature_too_low");
        }
        return super.rejectRecipe(recipe);
    }

    @Override
    public @Nullable GTRecipe doModifyRecipe(GTRecipe source) {
        var job = super.doModifyRecipe(source);
        if (job == null || !tank.manifold() && !tank.extension()) return job;
        // GTRecipe.copy() shares data with the reload entry. Keep these flags local to this paid job.
        if (job == source) job = job.copy();
        job.data = job.data.copy();
        if (tank.manifold()) job.data.putBoolean(MANIFOLD, true);
        if (tank.extension()) job.data.putBoolean(EXTENSION, true);
        if (tank.distributedHeat()) job.data.putInt(HEAT, getTemperature());
        return job;
    }

    private void vent(GTRecipe job) {
        long now = getOffsetTimer();
        if (now % 20 != 0 || now == lastVent || !digesting(job) || !(getLevel() instanceof ServerLevel level)) return;
        lastVent = now;
        ProcessTanks.vent(level, offset(4, 0, 2));
    }

    @Override
    public boolean onWorking() {
        if (!super.onWorking()) return false;
        var job = getRecipeLogic().getLastRecipe();
        if (job != null) vent(job);
        return true;
    }

    private static final class TankLogic extends ThreadedRecipeLogic {
        @Override
        public int threadLimit() {
            if (!(getMachine() instanceof DissolvingTankMachine machine) || machine.tank == null) return 1;
            return machine.tank.manifold() ? machine.tank.threads(super.threadLimit()) : 1;
        }

        @Override protected @Nullable Component missingEquipment(GTRecipe job) {
            return ((DissolvingTankMachine) getMachine()).rejectRecipe(job);
        }

        @Override protected void onAdditionalTick(GTRecipe job) {
            ((DissolvingTankMachine) getMachine()).vent(job);
        }
    }
}
