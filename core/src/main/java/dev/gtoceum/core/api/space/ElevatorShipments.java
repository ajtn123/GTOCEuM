// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.space;

import com.gregtechceu.gtceu.api.capability.recipe.IO;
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

/** All elevators in a save share the team's ore shipment schedule, including unloaded modules. */
final class ElevatorShipments extends SavedData {
    private static final int INTERVAL = 5 * 60 * 20;

    private record Window(long until, boolean delivered) {
        static final Codec<Window> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.LONG.fieldOf("until").forGetter(Window::until),
                Codec.BOOL.fieldOf("delivered").forGetter(Window::delivered)).apply(i, Window::new));
    }

    static final Codec<ElevatorShipments> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Window.CODEC)
            .xmap(windows -> {
                var data = new ElevatorShipments();
                data.windows.putAll(windows);
                return data;
            }, data -> data.windows);
    private static final SavedDataType<ElevatorShipments> TYPE = new SavedDataType<>(
            GtoceumCore.id("elevator_shipments"), level -> new ElevatorShipments(), level -> CODEC);
    private final Map<UUID, Window> windows = new HashMap<>();

    static ElevatorShipments get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    long remaining(UUID team, long now, IO io) {
        var window = windows.get(team);
        if (window == null || io == IO.OUT && !window.delivered()) return 0;
        return Math.max(0, window.until() - now);
    }

    // Reserve on fuel consumption so other modules don't waste fuel. A lost job's reservation expires.
    // A successful delivery starts the full cooldown, even if a previous job stalled or unloaded.
    void record(UUID team, long now, IO io) {
        windows.put(team, new Window(now + INTERVAL, io == IO.OUT));
        setDirty();
    }
}
