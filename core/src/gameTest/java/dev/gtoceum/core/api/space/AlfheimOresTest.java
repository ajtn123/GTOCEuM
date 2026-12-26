// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.space;

import cc.aoii.mineralogy.Mineralogy;
import cc.aoii.mineralogy.gto.HostMaterials;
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

    /** Core uses livingrock ores. Mineralogy's other pool places Masterful Botany blocks directly. */
    public static void check(GameTestHelper helper) {
        var alfheim = ResourceKey.create(Registries.DIMENSION, Identifier.parse("masterfulbotany:alfheim"));
        var prefix = PlanetaryOres.prefix(alfheim);
        helper.assertTrue(prefix != null && PlanetaryOres.prefix(Level.NETHER) == null, "Alfheim has its own ore prefix");
        for (var material : HostMaterials.resolve("alfheim"))
            helper.assertTrue(ChemicalHelper.getBlock(prefix, material) != null, "Missing ore of " + material);
        helper.assertTrue(ChemicalHelper.getBlock(prefix, GTOMaterials.Tartarite.get()) == null, "Other ores stay out");
        var veins = helper.getLevel().registryAccess().lookupOrThrow(GTRegistries.Keys.ORE_VEIN).listElements()
                .filter(entry -> entry.value().dimensionFilter().contains(alfheim)).toList();
        helper.assertValueEqual(veins.size(), 10, "Alfheim's veins");
        helper.assertTrue(veins.stream().allMatch(entry -> entry.key().identifier().getNamespace().equals(Mineralogy.ID)),
                "Mineralogy owns the Alfheim catalog");
        helper.assertValueEqual(veins.stream().filter(entry ->
                entry.key().identifier().getPath().startsWith("alfheim/minerals/")).count(), 6L, "Livingrock veins");
        var nativeVeins = veins.stream().filter(entry ->
                entry.key().identifier().getPath().startsWith("alfheim/botany/")).toList();
        helper.assertValueEqual(nativeVeins.size(), 4, "Masterful Botany veins");
        var goldenFields = Identifier.parse("masterfulbotany:golden_fields");
        var extra = nativeVeins.stream().filter(entry ->
                entry.key().identifier().getPath().equals("alfheim/botany/extra_gold")).findFirst().orElseThrow();
        helper.assertTrue(extra.value().biomes().size() == 1 &&
                        extra.value().biomes().get(0).getKey().identifier().equals(goldenFields),
                "Extra Alfheim gold only competes in Golden Fields");
        helper.succeed();
    }
}
