// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.space;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;
import org.exodusstudio.stellaris.common.data.PlanetsData;
import org.exodusstudio.stellaris.common.utils.OxygenUtils;

import java.util.OptionalDouble;

/** Read the current Stellaris data on demand, including changes made by datapack reloads. */
public final class SpaceEnvironment {
    private SpaceEnvironment() {}

    public static OptionalDouble gravity(ResourceKey<Level> dimension) {
        return ModList.get().isLoaded("stellaris") ? Stellaris.gravity(dimension) : OptionalDouble.empty();
    }

    public static boolean satisfiesGravity(ResourceKey<Level> dimension, boolean zero) {
        return zero ? SpaceBody.isOrbit(dimension) : dimension == SpaceBody.SOLAR_SURFACE.surface();
    }

    /** Solar Surface has no skylight. Use the saved storm flag, which also responds immediately to /weather. */
    public static boolean solarStorm(Level level) {
        return level instanceof ServerLevel server && level.dimension() == SpaceBody.SOLAR_SURFACE.surface()
                && server.getWeatherData().isRaining();
    }

    public static boolean vacuum(Level level, BlockPos pos) {
        return SpaceBody.isOrbit(level.dimension()) && ModList.get().isLoaded("stellaris") &&
                !Stellaris.oxygenated(level, pos);
    }

    private static final class Stellaris {
        static OptionalDouble gravity(ResourceKey<Level> dimension) {
            var planet = PlanetsData.getPlanet(dimension);
            return planet == null ? OptionalDouble.empty() : OptionalDouble.of(planet.gravity());
        }

        static boolean oxygenated(Level level, BlockPos pos) {
            return OxygenUtils.isOxygenated(level, pos);
        }
    }
}
