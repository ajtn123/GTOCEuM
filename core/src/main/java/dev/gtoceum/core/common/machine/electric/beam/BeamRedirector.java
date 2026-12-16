// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/machine/electric/beam/BeamRedirector.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use the selected block face as the output direction on the pack’s axis-aligned optical paths.
package dev.gtoceum.core.common.machine.electric.beam;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.utils.ExtendedUseOnContext;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;

public class BeamRedirector extends MetaMachine {
    @SaveField private int output = Direction.NORTH.get3DDataValue();

    public BeamRedirector(BlockEntityCreationInfo info) { super(info); }

    public Direction outputSide() { return Direction.from3DDataValue(output); }
    public void aim(Direction side) {
        output = side.get3DDataValue();
        setChanged();
    }

    public int redirectedPercent() { return 100; }

    @Override public InteractionResult onUse(ExtendedUseOnContext context) {
        var player = context.getPlayer();
        if (player == null || !context.getItemInHand().isEmpty()) return super.onUse(context);
        if (!isRemote()) {
            aim(context.getClickedFace());
            player.sendOverlayMessage(Component.translatable("gtoceum_core.beam.direction",
                    Component.translatable("gtoceum_core.beam." + outputSide().getName())));
        }
        return InteractionResult.SUCCESS;
    }
}
