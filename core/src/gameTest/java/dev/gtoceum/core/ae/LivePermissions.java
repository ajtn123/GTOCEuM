// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.ftb.mods.ftblibrary.icon.Color4I;
import dev.ftb.mods.ftbquests.integration.PermissionsHelper;
import dev.ftb.mods.ftbteams.api.FTBTeamsAPI;
import dev.ftb.mods.ftbteams.data.PartyTeam;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.api.research.TeamResearch;
import dev.gtoceum.core.common.wireless.energy.WirelessGrid;
import dev.gtoceum.core.integration.jade.MachineReadings;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.item.ItemStack;
import xaero.pac.common.server.api.OpenPACServerAPI;

import java.util.List;

/** Two independent permissions govern grid inspection. Exercise each with the same live network. */
public final class LivePermissions {
    private final MetaMachine tower;
    private final NetworkMachine controller;
    private int ticks;

    public LivePermissions(ServerPlayer owner, BlockPos pos) {
        var level = owner.level();
        tower = MetaMachine.getMachine(level, pos);
        level.setBlockAndUpdate(pos.below(2), CoreAE.SECURITY.get().defaultBlockState());
        controller = (NetworkMachine) level.getBlockEntity(pos.below(2));
        controller.interact(owner, ItemStack.EMPTY);
    }

    public boolean tick(ServerPlayer owner, ServerPlayer guest) {
        if (++ticks > 250) throw new AssertionError("Wireless access controller did not come online");
        if (controller.getMainNode().getNode() == null || !controller.getMainNode().isActive()) return false;
        var own = WirelessGrid.inspect(tower, owner);
        if (own == null || own.getGrid() != controller.getMainNode().getGrid()) return false;
        dev.gtoceum.core.integration.ftb.QuestLogin.trade(owner);
        dev.gtoceum.core.integration.ftb.QuestLogin.trade(guest);
        if (PermissionsHelper.hasEditorPermission(owner) || PermissionsHelper.canPlayerEdit(guest))
            throw new AssertionError("Ordinary players can edit the quest book");
        var level = owner.level();
        var api = OpenPACServerAPI.get(level.getServer());
        var claims = api.getServerClaimsManager();
        var dim = level.dimension().identifier();
        var chunk = level.getChunkAt(tower.getBlockPos()).getPos();
        var board = level.getScoreboard();
        var team = board.addPlayerTeam("GridChecks");
        claims.claim(dim, owner.getUUID(), 0, chunk.x(), chunk.z(), false);
        try {
            if (api.getChunkProtection().hasChunkAccess(guest, dim, chunk.x(), chunk.z()))
                throw new AssertionError("Unrelated player entered a protected claim");
            expect(guest, false);
            var manager = FTBTeamsAPI.api().getManager();
            var party = (PartyTeam) manager.createPartyTeam(owner, "Workshop", "", Color4I.BLUE);
            party.invite(owner, List.of(new NameAndId(guest.getGameProfile())));
            party.join(guest);
            if (!TeamResearch.team(owner.getUUID()).equals(TeamResearch.team(guest.getUUID()))
                    || !WirelessGrid.belongsTo(tower.getOwner(), guest.getUUID()))
                throw new AssertionError("Team research or machine membership did not follow the party");
            if (!api.getChunkProtection().hasChunkAccess(guest, dim, chunk.x(), chunk.z()))
                throw new AssertionError("Joining the party did not grant access to the claim");
            expect(guest, false);
            board.addPlayerToTeam(owner.getScoreboardName(), team);
            board.addPlayerToTeam(guest.getScoreboardName(), team);
            owner.setShiftKeyDown(true);
            controller.interact(owner, ItemStack.EMPTY);
            owner.setShiftKeyDown(false);
            expect(guest, true);
            board.removePlayerFromTeam(guest.getScoreboardName());
            expect(guest, false);
            board.addPlayerToTeam(guest.getScoreboardName(), team);
            expect(guest, true);
            party.leave(guest.getUUID());
            expect(guest, false);
            if (TeamResearch.team(owner.getUUID()).equals(TeamResearch.team(guest.getUUID()))
                    || api.getChunkProtection().hasChunkAccess(guest, dim, chunk.x(), chunk.z()))
                throw new AssertionError("Leaving party retained access");
        } catch (CommandSyntaxException failure) {
            throw new AssertionError("Could not exercise FTB party membership", failure);
        } finally {
            owner.setShiftKeyDown(false);
            board.removePlayerTeam(team);
            claims.unclaim(dim, chunk.x(), chunk.z());
        }
        GtoceumCore.LOGGER.info("Team changes, claim access, editor permissions and ME controller revocation passed");
        return true;
    }

    private void expect(ServerPlayer guest, boolean allowed) {
        if ((WirelessGrid.inspect(tower, guest) != null) != allowed
                || MachineReadings.read(tower, guest).contains("nodes") != allowed
                || dev.gtoceum.core.integration.jade.GridReadings.read(guest, tower.getBlockPos(),
                        net.minecraft.core.Direction.UP).contains("mounts") != allowed)
            throw new AssertionError("Incorrect grid map or Jade access, expected " + allowed);
    }
}
