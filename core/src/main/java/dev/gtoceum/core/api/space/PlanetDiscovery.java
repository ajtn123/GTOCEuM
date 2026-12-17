// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.space;

import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.api.research.ResearchPoints;
import dev.gtoceum.core.api.research.ResearchTag;
import dev.gtoceum.core.api.research.TeamResearch;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.UUID;
import java.util.function.Supplier;

/** Persistent team scan keys and a private, transient player view for the destination screen. */
@EventBusSubscriber(modid = GtoceumCore.ID)
public final class PlanetDiscovery {
    private static final DeferredRegister<AttachmentType<?>> TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, GtoceumCore.ID);
    private static final Supplier<AttachmentType<Integer>> DISCOVERED = TYPES.register("discovered_planets",
            () -> AttachmentType.builder(() -> 0).sync((owner, recipient) -> owner == recipient, ByteBufCodecs.VAR_INT).build());

    private PlanetDiscovery() {}

    public static void register(IEventBus bus) {
        TYPES.register(bus);
    }

    private static String key(SpaceBody body) {
        return "planet/" + body.surface().identifier();
    }

    public static boolean unlocked(TeamResearch progress, UUID team, SpaceBody body) {
        return body == SpaceBody.EARTH || team != null && progress.scanned(team, key(body));
    }

    public static long points(SpaceBody body) { return 1L << body.tier(); }

    public static boolean unlock(TeamResearch progress, UUID team, SpaceBody body) {
        if (team == null || unlocked(progress, team, body)) return false;
        progress.recordScan(team, key(body), "planet/" + body.galaxy().name());
        // ExResearchManager.triggerPlanetaryResearch awards 2^tier on the first unlock.
        progress.credit(team, ResearchPoints.of(ResearchTag.INTERSTELLAR_ENGINEERING, points(body)));
        return true;
    }

    public static boolean unlocked(Player player, SpaceBody body) {
        if (player instanceof ServerPlayer server) {
            return unlocked(TeamResearch.get(server.level()), TeamResearch.team(server.getUUID()), body);
        }
        return body == SpaceBody.EARTH || (player.getData(DISCOVERED.get()) & (1 << body.ordinal())) != 0;
    }

    /** Recompute after login, changing party or completing a scan. Only changes are sent. */
    @SubscribeEvent
    public static void sync(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 20 != 1) return;
        var team = TeamResearch.team(player.getUUID());
        var data = TeamResearch.get(player.level());
        int mask = 0;
        for (var body : SpaceBody.values()) {
            if (unlocked(data, team, body)) mask |= 1 << body.ordinal();
        }
        if (player.getData(DISCOVERED.get()) != mask) player.setData(DISCOVERED.get(), mask);
    }
}
