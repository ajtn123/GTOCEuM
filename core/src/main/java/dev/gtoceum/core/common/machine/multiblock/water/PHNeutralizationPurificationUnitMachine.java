// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/water/PHNeutralizationPurificationUnitMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core and built on the core's purification unit. The pH status line is left
//   out; the sensor hatches show it.
package dev.gtoceum.core.common.machine.multiblock.water;

import cc.aoii.chemistry.machine.water.Purification;
import dev.gtoceum.core.common.machine.multiblock.part.SensorPartMachine;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;

import java.util.List;

/**
 * Grade 4, pH Neutralization: each cycle the water starts at a random pH from 4.5 to 9.5. Every second the unit takes
 * all the sodium hydroxide dust (+0.01 each) and hydrochloric acid (-0.001 per mB) in its hatches, and its sensor
 * hatches read the pH. The run succeeds only if the pH ends between 6.95 and 7.05.
 */
public final class PHNeutralizationPurificationUnitMachine extends WaterPurificationUnitMachine {

    @SaveField
    private float ph = 7;
    @SaveField
    private long inputCount;

    public PHNeutralizationPurificationUnitMachine(BlockEntityCreationInfo info) {
        super(info, Purification.Stage.NEUTRALIZATION.powerFactor());
    }

    private static Item sodiumHydroxide() {
        return ChemicalHelper.get(TagPrefix.dust, GTMaterials.SodiumHydroxide).getItem();
    }

    public float getPh() {
        return ph;
    }

    public void setPh(float ph) {
        this.ph = ph;
    }

    private boolean isNeutral() {
        return Purification.neutral(ph);
    }

    @Override
    protected void addReadouts(List<Component> lines) {
        lines.add(Component.translatable("gtoceum_core.machine.water_purification_unit.ph",
                com.gregtechceu.gtceu.utils.FormattingUtil.formatNumber2Places(ph)));
    }

    @Override
    public double getSuccessChance() {
        return isNeutral() ? 100 : 0;
    }

    @Override
    void onCycleTick() {
        if (getOffsetTimer() % 20 == 0) {
            int sh = (int) Math.min(Integer.MAX_VALUE, itemAmount(sodiumHydroxide()));
            if (!inputItem(sodiumHydroxide(), sh)) sh = 0;
            var acid = GTMaterials.HydrochloricAcid.getFluid();
            int hc = (int) Math.min(Integer.MAX_VALUE, fluidAmount(acid));
            if (!inputFluid(acid, hc)) hc = 0;
            ph = Purification.addReagents(ph, sh, hc);
            updateSensors();
        }
    }

    private void updateSensors() {
        for (var part : getParts()) {
            if (part instanceof SensorPartMachine sensor) sensor.update(ph);
        }
    }

    @Override
    public void afterWorking() {
        super.afterWorking();
        if (isNeutral()) outputFluid(WaterPurificationPlantMachine.grade(4), Purification.output(inputCount));
    }

    @Override
    long prepareRecipe() {
        eut = 0;
        ph = Purification.initialPH(Math.random());
        inputCount = Math.min(parallel(), fluidAmount(WaterPurificationPlantMachine.grade(3)));
        if (inputCount > 0) {
            recipe = cycle().inputFluids(stack(WaterPurificationPlantMachine.grade(3), inputCount)).build();
            if (matchRecipe(recipe)) calculateVoltage(inputCount);
        }
        return eut;
    }
}
