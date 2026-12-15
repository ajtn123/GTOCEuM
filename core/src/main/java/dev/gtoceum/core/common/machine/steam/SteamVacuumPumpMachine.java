// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/steam/SteamVacuumPumpMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core and built on GregTech Modern 8's simple steam machine.
package dev.gtoceum.core.common.machine.steam;

import dev.gtoceum.core.api.machine.feature.IVacuumMachine;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.TickableSubscription;
import com.gregtechceu.gtceu.api.machine.steam.SimpleSteamMachine;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;

import org.jetbrains.annotations.Nullable;

/**
 * GTOCore's steam vacuum pump. After a minute of running (30 seconds at high pressure) it gives vacuum tier 1; a high
 * pressure pump gives tier 2 after a minute.
 */
public final class SteamVacuumPumpMachine extends SimpleSteamMachine implements IVacuumMachine {

    @SaveField
    private int vacuumTier;
    private @Nullable TickableSubscription tickSubs;

    public SteamVacuumPumpMachine(BlockEntityCreationInfo info, boolean isHighPressure) {
        super(info, isHighPressure);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (!isRemote()) tickSubs = subscribeServerTick(this::tick);
    }

    @Override
    public void onUnload() {
        super.onUnload();
        unsubscribe(tickSubs);
        tickSubs = null;
    }

    private void tick() {
        if (getOffsetTimer() % 20 != 0) return;
        long running = getRecipeLogic().getTotalContinuousRunningTime();
        if (isHighPressure() && running > 1200) {
            vacuumTier = 2;
        } else if (running > (isHighPressure() ? 600 : 1200)) {
            vacuumTier = 1;
        } else {
            vacuumTier = 0;
        }
    }

    @Override
    public int getVacuumTier() {
        return vacuumTier;
    }
}
