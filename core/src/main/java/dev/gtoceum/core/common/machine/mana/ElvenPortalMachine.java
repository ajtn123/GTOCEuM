// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.machine.mana;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableManaContainer;
import com.gregtechceu.gtceu.utils.ExtendedUseOnContext;
import dev.gtoceum.core.integration.magic.AlfheimGate;
import net.minecraft.world.InteractionResult;
import net.neoforged.fml.ModList;

/** Trades with the elves like the other stations craft, and opens a gate to Alfheim inside Botania's portal frame. */
public final class ElvenPortalMachine extends ManaStationMachine {
    private static final boolean GATE = ModList.get().isLoaded("botania") && ModList.get().isLoaded("masterfulbotany");

    public ElvenPortalMachine(BlockEntityCreationInfo info, int tier) {
        super(info, tier);
        if (GATE) AlfheimGate.attach(this, getTraitOrThrow(NotifiableManaContainer.class));
    }

    /** Sneak and use an empty hand to read why the gate is closed. */
    @Override
    public InteractionResult onUse(ExtendedUseOnContext context) {
        var player = context.getPlayer();
        if (!GATE || player == null || !player.isShiftKeyDown() || !context.getItemInHand().isEmpty()) return super.onUse(context);
        if (!isRemote()) player.sendOverlayMessage(getTraitOrThrow(AlfheimGate.class).status());
        return InteractionResult.SUCCESS;
    }
}
