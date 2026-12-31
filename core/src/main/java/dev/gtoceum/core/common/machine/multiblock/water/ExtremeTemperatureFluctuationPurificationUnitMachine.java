// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/water/ExtremeTemperatureFluctuationPurificationUnitMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core and built on the core's purification unit. The heat status line is
//   left out; the heat sensors show it.
// - Overheating ends the run, as GTOCore's tooltip says. There, the water stays and can boil off again or still
//   become grade 5 water.
package dev.gtoceum.core.common.machine.multiblock.water;

import cc.aoii.chemistry.machine.water.Purification;
import dev.gtoceum.core.common.machine.multiblock.part.SensorPartMachine;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;

import net.minecraft.network.chat.Component;

import java.util.List;

import static com.gregtechceu.gtceu.utils.FormattingUtil.formatNumbers;

/**
 * Grade 5, Extreme Temperature Fluctuation: the water starts at 298 K. Every second the unit takes up to 100 mB of
 * liquid helium, cooling it by 4 to 6 K per mB, and up to 10 mB of helium plasma, heating it by 80 to 120 K per mB,
 * giving back helium gas. Each swing above 10,000 K and back below 10 K adds 33% to the success chance, from 1%; above
 * 12,500 K the water boils off as supercritical steam and the run fails.
 */
public final class ExtremeTemperatureFluctuationPurificationUnitMachine extends WaterPurificationUnitMachine {

    @SaveField
    private int heat = Purification.ThermalCycle.AMBIENT;
    @SaveField
    private boolean cycle;

    public ExtremeTemperatureFluctuationPurificationUnitMachine(BlockEntityCreationInfo info) {
        super(info, Purification.Stage.THERMAL_CYCLING);
    }

    public int getHeat() {
        return heat;
    }

    public void setHeat(int heat) {
        this.heat = heat;
    }

    @Override
    protected void addReadouts(List<Component> lines) {
        lines.add(Component.translatable("gtoceum_core.machine.water_purification_unit.temperature",
                formatNumbers(heat)));
    }

    private void updateSensors() {
        for (var part : getParts()) {
            if (part instanceof SensorPartMachine sensor) sensor.update(heat);
        }
    }

    @Override
    public void afterWorking() {
        updateSensors();
        super.afterWorking();
        if (Math.random() * 100 <= chance) {
            outputFluid(WaterPurificationPlantMachine.grade(5), Purification.output(inputCount));
        }
    }

    @Override
    protected void onCycleTick() {
        if (getOffsetTimer() % 20 == 0) tickHeat();
    }

    /** A second of the cycle: takes the helium, moves the heat and checks the swing, until the water has boiled off. */
    public void tickHeat() {
        if (inputCount <= 0) return;
        var step = exchangeHeat(new Purification.ThermalCycle(heat, chance, cycle));
        heat = step.kelvin();
        cycle = step.heated();
        chance = step.chance();
        updateSensors();
    }

    @Override
    protected boolean ready() {
        heat = Purification.ThermalCycle.AMBIENT;
        chance = 1;
        cycle = false;
        updateSensors();
        return true;
    }
}
