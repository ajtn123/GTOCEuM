// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70.
// Source: src/main/java/com/gtocore/common/machine/multiblock/part/MEStorageHatch.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Expose the controller through a single live AE2 node per vault.
package dev.gtoceum.core.common.machine.multiblock.part;

import appeng.api.networking.IManagedGridNode;
import appeng.api.storage.IStorageMounts;
import appeng.api.storage.IStorageProvider;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.part.MultiblockPartMachine;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.integration.ae2.machine.feature.IGridConnectedMachine;
import com.gregtechceu.gtceu.integration.ae2.machine.trait.GridNodeHolder;
import dev.gtoceum.core.common.machine.multiblock.storage.MultiblockMEStorageMachine;
import net.minecraft.core.Direction;
import java.util.EnumSet;

public final class MEStorageHatch extends MultiblockPartMachine implements IGridConnectedMachine, IStorageProvider {
    @SaveField private final GridNodeHolder holder;
    private boolean online;

    public MEStorageHatch(BlockEntityCreationInfo info) {
        super(info);
        holder = attachTrait(new GridNodeHolder(this));
        getMainNode().addService(IStorageProvider.class, this);
    }

    @Override public IManagedGridNode getMainNode() { return holder.getMainNode(); }
    @Override public boolean isOnline() { return online; }
    @Override public void setOnline(boolean value) { online = value; }

    @Override
    public void onRotated(Direction oldFacing, Direction newFacing) {
        super.onRotated(oldFacing, newFacing);
        getMainNode().setExposedOnSides(EnumSet.of(newFacing));
    }

    @Override
    public void mountInventories(IStorageMounts mounts) {
        if (isFormed() && getControllers().first() instanceof MultiblockMEStorageMachine vault && vault.isFormed() &&
                vault.getParts().stream().filter(MEStorageHatch.class::isInstance).findFirst().orElse(null) == this)
            mounts.mount(vault);
    }

    public void refresh() { IStorageProvider.requestUpdate(getMainNode()); }

    @Override
    public void removedFromController(MultiblockControllerMachine controller) {
        super.removedFromController(controller);
        if (!isRemote()) refresh();
    }
}
