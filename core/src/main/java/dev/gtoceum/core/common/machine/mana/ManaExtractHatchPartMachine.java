// Adapted from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef:
// src/main/java/com/gtocore/common/machine/mana/part/ManaExtractHatchPartMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Reads the pool or Source container in front through its mod's capability, 1:1 and at four times the
// hatch's voltage each tick.
package dev.gtoceum.core.common.machine.mana;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.multiblock.part.MultiblockPartMachine;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableManaContainer;
import dev.gtoceum.core.integration.magic.ManaPull;
import net.neoforged.fml.ModList;

/** A mana input hatch that draws from the mana pool or Source jar it faces. */
public final class ManaExtractHatchPartMachine extends MultiblockPartMachine {
    private final NotifiableManaContainer mana;
    private final long rate;

    public ManaExtractHatchPartMachine(BlockEntityCreationInfo info, int tier) {
        super(info);
        rate = 4 * GTValues.V[tier];
        mana = new NotifiableManaContainer(IO.IN, 256 * GTValues.V[tier]);
        attachPersistentTrait("mana", mana);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (!isRemote()) subscribeServerTick(this::pull);
    }

    private void pull() {
        long space = Math.min(rate, mana.getCapacity() - mana.getStored());
        var pos = getBlockPos().relative(getFrontFacing());
        if (space <= 0 || !getLevel().hasChunkAt(pos)) return;
        var side = getFrontFacing().getOpposite();
        if (ModList.get().isLoaded("botania")) space -= ManaPull.Botania.pull(getLevel(), pos, side, mana, space);
        if (space > 0 && ModList.get().isLoaded("ars_nouveau")) ManaPull.Ars.pull(getLevel(), pos, side, mana, space);
    }
}
