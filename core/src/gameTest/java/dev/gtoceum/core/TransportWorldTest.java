// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.mojang.authlib.GameProfile;
import dev.gtoceum.core.common.data.machines.MultiBlockG;
import dev.gtoceum.core.common.machine.multiblock.electric.voidseries.VoidTransporterMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

import java.util.List;
import java.util.UUID;

/** Dedicated servers load the custom flat and void level stems, unlike GameTestServer. */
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
        for (var destination : List.of(VoidTransporterMachine.VOID, VoidTransporterMachine.FLAT, Level.NETHER)) {
            var level = earth.getServer().getLevel(destination);
            if (level == null) throw new IllegalStateException("Missing transporter world " + destination);
            boolean nether = destination == Level.NETHER;
            var definition = (nether ? MultiBlockG.NETHER_REACTOR_CORE : MultiBlockG.VOID_TRANSPORTER).get();
            var pos = feet.offset(nether ? 5 : -5, 0, destination == VoidTransporterMachine.FLAT ? 6 : 0);
            earth.setBlockAndUpdate(pos, definition.getBlock().defaultBlockState());
            var machine = (VoidTransporterMachine) MachinePortTest.formPlaced(earth, definition, pos, false);
            if (!machine.isFormed() || machine.travel(player, destination))
                throw new IllegalStateException("Unpowered transporter " + destination);
            for (int tick = 0; tick < 201; tick++) {
                machine.getEnergyContainer().addEnergy(2048);
                machine.chargeTick();
            }
            if (!machine.travel(player, destination) || player.level() != level || machine.stored() != 0)
                throw new IllegalStateException("Transport to " + destination + " at " + machine.stored());
            // FakePlayerNetHandler.teleport is a no-op. Apply the destination coordinates after
            // verifying that the server transferred the player to the requested dimension.
            var anchor = BlockPos.of(player.getPersistentData().getLongOr("gtoceum_transport_anchor", Long.MIN_VALUE));
            if (nether ? Math.abs(anchor.getX()) > 32 || Math.abs(anchor.getZ()) > 32 :
                    anchor.getX() != pos.getX() * 10 || anchor.getZ() != pos.getZ() * 10)
                throw new IllegalStateException("Unexpected landing column " + anchor);
            var landing = anchor.above();
            player.setPos(landing.getX() + 0.5, landing.getY(), landing.getZ() + 0.5);
            if (!level.getBlockState(landing.below()).is(destination == VoidTransporterMachine.FLAT ?
                    Blocks.CRYING_OBSIDIAN : Blocks.OBSIDIAN)) throw new IllegalStateException("Missing return anchor");
            VoidTransporterMachine.returnTrip(player);
            if (player.level() != earth || player.getPersistentData().contains("gtoceum_transport_anchor") ||
                    player.getPersistentData().getLongOr("gtoceum_transport_feet", Long.MIN_VALUE) != feet.asLong())
                throw new IllegalStateException("Lost transporter return address " + destination);
            player.setPos(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5);
        }
        GtoceumCore.LOGGER.info("Transport round trips passed for void, flat and Nether");
    }
}
