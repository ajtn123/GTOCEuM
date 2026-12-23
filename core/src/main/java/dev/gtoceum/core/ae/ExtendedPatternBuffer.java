// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableItemStackHandler;
import com.gregtechceu.gtceu.integration.ae2.machine.MEPatternBufferPartMachine;

/** GregTech's pattern buffer with more pattern slots. */
final class ExtendedPatternBuffer extends MEPatternBufferPartMachine {
    ExtendedPatternBuffer(BlockEntityCreationInfo info, int patterns) {
        super(info, new NotifiableItemStackHandler(9, IO.IN, IO.NONE), patterns);
    }
}
