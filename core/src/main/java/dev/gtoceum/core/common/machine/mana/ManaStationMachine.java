// Adapted from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef:
// src/main/java/com/gtocore/common/machine/mana/{SimpleManaMachine,SimpleManaStationMachine}.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use GregTech Modern 8's simple machine, with its energy input closed. Mana recipes do not overclock.
package dev.gtoceum.core.common.machine.mana;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.SimpleTieredMachine;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableEnergyContainer;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableManaContainer;
import dev.gtoceum.core.integration.magic.BotaniaHatches;
import net.neoforged.fml.ModList;

/** A single block that runs one Botania or Ars Nouveau crafting station's recipes on mana alone. */
public final class ManaStationMachine extends SimpleTieredMachine {
    public ManaStationMachine(BlockEntityCreationInfo info, int tier) {
        super(info, tier, level -> 16_000);
        if (energyContainer instanceof NotifiableEnergyContainer energy) energy.setSideInputCondition(side -> false);
        var mana = new NotifiableManaContainer(IO.IN, 256 * GTValues.V[tier]);
        attachPersistentTrait("mana", mana);
        if (ModList.get().isLoaded("botania")) BotaniaHatches.attach(this, mana, GTValues.V[tier]);
    }
}
