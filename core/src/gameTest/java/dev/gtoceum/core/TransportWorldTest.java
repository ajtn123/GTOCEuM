// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.mojang.authlib.GameProfile;
import dev.gtoceum.core.common.data.machines.MultiBlockG;
import dev.gtoceum.core.common.machine.multiblock.electric.NetherReactorCoreMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

import java.util.UUID;

/** Trips between worlds. Dedicated servers load the custom level stems, unlike GameTestServer. */
public final class TransportWorldTest {
    private TransportWorldTest() {}

    public static void check(ServerLevel earth) {
        dev.gtoceum.core.common.wireless.energy.EndpointTest.dimensions(earth);
        if (net.neoforged.fml.ModList.get().isLoaded("ftbessentials"))
            CommandTravelTest.dimensions(earth);
        var feet = new BlockPos(38, 272, 35);
        earth.setBlockAndUpdate(feet.below(), Blocks.STONE.defaultBlockState());
        var player = FakePlayerFactory.get(earth, new GameProfile(UUID.randomUUID(), "Transport-Test"));
        player.setPos(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5);
        var definition = MultiBlockG.NETHER_REACTOR_CORE.get();
        var pos = feet.east(5);
        earth.setBlockAndUpdate(pos, definition.getBlock().defaultBlockState());
        var machine = (NetherReactorCoreMachine) MachinePortTest.formPlaced(earth, definition, pos, false);
        if (!machine.isFormed() || machine.travel(player)) throw new IllegalStateException("Unpowered Nether Reactor Core");
        for (int tick = 0; tick < 201; tick++) {
            machine.getEnergyContainer().addEnergy(2048);
            machine.chargeTick();
        }
        if (!machine.travel(player) || player.level().dimension() != Level.NETHER || machine.stored() != 0)
            throw new IllegalStateException("Transport to the Nether at " + machine.stored());
        // FakePlayerNetHandler.teleport is a no-op. Apply the destination coordinates after
        // verifying that the server transferred the player to the requested dimension.
        var anchor = BlockPos.of(player.getPersistentData().getLongOr("gtoceum_transport_anchor", Long.MIN_VALUE));
        if (Math.abs(anchor.getX()) > 32 || Math.abs(anchor.getZ()) > 32)
            throw new IllegalStateException("Unexpected landing column " + anchor);
        if (!player.level().getBlockState(anchor).is(Blocks.OBSIDIAN)) throw new IllegalStateException("Missing return anchor");
        var landing = anchor.above();
        player.setPos(landing.getX() + 0.5, landing.getY(), landing.getZ() + 0.5);
        NetherReactorCoreMachine.returnTrip(player);
        if (player.level() != earth || player.getPersistentData().contains("gtoceum_transport_anchor") ||
                player.getPersistentData().getLongOr("gtoceum_transport_feet", Long.MIN_VALUE) != feet.asLong())
            throw new IllegalStateException("Lost transporter return address");
        GtoceumCore.LOGGER.info("Transport round trip passed for the Nether");
    }
}
