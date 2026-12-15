// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70.
// Source: src/main/java/com/gtocore/common/machine/multiblock/part/research/DataFormTestingPart.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Mount the input on Modern's grid node with low priority. Only active tests accept samples.
package dev.gtoceum.core.common.machine.multiblock.part.research;

import appeng.api.config.Actionable;
import appeng.api.networking.IManagedGridNode;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import appeng.api.storage.IStorageMounts;
import appeng.api.storage.IStorageProvider;
import appeng.api.storage.MEStorage;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.multiblock.part.TieredPartMachine;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.integration.ae2.machine.feature.IGridConnectedMachine;
import com.gregtechceu.gtceu.integration.ae2.machine.trait.GridNodeHolder;
import dev.gtoceum.core.common.machine.multiblock.electric.research.DataFormTestingPlantMachine;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;

import java.util.EnumSet;

public final class DataFormTestingPart extends TieredPartMachine implements IGridConnectedMachine, IStorageProvider, MEStorage {
    @SaveField private final GridNodeHolder holder;
    private boolean online;

    public DataFormTestingPart(BlockEntityCreationInfo info) {
        super(info, GTValues.EV);
        holder = attachTrait(new GridNodeHolder(this));
        getMainNode().addService(IStorageProvider.class, this);
    }

    @Override public IManagedGridNode getMainNode() { return holder.getMainNode(); }
    @Override public boolean isOnline() { return online; }
    @Override public void setOnline(boolean online) { this.online = online; }
    @Override public Component getDescription() { return getDefinition().asStack().getHoverName(); }
    @Override public void mountInventories(IStorageMounts mounts) { mounts.mount(this, Integer.MIN_VALUE + 1); }

    @Override
    public void onRotated(Direction oldFacing, Direction newFacing) {
        super.onRotated(oldFacing, newFacing);
        getMainNode().setExposedOnSides(EnumSet.of(newFacing));
    }

    @Override
    public long insert(AEKey what, long amount, Actionable mode, IActionSource source) {
        if (!isOnline() || !isFormed() || !(getControllers().first() instanceof DataFormTestingPlantMachine plant))
            return 0;
        return plant.insert(what, amount, mode);
    }
}
