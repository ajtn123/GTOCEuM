// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.wireless.energy;

import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.mojang.authlib.GameProfile;
import dev.gtoceum.core.MEGridFixture;
import dev.gtoceum.core.api.space.SpaceBody;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

import java.util.List;
import java.util.UUID;

public final class EndpointTest {
    private static METeleportationEndpointMachine place(ServerLevel level, BlockPos pos, ServerPlayer player) {
        level.setBlockAndUpdate(pos, WirelessReceivers.ENDPOINT.get().getBlock().defaultBlockState());
        var endpoint = (METeleportationEndpointMachine) MetaMachine.getMachine(level, pos);
        endpoint.setOwnerUUID(player.getUUID());
        for (int i = 1; i <= 2; i++) level.setBlockAndUpdate(pos.above(i), Blocks.AIR.defaultBlockState());
        return endpoint;
    }

    private static WirelessEnergyInterfaceMachine supply(ServerLevel level, BlockPos pos, METeleportationEndpointMachine source) {
        level.setBlockAndUpdate(pos, WirelessReceivers.INTERFACE.get().getBlock().defaultBlockState());
        var port = (WirelessEnergyInterfaceMachine) MetaMachine.getMachine(level, pos);
        MEGridFixture.join(MEGridFixture.power(level, source), port);
        return port;
    }

    private static void select(ServerPlayer player, METeleportationEndpointMachine source) {
        // NeoForge FakePlayer.openMenu always returns empty. The local test uses a normal server connection.
        if (player instanceof net.neoforged.neoforge.common.util.FakePlayer)
            player.containerMenu = new EndpointMenu(1, player, source, source.destinations(player));
        else source.open(player);
        if (!(player.containerMenu instanceof EndpointMenu menu)) throw new AssertionError("No ME destination menu");
        if (menu.getSlot(0).mayPickup(player) || menu.getSlot(0).getItem().isEmpty())
            throw new AssertionError("Destination icon must be visible and read-only");
        menu.clicked(0, 0, ContainerInput.PICKUP, player);
    }

    private static void charge(WirelessEnergyInterfaceMachine port, METeleportationEndpointMachine source) {
        var offer = port.offer();
        try { source.transfer(); }
        finally { if (offer != null) offer.finish(); }
    }

    public static void local(GameTestHelper h, ServerPlayer player) {
        var level = h.getLevel();
        var pos = h.absolutePos(new BlockPos(8, 2, 4));
        var source = place(level, pos, player);
        var dest = place(level, pos.east(4), player);
        var port = supply(level, pos.south(2), source);
        player.setPos(Vec3.atCenterOf(pos.above()));
        h.assertTrue(source.destinations(player).isEmpty(), "Separate grids cannot travel");
        var node = MEGridFixture.node(source);
        var link = MEGridFixture.join(node, dest);
        dest.setOwnerUUID(UUID.randomUUID());
        h.assertTrue(source.destinations(player).isEmpty(), "Private team destination");
        dest.setOwnerUUID(player.getUUID());
        h.assertTrue(source.destinations(player).equals(List.of(dest)) && source.fare(dest) == 32, "Four-block fare");
        select(player, source);
        source.transfer();
        h.assertTrue(player.blockPosition().equals(pos.above()), "No free trip without EU");
        port.energyContainer.addEnergy(100);
        level.setBlockAndUpdate(dest.getBlockPos().above(), Blocks.STONE.defaultBlockState());
        charge(port, source);
        h.assertTrue(port.energyContainer.getEnergyStored() == 100 && player.containerMenu == player.inventoryMenu,
                "Blocked landing cancels without charge");
        level.setBlockAndUpdate(dest.getBlockPos().above(), Blocks.AIR.defaultBlockState());
        select(player, source);
        link.destroy();
        charge(port, source);
        h.assertTrue(player.blockPosition().equals(pos.above()) && source.stored() == 0, "Stale grid link");
        MEGridFixture.join(node, dest);
        select(player, source);
        charge(port, source);
        h.assertTrue(player.blockPosition().equals(dest.getBlockPos().above()) && source.stored() == 0
                && port.energyContainer.getEnergyStored() == 68, "Paid local trip via direct generator offer");
    }

    public static void dimensions(ServerLevel earth) {
        var player = FakePlayerFactory.get(earth, new GameProfile(UUID.randomUUID(), "ME-Traveler"));
        var pos = new BlockPos(52, 242, 35);
        var nether = earth.getServer().getLevel(Level.NETHER);
        var moon = earth.getServer().getLevel(SpaceBody.MOON.surface());
        var source = place(earth, pos, player);
        // Offset all three axes to catch accidental coordinate charges across dimensions.
        var dest = place(nether, pos.offset(37, -12, 19), player);
        var lunar = place(moon, pos.offset(-28, -20, 43), player);
        var port = supply(earth, pos.east(2), source);
        player.setPos(Vec3.atCenterOf(pos.above()));
        var node = MEGridFixture.node(source);
        var link = MEGridFixture.join(node, lunar);
        port.energyContainer.addEnergy(50000);
        select(player, source);
        charge(port, source);
        if (player.level() != earth || player.containerMenu != player.inventoryMenu || source.stored() != 0)
            throw new IllegalStateException("Undiscovered lunar destination");
        link.destroy();
        MEGridFixture.join(node, dest);
        if (source.fare(dest) != 32768 || source.fare(lunar) != 98304) throw new IllegalStateException("Route pricing");
        select(player, source);
        charge(port, source);
        player.closeContainer();
        charge(port, source);
        if (source.stored() != 8192 || player.level() != earth) throw new IllegalStateException("Partial charge cancellation");
        select(player, source);
        for (int tick = 0; tick < 3; tick++) charge(port, source);
        if (player.level() != nether || source.stored() != 0 || port.energyContainer.getEnergyStored() != 50000 - 32768)
            throw new IllegalStateException("ME dimension transfer or EU accounting");
        dev.gtoceum.core.GtoceumCore.LOGGER.info("ME endpoint passed: interdimensional fare, survey, cancellation and retained charge");
    }
}
