// Adapted from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6:
// src/main/java/com/gtocore/common/machine/mana/MEManaInterface.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: GTOCore gives the network its team's wireless mana. Mana has no wireless storage here, so the interface
// holds it, and works as a Super Mana Tank on its sides.
package dev.gtoceum.core.common.machine.mana;

import appeng.api.config.Actionable;
import appeng.api.networking.IManagedGridNode;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.IStorageMounts;
import appeng.api.storage.IStorageProvider;
import appeng.api.storage.MEStorage;
import brachy.modularui.api.drawable.Text;
import brachy.modularui.factory.PosGuiData;
import brachy.modularui.screen.UISettings;
import brachy.modularui.utils.Alignment;
import brachy.modularui.value.sync.IntSyncValue;
import brachy.modularui.value.sync.LongSyncValue;
import brachy.modularui.value.sync.PanelSyncManager;
import brachy.modularui.widget.ParentWidget;
import brachy.modularui.widgets.TextWidget;
import brachy.modularui.widgets.layout.Flow;
import brachy.modularui.widgets.textfield.TextFieldWidget;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.feature.IMuiMachine;
import com.gregtechceu.gtceu.api.machine.mui.MachineUIPanel;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.integration.ae2.machine.feature.IGridConnectedMachine;
import com.gregtechceu.gtceu.utils.FormattingUtil;
import dev.gtoceum.core.ae.ManaKey;
import dev.gtoceum.core.common.wireless.energy.MEPowerNode;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.ModList;

/** A mana store that an ME network uses as both mana and Source, one for one. */
public final class MEManaInterface extends SuperManaTankMachine
        implements IGridConnectedMachine, IStorageProvider, IMuiMachine, MEStorage {
    @SaveField private final MEPowerNode node;
    @SaveField private int priority;
    private boolean online;

    public MEManaInterface(BlockEntityCreationInfo info) {
        super(info);
        node = attachTrait(new MEPowerNode(this));
        getMainNode().addService(IStorageProvider.class, this);
    }

    @Override public IManagedGridNode getMainNode() { return node.getMainNode(); }
    @Override public boolean isOnline() { return online; }
    @Override public void setOnline(boolean value) { online = value; }
    @Override public void saveChanges() { setChanged(); }

    public void setPriority(int priority) {
        this.priority = priority;
        setChanged();
        IStorageProvider.requestUpdate(getMainNode());
    }

    @Override
    public void mountInventories(IStorageMounts mounts) {
        mounts.mount(this, priority);
    }

    private static boolean holds(AEKey key) {
        return key == ManaKey.INSTANCE || key == Source.KEY;
    }

    @Override
    public long insert(AEKey what, long amount, Actionable mode, IActionSource source) {
        return holds(what) ? mana.insert(amount, mode == Actionable.SIMULATE) : 0;
    }

    @Override
    public long extract(AEKey what, long amount, Actionable mode, IActionSource source) {
        return holds(what) ? mana.extract(amount, mode == Actionable.SIMULATE) : 0;
    }

    @Override
    public void getAvailableStacks(KeyCounter out) {
        if (mana.getStored() == 0) return;
        out.add(ManaKey.INSTANCE, mana.getStored());
        if (Source.KEY != null) out.add(Source.KEY, mana.getStored());
    }

    @Override
    public boolean isPreferredStorageFor(AEKey what, IActionSource source) {
        return holds(what) && mana.getStored() > 0;
    }

    /** Tanks, spreaders and jars change the amount without telling the network. */
    @Override
    public boolean requiresLiveAvailability() {
        return true;
    }

    @Override
    public Component getDescription() {
        return getDefinition().getBlock().getName();
    }

    @Override
    public void buildMainUI(ParentWidget<?> mainWidget, PosGuiData guiData, PanelSyncManager sync, UISettings settings) {
        var stored = new LongSyncValue(mana::getStored, value -> {});
        sync.syncValue("stored", stored);
        mainWidget.child(Flow.column()
                .coverChildren(MachineUIPanel.DEFAULT_CONTENT_WIDTH, MachineUIPanel.DEFAULT_CONTENT_HEIGHT)
                .crossAxisAlignment(Alignment.CrossAxis.START)
                .padding(5)
                .childPadding(4)
                .child(new TextWidget<>(Text.dynamic(() -> Component.translatable("gtoceum_core.magic.stored_mana",
                        FormattingUtil.formatNumbers(stored.getLongValue())))))
                .child(new TextWidget<>(Text.dynamic(() -> Component.translatable("gtoceum_core.magic.me_mana_interface.priority"))))
                .child(new TextFieldWidget().setNumbers(Integer.MIN_VALUE, Integer.MAX_VALUE).setDefaultNumber(0)
                        .value(new IntSyncValue(() -> priority, this::setPriority).allowC2S())));
    }

    private static final class Source {
        private static final AEKey KEY = ModList.get().isLoaded("ars_nouveau") ? Ars.key() : null;

        private static final class Ars {
            private static AEKey key() {
                return com.hollingsworth.arsnouveau.common.compat.ae2.SourceKey.INSTANCE;
            }
        }
    }
}
