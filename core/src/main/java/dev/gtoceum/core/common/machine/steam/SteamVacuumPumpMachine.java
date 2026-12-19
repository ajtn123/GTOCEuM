// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6:
// src/main/java/com/gtocore/common/machine/steam/SteamVacuumPumpMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core and built on GregTech Modern 8's simple steam machine.
// - The vacuum shows in Jade, not in the machine's window.
package dev.gtoceum.core.common.machine.steam;

import dev.gtoceum.core.api.machine.feature.IVacuumMachine;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.TickableSubscription;
import com.gregtechceu.gtceu.api.machine.steam.SimpleSteamMachine;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;

import org.jetbrains.annotations.Nullable;

/**
 * GTOCore's steam vacuum pump. After a minute of running (30 seconds at high pressure) it gives vacuum tier 1; a high
 * pressure pump gives tier 2 after a minute. The time adds up over pauses, up to two minutes, and an idle pump loses it
 * twice as fast.
 */
public final class SteamVacuumPumpMachine extends SimpleSteamMachine implements IVacuumMachine {

    private static final int MAX_TIME = 2400;

    @SaveField
    private int vacuumTier;
    @SaveField
    private int totalTime;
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
        if (getOffsetTimer() % 20 == 0) updateVacuum(getRecipeLogic().isWorking());
    }

    /** Counts a second of running or of standing still. */
    public void updateVacuum(boolean working) {
        int time = working ? Math.min(MAX_TIME, totalTime + 20) : Math.max(0, totalTime - 40);
        if (time == totalTime) return;
        totalTime = time;
        vacuumTier = isHighPressure() && time >= 1200 ? 2 : time >= (isHighPressure() ? 600 : 1200) ? 1 : 0;
        setChanged();
    }

    @Override
    public int getVacuumTier() {
        return vacuumTier;
    }
}
