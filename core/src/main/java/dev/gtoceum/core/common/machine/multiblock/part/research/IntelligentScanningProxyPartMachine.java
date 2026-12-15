// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 66e57625.
// Source: src/main/java/com/gtocore/common/machine/multiblock/part/research/IntelligentScanningProxyPartMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use the native ME stocking bus for selection, extraction and grid disconnect handling.
package dev.gtoceum.core.common.machine.multiblock.part.research;

import appeng.api.stacks.AEItemKey;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.integration.ae2.machine.MEStockingBusPartMachine;
import dev.gtoceum.core.common.machine.multiblock.electric.research.IntelligentScanningManagementPlatformMachine;

public final class IntelligentScanningProxyPartMachine extends MEStockingBusPartMachine {
    public IntelligentScanningProxyPartMachine(BlockEntityCreationInfo info) {
        super(info);
    }

    @Override public void addedToController(com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine controller,
                                            String name) {
        super.addedToController(controller, name);
        setAutoPullTest(stack -> controller instanceof IntelligentScanningManagementPlatformMachine array
                && stack.what() instanceof AEItemKey key && !testConfiguredInOtherPart(stack) && array.wants(key.toStack(1)));
    }
}
