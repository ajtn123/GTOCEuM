// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.space;

import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import dev.gtoceum.core.common.data.GTOMaterials;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

public final class AlfheimOresTest {
    private AlfheimOresTest() {}

    /** Alfheim's veins place ores in livingrock, and each of their materials has that ore. */
    public static void check(GameTestHelper helper) {
        var alfheim = ResourceKey.create(Registries.DIMENSION, Identifier.parse("masterfulbotany:alfheim"));
        var prefix = PlanetaryOres.prefix(alfheim);
        helper.assertTrue(prefix != null && PlanetaryOres.prefix(Level.NETHER) == null, "Alfheim has its own ore prefix");
        for (var material : PlanetaryMaterials.forAlfheim())
            helper.assertTrue(ChemicalHelper.getBlock(prefix, material.get()) != null, "Missing ore of " + material.getId());
        helper.assertTrue(ChemicalHelper.getBlock(prefix, GTOMaterials.Tartarite.get()) == null, "Other ores stay out");
        var veins = helper.getLevel().registryAccess().lookupOrThrow(GTRegistries.Keys.ORE_VEIN).listElements()
                .filter(entry -> entry.value().dimensionFilter().contains(alfheim)).toList();
        helper.assertValueEqual(veins.size(), 6, "Alfheim's veins");
        helper.succeed();
    }
}
