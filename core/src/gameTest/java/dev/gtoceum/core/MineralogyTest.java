// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import cc.aoii.mineralogy.Mineralogy;
import cc.aoii.mineralogy.MineralogyAddon;
import cc.aoii.mineralogy.Minerals;
import cc.aoii.mineralogy.NativeLayer;
import cc.aoii.mineralogy.OrePlacements;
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
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import com.gregtechceu.gtceu.config.ConfigHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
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
        deposits(helper);
        planetaryPack(helper, planetary);
        selection(helper, planetary);
        placements(helper, planetary);
        helper.succeed();
    }

    private static void blocks(GameTestHelper helper) {
        int specimens = 0;
        for (var material : GTRegistries.MATERIALS) {
            if (!material.hasProperty(PropertyKey.ORE)) continue;
            var indicator = GTMaterialBlocks.SURFACE_ROCK_BLOCKS.get(material);
            boolean cheese = material.getResourceLocation().equals(Identifier.parse("gregtech_mineralogy:cheese"));
            boolean specimen = material.getModid().equals(Mineralogy.ID) && !cheese &&
                    material != Minerals.WOLFRAMITE.get() && material != Minerals.PHOSPHORITE.get();
            if (specimen) specimens++;
            helper.assertTrue(cheese || specimen ? indicator == null : indicator != null && indicator.getId().equals(
                    material.getResourceLocation().withSuffix("_indicator")), "Wrong indicator for " + material);
            for (var host : TagPrefix.ORES.keySet()) {
                var ore = GTMaterialBlocks.MATERIAL_BLOCKS.get(host, material);
                if (cheese) helper.assertTrue((ore != null) == host.name.equals("moon_stone"),
                        "Cheese ore must be limited to Moon stone, checking " + host.name);
                if (specimen) helper.assertTrue((ore != null) ==
                                (host == TagPrefix.ore.value() || host == TagPrefix.oreDeepslate.value()),
                        "Unexpected host selection for " + material + " in " + host.name);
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
        helper.assertTrue(specimens == 205, "All unassigned mineral specimens registered");
    }

    private static void deposits(GameTestHelper helper) {
        for (var chemical : List.of(GTMaterials.Tungstate, GTMaterials.TricalciumPhosphate)) {
            helper.assertTrue(!chemical.hasProperty(PropertyKey.ORE), "No ore forms for " + chemical.getId());
            for (var prefix : List.of(TagPrefix.dust, TagPrefix.dustSmall, TagPrefix.dustTiny)) {
                helper.assertTrue(!ChemicalHelper.get(prefix, chemical).isEmpty(),
                        "Missing " + prefix.getId() + " for " + chemical.getId());
            }
        }
        var wolframite = Minerals.WOLFRAMITE.getPropertyOrThrow(PropertyKey.ORE);
        helper.assertTrue(wolframite.getOreByProduct(2) == GTMaterials.Lithium.get() &&
                        wolframite.getWashedIn().first() == GTMaterials.Mercury.get(),
                "Wolframite retains the lithium byproduct and mercury wash");
        var recipes = helper.getLevel().getServer().getRecipeManager().recipeMap();
        helper.assertTrue(recipes.byType(GTRecipeTypes.CHEMICAL_BATH_RECIPES.get()).stream().anyMatch(holder ->
                        holder.id().identifier().equals(Identifier.parse(
                                "gregtech_mineralogy:chemical_bath/tungstic_acid_from_wolframite"))),
                "Wolframite can be processed into tungstic acid");
        helper.assertTrue(recipes.byType(GTRecipeTypes.CENTRIFUGE_RECIPES.get()).stream().anyMatch(holder ->
                        holder.id().identifier().getPath().endsWith("_phosphorite")),
                "Phosphorite can be separated into tricalcium phosphate and calcite");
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
                    Identifier.parse("gregtech_mineralogy:overworld/titanium")), "Draw titanium last");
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
        var deposits = new HashSet<String>();
        if (ModList.get().isLoaded("ae2")) deposits.addAll(Set.of("ancient_certus", "ancient_sky_stone"));
        if (planetary) deposits.addAll(Set.of("meteorite", "solar_surface_tartarite"));
        for (var id : registry.keySet()) {
            if (!id.getNamespace().equals(Mineralogy.ID)) continue;
            helper.assertTrue(deposits.remove(id.getPath()) && attached.contains(id),
                    "Unexpected or detached special deposit " + id);
        }
        helper.assertTrue(deposits.isEmpty(), "Missing special deposits " + deposits);
        var veins = registries.lookupOrThrow(GTRegistries.Keys.ORE_VEIN);
        helper.assertTrue(veins.keySet().stream().allMatch(id -> id.getNamespace().equals(Mineralogy.ID)),
                "Mineralogy owns the full vein catalog");
        helper.assertTrue(veins.stream().filter(vein -> vein.layer().getSerializedName().startsWith("gtceu:")).count() == 40,
                "The managed catalog contains all 40 GT8 defaults");

        // Each native conversion must account for one removed set of block states. Some heights share outputs.
        var outputs = new ArrayList<Set<BlockState>>();
        for (var modifier : registries.lookupOrThrow(NeoForgeRegistries.Keys.BIOME_MODIFIERS)) {
            if (!(modifier instanceof OrePlacements rule)) continue;
            for (var slot : rule.remove()) {
                var source = slot.getKey().identifier();
                helper.assertTrue(!attached.contains(source), "Original placement is still active " + source);
                var original = (OreConfiguration) slot.value().feature().value().config();
                var states = original.targetStates.stream().map(target -> target.state).toList();
                if (states.stream().map(state -> BuiltInRegistries.BLOCK.getKey(state.getBlock()))
                        .allMatch(id -> id.getNamespace().equals("minecraft") && id.getPath().endsWith("_ore"))) continue;
                outputs.add(Set.copyOf(states));
            }
        }
        int expected = (replaceVanilla ? 2 : 0) + (ModList.get().isLoaded("masterfulbotany") ? 4 : 0) +
                (planetary ? 4 : 0) + (ModList.get().isLoaded("world_of_silence") ? 18 : 0);
        int converted = 0;
        for (var id : veins.keySet()) {
            var vein = veins.getValue(id);
            if (!(vein.layer() instanceof NativeLayer)) continue;
            converted++;
            helper.assertTrue(vein.veinGenerator() instanceof LayeredVeinGenerator && vein.canGenerate() &&
                            vein.biomes().size() > 0 && vein.dimensionFilter().equals(vein.layer().getLevels()),
                    "Expected an eligible GT layer and biome filter for " + id);
            helper.assertTrue(outputs.remove(Set.copyOf(vein.veinGenerator().getAllBlocks())),
                    "No removed deposit supplies the outputs of " + id);
        }
        helper.assertTrue(outputs.isEmpty(), "Unmatched native outputs " + outputs);
        helper.assertTrue(converted == expected, "Expected " + expected + " converted veins, got " + converted);
        if (ModList.get().isLoaded("stellaris")) {
            Map.of("ore_titanium", "overworld/titanium", "moon_desh_ore", "moon/stellaris/desh",
                    "moon_stone_iron_ore", "moon/stellaris/iron", "moon_titanium_ore", "moon/stellaris/titanium")
                    .forEach((feature, path) -> {
                var original = Identifier.fromNamespaceAndPath("stellaris", feature);
                var replacement = Identifier.fromNamespaceAndPath(Mineralogy.ID, path);
                helper.assertTrue(veins.containsKey(replacement) == planetary && attached.contains(original) != planetary,
                        "Exactly one source for " + original);
            });
        }
        if (replaceVanilla) {
            helper.assertTrue(!attached.contains(Identifier.parse("terralith:cave/fungal/ore_coal_extra")),
                    "Fungal caves use GregTech coal");
        }
        Map.of("ore_ancient_debris_large", "large", "ore_debris_small", "small").forEach((feature, size) -> {
            helper.assertTrue(veins.containsKey(Identifier.parse("gregtech_mineralogy:nether/ancient_debris/" + size)) == replaceVanilla &&
                            attached.contains(Identifier.parse("minecraft:" + feature)) != replaceVanilla,
                    "Exactly one source of Nether debris for " + feature);
        });
        if (ModList.get().isLoaded("world_of_silence")) {
            for (var pool : Set.of("sculkstone", "echo_slade")) {
                helper.assertTrue(veins.containsKey(Identifier.parse("gregtech_mineralogy:otherside/" + pool + "/resonant_quartz")),
                        "The Otherside retains resonant quartz in " + pool);
            }
        }
    }
}
