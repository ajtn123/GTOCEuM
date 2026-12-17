// Adapted from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/integration/ftbquests/AdditionalTeamData.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Persist scheduled quest completion times by effective team in overworld saved data.
package dev.gtoceum.core.integration.ftb;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.gtoceum.core.GtoceumCore;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Completion clocks for scheduled FTB tasks, keyed by quest team and quest ID. */
final class QuestTaskTimes extends SavedData {
    record Stamp(long gameTimeSeconds, long wallTimeSeconds) {
        static final Codec<Stamp> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.LONG.optionalFieldOf("game_time", 0L).forGetter(Stamp::gameTimeSeconds),
                Codec.LONG.optionalFieldOf("wall_time", 0L).forGetter(Stamp::wallTimeSeconds))
                .apply(instance, Stamp::new));
    }

    private static final Codec<Map<UUID, Map<String, Stamp>>> DATA_CODEC = Codec.unboundedMap(
            UUIDUtil.STRING_CODEC, Codec.unboundedMap(Codec.STRING, Stamp.CODEC));
    private static final SavedDataType<QuestTaskTimes> TYPE = new SavedDataType<>(
            GtoceumCore.id("ftb_quest_task_times"), level -> new QuestTaskTimes(), level -> DATA_CODEC.xmap(
                    QuestTaskTimes::new, QuestTaskTimes::snapshot));

    private final Map<UUID, Map<String, Stamp>> teams = new HashMap<>();

    private QuestTaskTimes() {}

    private QuestTaskTimes(Map<UUID, Map<String, Stamp>> saved) {
        saved.forEach((team, quests) -> teams.put(team, new HashMap<>(quests)));
    }

    static QuestTaskTimes get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    @org.jetbrains.annotations.Nullable Stamp get(UUID team, long quest) {
        return teams.getOrDefault(team, Map.of()).get(Long.toUnsignedString(quest, 16));
    }

    void complete(UUID team, long quest, long gameTime, long wallTime) {
        if (team == null || quest == 0L) return;
        teams.computeIfAbsent(team, ignored -> new HashMap<>())
                .put(Long.toUnsignedString(quest, 16), new Stamp(gameTime, wallTime));
        setDirty();
    }

    private Map<UUID, Map<String, Stamp>> snapshot() {
        Map<UUID, Map<String, Stamp>> copy = new HashMap<>();
        teams.forEach((team, quests) -> copy.put(team, Map.copyOf(quests)));
        return copy;
    }
}
