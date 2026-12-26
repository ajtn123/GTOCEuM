// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.space;

import cc.aoii.mineralogy.gto.MeteoriteFeature;
import cc.aoii.mineralogy.gto.MeteoriteFeature.Deposit;
import cc.aoii.mineralogy.gto.SolarSurfaceBlobFeature;
import cc.aoii.mineralogy.gto.VeinPack;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.common.data.GTOMaterials;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jetbrains.annotations.Nullable;

/** Bind Mineralogy's special deposits to Core's feature IDs and optional meteorite palettes. */
public final class SpaceDeposits {
    private SpaceDeposits() {}

    public static void register(IEventBus bus) {
        if (!VeinPack.STELLARIS.enabled()) return;
        DeferredRegister<Feature<?>> features = DeferredRegister.create(Registries.FEATURE, GtoceumCore.ID);
        features.register("meteorite", () -> new MeteoriteFeature(
                ModList.get().isLoaded("arsmeteorites") ? Ars::select : random -> null));
        features.register("solar_surface_blob", () -> new SolarSurfaceBlobFeature(
                SpaceBody.SOLAR_SURFACE.surface(), () -> GTOMaterials.Tartarite));
        features.register(bus);
    }

    private static final class Ars {
        @Nullable
        static Deposit select(RandomSource random) {
            var palettes = com.arsmeteorites.arsmeteorites.common.RecipeRegistry.getAllTypes();
            if (palettes.isEmpty()) return null;
            int index = random.nextInt(palettes.size());
            for (var palette : palettes) {
                if (index-- == 0) {
                    return new Deposit(palette.model(), palette.meteorites(), palette.weights(),
                            palette.totalWeight(), palette.layer());
                }
            }
            return null;
        }
    }
}
