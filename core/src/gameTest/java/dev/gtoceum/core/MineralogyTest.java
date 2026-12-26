// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import cc.aoii.mineralogy.Mineralogy;
import cc.aoii.mineralogy.MineralogyAddon;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.chemical.material.properties.PropertyKey;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.data.worldgen.GTOreDefinition;
import com.gregtechceu.gtceu.api.data.worldgen.IWorldGenLayer;
import com.gregtechceu.gtceu.api.data.worldgen.WorldGeneratorUtils.WeightedVein;
import com.gregtechceu.gtceu.api.data.worldgen.ores.OreGenerationProvider;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.common.data.GTMaterialBlocks;
import com.gregtechceu.gtceu.config.ConfigHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;
import net.neoforged.fml.ModList;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class MineralogyTest {
    private MineralogyTest() {}

    static void check(GameTestHelper helper) {
        helper.assertTrue(OreGenerationProvider.get() instanceof MineralogyAddon, "Mineralogy owns ore generation");
        blocks(helper);
        selection(helper);
        placements(helper);
        helper.succeed();
    }

    private static void blocks(GameTestHelper helper) {
        for (var material : GTRegistries.MATERIALS) {
            if (!material.hasProperty(PropertyKey.ORE)) continue;
            var indicator = GTMaterialBlocks.SURFACE_ROCK_BLOCKS.get(material);
            helper.assertTrue(indicator != null && indicator.getId().equals(
                    material.getResourceLocation().withSuffix("_indicator")), "Missing indicator for " + material);
            for (var host : TagPrefix.ORES.keySet()) {
                var ore = GTMaterialBlocks.MATERIAL_BLOCKS.get(host, material);
                if (host.isIgnored(material)) {
                    helper.assertTrue(ore == null, "Ignored pair registered for " + host.name + " and " + material);
                    continue;
                }
                var prefix = host == TagPrefix.ore.value() ? "" : host.name + "_";
                var expected = Identifier.fromNamespaceAndPath(material.getModid(), prefix + material.getName() + "_ore");
                helper.assertTrue(ore != null && expected.equals(ore.getId()) &&
                        expected.equals(BuiltInRegistries.ITEM.getKey(ore.get().asItem())), "Missing ore pair " + expected);
            }
        }
        if (ModList.get().isLoaded("stellaris")) {
            var sand = BuiltInRegistries.BLOCK.getValue(Identifier.parse("stellaris:moon_sand"));
            helper.assertTrue(ChemicalHelper.getOrePrefix(sand.defaultBlockState()).isEmpty(),
                    "A direct Moon Cheese target must not admit ordinary ores");
        }
    }

    private record Draw(Identifier id, long centerSeed) {}

    private static List<Draw> draw(OreGenerationProvider provider, List<IWorldGenLayer> layers,
                                   List<WeightedVein> candidates, long seed) {
        var random = new XoroshiroRandomSource(seed);
        return provider.selectVeins(layers, candidates, random)
                .map(entry -> new Draw(entry.getKey().identifier(), random.nextLong())).toList();
    }

    private static void selection(GameTestHelper helper) {
        var access = helper.getLevel().registryAccess();
        var layers = access.lookupOrThrow(GTRegistries.Keys.WORLD_GEN_LAYER).stream()
                .filter(layer -> layer.isApplicableForLevel(Level.OVERWORLD)).toList();
        var candidates = access.lookupOrThrow(GTRegistries.Keys.ORE_VEIN).listElements()
                .filter(vein -> vein.value().dimensionFilter().contains(Level.OVERWORLD) && vein.value().weight() > 0)
                .map(vein -> new WeightedVein(vein, vein.value().weight())).toList();
        var crystals = candidates.stream().filter(vein -> vein.vein().value().layer().getSerializedName()
                .equals("gtoceum_core:overworld")).toList();
        helper.assertTrue(candidates.size() == 24 && crystals.size() == 2 && crystals.stream().allMatch(v -> v.weight() == 20),
                "The Overworld has 22 ordinary veins and two equally weighted dikes");
        var original = new OreGenerationProvider();
        for (long seed : new long[]{271828L, 314159L}) {
            var actual = draw(OreGenerationProvider.get(), layers, candidates, seed);
            helper.assertTrue(actual.size() == 3 && actual.equals(draw(original, layers, candidates, seed)),
                    "One stone, deepslate and crystal draw with GT's center seeds for " + seed);
        }
        for (var crystal : crystals) dike(helper, crystal.vein().value());
    }

    private static void dike(GameTestHelper helper, GTOreDefinition vein) {
        var generator = vein.veinGenerator();
        var id = GTRegistries.VEIN_GENERATORS.getKey(generator.type());
        helper.assertTrue(Identifier.parse("gregtech_mineralogy:dike").equals(id) && vein.indicatorGenerators().size() == 1,
                "Crystal dikes use Mineralogy with a surface indicator");
        var center = new BlockPos(-17, -20, 31);
        var first = generator.generate(helper.getLevel(), new XoroshiroRandomSource(271828L), vein, center);
        var second = generator.copy().generate(helper.getLevel(), new XoroshiroRandomSource(271828L), vein, center);
        helper.assertTrue(!first.isEmpty() && first.keySet().equals(second.keySet()), "A rebuilt dike keeps its positions");
        for (var pos : first.keySet()) {
            int dx = pos.getX() - center.getX(), dz = pos.getZ() - center.getZ();
            helper.assertTrue(dx * dx + dz * dz <= 40 && pos.getY() >= -60 && pos.getY() <= 20,
                    "Crystal out of range of its recorded center at " + pos);
        }
        for (var block : List.of(Blocks.STONE, Blocks.DEEPSLATE)) {
            var host = ChemicalHelper.getOrePrefix(block.defaultBlockState()).orElseThrow();
            for (var entry : generator.getAllEntries()) {
                var material = entry.vein().right().orElseThrow();
                helper.assertTrue(GTMaterialBlocks.MATERIAL_BLOCKS.contains(host, material),
                        "Missing " + host.name + " crystal for " + material);
            }
        }
    }

    private static void placements(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        var attached = new HashSet<Identifier>();
        boolean replaceVanilla = ConfigHolder.INSTANCE.worldgen.oreVeins.removeVanillaOreGen;
        for (var biome : registries.lookupOrThrow(Registries.BIOME)) {
            for (var step : biome.getGenerationSettings().features()) {
                for (var slot : step) {
                    if (slot.unwrapKey().isEmpty()) continue;
                    var id = slot.getKey().identifier();
                    attached.add(id);
                    if (replaceVanilla && id.getNamespace().equals("minecraft") &&
                            slot.value().feature().value().config() instanceof OreConfiguration ore) {
                        helper.assertTrue(ore.targetStates.stream().noneMatch(target ->
                                        BuiltInRegistries.BLOCK.getKey(target.state.getBlock()).getPath().endsWith("_ore")),
                                "Vanilla ore still attached at " + id);
                    }
                }
            }
        }
        var registry = registries.lookupOrThrow(Registries.PLACED_FEATURE);
        for (var id : registry.keySet()) {
            if (!id.getNamespace().equals(Mineralogy.ID)) continue;
            var source = Identifier.parse(id.getPath().replaceFirst("/", ":"));
            if (!replaceVanilla && source.getNamespace().equals("minecraft")) continue;
            helper.assertTrue(!attached.contains(source), "Original placement is still active " + source);
            helper.assertTrue(registry.getValue(id).feature().equals(registry.getValue(source).feature()),
                    "Preserve the native configured feature for " + source);
        }
        if (replaceVanilla) {
            helper.assertTrue(!attached.contains(Identifier.parse("terralith:cave/fungal/ore_coal_extra")),
                    "Fungal caves use GregTech coal");
            for (var feature : Set.of("ore_ancient_debris_large", "ore_debris_small")) {
                helper.assertTrue(attached.contains(Identifier.parse("gregtech_mineralogy:minecraft/" + feature)),
                        "Nether biomes retain " + feature);
            }
        }
        if (ModList.get().isLoaded("world_of_silence")) {
            for (var feature : Set.of("resonant_quarz_ore", "echo_slade_resonant_quarz_ore")) {
                helper.assertTrue(attached.contains(Identifier.parse("gregtech_mineralogy:world_of_silence/" + feature)),
                        "The Otherside retains " + feature + " for Resonarium");
            }
        }
    }
}
