// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.space;

import cc.aoii.mineralogy.MineralCatalog;
import cc.aoii.mineralogy.VeinPools;
import com.gregtechceu.gtceu.api.data.chemical.material.Material;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import java.util.stream.Stream;

/** Dimension-wide mining uses material entries from unrestricted veins. Keep repeated occurrences for the Void Miner. */
public record IndustrialOre(Material material, int share) {
    public static Stream<IndustrialOre> in(RegistryAccess registries, ResourceKey<Level> dimension) {
        return registries.lookupOrThrow(GTRegistries.Keys.ORE_VEIN).listElements()
                .map(holder -> holder.value())
                .filter(vein -> vein.dimensionFilter().contains(dimension) && !VeinPools.restricted(vein))
                .flatMap(vein -> vein.veinGenerator().getAllEntries().stream())
                .filter(entry -> entry.chance() > 0)
                .flatMap(entry -> entry.vein().right().stream()
                        .filter(material -> !MineralCatalog.isSpecimen(material))
                        .map(material -> new IndustrialOre(material, entry.chance())));
    }
}
