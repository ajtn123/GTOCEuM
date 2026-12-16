// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/machine/multiblock/part/PrimitiveBlastFurnaceHatch.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use Modern's inventory proxies. The controller retains ownership of both inventories.
package dev.gtoceum.core.common.machine.multiblock.part;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.part.MultiblockPartMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.primitive.PrimitiveBlastFurnaceMachine;
import com.gregtechceu.gtceu.common.machine.trait.ItemHandlerProxyTrait;

public final class PrimitiveBlastFurnaceHatch extends MultiblockPartMachine {
    private final ItemHandlerProxyTrait input = attachTrait(new ItemHandlerProxyTrait(IO.IN));
    private final ItemHandlerProxyTrait output = attachTrait(new ItemHandlerProxyTrait(IO.OUT));

    public PrimitiveBlastFurnaceHatch(BlockEntityCreationInfo info) {
        super(info);
    }

    @Override public void onLoad() {
        super.onLoad();
        if (!isRemote()) subscribeServerTick(() -> {
            if (getOffsetTimer() % 20 == 0 && isFormed() && !output.isEmpty()) output.exportToNearby(getFrontFacing());
        });
    }

    @Override public void addedToController(MultiblockControllerMachine controller, String name) {
        super.addedToController(controller, name);
        if (controller instanceof PrimitiveBlastFurnaceMachine furnace) {
            input.setProxy(furnace.importItems);
            output.setProxy(furnace.exportItems);
            getLevel().invalidateCapabilities(getBlockPos());
            notifyBlockUpdate();
        }
    }

    private void disconnect() {
        input.setProxy(null);
        output.setProxy(null);
    }

    @Override public void removedFromController(MultiblockControllerMachine controller) {
        disconnect();
        super.removedFromController(controller);
        if (getLevel() != null) getLevel().invalidateCapabilities(getBlockPos());
        notifyBlockUpdate();
    }

    @Override public void onUnload() {
        disconnect();
        super.onUnload();
    }

    @Override public boolean canShared(MultiblockControllerMachine controller, String name) { return false; }
    @Override public boolean replacePartModelWhenFormed() { return false; }
}
