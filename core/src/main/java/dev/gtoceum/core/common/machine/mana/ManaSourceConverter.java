// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.machine.mana;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.TieredMachine;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableManaContainer;
import dev.gtoceum.core.integration.magic.BotaniaHatches;
import dev.gtoceum.core.integration.magic.SourceHatches;
import net.neoforged.fml.ModList;

/** One-way Botania input and Ars output, without exposing either buffer to the opposite API. */
public final class ManaSourceConverter extends TieredMachine {
    private static final long RATE = GTValues.V[GTValues.LV];
    private final NotifiableManaContainer mana = new NotifiableManaContainer(IO.IN, 10_000);
    private final NotifiableManaContainer source = new NotifiableManaContainer(IO.OUT, 10_000);

    public ManaSourceConverter(BlockEntityCreationInfo info) {
        super(info, GTValues.LV);
        attachPersistentTrait("mana_input", mana);
        attachPersistentTrait("source_output", source);
        if (ModList.get().isLoaded("botania")) BotaniaHatches.attach(this, mana, RATE);
        if (ModList.get().isLoaded("ars_nouveau")) SourceHatches.attach(this, source, RATE);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (!isRemote()) subscribeServerTick(this::convert);
    }

    private void convert() {
        long accepted = source.insert(Math.min(RATE, mana.getStored()), true);
        source.insert(mana.extract(accepted, false), false);
    }
}
