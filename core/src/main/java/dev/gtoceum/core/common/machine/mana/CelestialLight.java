// Adapted from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef:
// src/main/java/com/gtocore/common/machine/mana/CelestialHandler.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - A store of light that its machine keeps, rather than amounts passed in and out. Adding to a nearly full store does
//   not overflow.
// - Any kind of light is taken in GTOCore's order: sunlight, moonlight, void flux, then Stellarm.
// - Stellarm is gathered in orbit. The Void dimension is not in the pack, and the Otherside has no rate of its own.
package dev.gtoceum.core.common.machine.mana;

import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.utils.FormattingUtil;
import dev.gtoceum.core.api.space.SpaceBody;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** The light a celestial machine has gathered, by kind. */
public abstract class CelestialLight {
    /** Recipe data: the light a recipe spends. */
    public static final String SOLARIS = "solaris", LUNARA = "lunara", VOIDFLUX = "voidflux", STELLARM = "stellarm";
    /** Recipe data: light of any kind that a recipe spends. */
    public static final String ANY = "any";
    public static final List<String> KINDS = List.of(SOLARIS, LUNARA, VOIDFLUX, STELLARM);
    public static final int INTERVAL = 10;
    private static final int GAIN = 10;

    private final long capacity;

    protected CelestialLight(long capacity) { this.capacity = capacity; }

    public abstract long held(String kind);

    protected abstract void set(String kind, long amount);

    public long total() {
        long total = 0;
        for (var kind : KINDS) total = saturated(total, held(kind));
        return total;
    }

    private static long saturated(long a, long b) { return a > Long.MAX_VALUE - b ? Long.MAX_VALUE : a + b; }

    public void add(String kind, long amount) { set(kind, Math.min(capacity, saturated(held(kind), amount))); }

    /** One gathering, every {@link #INTERVAL} ticks, of the light the level has now. */
    public void gather(Level level, long multiple) {
        if (SpaceBody.isOrbit(level.dimension())) add(STELLARM, 4 * GAIN * multiple);
        else if (level.dimension() == Level.END) add(VOIDFLUX, GAIN * multiple);
        else if (level.dimension() == ManaCondenserMachine.ALFHEIM) add(sky(level), 2 * GAIN * multiple);
        else if (level.dimensionType().hasSkyLight()) add(sky(level), GAIN * multiple);
    }

    private static String sky(Level level) { return level.isBrightOutside() ? SOLARIS : LUNARA; }

    /** How many times the recipe's light is held. A recipe that spends none is for another machine. */
    public long parallel(GTRecipe recipe) {
        long parallel = Long.MAX_VALUE;
        for (var kind : KINDS) {
            int cost = recipe.data.getIntOr(kind, 0);
            if (cost > 0) parallel = Math.min(parallel, held(kind) / cost);
        }
        int any = recipe.data.getIntOr(ANY, 0);
        if (any > 0) parallel = Math.min(parallel, total() / any);
        return parallel == Long.MAX_VALUE ? 0 : parallel;
    }

    /** Why the recipe cannot run this many times on the light held, or null when it can. */
    public @Nullable Component shortage(GTRecipe recipe, long parallel) {
        for (var kind : KINDS) {
            long cost = recipe.data.getIntOr(kind, 0) * parallel;
            if (held(kind) < cost) return shortage(kind, held(kind), cost);
        }
        long any = recipe.data.getIntOr(ANY, 0) * parallel;
        return total() < any ? shortage(ANY, total(), any) : null;
    }

    private static Component shortage(String kind, long held, long cost) {
        return Component.translatable("gtoceum_core.machine.celestial_condenser.short." + kind,
                FormattingUtil.formatNumbers(held), FormattingUtil.formatNumbers(cost));
    }

    /** Takes the recipe's light, or nothing when there is too little. */
    public boolean spend(GTRecipe recipe, long parallel) {
        if (shortage(recipe, parallel) != null) return false;
        for (var kind : KINDS) {
            long cost = recipe.data.getIntOr(kind, 0) * parallel;
            if (cost > 0) set(kind, held(kind) - cost);
        }
        long any = recipe.data.getIntOr(ANY, 0) * parallel;
        for (var kind : KINDS) {
            long taken = Math.min(any, held(kind));
            if (taken > 0) set(kind, held(kind) - taken);
            any -= taken;
        }
        return true;
    }
}
