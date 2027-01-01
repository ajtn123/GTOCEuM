// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.mojang.authlib.GameProfile;
import dev.ftb.mods.ftbessentials.util.FTBEPlayerData;
import dev.ftb.mods.ftbessentials.util.TeleportPos;
import dev.ftb.mods.ftbessentials.util.WarmupCooldownTeleporter;
import dev.gtoceum.core.api.space.SpaceBody;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

import java.util.List;
import java.util.UUID;

public final class CommandTravelTest {
    private CommandTravelTest() {}

    static void local(ServerPlayer player) {
        var data = new FTBEPlayerData(player.getUUID(), "Local");
        var foreign = new TeleportPos(Level.NETHER, player.blockPosition());
        var local = new TeleportPos(player.level().dimension(), player.blockPosition().east());
        data.teleportHistory.add(foreign);
        for (var command : List.of(data.backTeleporter, data.tpaTeleporter, data.spawnTeleporter,
                data.warpTeleporter, data.rtpTeleporter)) {
            reject(command, player, foreign);
        }
        if (data.teleportHistory.size() != 1 || data.teleportHistory.getLast() != foreign)
            throw new AssertionError("Rejected /back modified teleport history");
        if (!data.tpaTeleporter.teleport(player, p -> local).isSuccess()
                || !player.blockPosition().equals(local.getPos()))
            throw new AssertionError("Local teleport after a blocked request");
    }

    private static void reject(WarmupCooldownTeleporter command, ServerPlayer player, TeleportPos target) {
        var before = player.level();
        if (command.teleport(player, p -> target).isSuccess() || player.level() != before
                || !command.checkCooldown(player).isSuccess())
            throw new AssertionError("Cross-dimension command moved the player or consumed cooldown: " + target.getDimensionId());
    }

    public static void dimensions(ServerLevel earth) {
        var moon = earth.getServer().getLevel(SpaceBody.MOON.surface());
        if (moon == null) throw new IllegalStateException("Missing Moon for command checks");
        var player = FakePlayerFactory.get(earth, new GameProfile(UUID.randomUUID(), "Home-Tester"));
        var data = new FTBEPlayerData(player.getUUID(), "Home-Tester");
        var home = new TeleportPos(earth.dimension(), new BlockPos(38, 272, 35));
        data.homeManager().addDestination("base", home, player);
        for (var level : earth.getServer().getAllLevels()) {
            if (level != earth) reject(data.tpaTeleporter, player, new TeleportPos(level.dimension(), home.getPos()));
        }
        // Simulate a player who arrived through exploration. The normal rocket test checks the actual flight.
        if (!player.teleportTo(moon, 8.5, 180, 8.5, java.util.Set.of(), 0, 0, false))
            throw new IllegalStateException("Could not position player on the Moon");
        for (var command : List.of(data.backTeleporter, data.warpTeleporter, data.spawnTeleporter, data.tpaTeleporter))
            reject(command, player, home);
        reject(data.homeTeleporter, player, new TeleportPos(earth.dimension(), home.getPos().east()));
        var guest = FakePlayerFactory.get(moon, new GameProfile(UUID.randomUUID(), "Home-Guest"));
        reject(data.homeTeleporter, guest, home);
        if (!data.homeManager().teleportTo("base", player, data.homeTeleporter).isSuccess() || player.level() != earth)
            throw new IllegalStateException("Saved /home failed to return from Moon");
        reject(data.backTeleporter, player, data.teleportHistory.getLast());
        GtoceumCore.LOGGER.info("Command travel passed: saved home, cross-dimension requests and return history");
    }
}
