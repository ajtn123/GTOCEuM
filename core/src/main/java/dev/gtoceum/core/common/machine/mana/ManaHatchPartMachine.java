// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.machine.mana;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.multiblock.part.MultiblockPartMachine;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableManaContainer;
import dev.gtoceum.core.integration.magic.BotaniaHatches;
import dev.gtoceum.core.integration.magic.SourceHatches;
import net.neoforged.fml.ModList;

public final class ManaHatchPartMachine extends MultiblockPartMachine {
    private final NotifiableManaContainer mana;

    public ManaHatchPartMachine(BlockEntityCreationInfo info, int tier, IO io, boolean source) {
        super(info);
        long rate = GTValues.V[tier];
        mana = new NotifiableManaContainer(io, 256 * rate);
        attachPersistentTrait("mana", mana);
        if (source && ModList.get().isLoaded("ars_nouveau")) {
            SourceHatches.attach(this, mana, rate);
        } else if (!source && ModList.get().isLoaded("botania")) {
            BotaniaHatches.attach(this, mana, rate);
        }
    }
}
