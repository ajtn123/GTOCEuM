// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.mining;

import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.api.recipe.DimensionRecords;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

/** The ritual and JEI use the same dimension-specific item that a World Data Scanner writes locally. */
@EventBusSubscriber(modid = GtoceumCore.ID)
public final class MeteoriteSurveys {
    private MeteoriteSurveys() {}

    @SubscribeEvent
    public static void setup(FMLCommonSetupEvent event) {
        if (ModList.get().isLoaded("arsmeteorites")) event.enqueueWork(Ars::install);
    }

    private static final class Ars {
        static void install() {
            com.arsmeteorites.arsmeteorites.common.RecipeRegistry.setPlacementPolicy(MineAccess::meteorite);
            com.arsmeteorites.arsmeteorites.common.RecipeRegistry.setSurveyProvider(
                    id -> DimensionRecords.stack(ResourceKey.create(Registries.DIMENSION, id)));
        }
    }
}
