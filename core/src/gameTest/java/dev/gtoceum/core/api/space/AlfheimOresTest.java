// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.space;

import cc.aoii.mineralogy.Mineralogy;
import cc.aoii.mineralogy.NativeLayer;
import cc.aoii.mineralogy.gto.HostMaterials;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.common.data.GTMaterialBlocks;
import dev.gtoceum.core.common.data.GTOMaterials;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import java.util.Set;
import java.util.stream.Collectors;

public final class AlfheimOresTest {
    private AlfheimOresTest() {}

    /** Core uses livingrock ores. Mineralogy's other pool places Masterful Botany blocks directly. */
    public static void check(GameTestHelper helper) {
        var alfheim = ResourceKey.create(Registries.DIMENSION, Identifier.parse("masterfulbotany:alfheim"));
        var prefix = PlanetaryOres.prefix(alfheim);
        helper.assertTrue(prefix != null && PlanetaryOres.prefix(Level.NETHER) == null, "Alfheim has its own ore prefix");
        var host = TagPrefix.ORES.get(prefix).stoneType().get();
        helper.assertTrue(BuiltInRegistries.BLOCK.getKey(host.getBlock()).equals(Identifier.parse("botania:livingrock")),
                "Alfheim minerals use Livingrock");
        var registered = GTMaterialBlocks.MATERIAL_BLOCKS.row(prefix);
        helper.assertTrue(registered.keySet().equals(Set.copyOf(HostMaterials.resolve("alfheim"))),
                "Livingrock registrations must match the material allowlist");
        helper.assertTrue(ChemicalHelper.getBlock(prefix, GTOMaterials.Tartarite.get()) == null, "Other ores stay out");
        var veins = helper.getLevel().registryAccess().lookupOrThrow(GTRegistries.Keys.ORE_VEIN).listElements()
                .filter(entry -> entry.value().dimensionFilter().contains(alfheim)).toList();
        helper.assertValueEqual(veins.size(), 11, "Alfheim's veins");
        helper.assertTrue(veins.stream().allMatch(entry -> entry.key().identifier().getNamespace().equals(Mineralogy.ID)),
                "Mineralogy owns the Alfheim catalog");
        var livingrock = veins.stream().filter(entry -> !(entry.value().layer() instanceof NativeLayer)).toList();
        helper.assertTrue(livingrock.stream().map(entry -> entry.key().identifier().getPath()).collect(Collectors.toSet())
                .equals(Set.of("alfheim/heart", "alfheim/beryl", "alfheim/mana", "alfheim/agate",
                        "alfheim/sky", "alfheim/flame", "alfheim/ley")), "Livingrock veins");
        for (var entry : livingrock) {
            var vein = entry.value();
            var materials = vein.veinGenerator().getAllMaterials();
            helper.assertTrue(vein.layer().getTarget().test(host, helper.getLevel().getRandom()) &&
                    !materials.isEmpty() && registered.keySet().containsAll(materials),
                    "Missing Livingrock host or ore in " + entry.key());
        }
        var nativeVeins = veins.stream().filter(entry -> entry.value().layer() instanceof NativeLayer).toList();
        helper.assertTrue(nativeVeins.stream().map(entry -> entry.key().identifier().getPath()).collect(Collectors.toSet())
                .equals(Set.of("alfheim/dragonstone", "alfheim/elementium", "alfheim/gold", "alfheim/harvest")),
                "Masterful Botany veins");
        var goldenFields = Identifier.parse("masterfulbotany:golden_fields");
        var extra = nativeVeins.stream().filter(entry ->
                entry.key().identifier().getPath().equals("alfheim/harvest")).findFirst().orElseThrow();
        helper.assertTrue(extra.value().biomes().size() == 1 &&
                        extra.value().biomes().get(0).getKey().identifier().equals(goldenFields) &&
                        extra.value().veinGenerator().getAllBlocks().stream().anyMatch(state ->
                                BuiltInRegistries.BLOCK.getKey(state.getBlock()).equals(Identifier.parse("masterfulbotany:gold_ore"))),
                "Extra Alfheim gold only competes in Golden Fields");
        helper.succeed();
    }
}
