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
import com.gregtechceu.gtceu.api.data.worldgen.generator.veins.LayeredVeinGenerator;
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
        helper.assertTrue(OreGenerationProvider.get().suppliesDefaultVeins() &&
                        !helper.getLevel().getServer().getPackRepository().getSelectedIds()
                                .contains("mod/gtceu:default_ore_veins"),
                "Mineralogy replaces the standalone GregTech vein pack");
        var mods = ModList.get();
        boolean planetary = mods.isLoaded("stellaris") && mods.isLoaded("stellaris_far_orbits");
        blocks(helper);
        planetaryPack(helper, planetary);
        selection(helper, planetary);
        placements(helper, planetary);
        helper.succeed();
    }

    private static void blocks(GameTestHelper helper) {
        for (var material : GTRegistries.MATERIALS) {
            if (!material.hasProperty(PropertyKey.ORE)) continue;
            var indicator = GTMaterialBlocks.SURFACE_ROCK_BLOCKS.get(material);
            boolean cheese = material.getResourceLocation().equals(Identifier.parse("gregtech_mineralogy:cheese"));
            helper.assertTrue(cheese ? indicator == null : indicator != null && indicator.getId().equals(
                    material.getResourceLocation().withSuffix("_indicator")), "Wrong indicator for " + material);
            for (var host : TagPrefix.ORES.keySet()) {
                var ore = GTMaterialBlocks.MATERIAL_BLOCKS.get(host, material);
                if (cheese) helper.assertTrue((ore != null) == host.name.equals("moon_stone"),
                        "Cheese ore must be limited to Moon stone, checking " + host.name);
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
    }

    private static void planetaryPack(GameTestHelper helper, boolean enabled) {
        var packs = helper.getLevel().getServer().getPackRepository().getSelectedIds();
        helper.assertTrue(packs.contains("mod/gregtech_mineralogy:gtoceum/stellaris") == enabled,
                "The planetary pack requires both Stellaris and Far Orbits");
        var layers = helper.getLevel().registryAccess().lookupOrThrow(GTRegistries.Keys.WORLD_GEN_LAYER);
        var lunar = layers.getValue(Identifier.parse("gtoceum_core:moon"));
        var cheese = layers.getValue(Identifier.parse("gregtech_mineralogy:moon_cheese"));
        helper.assertTrue((lunar != null) == enabled && (cheese != null) == enabled &&
                        BuiltInRegistries.ITEM.containsKey(Identifier.parse("gregtech_mineralogy:cheese")) == enabled,
                "Lunar layers and edible cheese must load with the planetary pack");
        for (var layer : List.of("titanium", "moon")) {
            helper.assertTrue(layers.containsKey(Identifier.fromNamespaceAndPath(Mineralogy.ID, layer)) == enabled,
                    "Stellaris layer must follow the planetary pack: " + layer);
        }
        if (!ModList.get().isLoaded("stellaris")) return;
        var state = BuiltInRegistries.BLOCK.getValue(Identifier.parse("stellaris:moon_sand")).defaultBlockState();
        helper.assertTrue(ChemicalHelper.getOrePrefix(state).map(p -> p.name.equals("moon_stone")).orElse(false) == enabled,
                "Moon sand should resolve to the lunar stone host when cheese is enabled");
        if (!enabled) return;
        helper.assertTrue(!lunar.getTarget().test(state, helper.getLevel().getRandom()),
                "Ordinary lunar veins must leave sand intact");
        helper.assertTrue(cheese.getTarget().test(state, helper.getLevel().getRandom()),
                "Moon cheese must also accept lunar sand");
        var candidates = helper.getLevel().registryAccess().lookupOrThrow(GTRegistries.Keys.ORE_VEIN)
                .listElements().filter(v -> v.value().layer() == lunar || v.value().layer() == cheese)
                .map(v -> new WeightedVein(v, v.value().weight())).toList();
        helper.assertTrue(draw(OreGenerationProvider.get(), List.of(lunar, cheese), candidates, 42L).size() == 1,
                "Moon cheese and lunar minerals must share one draw");
    }

    private record Draw(Identifier id, long centerSeed) {}

    private static List<Draw> draw(OreGenerationProvider provider, List<IWorldGenLayer> layers,
                                   List<WeightedVein> candidates, long seed) {
        var random = new XoroshiroRandomSource(seed);
        return provider.selectVeins(layers, candidates, random)
                .map(entry -> new Draw(entry.getKey().identifier(), random.nextLong())).toList();
    }

    private static void selection(GameTestHelper helper, boolean titanium) {
        var access = helper.getLevel().registryAccess();
        var layers = access.lookupOrThrow(GTRegistries.Keys.WORLD_GEN_LAYER).stream()
                .filter(layer -> layer.isApplicableForLevel(Level.OVERWORLD)).toList();
        var candidates = access.lookupOrThrow(GTRegistries.Keys.ORE_VEIN).listElements()
                .filter(vein -> vein.value().dimensionFilter().contains(Level.OVERWORLD) && vein.value().weight() > 0)
                .map(vein -> new WeightedVein(vein, vein.value().weight())).toList();
        var crystals = candidates.stream().filter(vein -> vein.vein().value().layer().getSerializedName()
                .equals("gtoceum_core:overworld")).toList();
        var previousLayers = layers.stream().filter(layer ->
                !layer.getSerializedName().startsWith(Mineralogy.ID + ":")).toList();
        var previous = candidates.stream().filter(v -> previousLayers.contains(v.vein().value().layer())).toList();
        helper.assertTrue(previous.size() == 24 && crystals.size() == 2 &&
                        crystals.stream().allMatch(v -> v.weight() == 20) && candidates.size() == (titanium ? 25 : 24),
                "Overworld pools contain 22 ordinary veins, two crystal dikes and optional Stellaris titanium");
        var original = new OreGenerationProvider();
        for (long seed : new long[]{271828L, 314159L}) {
            var actual = draw(OreGenerationProvider.get(), layers, candidates, seed);
            helper.assertTrue(actual.size() == (titanium ? 4 : 3) &&
                            actual.subList(0, 3).equals(draw(original, previousLayers, previous, seed)),
                    "Preserve stone, deepslate and crystal draws and center seeds for " + seed);
            if (titanium) helper.assertTrue(actual.getLast().id().equals(
                    Identifier.parse("gregtech_mineralogy:stellaris/ore_titanium")), "Draw titanium last");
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

    private static void placements(GameTestHelper helper, boolean planetary) {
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
        helper.assertTrue(registry.keySet().stream().noneMatch(id -> id.getNamespace().equals(Mineralogy.ID)),
                "Mineralogy must not register placed feature wrappers");
        var veins = registries.lookupOrThrow(GTRegistries.Keys.ORE_VEIN);
        helper.assertTrue(veins.keySet().stream().filter(id -> id.getNamespace().equals("gtceu")).count() == 40,
                "The managed catalog retains the 40 GT8 vein IDs");
        int expected = (replaceVanilla ? 2 : 0) + (ModList.get().isLoaded("masterfulbotany") ? 4 : 0) +
                (planetary ? 4 : 0) + (ModList.get().isLoaded("world_of_silence") ? 18 : 0);
        int converted = 0;
        for (var id : veins.keySet()) {
            if (!id.getNamespace().equals(Mineralogy.ID)) continue;
            converted++;
            var source = Identifier.parse(id.getPath().replaceFirst("/", ":"));
            helper.assertTrue(!attached.contains(source), "Original placement is still active " + source);
            var original = (OreConfiguration) registry.getValue(source).feature().value().config();
            var vein = veins.getValue(id);
            helper.assertTrue(vein.veinGenerator() instanceof LayeredVeinGenerator && vein.canGenerate() &&
                            vein.biomes().size() > 0 && vein.dimensionFilter().equals(vein.layer().getLevels()),
                    "Expected an eligible GT layer and biome filter for " + source);
            helper.assertTrue(new HashSet<>(vein.veinGenerator().getAllBlocks()).equals(
                    new HashSet<>(original.targetStates.stream().map(target -> target.state).toList())),
                    "Preserve all native outputs for " + source);
        }
        helper.assertTrue(converted == expected, "Expected " + expected + " converted veins, got " + converted);
        if (ModList.get().isLoaded("stellaris")) {
            for (var feature : Set.of("ore_titanium", "moon_desh_ore", "moon_stone_iron_ore", "moon_titanium_ore")) {
                var original = Identifier.fromNamespaceAndPath("stellaris", feature);
                var replacement = Identifier.fromNamespaceAndPath(Mineralogy.ID, "stellaris/" + feature);
                helper.assertTrue(veins.containsKey(replacement) == planetary && attached.contains(original) != planetary,
                        "Exactly one source for " + original);
            }
        }
        if (replaceVanilla) {
            helper.assertTrue(!attached.contains(Identifier.parse("terralith:cave/fungal/ore_coal_extra")),
                    "Fungal caves use GregTech coal");
        }
        for (var feature : Set.of("ore_ancient_debris_large", "ore_debris_small")) {
            helper.assertTrue(veins.containsKey(Identifier.parse("gregtech_mineralogy:minecraft/" + feature)) == replaceVanilla &&
                            attached.contains(Identifier.parse("minecraft:" + feature)) != replaceVanilla,
                    "Exactly one source of Nether debris for " + feature);
        }
        if (ModList.get().isLoaded("world_of_silence")) {
            for (var feature : Set.of("resonant_quarz_ore", "echo_slade_resonant_quarz_ore")) {
                helper.assertTrue(veins.containsKey(Identifier.parse("gregtech_mineralogy:world_of_silence/" + feature)),
                        "The Otherside retains " + feature + " for Resonarium");
            }
        }
    }
}
