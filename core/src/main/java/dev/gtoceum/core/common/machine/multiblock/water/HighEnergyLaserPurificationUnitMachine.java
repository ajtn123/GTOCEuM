// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/water/HighEnergyLaserPurificationUnitMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core and built on the core's purification unit. The current lens line is
//   left out; the indicator hatch signals when to change it.
// - The signal goes off when a cycle ends, and the timers start again with the next one.
package dev.gtoceum.core.common.machine.multiblock.water;

import dev.gtoceum.core.api.machine.part.ItemPartMachine;
import dev.gtoceum.core.common.machine.multiblock.part.IndicatorHatchPartMachine;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.common.data.GTItems;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;

import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Grade 6, High Energy Laser: every 6 to 12 seconds of the cycle the laser wants the next of ten glass lens colours,
 * and the lens indicator hatch gives a signal for 4 seconds. Putting that lens in the lens housing in time, and
 * keeping it there for 4 seconds, adds 10% to the success chance.
 */
public final class HighEnergyLaserPurificationUnitMachine extends WaterPurificationUnitMachine {

    private static final DyeColor[] COLOURS = { DyeColor.RED, DyeColor.ORANGE, DyeColor.BROWN, DyeColor.YELLOW,
            DyeColor.GREEN, DyeColor.CYAN, DyeColor.BLUE, DyeColor.PURPLE, DyeColor.MAGENTA, DyeColor.PINK };

    @SaveField
    private int index;
    @SaveField
    private int time;
    @SaveField
    private int await;
    @SaveField
    private int working;
    @SaveField
    private int chance;
    @SaveField
    private long inputCount;

    public HighEnergyLaserPurificationUnitMachine(BlockEntityCreationInfo info) {
        super(info, 32);
    }

    /** The glass lens the laser wants. */
    public static Item lens(int index) {
        return GTItems.GLASS_LENSES.get(COLOURS[index]).get();
    }

    public int getLensIndex() {
        return index;
    }

    @Override
    protected void addReadouts(List<Component> lines) {
        lines.add(Component.translatable("gtoceum_core.machine.water_purification_unit.lens",
                new net.minecraft.world.item.ItemStack(lens(index)).getHoverName()));
    }

    @Override
    public double getSuccessChance() {
        return chance;
    }

    private <T> @Nullable T part(Class<T> type) {
        for (var part : getParts()) {
            if (type.isInstance(part)) return type.cast(part);
        }
        return null;
    }

    private void signal(int signal) {
        var indicator = part(IndicatorHatchPartMachine.class);
        if (indicator != null) indicator.setRedstoneSignalOutput(signal);
    }

    private boolean match() {
        var housing = part(ItemPartMachine.class);
        return housing != null && housing.getInventory().storage.getStackInSlot(0).is(lens(index));
    }

    @Override
    void onCycleTick() {
        int progress = getRecipeLogic().getProgress();
        if (progress > time) {
            time = GTValues.RNG.nextInt(120) + 120 + progress;
            index = index < COLOURS.length - 1 ? index + 1 : 0;
            await = 80;
        }
        if (working > 0 && match()) working++;
        if (working > 80) {
            working = -1;
            chance += 10;
        }
        if (await > 0) {
            if (match()) {
                await = 0;
                working = 1;
            } else {
                signal(15);
            }
            await--;
        } else {
            signal(0);
        }
    }

    @Override
    void onLogicReset() {
        signal(0);
    }

    @Override
    public void afterWorking() {
        super.afterWorking();
        signal(0);
        if (GTValues.RNG.nextInt(100) < chance) {
            outputFluid(WaterPurificationPlantMachine.grade(6), inputCount * 9 / 10);
        }
    }

    @Override
    long prepareRecipe() {
        eut = 0;
        chance = 0;
        await = 0;
        working = 0;
        time = GTValues.RNG.nextInt(120) + 120;
        inputCount = Math.min(parallel(), fluidAmount(WaterPurificationPlantMachine.grade(5)));
        if (inputCount > 0) {
            recipe = cycle().inputFluids(stack(WaterPurificationPlantMachine.grade(5), inputCount)).build();
            if (matchRecipe(recipe)) calculateVoltage(inputCount);
        }
        return eut;
    }
}
