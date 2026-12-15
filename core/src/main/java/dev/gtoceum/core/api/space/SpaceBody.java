// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.space;

import net.minecraft.core.registries.Registries;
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
    SATURN_RING(6, 0, 0),
    GLACIO("stellaris_far_orbits", 7, Galaxy.PROXIMA_CENTAURI, 14, 256),
    SOLAR_SURFACE(7, 0, 0),
    BARNARDA_C("stellaris_far_orbits", 8, Galaxy.BARNARDA, 48, 96);

    public enum Galaxy { SOLAR, PROXIMA_CENTAURI, BARNARDA, NONE }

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
    public ResourceKey<Level> surface() { return surface; }
    public @Nullable ResourceKey<Level> orbit() { return orbit; }

    /** Registration-time check. Mars exists in Stellaris 2.1 but not in the 2.0.11 pack pin. */
    public boolean installed() {
        var mod = ModList.get().getModFileById(namespace);
        return mod != null && mod.getFile().getContents().containsFile("data/" + namespace + "/planets/" + path() + ".json");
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
