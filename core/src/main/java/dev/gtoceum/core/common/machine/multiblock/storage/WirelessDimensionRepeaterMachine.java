// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70.
// Source: src/main/java/com/gtocore/common/machine/multiblock/storage/WirelessDimensionRepeaterMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Register live links in the server's wireless grid and select targets by command.
package dev.gtoceum.core.common.machine.multiblock.storage;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.common.machine.owner.MachineOwner;
import dev.gtoceum.core.api.machine.multiblock.TierCasings;
import dev.gtoceum.core.common.data.GTORecipeDataKeys;
import dev.gtoceum.core.common.wireless.energy.WirelessGrid;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

public final class WirelessDimensionRepeaterMachine extends MultiblockControllerMachine implements WirelessGrid.Relay {
    @SaveField private String destination = "";
    private int tier;
    private final WirelessGrid.Budget budget = new WirelessGrid.Budget();

    public WirelessDimensionRepeaterMachine(BlockEntityCreationInfo info) {
        super(info);
    }

    public void target(ResourceKey<Level> level) {
        destination = level == null ? "" : level.identifier().toString();
        setChanged();
    }

    @Override public MachineOwner owner() { return getOwner(); }
    @Override public int tier() { return tier; }
    @Override public WirelessGrid.Budget budget() { return budget; }
    @Override public ResourceKey<Level> target() {
        return destination.isEmpty() ? null : ResourceKey.create(Registries.DIMENSION, Identifier.parse(destination));
    }

    @Override
    public void formStructure(String name) {
        super.formStructure(name);
        if (!isFormed() || !(getLevel() instanceof ServerLevel level)) return;
        var frames = new TierCasings(GTORecipeDataKeys.INTEGRAL_FRAMEWORK_TIER);
        frames.read(getDefaultPatternState());
        tier = frames.getTier(GTORecipeDataKeys.INTEGRAL_FRAMEWORK_TIER);
        WirelessGrid.get(level).link(this);
    }

    @Override
    public void invalidateStructure(String name) {
        if (getLevel() instanceof ServerLevel level) WirelessGrid.get(level).unlink(this);
        super.invalidateStructure(name);
    }

    @Override
    public void onUnload() {
        if (getLevel() instanceof ServerLevel level) WirelessGrid.get(level).unlink(this);
        super.onUnload();
    }
}
