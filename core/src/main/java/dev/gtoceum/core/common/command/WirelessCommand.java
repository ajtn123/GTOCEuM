// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.command;

import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.common.wireless.energy.WirelessDispatch;
import dev.gtoceum.core.common.wireless.energy.WirelessGrid;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import static com.gregtechceu.gtceu.utils.FormattingUtil.formatNumbers;

@EventBusSubscriber(modid = GtoceumCore.ID)
public final class WirelessCommand {
    private static MetaMachine selected(ServerPlayer player) {
        var hit = player.pick(player.blockInteractionRange(), 1, false);
        if (!(hit instanceof BlockHitResult block) || hit.getType() != HitResult.Type.BLOCK) return null;
        return MetaMachine.getMachine(player.level(), block.getBlockPos());
    }

    private static appeng.api.networking.IGridNode node(ServerPlayer player) {
        return WirelessGrid.inspect(selected(player), player);
    }

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        var command = Commands.literal("gto_grid").executes(ctx -> {
            var player = ctx.getSource().getPlayerOrException();
            var lines = WirelessGrid.describe(node(player));
            if (lines.isEmpty()) player.sendSystemMessage(Component.translatable("gtoceum_core.grid.no_machine"));
            lines.forEach(player::sendSystemMessage);
            return lines.size();
        });
        command.then(Commands.literal("map").executes(ctx -> {
            var player = ctx.getSource().getPlayerOrException();
            var node = node(player);
            if (node == null) {
                ctx.getSource().sendFailure(Component.translatable("gtoceum_core.grid.no_access"));
                return 0;
            }
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player, WirelessGrid.overview(node));
            return 1;
        }));
        command.then(Commands.literal("priority").then(Commands.argument("value", IntegerArgumentType.integer(0, 4))
                .executes(ctx -> {
                    var player = ctx.getSource().getPlayerOrException();
                    var machine = selected(player);
                    if (machine == null || !WirelessGrid.belongsTo(machine.getOwner(), player.getUUID())) {
                        ctx.getSource().sendFailure(Component.translatable("gtoceum_core.grid.no_access"));
                        return 0;
                    }
                    WirelessDispatch.Port port = machine instanceof WirelessDispatch.Port hatch ? hatch :
                            machine.getCoverContainer().getCovers().stream()
                                    .filter(WirelessDispatch.Port.class::isInstance).map(WirelessDispatch.Port.class::cast)
                                    .findFirst().orElse(null);
                    if (port == null) {
                        ctx.getSource().sendFailure(Component.translatable("gtoceum_core.grid.no_port"));
                        return 0;
                    }
                    port.priority(IntegerArgumentType.getInteger(ctx, "value"));
                    player.sendSystemMessage(Component.translatable("gtoceum_core.grid.priority",
                            formatNumbers(port.priority())));
                    return 1;
                })));
        event.getDispatcher().register(command);
    }
}
