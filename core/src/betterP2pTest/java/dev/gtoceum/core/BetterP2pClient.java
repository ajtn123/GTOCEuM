// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import appeng.api.parts.IPartHost;
import appeng.parts.p2p.MEP2PTunnelPart;
import dev.lasm.betterp2p.client.gui.GuiAdvancedMemoryCard;
import dev.lasm.betterp2p.network.data.P2PLocation;
import dev.lasm.betterp2p.network.packet.C2SLinkP2P;
import dev.lasm.betterp2p.network.packet.C2SRenameP2P;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Direction;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/** Compiled only by verify-logins --better-p2p. Use the card's normal serverbound packets. */
@EventBusSubscriber(modid = GtoceumCore.ID, value = Dist.CLIENT)
public final class BetterP2pClient {
    private static int ticks, linked;

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (Integer.getInteger("gtoceum.verify.loginPort", 0) == 0) return;
        var mc = Minecraft.getInstance();
        if (!(mc.screen instanceof GuiAdvancedMemoryCard screen)) return;
        if (++ticks > 200) throw new AssertionError("Better P2P pair did not synchronize");
        var input = screen.getMemoryInfo().getSelectedEntry().orElseThrow();
        var output = new P2PLocation(input.getPos().south(), Direction.UP, input.getDim());
        if (ticks == 10) {
            ClientPacketDistributor.sendToServer(new C2SLinkP2P(input, output, false));
            ClientPacketDistributor.sendToServer(new C2SRenameP2P(input, mc.getUser().getName()));
        }
        if (ticks < 11 || !(mc.level.getBlockEntity(input.getPos()) instanceof IPartHost source)
                || !(mc.level.getBlockEntity(output.getPos()) instanceof IPartHost target)
                || !(source.getPart(Direction.UP) instanceof MEP2PTunnelPart a)
                || !(target.getPart(Direction.UP) instanceof MEP2PTunnelPart b)
                || a.getFrequency() == 0 || a.getFrequency() != b.getFrequency()) return;
        if (++linked == 10) GridLoginClient.capture(mc, "better-p2p");
        if (linked == 18) screen.onClose();
    }
}
