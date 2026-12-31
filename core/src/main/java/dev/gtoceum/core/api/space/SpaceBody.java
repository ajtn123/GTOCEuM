// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.space;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalInt;

/**
 * Progression metadata shared by a destination and its orbit. The planet records own physical
 * properties. Solar output values follow GTOCore 3121e23 and Ad Astra 1.15.21 planet data.
 * The pack assigns Saturn Ring the Titan orbit value and the Sun 256 at the surface, 512 in orbit.
 */
public enum SpaceBody {
    EARTH("stellaris", 0, Galaxy.SOLAR, 16, 32),
    MOON("stellaris", 1, Galaxy.SOLAR, 24, 0),
    MARS("stellaris", 2, Galaxy.SOLAR, 12, 0),
    VENUS(3, 8, 48),
    MERCURY(3, 64, 72),
    CERES(4, 8, 16),
    IO(5, 14, 24),
    GANYMEDE(5, 12, 24),
    ENCELADUS(6, 11, 22),
    TITAN(6, 6, 14),
    PLUTO(6, 7, 14),
    SATURN_RING(6, 14, 0),
    GLACIO("stellaris_far_orbits", 7, Galaxy.PROXIMA_CENTAURI, 14, 256),
    SOLAR_SURFACE(7, 256, 512),
    BARNARDA_C("stellaris_far_orbits", 8, Galaxy.BARNARDA, 48, 96);

    public enum Galaxy {
        SOLAR, PROXIMA_CENTAURI, BARNARDA, NONE;

        public Component displayName() {
            return Component.translatable("gtoceum_core.galaxy." + name().toLowerCase(Locale.ROOT));
        }
    }

    private static final Map<ResourceKey<Level>, SpaceBody> BY_LEVEL = new HashMap<>();
    static {
        for (var body : values()) {
            BY_LEVEL.put(body.surface, body);
            if (body.orbit != null) BY_LEVEL.put(body.orbit, body);
        }
    }

    private final String namespace;
    private final int tier;
    private final Galaxy galaxy;
    private final int surfacePower;
    private final int orbitPower;
    private final ResourceKey<Level> surface;
    private final @Nullable ResourceKey<Level> orbit;

    SpaceBody(int tier, int surfacePower, int orbitPower) {
        this("stellaris_far_orbits", tier, Galaxy.SOLAR, surfacePower, orbitPower);
    }

    SpaceBody(String namespace, int tier, Galaxy galaxy, int surfacePower, int orbitPower) {
        this.namespace = namespace;
        this.tier = tier;
        this.galaxy = galaxy;
        this.surfacePower = surfacePower;
        this.orbitPower = orbitPower;
        surface = tier == 0 ? Level.OVERWORLD : key(path());
        orbit = switch (path()) {
            case "moon", "mars", "saturn_ring" -> null;
            default -> key(path() + "_orbit");
        };
    }

    private ResourceKey<Level> key(String path) {
        return ResourceKey.create(Registries.DIMENSION, Identifier.fromNamespaceAndPath(namespace, path));
    }

    public String path() { return name().toLowerCase(Locale.ROOT); }
    public String translationKey() { return "planet." + namespace + "." + path(); }
    public int tier() { return tier; }
    public Galaxy galaxy() { return galaxy; }

    /** Mean stellar radius in Stellaris units (100 per AU). Moons share their parent planet's solar distance. */
    public int stellarDistance() {
        return switch (this) {
            case SOLAR_SURFACE -> 0;
            case MERCURY -> 39;
            case VENUS -> 72;
            case EARTH, MOON, GLACIO -> 100;
            case BARNARDA_C -> 30;
            case MARS -> 152;
            case CERES -> 277;
            case IO, GANYMEDE -> 520;
            case ENCELADUS, TITAN, SATURN_RING -> 954;
            case PLUTO -> 3950;
        };
    }

    /** Four units at Earth, rounded to the nearest quarter AU with a one-unit minimum. */
    public int dysonDistance() { return Math.max(1, (stellarDistance() + 12) / 25); }

    public int receiverCWU(int launches) {
        return Math.max(1, launches * dysonDistance() / 10);
    }

    public int launchTicks(int base) {
        return (int) Math.clamp((long) base * dysonDistance() / 4, 1, Integer.MAX_VALUE);
    }

    /** Distance between two dimensions in Stellaris units, or 0 if one of them is no space destination. */
    public static double routeDistance(ResourceKey<Level> from, ResourceKey<Level> to) {
        var a = of(from);
        var b = of(to);
        if (a == null || b == null || from == to) return 0;
        if (a == b) return 1;
        int ascent = (from == a.orbit ? 1 : 0) + (to == b.orbit ? 1 : 0);
        if (a.galaxy != b.galaxy) return 110 + 3 * (a.tier + b.tier) + ascent;
        int gap = Math.abs(a.stellarDistance() - b.stellarDistance());
        int local = (a == MOON || b == MOON) ? 3 : 0;
        return Math.max(3, gap + local) + ascent;
    }
    public ResourceKey<Level> surface() { return surface; }
    public @Nullable ResourceKey<Level> orbit() { return orbit; }

    /** Whether the mod with this destination is loaded. Works during registration. */
    public boolean installed() {
        return ModList.get().isLoaded(namespace);
    }

    public static @Nullable SpaceBody of(ResourceKey<Level> dimension) {
        return BY_LEVEL.get(dimension);
    }

    public static Galaxy galaxyOf(ResourceKey<Level> dimension) {
        var body = of(dimension);
        if (body != null) return body.galaxy;
        return dimension == Level.NETHER || dimension == Level.END ? Galaxy.SOLAR : Galaxy.NONE;
    }

    public static boolean isOrbit(ResourceKey<Level> dimension) {
        var body = of(dimension);
        return body != null && dimension == body.orbit;
    }

    public static OptionalInt solarPower(ResourceKey<Level> dimension) {
        var body = of(dimension);
        int power = body == null ? 0 : dimension == body.orbit ? body.orbitPower : body.surfacePower;
        return power == 0 ? OptionalInt.empty() : OptionalInt.of(power);
    }
}
