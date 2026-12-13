// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.research;

import com.gregtechceu.gtceu.common.machine.owner.MachineOwner;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.gtoceum.core.GtoceumCore;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.neoforged.fml.ModList;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** One research history per effective team across all dimensions. No live machine or registry references are saved. */
public final class TeamResearch extends SavedData {
    private record Progress(Set<String> scans, ResearchPoints points) {
        private static final Progress EMPTY = new Progress(Set.of(), ResearchPoints.EMPTY);
        private static final Codec<Progress> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.listOf().fieldOf("scans").forGetter(p -> p.scans.stream().sorted().toList()),
                ResearchPoints.CODEC.fieldOf("points").forGetter(Progress::points))
                .apply(i, (scans, points) -> new Progress(new HashSet<>(scans), points)));
    }

    public static final Codec<TeamResearch> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Progress.CODEC)
            .xmap(TeamResearch::new, data -> data.teams);
    private static final SavedDataType<TeamResearch> TYPE = new SavedDataType<>(
            GtoceumCore.id("team_research"), level -> new TeamResearch(Map.of()), level -> CODEC);
    private final Map<UUID, Progress> teams;

    private TeamResearch(Map<UUID, Progress> teams) {
        this.teams = new HashMap<>(teams);
    }

    public static TeamResearch get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public static UUID team(UUID player) {
        if (player == null || MachineOwner.EMPTY.equals(player)) return null;
        return ModList.get().isLoaded("ftbteams") ? Parties.effectiveTeam(player) : player;
    }

    private static final class Parties {
        static UUID effectiveTeam(UUID player) {
            var api = dev.ftb.mods.ftbteams.api.FTBTeamsAPI.api();
            if (!api.isManagerLoaded()) return null;
            return api.getManager().getTeamForPlayerID(player).map(team -> team.getId()).orElse(player);
        }
    }

    public boolean scanned(UUID team, String key) {
        return teams.getOrDefault(team, Progress.EMPTY).scans.contains(key);
    }

    public ResearchPoints points(UUID team) {
        return teams.getOrDefault(team, Progress.EMPTY).points;
    }

    public void recordScan(UUID team, String key, String group) {
        var progress = teams.computeIfAbsent(team, id -> new Progress(new HashSet<>(), ResearchPoints.EMPTY));
        if (progress.scans.add(key) | progress.scans.add(group)) setDirty();
    }

    public void credit(DataCrystal crystal) {
        var old = teams.get(crystal.team());
        var scans = old == null ? new HashSet<String>() : old.scans;
        teams.put(crystal.team(), new Progress(scans, points(crystal.team()).plus(crystal.points())));
        setDirty();
    }
}
