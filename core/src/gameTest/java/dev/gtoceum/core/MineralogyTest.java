// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import cc.aoii.mineralogy.MineralCatalog;
import cc.aoii.mineralogy.Mineralogy;
import cc.aoii.mineralogy.MineralogyAddon;
import cc.aoii.mineralogy.Minerals;
import cc.aoii.mineralogy.NativeLayer;
import cc.aoii.mineralogy.OrePlacements;
import cc.aoii.mineralogy.VeinPools;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.chemical.material.info.MaterialFlags;
import com.gregtechceu.gtceu.api.data.chemical.material.properties.PropertyKey;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.data.worldgen.GTOreDefinition;
import com.gregtechceu.gtceu.api.data.worldgen.IWorldGenLayer;
import com.gregtechceu.gtceu.api.data.worldgen.WorldGeneratorUtils.WeightedVein;
import com.gregtechceu.gtceu.api.data.worldgen.ores.OreGenerationProvider;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.common.data.GTMaterialBlocks;
import com.gregtechceu.gtceu.common.data.GTMaterialItems;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import com.gregtechceu.gtceu.config.ConfigHolder;
import dev.gtoceum.core.common.data.GTOMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class MineralogyTest {
    private MineralogyTest() {}

    static void check(GameTestHelper helper) {
        try {
            verify(helper);
        } catch (RuntimeException failure) {
            GtoceumCore.LOGGER.error("mineralogy failed", failure);
            if (failure.getMessage() != null) throw failure;
            throw new IllegalStateException("mineralogy failed with " + failure, failure);
        }
    }

    private static void verify(GameTestHelper helper) {
        helper.assertTrue(OreGenerationProvider.get() instanceof MineralogyAddon, "Mineralogy owns ore generation");
        helper.assertTrue(OreGenerationProvider.get().suppliesDefaultVeins() &&
                        !helper.getLevel().getServer().getPackRepository().getSelectedIds()
                                .contains("mod/gtceu:default_ore_veins"),
                "Mineralogy replaces the standalone GregTech vein pack");
        var mods = ModList.get();
        boolean planetary = mods.isLoaded("stellaris") && mods.isLoaded("stellaris_far_orbits");
        blocks(helper);
        hierarchy(helper);
        deposits(helper);
        planetaryPack(helper, planetary);
        selection(helper, planetary);
        geometry(helper);
        MineralPocketTest.check(helper, mods.isLoaded("masterfulbotany"));
        placements(helper, planetary);
        helper.succeed();
    }

    private static void blocks(GameTestHelper helper) {
        int specimens = 0;
        var inventory = new java.util.HashMap<String, Set<String>>();
        for (var host : TagPrefix.ORES.keySet()) inventory.put(host.name, MineralCatalog.ores(host.name));
        for (var material : GTRegistries.MATERIALS) {
            if (!material.hasProperty(PropertyKey.ORE)) continue;
            var indicator = GTMaterialBlocks.SURFACE_ROCK_BLOCKS.get(material);
            boolean cheese = material.getResourceLocation().equals(Identifier.parse("gregtech_mineralogy:cheese"));
            boolean specimen = MineralCatalog.isSpecimen(material);
            if (specimen) specimens++;
            helper.assertTrue(cheese || specimen ? indicator == null : indicator != null && indicator.getId().equals(
                    material.getResourceLocation().withSuffix("_indicator")), "Wrong indicator for " + material);
            for (var host : TagPrefix.ORES.keySet()) {
                var ore = GTMaterialBlocks.MATERIAL_BLOCKS.get(host, material);
                if (cheese) helper.assertTrue((ore != null) == host.name.equals("moon_stone"),
                        "Cheese ore must be limited to Moon stone, checking " + host.name);
                if (specimen) helper.assertTrue((ore != null) ==
                                inventory.get(host.name).contains(material.getResourceLocation().toString()),
                        "Unexpected host selection for " + material + " in " + host.name);
                if (host.isIgnored(material)) {
                    helper.assertTrue(ore == null, "Ignored pair registered for " + host.name + " and " + material);
                    if (specimen) helper.assertTrue(ChemicalHelper.getBlock(host, material) == null &&
                                    !material.shouldGenerateRecipesFor(host),
                            "Another host must not supply a missing pair " + host.name + " / " + material);
                    continue;
                }
                var prefix = host == TagPrefix.ore.value() ? "" : host.name + "_";
                var expected = Identifier.fromNamespaceAndPath(material.getModid(), prefix + material.getName() + "_ore");
                helper.assertTrue(ore != null && expected.equals(ore.getId()) &&
                        expected.equals(BuiltInRegistries.ITEM.getKey(ore.get().asItem())), "Missing ore pair " + expected);
            }
        }
        helper.assertTrue(specimens == 213, "All mineral specimens registered");
    }

    private static void hierarchy(GameTestHelper helper) {
        var beryl = GTRegistries.MATERIALS.getValue(Identifier.parse("gregtech_mineralogy:beryl"));
        var aqua = GTRegistries.MATERIALS.getValue(Identifier.parse("gregtech_mineralogy:aquamarine"));
        var morganite = GTRegistries.MATERIALS.getValue(Identifier.parse("gregtech_mineralogy:morganite"));
        var agate = GTRegistries.MATERIALS.getValue(Identifier.parse("gregtech_mineralogy:moss_agate"));
        helper.assertTrue(MineralCatalog.family(beryl).containsAll(List.of(beryl, aqua, morganite, GTMaterials.Emerald.get()))
                        && GTMaterials.Emerald.get().getProcessingMaterial() == GTMaterials.Emerald.get(),
                "Emerald has beryl ancestry and keeps its own chemistry");
        helper.assertTrue(agate.getProcessingMaterial().getName().equals("quartz") &&
                        MineralCatalog.entry(agate).parent().equals("gregtech_mineralogy:agate"),
                "Nested varieties retain their immediate name and resolve to a terminal process");
        helper.assertTrue(MineralCatalog.group("feldspar").stream().anyMatch(m -> m.getName().equals("amazonite")) &&
                        MineralCatalog.group("axinite").isEmpty(),
                "Nested groups expand without placeholder minerals");
        for (var prefix : List.of(TagPrefix.gem, TagPrefix.gemFlawless, TagPrefix.gemExquisite, TagPrefix.rawOre,
                TagPrefix.crushed, TagPrefix.crushedPurified, TagPrefix.crushedRefined, TagPrefix.dustImpure,
                TagPrefix.dustPure)) {
            var first = ChemicalHelper.get(prefix, aqua);
            var second = ChemicalHelper.get(prefix, morganite);
            helper.assertTrue(!first.isEmpty() && !second.isEmpty() && first.getItem() != second.getItem(),
                    "Variety-specific form " + prefix.name);
        }
        var family = TagKey.create(Registries.ITEM, Identifier.parse("gregtech_mineralogy:families/beryl/gems"));
        var exact = TagKey.create(Registries.ITEM, Identifier.parse("c:gems/beryl"));
        var gem = ChemicalHelper.get(TagPrefix.gem, aqua);
        helper.assertTrue(gem.is(family) && !gem.is(exact) && !ChemicalHelper.get(TagPrefix.gemExquisite, aqua).is(family),
                "Opt-in gem families preserve exact and grade-specific inputs");
        var hammers = helper.getLevel().getServer().getRecipeManager().recipeMap()
                .byType(GTRecipeTypes.FORGE_HAMMER_RECIPES.get());
        int shared = 0;
        for (var material : GTRegistries.MATERIALS) {
            var parent = material.getProcessingMaterial();
            if (parent == material) continue;
            shared++;
            helper.assertTrue(parent.getProcessingMaterial() == parent && parent.getMass() == material.getMass() &&
                            parent.getChemicalFormula().equals(material.getChemicalFormula()),
                    "Variety chemistry " + material);
            if (parent.hasProperty(PropertyKey.ORE)) {
                helper.assertTrue(material.getPropertyOrThrow(PropertyKey.ORE) == parent.getPropertyOrThrow(PropertyKey.ORE),
                        "Variety ore settings " + material);
            }
            var input = ChemicalHelper.get(TagPrefix.crushedRefined, material);
            var recovered = ChemicalHelper.get(TagPrefix.dust, parent);
            var recipe = "hammer_" + material.getName() + "_refined_ore_to_dust";
            helper.assertTrue(hammers.stream().filter(h -> h.id().identifier().getPath().endsWith(recipe))
                            .anyMatch(h -> RecipeHelper.getInputItems(h.value()).stream().anyMatch(i -> i.is(input.getItem())) &&
                                    RecipeHelper.getOutputItems(h.value()).stream().anyMatch(i -> i.is(recovered.getItem()))),
                    "Missing refining route from " + material + " to " + parent);
            for (var prefix : List.of(TagPrefix.dust, TagPrefix.dustSmall, TagPrefix.dustTiny)) {
                var output = ChemicalHelper.get(prefix, material);
                helper.assertTrue(!output.isEmpty() && output.getItem() == ChemicalHelper.get(prefix, parent).getItem() &&
                                !GTMaterialItems.MATERIAL_ITEMS.contains(prefix.value(), material) &&
                                !material.shouldGenerateRecipesFor(prefix),
                        "Shared final dust without reverse crafting " + material);
            }
        }
        helper.assertTrue(shared == 38, "Expected 38 shared variety processes, got " + shared);
        var watermelon = GTRegistries.MATERIALS.getValue(Identifier.parse("gregtech_mineralogy:watermelon_tourmaline"));
        var redBeryl = GTRegistries.MATERIALS.getValue(Identifier.parse("gregtech_mineralogy:red_beryl"));
        helper.assertTrue(watermelon.getProcessingMaterial().getName().equals("elbaite")
                        && MineralCatalog.group("tourmaline").contains(watermelon)
                        && redBeryl.getProcessingMaterial() == beryl && MineralCatalog.family(beryl).contains(redBeryl),
                "Collectible gems refine through their respective parents");
        helper.assertTrue(MineralCatalog.group("amphibole").containsAll(MineralCatalog.group("hornblende"))
                        && MineralCatalog.group("hornblende").size() == 1,
                "Magnesio-hornblende fills the hornblende subgroup");
    }

    private static void deposits(GameTestHelper helper) {
        helper.assertTrue(GTOMaterials.Fluorite == Minerals.FLUORITE &&
                        Minerals.FLUORITE.hasProperty(PropertyKey.FLUID) && Minerals.FLUORITE.hasProperty(PropertyKey.ORE)
                        && !ChemicalHelper.get(TagPrefix.gem, Minerals.FLUORITE).isEmpty()
                        && !ChemicalHelper.get(TagPrefix.dust, Minerals.FLUORITE).isEmpty(),
                "Fluorite ore, gem and Core chemistry share one identity");
        helper.assertTrue(GTMaterials.Zincite.hasProperty(PropertyKey.ORE) &&
                        GTMaterials.Rutile.hasProperty(PropertyKey.ORE) ==
                                (ModList.get().isLoaded("stellaris") && ModList.get().isLoaded("stellaris_far_orbits")),
                "Zincite is a base ore and Rutile belongs to the planetary profile");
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
        var electrolysis = recipes.byType(GTRecipeTypes.ELECTROLYZER_RECIPES.get()).stream()
                .filter(holder -> holder.id().identifier().equals(Identifier.parse(
                        "gregtech_mineralogy:electrolyzer/fluorine_from_fluorite")))
                .findFirst().orElseThrow().value();
        var input = RecipeHelper.getInputItems(electrolysis).getFirst();
        var calcium = RecipeHelper.getOutputItems(electrolysis).getFirst();
        var fluorine = RecipeHelper.getOutputFluids(electrolysis).getFirst();
        helper.assertTrue(Minerals.FLUORITE.get().hasFlag(MaterialFlags.DISABLE_DECOMPOSITION)
                        && electrolysis.getInputEUt().getTotalEU() == 60 && electrolysis.duration == 72
                        && input.is(ChemicalHelper.get(TagPrefix.dust, Minerals.FLUORITE).getItem()) && input.getCount() == 3
                        && calcium.is(ChemicalHelper.get(TagPrefix.dust, GTMaterials.Calcium).getItem()) && calcium.getCount() == 1
                        && fluorine.getFluid() == GTMaterials.Fluorine.get().getFluid() && fluorine.getAmount() == 2000,
                "Fluorite keeps the calcium fluoride batch at the same voltage as Lepidolite");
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
        var nativeSeam = helper.getLevel().registryAccess().lookupOrThrow(GTRegistries.Keys.ORE_VEIN)
                .getValue(Identifier.parse("gregtech_mineralogy:moon/native"));
        helper.assertTrue(nativeSeam.veinGenerator().getAllChances().equals(List.of(16, 10, 6)),
                "The Moon seam displays its three original selection weights");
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
        helper.assertTrue(crystals.size() == 2 && crystals.stream().allMatch(v -> v.weight() == 20) &&
                        candidates.size() == (titanium ? 34 : 33), "Overworld deposit count");
        var normal = VeinPools.regionalWeights(candidates, y -> Identifier.parse("minecraft:plains"));
        var river = VeinPools.regionalWeights(candidates, y -> Identifier.parse(
                y == 80 ? "minecraft:river" : y == 32 ? "minecraft:dripstone_caves" : "minecraft:plains"));
        helper.assertTrue(normal.size() + 7 == candidates.size() && river.size() == normal.size() + 3,
                "Independent surface and cave gates");
        helper.assertTrue(weight(river, "placer") == 32 && weight(river, "carbonate") == 25 &&
                        weight(river, "sands") == 43 && weight(normal, "sands") == 100 &&
                        weight(normal, "franklinite") == 0 && weight(river, "franklinite") == 6 &&
                        weight(river, "zinc") == 30 && weight(normal, "zinc") == 24,
                "Multiple active gates conserve donor tickets");
        for (var list : List.of(normal, river)) {
            helper.assertTrue(list.stream().mapToInt(WeightedVein::weight).sum() == 1490 + (titanium ? 6 : 0),
                    "Regional transfers conserve Overworld totals");
            for (long seed : new long[]{271828L, 314159L}) {
                var actual = draw(OreGenerationProvider.get(), layers, list, seed);
                helper.assertTrue(actual.size() == (titanium ? 4 : 3) &&
                                actual.equals(draw(OreGenerationProvider.get(), layers, list, seed)),
                        "One repeatable draw per Overworld pool");
            }
        }
        for (var crystal : crystals) dike(helper, crystal.vein().value());
    }

    private static int weight(List<WeightedVein> candidates, String name) {
        return candidates.stream().filter(v -> v.vein().getKey().identifier().getPath().equals("overworld/" + name))
                .mapToInt(WeightedVein::weight).sum();
    }

    /** Plan one example of each geometry without writing any chunks. */
    private static void geometry(GameTestHelper helper) {
        var registry = helper.getLevel().registryAccess().lookupOrThrow(GTRegistries.Keys.ORE_VEIN);
        var center = new BlockPos(-17, 36, 31);
        for (var path : List.of("overworld/iron", "overworld/bog", "overworld/tin", "overworld/oxide",
                "overworld/placer", "overworld/laterite", "overworld/carbonate", "overworld/garnet",
                "overworld/carbon", "end/impact", "end/naquadah")) {
            var vein = registry.getValue(Identifier.fromNamespaceAndPath(Mineralogy.ID, path));
            var generator = vein.veinGenerator();
            var first = generator.generate(helper.getLevel(), new XoroshiroRandomSource(42), vein, center);
            var copy = generator.copy().generate(helper.getLevel(), new XoroshiroRandomSource(42), vein, center);
            helper.assertTrue(!first.isEmpty() && first.keySet().equals(copy.keySet()), "Repeatable geometry for " + path);
            int diameter = generator.getSearchSize(vein.clusterSize());
            helper.assertTrue(diameter <= 64, "Search limit for " + path);
            var heights = new HashSet<Integer>();
            for (var pos : first.keySet()) {
                helper.assertTrue(2 * Math.abs(pos.getX() - center.getX()) <= diameter &&
                                2 * Math.abs(pos.getZ() - center.getZ()) <= diameter,
                        "Outside search radius for " + path);
                heights.add(pos.getY() - center.getY());
            }
            if (path.equals("end/naquadah")) {
                helper.assertTrue(heights.equals(Set.of(-3, -2, -1, 0, 1, 2, 3)), "Centered Naquadah sheets");
            }
        }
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
        helper.assertTrue(veins.stream().filter(vein -> vein.layer().getSerializedName().startsWith("gtceu:")).count() == 51,
                "Shelf, basement, mantle and island deposits use GT layers");

        // Multiple native height profiles may now share a single registered deposit.
        var outputs = new HashSet<BlockState>();
        int removed = 0;
        for (var modifier : registries.lookupOrThrow(NeoForgeRegistries.Keys.BIOME_MODIFIERS)) {
            if (!(modifier instanceof OrePlacements rule)) continue;
            for (var slot : rule.remove()) {
                var source = slot.getKey().identifier();
                helper.assertTrue(!attached.contains(source), "Original placement is still active " + source);
                var original = (OreConfiguration) slot.value().feature().value().config();
                var states = original.targetStates.stream().map(target -> target.state).toList();
                if (states.stream().map(state -> BuiltInRegistries.BLOCK.getKey(state.getBlock()))
                        .allMatch(id -> id.getNamespace().equals("minecraft") && id.getPath().endsWith("_ore"))) continue;
                outputs.addAll(states);
                removed++;
            }
        }
        int expected = (replaceVanilla ? 2 : 0) + (ModList.get().isLoaded("masterfulbotany") ? 4 : 0) +
                (planetary ? 4 : 0) + (ModList.get().isLoaded("world_of_silence") ? 18 : 0);
        int converted = 0;
        var covered = new HashSet<BlockState>();
        for (var id : veins.keySet()) {
            var vein = veins.getValue(id);
            if (!(vein.layer() instanceof NativeLayer)) continue;
            converted++;
            helper.assertTrue(vein.canGenerate() && vein.biomes().size() > 0 &&
                            vein.dimensionFilter().equals(vein.layer().getLevels()),
                    "Expected a native layer and biome filter for " + id);
            for (var entry : vein.veinGenerator().getAllEntries()) entry.vein().ifLeft(covered::add);
        }
        helper.assertTrue(outputs.equals(covered) && removed == expected, "Each removed native ore has a source");
        int expectedVeins = (replaceVanilla ? 1 : 0) + (ModList.get().isLoaded("masterfulbotany") ? 4 : 0) +
                (planetary ? 2 : 0) + (ModList.get().isLoaded("world_of_silence") ? 11 : 0);
        helper.assertTrue(converted == expectedVeins, "Expected " + expectedVeins + " native veins, got " + converted);
        if (ModList.get().isLoaded("stellaris")) {
            Map.of("ore_titanium", "overworld/titanium", "moon_desh_ore", "moon/native",
                    "moon_stone_iron_ore", "moon/native", "moon_titanium_ore", "moon/native")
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
        for (var feature : List.of("ore_ancient_debris_large", "ore_debris_small")) {
            helper.assertTrue(veins.containsKey(Identifier.parse("gregtech_mineralogy:nether/debris")) == replaceVanilla &&
                            attached.contains(Identifier.parse("minecraft:" + feature)) != replaceVanilla,
                    "Exactly one source of Nether debris for " + feature);
        }
        if (ModList.get().isLoaded("world_of_silence")) {
            for (var pool : Set.of("blue", "echo_quartz")) {
                helper.assertTrue(veins.containsKey(Identifier.parse("gregtech_mineralogy:otherside/" + pool)),
                        "The Otherside retains resonant quartz in " + pool);
            }
        }
    }
}
