// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.space;

import dev.gtoceum.core.GtoceumCore;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

final class PelaraTest {
    static void check(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        // The test level itself is flat. Exercise the same normal world preset as a new save.
        var generator = (NoiseBasedChunkGenerator) WorldPresets.getNormalOverworld(registries).generator();
        var biomes = (MultiNoiseBiomeSource) generator.getBiomeSource();
        var settings = generator.generatorSettings();
        helper.assertTrue(settings.is(NoiseGeneratorSettings.OVERWORLD) && settings.value().seaLevel() == 63,
                "Pelara keeps the Overworld settings key and sea level");
        registries.lookupOrThrow(Registries.DENSITY_FUNCTION).getOrThrow(
                ResourceKey.create(Registries.DENSITY_FUNCTION, GtoceumCore.id("pelara/continents")));

        int oceans = 0;
        int points = 0;
        for (long seed : new long[]{271828L, 1234L, 7919L, 987654321L}) {
            var sampler = RandomState.create(settings.value(), registries.lookupOrThrow(Registries.NOISE), seed).sampler();
            // A sparse surface sample avoids counting unrelated vertical cave biomes.
            for (int x = -14; x < 14; x++) {
                for (int z = -14; z < 14; z++) {
                    var p = sampler.sample(x * 128 + 4, 16, z * 128 + 4);
                    var surface = new Climate.TargetPoint(p.temperature(), p.humidity(), p.continentalness(), p.erosion(), 0, p.weirdness());
                    if (biomes.getNoiseBiome(surface).is(BiomeTags.IS_OCEAN)) oceans++;
                    points++;
                }
            }
        }
        helper.assertTrue(oceans * 100 >= 65 * points && oceans * 100 <= 75 * points,
                "Pelara ocean coverage " + oceans + "/" + points);
    }
}
