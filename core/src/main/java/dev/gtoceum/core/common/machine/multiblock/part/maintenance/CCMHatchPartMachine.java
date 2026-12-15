// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/part/maintenance/CCMHatchPartMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core. It gives its cleanroom as GregTech Modern 8's cleaning maintenance
//   hatch does, with a cleanroom provider trait, and takes a GregTech cleanroom type.
package dev.gtoceum.core.common.machine.multiblock.part.maintenance;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.multiblock.CleanroomType;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.common.machine.trait.CleanroomProviderTrait;
import com.gregtechceu.gtceu.common.machine.trait.CleanroomReceiverTrait;

import net.minecraft.network.chat.Component;

import brachy.modularui.value.sync.PanelSyncManager;
import brachy.modularui.widgets.layout.Flow;

import java.util.Set;

/** A load regulating auto maintenance hatch that makes its multiblock a cleanroom of its level. */
public final class CCMHatchPartMachine extends ACMHatchPartMachine {

    private final CleanroomProviderTrait cleanroomProvider;
    private final CleanroomType cleanroomType;

    public CCMHatchPartMachine(BlockEntityCreationInfo info, CleanroomType cleanroomType) {
        super(info);
        this.cleanroomType = cleanroomType;
        this.cleanroomProvider = attachTrait(new CleanroomProviderTrait(Set.of(cleanroomType)));
        cleanroomProvider.setActive(true);
    }

    public CleanroomType getCleanroomType() {
        return cleanroomType;
    }

    @Override
    public void addedToController(MultiblockControllerMachine controller, String name) {
        super.addedToController(controller, name);
        controller.getTraitOptional(CleanroomReceiverTrait.class)
                .ifPresent(t -> t.setCleanroomProvider(cleanroomProvider));
    }

    @Override
    public void removedFromController(MultiblockControllerMachine controller) {
        super.removedFromController(controller);
        controller.getTraitOptional(CleanroomReceiverTrait.class).ifPresent(CleanroomReceiverTrait::removeCleanroom);
    }

    @Override
    protected void addReadouts(Flow column, PanelSyncManager syncManager) {
        column.child(readout(READ_CLEANROOM, () -> Component.translatable(cleanroomType.getTranslationKey())));
    }
}
