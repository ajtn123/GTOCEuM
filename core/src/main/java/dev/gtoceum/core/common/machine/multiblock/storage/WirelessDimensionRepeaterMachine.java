// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70.
// Source: src/main/java/com/gtocore/common/machine/multiblock/storage/WirelessDimensionRepeaterMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Retain existing controllers as ME grid monitors. AE handles remote links.
package dev.gtoceum.core.common.machine.multiblock.storage;

import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import appeng.api.networking.IManagedGridNode;
import com.gregtechceu.gtceu.utils.ExtendedUseOnContext;
import dev.gtoceum.core.common.wireless.energy.WirelessGrid;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.neoforged.neoforge.network.PacketDistributor;
import com.gregtechceu.gtceu.integration.ae2.machine.feature.IGridConnectedMachine;
import dev.gtoceum.core.common.wireless.energy.MEPowerNode;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;

public final class WirelessDimensionRepeaterMachine extends MultiblockControllerMachine implements IGridConnectedMachine {
    @SaveField private final MEPowerNode me = attachTrait(new MEPowerNode(this));
    private boolean online;

    @Override public IManagedGridNode getMainNode() { return me.getMainNode(); }
    @Override public boolean isOnline() { return online; }
    @Override public void setOnline(boolean value) { online = value; }

    @Override public InteractionResult onUse(ExtendedUseOnContext context) {
        if (!isFormed() || !context.getItemInHand().isEmpty() || context.getPlayer() == null ||
                context.getPlayer().isShiftKeyDown()) return super.onUse(context);
        if (context.getPlayer() instanceof ServerPlayer player) {
            var node = WirelessGrid.inspect(this, player);
            if (node != null) PacketDistributor.sendToPlayer(player, WirelessGrid.overview(node));
            else player.sendSystemMessage(net.minecraft.network.chat.Component.translatable("gtoceum_core.grid.no_access"));
        }
        return InteractionResult.SUCCESS;
    }

    public WirelessDimensionRepeaterMachine(BlockEntityCreationInfo info) {
        super(info);
    }
}
