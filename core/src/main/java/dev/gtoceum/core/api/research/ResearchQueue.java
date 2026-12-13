// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore) at c63ceb70:
// src/main/java/com/gtocore/api/research/TeamDataCenterSavedData.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Store each controller's assigned node with its team and position in overworld SavedData.
package dev.gtoceum.core.api.research;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.gtoceum.core.GtoceumCore;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** One slot per data center. Unloaded centers keep their assignment without holding a chunk ticket. */
public final class ResearchQueue extends SavedData {
    public record Slot(UUID team, GlobalPos position, Optional<ResearchNode> target) {
        private static final Codec<Slot> CODEC = RecordCodecBuilder.create(i -> i.group(
                UUIDUtil.CODEC.fieldOf("team").forGetter(Slot::team),
                GlobalPos.CODEC.fieldOf("position").forGetter(Slot::position),
                StringRepresentable.fromEnum(ResearchNode::values).optionalFieldOf("target").forGetter(Slot::target))
                .apply(i, Slot::new));
    }

    public static final Codec<ResearchQueue> CODEC = Slot.CODEC.listOf()
            .xmap(ResearchQueue::new, queue -> List.copyOf(queue.slots.values()));
    private static final SavedDataType<ResearchQueue> TYPE = new SavedDataType<>(
            GtoceumCore.id("research_queue"), level -> new ResearchQueue(List.of()), level -> CODEC);
    private final Map<GlobalPos, Slot> slots = new LinkedHashMap<>();

    private ResearchQueue(List<Slot> saved) {
        for (var slot : saved) slots.put(slot.position(), slot);
    }

    public static ResearchQueue get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public List<Slot> slots(UUID team) {
        return slots.values().stream().filter(slot -> slot.team().equals(team)).toList();
    }

    public Slot bind(UUID team, GlobalPos position) {
        var slot = slots.get(position);
        if (slot == null || !slot.team().equals(team)) {
            slot = new Slot(team, position, Optional.empty());
            slots.put(position, slot);
            setDirty();
        }
        return slot;
    }

    public void remove(GlobalPos position) {
        if (slots.remove(position) != null) setDirty();
    }

    public boolean start(UUID team, GlobalPos position, ResearchNode node, TeamResearch history) {
        var slot = slots.get(position);
        if (slot == null || !slot.team().equals(team) || slot.target().isPresent() ||
                !node.prerequisitesMet(history, team) || history.work(team, node) >= node.requiredWork(history, team)) {
            return false;
        }
        slots.put(position, new Slot(team, position, Optional.of(node)));
        setDirty();
        return true;
    }

    public boolean cancel(UUID team, GlobalPos position) {
        var slot = slots.get(position);
        if (slot == null || !slot.team().equals(team) || slot.target().isEmpty()) return false;
        slots.put(position, new Slot(team, position, Optional.empty()));
        setDirty();
        return true;
    }
}
