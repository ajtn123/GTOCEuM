// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/common/machine/multiblock/part/ae/METagFilterInputBusPartMachineV2.java,
// METagFilterInputHatchPartMachineV2.java, METagFilterStockBusPartMachineV2.java and
// METagFilterStockHatchPartMachineV2.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Build on GregTech Modern 8's ME buses and hatches, with their 16 slots. Stocking parts also keep
// GregTech's check for resources that another part of the multiblock already stocks.
package dev.gtoceum.core.ae;

import java.util.function.Predicate;

import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import brachy.modularui.factory.PosGuiData;
import brachy.modularui.screen.UISettings;
import brachy.modularui.value.sync.PanelSyncManager;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.mui.MachineUIPanelBuilder;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableFluidTank;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.integration.ae2.machine.MEInputBusPartMachine;
import com.gregtechceu.gtceu.integration.ae2.machine.MEInputHatchPartMachine;
import com.gregtechceu.gtceu.integration.ae2.machine.MEStockingBusPartMachine;
import com.gregtechceu.gtceu.integration.ae2.machine.MEStockingHatchPartMachine;
import com.gregtechceu.gtceu.integration.ae2.slot.ExportOnlyAEFluidList;
import com.gregtechceu.gtceu.integration.ae2.slot.ExportOnlyAEItemList;
import com.gregtechceu.gtceu.utils.ExtendedUseOnContext;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionResult;

final class TagFilterHatches {
    private static final String TAG = "TagFilter";

    private TagFilterHatches() {}

    private static CompoundTag write(CompoundTag tag, TagSelection filter, HolderLookup.Provider provider) {
        tag.put(TAG, filter.serializeNBT(provider));
        return tag;
    }

    private static void read(CompoundTag tag, TagSelection filter, HolderLookup.Provider provider) {
        if (tag.contains(TAG)) filter.deserializeNBT(provider, tag.getCompoundOrEmpty(TAG));
    }

    static final class InputBus extends MEInputBusPartMachine {
        @SaveField final TagSelection filter = new TagSelection(this::setChanged, 64, Integer.MAX_VALUE);

        InputBus(BlockEntityCreationInfo info) {
            super(info, new ExportOnlyAEItemList(CONFIG_SIZE) {
                @Override
                public boolean isAutoPull() {
                    return true;
                }
            });
            aeItemHandler = (ExportOnlyAEItemList) getInventory();
        }

        @Override
        protected void syncME() {
            filter.configure(aeItemHandler.getInventory(), AEItemKey.class,
                    getMainNode().getGrid().getStorageService(), actionSource);
            super.syncME();
        }

        @Override
        public MachineUIPanelBuilder getPanelBuilder(PosGuiData data, PanelSyncManager sync, UISettings settings) {
            return filter.panel(this, sync, null);
        }

        @Override
        protected CompoundTag writeConfigToTag(HolderLookup.Provider provider) {
            return write(super.writeConfigToTag(provider), filter, provider);
        }

        @Override
        protected void readConfigFromTag(HolderLookup.Provider provider, CompoundTag tag) {
            super.readConfigFromTag(provider, tag);
            read(tag, filter, provider);
        }
    }

    static final class InputHatch extends MEInputHatchPartMachine {
        @SaveField final TagSelection filter = new TagSelection(this::setChanged, 64_000, Integer.MAX_VALUE);

        InputHatch(BlockEntityCreationInfo info) {
            super(info);
        }

        @Override
        protected NotifiableFluidTank createTank(int initialCapacity, int slots) {
            aeFluidHandler = new ExportOnlyAEFluidList(this, slots) {
                @Override
                public boolean isAutoPull() {
                    return true;
                }
            };
            return aeFluidHandler;
        }

        @Override
        protected void syncME() {
            filter.configure(aeFluidHandler.getInventory(), AEFluidKey.class,
                    getMainNode().getGrid().getStorageService(), actionSource);
            super.syncME();
        }

        @Override
        public MachineUIPanelBuilder getPanelBuilder(PosGuiData data, PanelSyncManager sync, UISettings settings) {
            return filter.panel(this, sync, null);
        }

        @Override
        protected CompoundTag writeConfigToTag(HolderLookup.Provider provider) {
            return write(super.writeConfigToTag(provider), filter, provider);
        }

        @Override
        protected void readConfigFromTag(HolderLookup.Provider provider, CompoundTag tag) {
            super.readConfigFromTag(provider, tag);
            read(tag, filter, provider);
        }
    }

    static final class StockBus extends MEStockingBusPartMachine {
        @SaveField final TagSelection filter = new TagSelection(this::setChanged, 1, 1);

        StockBus(BlockEntityCreationInfo info) {
            super(info);
        }

        @Override
        public void onLoad() {
            super.onLoad();
            if (!isRemote()) setAutoPull(true);
        }

        /** The tags always choose the contents. */
        @Override
        public void setAutoPull(boolean autoPull) {
            super.setAutoPull(true);
        }

        @Override
        public void setAutoPullTest(Predicate<GenericStack> test) {
            super.setAutoPullTest(stack -> filter.test(stack.what()) && test.test(stack));
        }

        @Override
        protected InteractionResult onScrewdriverClick(ExtendedUseOnContext context) {
            return InteractionResult.PASS;
        }

        @Override
        public MachineUIPanelBuilder getPanelBuilder(PosGuiData data, PanelSyncManager sync, UISettings settings) {
            return filter.panel(this, sync, this);
        }

        @Override
        protected CompoundTag writeConfigToTag(HolderLookup.Provider provider) {
            return write(super.writeConfigToTag(provider), filter, provider);
        }

        @Override
        protected void readConfigFromTag(HolderLookup.Provider provider, CompoundTag tag) {
            read(tag, filter, provider);
            super.readConfigFromTag(provider, tag);
        }
    }

    static final class StockHatch extends MEStockingHatchPartMachine {
        @SaveField final TagSelection filter = new TagSelection(this::setChanged, 1, 1);

        StockHatch(BlockEntityCreationInfo info) {
            super(info);
        }

        @Override
        public void onLoad() {
            super.onLoad();
            if (!isRemote()) setAutoPull(true);
        }

        @Override
        public void setAutoPull(boolean autoPull) {
            super.setAutoPull(true);
        }

        @Override
        public void setAutoPullTest(Predicate<GenericStack> test) {
            super.setAutoPullTest(stack -> filter.test(stack.what()) && test.test(stack));
        }

        @Override
        protected InteractionResult onScrewdriverClick(ExtendedUseOnContext context) {
            return InteractionResult.PASS;
        }

        @Override
        public MachineUIPanelBuilder getPanelBuilder(PosGuiData data, PanelSyncManager sync, UISettings settings) {
            return filter.panel(this, sync, this);
        }

        @Override
        protected CompoundTag writeConfigToTag(HolderLookup.Provider provider) {
            return write(super.writeConfigToTag(provider), filter, provider);
        }

        @Override
        protected void readConfigFromTag(HolderLookup.Provider provider, CompoundTag tag) {
            read(tag, filter, provider);
            super.readConfigFromTag(provider, tag);
        }
    }
}
