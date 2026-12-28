// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/water/ClarifierPurificationUnitMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core and built on the core's purification unit. GTOLib's chance count is
//   written out as the number of successes in as many trials at 3 in 800. The maintenance line is left out. The wash checks
//   for both its air and its water before it takes either.
// - The boosting water is an input of the cycle's recipe, and the filter clogs when the cycle starts. A cycle that
//   cannot start, for example because its output is full, costs nothing.
package dev.gtoceum.core.common.machine.multiblock.water;

import cc.aoii.chemistry.machine.water.Purification;
import dev.gtoceum.core.api.machine.multiblock.SyncedText;
import dev.gtoceum.core.common.data.GTOItems;
import dev.gtoceum.core.api.machine.multiblock.RecordedFluid;
import dev.gtoceum.core.api.pattern.GTOPredicates;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.common.data.GTMaterials;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;

import brachy.modularui.api.widget.IWidget;
import brachy.modularui.value.sync.PanelSyncManager;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Grade 1, the Clarifier: it filters water into grade 1 water at a 70% chance, raised by spending higher grades.
 * Each run clogs the filter a little; past 100, the next run first washes it with air and water into scrap.
 */
public final class ClarifierPurificationUnitMachine extends WaterPurificationUnitMachine {

    @SaveField
    private int count;
    @SaveField
    private int chance;
    private long inputCount;

    public ClarifierPurificationUnitMachine(BlockEntityCreationInfo info) {
        super(info, Purification.Stage.CLARIFICATION.powerFactor());
    }

    private final RecordedFluid fluid = RecordedFluid.attach(this, GTOPredicates.DataKeys.A);

    @Override
    public void formStructure(String name) {
        super.formStructure(name);
        fluid.record(name);
    }

    /** How clogged the filter is; it is washed past 100. */
    public int getClog() {
        return count;
    }

    public void setClog(int count) {
        this.count = count;
    }

    /** The filter also shows between cycles: a clogged one stops the unit until it is washed. */
    @Override
    public List<IWidget> getWidgetsForDisplay(PanelSyncManager syncManager) {
        var widgets = super.getWidgetsForDisplay(syncManager);
        widgets.add(SyncedText.line(syncManager, "clog", () -> !isFormed() ? null :
                Component.translatable("gtoceum_core.machine.water_purification_unit.clog", count)
                        .withStyle(count > Purification.CLOG_LIMIT ? ChatFormatting.RED : ChatFormatting.GRAY)));
        return widgets;
    }

    @Override
    long prepareRecipe() {
        eut = 0;
        if (count > Purification.CLOG_LIMIT) {
            var wash = Purification.Backwash.forClog(count, GTValues.RNG::nextInt);
            if (!canOutputItem(GTOItems.SCRAP.get(), wash.scrap())) return 0;
            if (fluidAmount(GTMaterials.Air.getFluid()) >= wash.air() && fluidAmount(Fluids.WATER) >= wash.water() &&
                    inputFluid(GTMaterials.Air.getFluid(), wash.air()) && inputFluid(Fluids.WATER, wash.water()) &&
                    outputItem(GTOItems.SCRAP.get(), wash.scrap())) {
                count = 0;
            } else {
                return 0;
            }
        }
        inputCount = Math.min(parallel(), fluidAmount(Fluids.WATER));
        long outputCount = Purification.output(inputCount);
        if (outputCount > 0) {
            var inputs = new ArrayList<>(List.of(stack(Fluids.WATER, inputCount)));
            chance = Purification.clarification(outputCount / 10,
                    (grade, amount) -> addBoost(inputs, WaterPurificationPlantMachine.grade(grade), amount));
            var builder = cycle().inputFluids(inputs.toArray(FluidStack[]::new));
            if (GTValues.RNG.nextInt(100) < chance) {
                builder.outputFluids(stack(WaterPurificationPlantMachine.grade(1), outputCount));
            } else {
                builder.outputFluids(stack(Fluids.WATER, outputCount));
            }
            recipe = builder.build();
            if (matchRecipe(recipe)) calculateVoltage(inputCount);
        }
        return eut;
    }

    @Override
    public boolean beforeWorking(@Nullable GTRecipe recipe) {
        if (!super.beforeWorking(recipe)) return false;
        count += Purification.sediment(inputCount, GTValues.RNG::nextInt);
        return true;
    }

    @Override
    public double getSuccessChance() {
        return chance;
    }
}
