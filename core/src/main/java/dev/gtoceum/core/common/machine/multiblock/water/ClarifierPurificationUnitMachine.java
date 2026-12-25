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
        super(info, 1);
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

    /** The successes in {@code trials} trials at {@code numerator} in {@code denominator}. */
    static int chanceOccurrences(int trials, int numerator, int denominator) {
        int successes = 0;
        for (int i = 0; i < trials; i++) {
            if (GTValues.RNG.nextInt(denominator) < numerator) successes++;
        }
        return successes;
    }

    /** The filter also shows between cycles: a clogged one stops the unit until it is washed. */
    @Override
    public List<IWidget> getWidgetsForDisplay(PanelSyncManager syncManager) {
        var widgets = super.getWidgetsForDisplay(syncManager);
        widgets.add(SyncedText.line(syncManager, "clog", () -> !isFormed() ? null :
                Component.translatable("gtoceum_core.machine.water_purification_unit.clog", count)
                        .withStyle(count > 100 ? ChatFormatting.RED : ChatFormatting.GRAY)));
        return widgets;
    }

    @Override
    long prepareRecipe() {
        eut = 0;
        if (count > 100) {
            if (!canOutputItem(GTOItems.SCRAP.get(), count / 20)) return 0;
            long wash = (200L + GTValues.RNG.nextInt(100)) * 1000;
            if (fluidAmount(GTMaterials.Air.getFluid()) >= count * 10000L && fluidAmount(Fluids.WATER) >= wash &&
                    inputFluid(GTMaterials.Air.getFluid(), count * 10000L) && inputFluid(Fluids.WATER, wash) &&
                    outputItem(GTOItems.SCRAP.get(), count / 20)) {
                count = 0;
            } else {
                return 0;
            }
        }
        inputCount = Math.min(parallel(), fluidAmount(Fluids.WATER));
        long outputCount = inputCount * 9 / 10;
        if (outputCount > 0) {
            var inputs = new ArrayList<>(List.of(stack(Fluids.WATER, inputCount)));
            chance = getChance(inputs, outputCount / 10);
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
        count += chanceOccurrences((int) Math.min(10000, inputCount / 1000), 3, 800);
        return true;
    }

    @Override
    public double getSuccessChance() {
        return chance;
    }

    private int getChance(List<FluidStack> inputs, long count) {
        if (addBoost(inputs, WaterPurificationPlantMachine.grade(4), count / 16)) {
            return 100;
        } else if (addBoost(inputs, WaterPurificationPlantMachine.grade(3), count / 4)) {
            return 95;
        } else if (addBoost(inputs, WaterPurificationPlantMachine.grade(2), count / 2)) {
            return 90;
        } else if (addBoost(inputs, WaterPurificationPlantMachine.grade(1), count)) {
            return 85;
        }
        return 70;
    }
}
