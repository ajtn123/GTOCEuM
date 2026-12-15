// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 66e57625.
// Source: src/main/java/com/gtocore/common/saved/DysonSphereSavaedData.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Save galaxy totals with the overworld. Only loaded machines hold transient exclusive access.
package dev.gtoceum.core.api.space;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.EnumMap;

final class DysonSphere extends SavedData {
    static final int LIMIT = 100000;

    record State(int launches, int damage) {
        static final Codec<State> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.intRange(0, LIMIT).fieldOf("launches").forGetter(State::launches),
                Codec.intRange(0, 100).fieldOf("damage").forGetter(State::damage)).apply(i, State::new));

        boolean acceptsLaunch() { return launches < LIMIT || damage > 60; }

        State launch(int count) {
            if (!acceptsLaunch() || count < 1) return this;
            int repair = damage > 60 ? 1 : 0;
            return new State((int) Math.min(LIMIT, launches + (long) count - repair), repair == 1 ? 0 : damage);
        }

        State wear(float roll) {
            if (launches == 0 || roll >= 0.01 * (1 + launches / 128.0)) return this;
            return damage == 100 ? new State(launches - 1, 0) : new State(launches, damage + 1);
        }

        long power() {
            return (long) com.gregtechceu.gtceu.api.GTValues.V[com.gregtechceu.gtceu.api.GTValues.MAX] *
                    launches * (50 - Math.max(0, damage - 60)) / 50;
        }
    }

    static final Codec<DysonSphere> CODEC = Codec.unboundedMap(
            Codec.STRING.xmap(SpaceBody.Galaxy::valueOf, SpaceBody.Galaxy::name), State.CODEC)
            .xmap(map -> {
                var data = new DysonSphere();
                data.states.putAll(map);
                return data;
            }, data -> data.states);
    private static final SavedDataType<DysonSphere> TYPE = new SavedDataType<>(
            GtoceumCore.id("dyson_spheres"), level -> new DysonSphere(), level -> CODEC);
    private final EnumMap<SpaceBody.Galaxy, State> states = new EnumMap<>(SpaceBody.Galaxy.class);
    private final EnumMap<SpaceBody.Galaxy, ElectricMultiblockMachine> users = new EnumMap<>(SpaceBody.Galaxy.class);

    static DysonSphere get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    State state(ServerLevel level) {
        return states.getOrDefault(SpaceBody.galaxyOf(level.dimension()), new State(0, 0));
    }

    void update(ServerLevel level, State state) {
        if (state.equals(state(level))) return;
        states.put(SpaceBody.galaxyOf(level.dimension()), state);
        setDirty();
    }

    boolean available(ServerLevel level, ElectricMultiblockMachine machine) {
        var current = users.get(SpaceBody.galaxyOf(level.dimension()));
        return current == null || current == machine || current.isRemoved() || !current.isFormed() ||
                current.getRecipeLogic().getLastRecipe() == null || current.getRecipeLogic().isIdle();
    }

    boolean claim(ServerLevel level, ElectricMultiblockMachine machine) {
        if (!available(level, machine)) return false;
        users.put(SpaceBody.galaxyOf(level.dimension()), machine);
        return true;
    }

    void release(ServerLevel level, ElectricMultiblockMachine machine) {
        users.remove(SpaceBody.galaxyOf(level.dimension()), machine);
    }
}
