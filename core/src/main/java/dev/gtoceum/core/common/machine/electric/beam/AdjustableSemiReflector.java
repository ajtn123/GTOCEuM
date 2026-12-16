// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/machine/electric/beam/AdjustableSemiReflector.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Select the reflected face and adjust the reflected share in five-percent increments.
package dev.gtoceum.core.common.machine.electric.beam;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.utils.ExtendedUseOnContext;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;

public final class AdjustableSemiReflector extends BeamRedirector {
    @SaveField private int percent = 50;

    public AdjustableSemiReflector(BlockEntityCreationInfo info) { super(info); }

    @Override public int redirectedPercent() { return percent; }

    public void setPercent(int value) {
        percent = Math.clamp(value, 0, 100);
        setChanged();
    }

    @Override public InteractionResult onUse(ExtendedUseOnContext context) {
        var player = context.getPlayer();
        if (player == null || !player.isShiftKeyDown() || !context.getItemInHand().isEmpty()) return super.onUse(context);
        if (!isRemote()) {
            setPercent(percent == 100 ? 0 : percent + 5);
            player.sendOverlayMessage(Component.translatable("gtoceum_core.beam.split", percent, 100 - percent));
        }
        return InteractionResult.SUCCESS;
    }
}
