// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import appeng.api.networking.IManagedGridNode;
import appeng.api.networking.security.IActionSource;
import appeng.api.storage.IStorageMounts;
import appeng.api.storage.IStorageProvider;
import appeng.api.storage.MEStorage;
import brachy.modularui.api.drawable.Text;
import brachy.modularui.value.sync.IntSyncValue;
import brachy.modularui.widgets.layout.Flow;
import brachy.modularui.widgets.textfield.TextFieldWidget;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.feature.IMuiMachine;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.integration.ae2.machine.feature.IGridConnectedMachine;
import dev.gtoceum.core.common.wireless.energy.MEPowerNode;
import net.minecraft.network.chat.Component;

/** A block that offers itself to its network as storage with a priority. */
abstract class NetworkStorageMachine extends MetaMachine
        implements IGridConnectedMachine, IStorageProvider, IMuiMachine, MEStorage {
    @SaveField private final MEPowerNode node;
    @SaveField int priority;
    protected final IActionSource source;
    private boolean online;

    NetworkStorageMachine(BlockEntityCreationInfo info, int priority) {
        super(info);
        this.priority = priority;
        node = attachTrait(new MEPowerNode(this));
        source = IActionSource.ofMachine(node.getMainNode()::getNode);
        getMainNode().addService(IStorageProvider.class, this);
    }

    @Override public IManagedGridNode getMainNode() { return node.getMainNode(); }
    @Override public boolean isOnline() { return online; }
    @Override public void setOnline(boolean value) { online = value; }
    @Override public void saveChanges() { setChanged(); }

    void setPriority(int value) {
        // AE2 reserves the two extreme priorities.
        priority = Math.clamp(value, Integer.MIN_VALUE + 1, Integer.MAX_VALUE - 1);
        setChanged();
        IStorageProvider.requestUpdate(getMainNode());
    }

    @Override
    public void mountInventories(IStorageMounts mounts) {
        mounts.mount(this, priority);
    }

    @Override
    public Component getDescription() {
        return getDefinition().getBlock().getName();
    }

    protected final Flow priorityRow() {
        return Flow.row().coverChildren().childPadding(4)
                .child(Text.lang("gui.ae2.Priority").asWidget())
                .child(new TextFieldWidget().size(90, 16)
                        .setNumbers(Integer.MIN_VALUE + 1, Integer.MAX_VALUE - 1)
                        .value(new IntSyncValue(() -> priority, this::setPriority).allowC2S()));
    }
}
