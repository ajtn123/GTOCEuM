// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import appeng.api.util.AEColor;
import appeng.blockentity.networking.CableBusBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEParts;
import appeng.parts.p2p.MEP2PTunnelPart;
import dev.gtoceum.core.GtoceumCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.BlockHitResult;

/** The optional Better P2P clients each operate a distinct, powered pair of ME tunnels. */
final class TunnelPair {
    private final BlockPos pos;
    private final MEP2PTunnelPart input, output;

    TunnelPair(ServerPlayer player, BlockPos pos) {
        this.pos = pos;
        player.level().setBlockAndUpdate(pos.below(), AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
        input = place(player, pos);
        output = place(player, pos.south());
    }

    private static MEP2PTunnelPart place(ServerPlayer player, BlockPos pos) {
        var level = player.level();
        level.setBlockAndUpdate(pos, AEBlocks.CABLE_BUS.block().defaultBlockState());
        var bus = (CableBusBlockEntity) level.getBlockEntity(pos);
        bus.addPart(AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT), null, player);
        return bus.addPart(AEParts.ME_P2P_TUNNEL.get(), Direction.UP, player);
    }

    void open(ServerPlayer player) {
        var card = BuiltInRegistries.ITEM.getOptional(Identifier.parse("betterp2p:advanced_memory_card")).orElseThrow();
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(card));
        var hit = new BlockHitResult(pos.getCenter().add(0, .49, 0), Direction.UP, pos, false);
        if (!card.useOn(new UseOnContext(player, InteractionHand.OFF_HAND, hit)).consumesAction()
                || player.containerMenu == player.inventoryMenu)
            throw new IllegalStateException("Better P2P card did not open on a placed tunnel");
    }

    void verify(ServerPlayer player) {
        String name = player.getGameProfile().name();
        if (input.getFrequency() == 0 || output.getFrequency() != input.getFrequency()
                || input.isOutput() || !output.isOutput() || output.getInput() != input
                || input.getCustomName() == null || output.getCustomName() == null
                || !name.equals(input.getCustomName().getString()) || !name.equals(output.getCustomName().getString()))
            throw new IllegalStateException("Incorrect Better P2P connection for " + name);
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        GtoceumCore.LOGGER.info("Better P2P pair linked and named for {}", name);
    }
}
