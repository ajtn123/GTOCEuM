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
    private record Progress(Set<String> scans, ResearchPoints points, Map<String, Long> work) {
        private static final Progress EMPTY = new Progress(Set.of(), ResearchPoints.EMPTY, Map.of());
        private static Progress create(UUID ignored) {
            return new Progress(new HashSet<>(), ResearchPoints.EMPTY, new HashMap<>());
        }
        private static final Codec<Progress> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.listOf().fieldOf("scans").forGetter(p -> p.scans.stream().sorted().toList()),
                ResearchPoints.CODEC.fieldOf("points").forGetter(Progress::points),
                Codec.unboundedMap(Codec.STRING, Codec.LONG).optionalFieldOf("work", Map.of()).forGetter(Progress::work))
                .apply(i, (scans, points, work) -> new Progress(new HashSet<>(scans), points, new HashMap<>(work))));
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
        var progress = teams.computeIfAbsent(team, Progress::create);
        boolean added = progress.scans.add(key);
        if (progress.scans.add(group) || added) setDirty();
    }

    public void credit(DataCrystal crystal) {
        credit(crystal.team(), crystal.points());
    }

    public void credit(UUID team, ResearchPoints reward) {
        var old = teams.computeIfAbsent(team, Progress::create);
        teams.put(team, new Progress(old.scans, old.points.plus(reward), old.work));
        setDirty();
    }

    public long work(UUID team, ResearchNode node) {
        return teams.getOrDefault(team, Progress.EMPTY).work.getOrDefault(node.getSerializedName(), 0L);
    }

    public void contribute(UUID team, ResearchNode node, long amount) {
        long remaining = node.requiredWork(this, team) - work(team, node);
        if (amount <= 0 || remaining <= 0 || !node.prerequisitesMet(this, team)) return;
        teams.computeIfAbsent(team, Progress::create).work.merge(node.getSerializedName(),
                Math.min(amount, remaining), Long::sum);
        setDirty();
    }
}
