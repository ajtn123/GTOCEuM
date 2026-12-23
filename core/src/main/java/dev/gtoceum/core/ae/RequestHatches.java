// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/common/machine/multiblock/part/ae/MERequestableInputBusMachineV2.java and
// MERequestableInputHatchMachineV2.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Build on GregTech Modern 8's ME input bus and hatch. The network receives the crafted resources, and the
// part takes them from there.
package dev.gtoceum.core.ae;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.integration.ae2.machine.MEInputBusPartMachine;
import com.gregtechceu.gtceu.integration.ae2.machine.MEInputHatchPartMachine;
import com.gregtechceu.gtceu.integration.ae2.slot.ExportOnlyAESlot;
import net.minecraft.world.level.Level;

final class RequestHatches {
    private RequestHatches() {}

    private static void request(ExportOnlyAESlot[] slots, CraftingRequests requests, Level level) {
        for (int i = 0; i < slots.length; i++) {
            var missing = slots[i].requestStack();
            if (missing != null && missing.amount() > 0) requests.request(i, missing.what(), missing.amount(), level);
        }
    }

    static final class Bus extends MEInputBusPartMachine {
        @SaveField final CraftingRequests requests =
                new CraftingRequests(getMainNode(), actionSource, CONFIG_SIZE, this::setChanged);

        Bus(BlockEntityCreationInfo info) {
            super(info);
        }

        @Override
        protected void syncME() {
            super.syncME();
            request(aeItemHandler.getInventory(), requests, getLevel());
        }

        @Override
        public void onMachineDestroyed() {
            requests.cancel();
            super.onMachineDestroyed();
        }
    }

    static final class Hatch extends MEInputHatchPartMachine {
        @SaveField final CraftingRequests requests =
                new CraftingRequests(getMainNode(), actionSource, CONFIG_SIZE, this::setChanged);

        Hatch(BlockEntityCreationInfo info) {
            super(info);
        }

        @Override
        protected void syncME() {
            super.syncME();
            request(aeFluidHandler.getInventory(), requests, getLevel());
        }

        @Override
        public void onMachineDestroyed() {
            requests.cancel();
            super.onMachineDestroyed();
        }
    }
}
