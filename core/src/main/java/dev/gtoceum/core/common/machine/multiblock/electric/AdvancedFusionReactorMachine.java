// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/machine/multiblock/electric/AdvancedFusionReactorMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use the Modern fusion storage formula, threaded input handling and separate startup heat charged from laser ports.
package dev.gtoceum.core.common.machine.multiblock.electric;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.capability.recipe.EURecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.api.sync_system.annotations.SyncToClient;
import com.gregtechceu.gtceu.common.machine.multiblock.electric.FusionReactorMachine;
import dev.gtoceum.core.api.machine.multiblock.CrossRecipeMultiblockMachine;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import dev.gtoceum.core.api.pattern.ParamKey;
import dev.gtoceum.core.api.pattern.PortKey;
import dev.gtoceum.core.api.pattern.StructureModules;

public final class AdvancedFusionReactorMachine extends CrossRecipeMultiblockMachine {
    public static final PortKey HIGH_ENERGY_OUT = PortKey.of("high_energy_out");
    public static final PortKey OVERCLOCK_OUT = PortKey.of("overclock_out");
    private static final String BASE = "gtoceum_core.multiblock.kuangbiao_one.";
    public static final ParamKey HIGH_ENERGY_1 = module("high_energy_1");
    public static final ParamKey HIGH_ENERGY_2 = module("high_energy_2");
    public static final ParamKey HIGH_ENERGY_3 = module("high_energy_3");
    public static final ParamKey HIGH_ENERGY_4 = module("high_energy_4");
    public static final ParamKey OVERCLOCK_MODULE = module("overclock");

    private static ParamKey module(String key) { return ParamKey.of(BASE + key, BASE + key + ".desc"); }

    @SyncToClient private int modules;
    private long capacity;
    @SaveField private long stored;
    @SaveField private long heat;

    public AdvancedFusionReactorMachine(BlockEntityCreationInfo info) {
        super(info, ElectricMultiblockMachine::getHatchParallel);
    }

    @Override public int getTier() { return GTValues.LuV + modules; }
    public long startupCapacity() { return capacity; }
    public long heat() { return heat; }
    public int highEnergyModules() { return modules; }

    @Override public void formStructure(String name) {
        super.formStructure(name);
        modules = 0;
        for (int i = 1; i <= 4; i++)
            if (StructureModules.has(this, BASE + "high_energy_" + i)) modules++;
        getSyncDataHolder().markClientSyncFieldDirty("modules");
        capacity = FusionReactorMachine.calculateEnergyStorageFactor(getTier(),
                getCapabilitiesFlat(IO.IN, EURecipeCapability.CAP).size());
        stored = Math.min(stored, capacity);
        heat = Math.min(heat, capacity);
    }

    @Override public void invalidateStructure(String name) {
        super.invalidateStructure(name);
        modules = 0;
        getSyncDataHolder().markClientSyncFieldDirty("modules");
        stored = heat = capacity = 0;
    }

    @Override public void onLoad() {
        super.onLoad();
        if (!isRemote()) subscribeServerTick(this::updateHeat);
    }

    public void updateHeat() {
        if (!isFormed()) return;
        var logic = getRecipeLogic();
        if (heat > 0 && (!isWorkingEnabled() || logic.isIdle() || logic.isWaiting() && logic.getProgress() == 0)) {
            heat = Math.max(0, heat - 10000);
            setChanged();
        }
        if (stored >= capacity) return;
        long accepted = getEnergyContainer().removeEnergy(capacity - stored);
        if (accepted > 0) {
            stored += accepted;
            setChanged();
            logic.updateTickSubscription();
        }
    }

    @Override public boolean beforeWorking(GTRecipe job) {
        long start = job.data.getLongOr("eu_to_start", 0L);
        long required = Math.max(0, start - heat);
        if (start > capacity || required > stored || !super.beforeWorking(job)) return false;
        stored -= required;
        heat += required;
        setChanged();
        return true;
    }
}
