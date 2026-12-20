// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/common/saved/VirtualCoinSavedData.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: A codec instead of hand-written tags, and no lock because only the server thread uses it.
package dev.gtoceum.core.common.trade;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.config.GTORules;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** How many virtual coins each team has mined. Every coin takes more work than the one before it. */
public final class VirtualCoins extends SavedData {
    private record Progress(long work, long mined) {
        static final Progress NONE = new Progress(0, 0);
        static final Codec<Progress> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.LONG.fieldOf("work").forGetter(Progress::work),
                Codec.LONG.fieldOf("mined").forGetter(Progress::mined)).apply(instance, Progress::new));
    }

    private static final Codec<VirtualCoins> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Progress.CODEC)
            .xmap(VirtualCoins::new, data -> data.teams);
    private static final SavedDataType<VirtualCoins> TYPE = new SavedDataType<>(
            GtoceumCore.id("virtual_coins"), level -> new VirtualCoins(Map.of()), level -> CODEC);

    private final Map<UUID, Progress> teams;

    private VirtualCoins(Map<UUID, Progress> teams) { this.teams = new HashMap<>(teams); }

    public static VirtualCoins get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    /** The first coin is free. */
    static long cost(long mined) { return GTORules.VIRTUAL_COIN_COST.get() * (mined + 1) * mined; }

    private Progress of(UUID team) { return teams.getOrDefault(team, Progress.NONE); }

    public long mined(UUID team) { return of(team).mined; }

    /** The work still missing for the next coin. */
    public long missing(UUID team) {
        var progress = of(team);
        return cost(progress.mined) - progress.work;
    }

    /** Adds work and returns how many coins it finished. */
    public long work(UUID team, long amount) {
        var progress = of(team);
        long work = progress.work + amount, mined = progress.mined;
        while (work >= cost(mined)) work -= cost(mined++);
        teams.put(team, new Progress(work, mined));
        setDirty();
        return mined - progress.mined;
    }
}
