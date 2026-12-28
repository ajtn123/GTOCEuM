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
            // Each of the four pylons is an Arcane Pedestal displaying a GregTech field generator.
            var generators = new java.util.IdentityHashMap<net.minecraft.world.item.Item, Integer>();
            var tiers = com.gregtechceu.gtceu.common.data.GTItems.FIELD_GENERATORS;
            for (int tier = 1; tier < tiers.length; tier++) {
                if (tiers[tier] != null) generators.put(tiers[tier].asItem(), tier);
            }
            com.arsmeteorites.arsmeteorites.common.RecipeRegistry.setFieldGenerators(
                    item -> generators.getOrDefault(item, 0));
            com.arsmeteorites.arsmeteorites.common.RecipeRegistry.setPlacementPolicy(MineAccess::meteorite);
            com.arsmeteorites.arsmeteorites.common.RecipeRegistry.setSurveyProvider(
                    id -> DimensionRecords.stack(ResourceKey.create(Registries.DIMENSION, id)));
        }
    }
}
