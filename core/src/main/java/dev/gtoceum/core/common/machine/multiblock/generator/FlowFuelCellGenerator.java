// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/generator/FlowFuelCellGenerator.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use Modern's fluid recipe handlers, mode-specific energy hatches and exact parallel batches.
package dev.gtoceum.core.common.machine.multiblock.generator;

import cc.aoii.chemistry.recipe.FlowCells;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.IEnergyContainer;
import com.gregtechceu.gtceu.api.capability.recipe.EURecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.misc.EnergyContainerList;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.modifier.ModifierFunction;
import com.gregtechceu.gtceu.api.registry.registrate.entry.MaterialRegistryEntry;
import com.gregtechceu.gtceu.utils.GTUtil;
import cc.aoii.chemistry.electrochemistry.IonMembrane;
import dev.gtoceum.core.api.machine.multiblock.IOwnRecipeModifier;
import dev.gtoceum.core.api.machine.multiblock.IParallelMachine;
import dev.gtoceum.core.common.machine.multiblock.electric.ElectrochemicalMachine;
import net.minecraft.network.chat.Component;

import java.util.LinkedHashMap;
import java.util.Map;

import static com.gregtechceu.gtceu.api.GTValues.*;
import static dev.gtoceum.core.common.data.GTOMaterials.*;

public final class FlowFuelCellGenerator extends ElectrochemicalMachine implements IOwnRecipeModifier {
    public FlowFuelCellGenerator(BlockEntityCreationInfo info) {
        super(info);
    }

    /** EU per mB, also the discharge rate of one 200 mB batch over 200 ticks. */
    public static Map<MaterialRegistryEntry, Long> electrolytes() {
        var values = new LinkedHashMap<MaterialRegistryEntry, Long>();
        values.put(IronChromiumRedoxFlowBatteryElectrolyte, V[UEV] / 50);
        values.put(VanadiumRedoxFlowBatteryElectrolyte, V[UIV] * 3 / 50);
        values.put(ZincIodideFlowBatteryElectrolyte, V[UXV] * 9 / 50);
        values.put(OrganicMoleculeRedoxFlowBatteryElectrolyte, V[OpV] * 20 / 50);
        values.put(SuperconductingIonRedoxFlowBatteryElectrolyte, V[MAX] * 80 / 50);
        values.put(AntimatterRedoxFlowBatteryElectrolyte, V[MAX] * 900 / 50);
        return values;
    }

    @Override
    public boolean isGenerator() {
        return getActiveRecipeType() == 1;
    }

    @Override
    public EnergyContainerList getEnergyContainer() {
        return new EnergyContainerList(getCapabilitiesFlat(isGenerator() ? IO.OUT : IO.IN, EURecipeCapability.CAP)
                .stream().filter(IEnergyContainer.class::isInstance).map(IEnergyContainer.class::cast).toList());
    }

    @Override
    public void setActiveRecipeType(int mode) {
        if (mode < 0 || mode > 1 || getRecipeLogic().isActive()) return;
        super.setActiveRecipeType(mode);
        energyContainer = null;
        if (isFormed() && !isRemote()) {
            tier = GTUtil.getFloorTierByVoltage(getMaxVoltage());
            getRecipeLogic().markLastRecipeDirty();
            getRecipeLogic().updateTickSubscription();
        }
    }

    public IonMembrane dischargeMembrane() {
        return hatch == null ? null : hatch.firstAvailable();
    }

    @Override
    public ModifierFunction getOwnModifier(GTRecipe recipe) {
        long cap;
        if (isGenerator()) {
            var membrane = dischargeMembrane();
            long rate = recipe.getOutputEUt().getTotalEU();
            if (membrane == null) {
                return ModifierFunction.cancel(Component.translatable("gtceu.recipe_logic.insufficient_in")
                        .append(" — ").append(Component.translatable("block.gtoceum_core.semipermeable_membrane_hatch")));
            }
            if (rate <= 0) return ModifierFunction.cancel(Component.translatable("gtceu.recipe_logic.insufficient_fuel"));
            cap = FlowCells.dischargeLimit(getMaxVoltage(), rate, membrane.fuelcellParallel(), hatch.remaining(membrane));
        } else {
            cap = getParallelLimit();
        }
        if (cap <= 0) return ModifierFunction.cancel(Component.translatable("gtceu.recipe_modifier.insufficient_voltage"));
        return IParallelMachine.accurateParallel(cap).getModifier(this, recipe);
    }
}
