// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.space;

import cc.aoii.mineralogy.Mineralogy;
import cc.aoii.mineralogy.NativeLayer;
import cc.aoii.mineralogy.Reservoirs;
import cc.aoii.mineralogy.gto.HostMaterials;
import com.google.gson.JsonObject;
import com.gregtechceu.gtceu.api.block.OreBlock;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.data.worldgen.GTOreDefinition;
import com.gregtechceu.gtceu.api.data.worldgen.generator.VeinGenerator;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.SimpleTieredMachine;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.common.data.GTMaterialBlocks;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.recipe.condition.DimensionCondition;
import com.mojang.serialization.JsonOps;
import dev.gtoceum.core.api.research.TeamResearch;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import dev.gtoceum.core.common.data.GTOItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.BulkSectionAccess;
import net.neoforged.fml.ModList;

import java.util.Set;
import java.util.UUID;

public final class SpaceProgressionTest {
    static final Identifier CHEESE_VEIN = Identifier.parse("gregtech_mineralogy:moon/cheese");
    static final Identifier CHEESE = Identifier.parse("gregtech_mineralogy:cheese");
    static final Identifier CHEESE_ORE = Identifier.parse("gregtech_mineralogy:moon_stone_cheese_ore");
    static final Identifier CHEESE_BLOCK = Identifier.parse("gregtech_mineralogy:cheese_block");

    // The test preset lacks planetary terrain. Try the same placer in a forbidden rock and its intended host.
    private static void placeSample(GameTestHelper helper, GTOreDefinition vein, TagPrefix prefix, TagPrefix excluded) {
        var level = helper.getLevel();
        var origin = helper.absolutePos(BlockPos.ZERO).above(32);
        var placements = vein.veinGenerator().generate(level, RandomSource.create(42L), vein, origin);
        var stone = TagPrefix.ORES.get(prefix).stoneType().get();
        var other = TagPrefix.ORES.get(excluded).stoneType().get();
        try (var access = new BulkSectionAccess(level)) {
            for (var pos : BlockPos.betweenClosed(origin.offset(-5, -5, -5), origin.offset(5, 5, 5))) {
                var placer = placements.get(pos);
                if (placer == null || !access.getBlockState(pos).isAir()) continue;
                var section = access.getSection(pos);
                int x = pos.getX() & 15, y = pos.getY() & 15, z = pos.getZ() & 15;
                var old = section.setBlockState(x, y, z, other, false);
                try {
                    placer.placeBlock(access, section);
                    helper.assertTrue(access.getBlockState(pos) == other, prefix.name + " vein replaced " + excluded.name);
                    section.setBlockState(x, y, z, stone, false);
                    placer.placeBlock(access, section);
                    if (access.getBlockState(pos).getBlock() instanceof OreBlock ore) {
                        helper.assertTrue(ore.tagPrefix == prefix && vein.veinGenerator().getAllMaterials().contains(ore.material),
                                "Unexpected sample ore for " + prefix.name);
                        return;
                    }
                } finally {
                    section.setBlockState(x, y, z, old, false);
                }
            }
        }
        helper.fail("No ore in the " + prefix.name + " sample");
    }

    private static void checkCheese(GameTestHelper helper, GTOreDefinition vein, TagPrefix prefix) {
        var level = helper.getLevel();
        var material = GTRegistries.MATERIALS.getValueOrThrow(ResourceKey.create(GTRegistries.Keys.MATERIAL, CHEESE));
        var ore = BuiltInRegistries.BLOCK.getOptional(CHEESE_ORE).orElseThrow();
        var cheese = BuiltInRegistries.ITEM.getOptional(CHEESE).orElseThrow();
        var storage = BuiltInRegistries.BLOCK.getOptional(CHEESE_BLOCK).orElseThrow();
        helper.assertTrue(prefix == PlanetaryOres.prefix(SpaceBody.MOON) &&
                ore instanceof OreBlock lunar && lunar.tagPrefix == prefix && lunar.material == material &&
                ChemicalHelper.getBlock(prefix, material) == ore && BuiltInRegistries.ITEM.getKey(ore.asItem()).equals(CHEESE_ORE),
                "Lunar cheese must be GregTech's Moon stone ore");
        helper.assertTrue(ChemicalHelper.getItem(TagPrefix.rawOre, material) == cheese &&
                ChemicalHelper.getBlock(TagPrefix.rawOreBlock.value(), material) == storage,
                "GT must unify both edible cheese and its storage block");
        var entries = vein.veinGenerator().getAllEntries();
        helper.assertTrue(entries.size() == 2 && entries.stream().anyMatch(part -> part.chance() == 4 &&
                part.vein().right().orElse(null) == material) && entries.stream().anyMatch(part -> part.chance() == 1 &&
                part.vein().left().filter(state -> state.is(storage)).isPresent()) &&
                vein.weight() == 20 && vein.density() == 0.8f &&
                vein.clusterSize().minInclusive() == 40 && vein.clusterSize().maxInclusive() == 40,
                "Moon cheese dikes require four parts ore to one part storage block");

        var tool = new ItemStack(Items.DIAMOND_PICKAXE);
        var pos = helper.absolutePos(BlockPos.ZERO);
        var drops = Block.getDrops(ore.defaultBlockState(), level, pos, null, null, tool);
        // GregTech may also drop dust from the host rock.
        helper.assertTrue(drops.stream().anyMatch(stack -> stack.is(cheese) && stack.getCount() == 1 &&
                stack.has(DataComponents.FOOD) && stack.has(DataComponents.CONSUMABLE)), "Expected edible lunar cheese " + drops);
        tool.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(Enchantments.SILK_TOUCH), 1);
        var silk = Block.getDrops(ore.defaultBlockState(), level, pos, null, null, tool);
        helper.assertTrue(silk.size() == 1 && silk.getFirst().is(ore.asItem()), "Silk Touch must preserve the ore");
        var grid = CraftingInput.of(3, 3, java.util.Collections.nCopies(9, new ItemStack(cheese)));
        var recipes = level.getServer().getRecipeManager();
        var packed = recipes.getRecipeFor(RecipeType.CRAFTING, grid, level).orElseThrow().value().assemble(grid);
        helper.assertTrue(packed.is(storage.asItem()) && packed.getCount() == 1 &&
                BuiltInRegistries.ITEM.getKey(packed.getItem()).equals(CHEESE_BLOCK),
                "Nine cheese must pack into one block");
        var single = CraftingInput.of(1, 1, java.util.List.of(packed));
        var unpacked = recipes.getRecipeFor(RecipeType.CRAFTING, single, level).orElseThrow().value().assemble(single);
        helper.assertTrue(unpacked.is(cheese) && unpacked.getCount() == 9, "Cheese storage must round-trip");
    }

    public static void check(GameTestHelper helper) {
        var pos = new BlockPos(8, 2, 8);
        helper.setBlock(pos, GTMachines.SCANNER[GTValues.HV].get().getBlock());
        helper.runAfterDelay(2, () -> {
            checkPrinting(helper, (SimpleTieredMachine) MetaMachine.getMachine(helper.getLevel(), helper.absolutePos(pos)));
            checkProgression(helper);
        });
    }

    private static void checkPrinting(GameTestHelper helper, SimpleTieredMachine scanner) {
        var recipes = helper.getLevel().recipeAccess().recipeMap();
        var blank = GTOItems.DATA_DISC.asStack();
        var discs = new java.util.HashMap<Item, ItemStack>();
        for (var holder : recipes.byType(GTORecipeTypes.SCANNER_RECIPES.get())) {
            var recipe = holder.value();
            for (var disc : RecipeHelper.getOutputItems(recipe)) {
                if (!disc.is(blank.getItem()) || recipe.id.getPath().startsWith("scanner/element_")) continue;
                var inputs = RecipeHelper.getInputItems(recipe);
                var sample = inputs.stream().filter(stack -> !stack.is(blank.getItem())).findFirst().orElseThrow();
                helper.assertTrue(ItemStack.isSameItemSameComponents(
                        disc, dev.gtoceum.core.api.recipe.DataDiscs.component(sample)), "Wrong disc " + recipe.id);
                discs.put(sample.getItem(), disc);
            }
        }
        helper.assertTrue(discs.size() >= 6, "Missing component scans");
        var sample = discs.keySet().iterator().next();
        var logic = scanner.getRecipeLogic();
        scanner.energyContainer.changeEnergy(scanner.energyContainer.getEnergyCapacity());
        scanner.importItems.setStackInSlot(0, blank.copy());
        scanner.importItems.setStackInSlot(1, sample.getDefaultInstance());
        logic.findAndHandleRecipe();
        helper.assertTrue(logic.isWorking(), "Component scan failed " + logic.getBestFailureReason());
        logic.onRecipeFinish();
        var programmed = scanner.exportItems.getStackInSlot(0).copy();
        helper.assertTrue(ItemStack.isSameItemSameComponents(programmed, discs.get(sample)), "Scanner wrote the wrong disc");
        scanner.exportItems.setStackInSlot(0, ItemStack.EMPTY);
        scanner.importItems.setStackInSlot(0, programmed);
        scanner.importItems.setStackInSlot(1, sample.getDefaultInstance());
        logic.findAndHandleRecipe();
        helper.assertFalse(logic.isWorking(), "Scanner overwrote a programmed disc");
        for (var holder : recipes.byType(GTORecipeTypes.THREE_DIMENSIONAL_PRINTER_RECIPES.get())) {
            var recipe = holder.value();
            var output = RecipeHelper.getOutputItems(recipe).getFirst();
            var disc = discs.remove(output.getItem());
            if (disc == null) continue;
            var input = recipe.getInputContents(ItemRecipeCapability.CAP).getFirst();
            var selector = ItemRecipeCapability.CAP.of(input.content());
            helper.assertTrue(input.chance() == 0 && selector.test(disc) && !selector.test(blank)
                    && discs.values().stream().noneMatch(selector::test), "Printer selector " + recipe.id);
        }
        helper.assertTrue(discs.isEmpty(), "Missing printer recipes " + discs.keySet());
    }

    private static void checkProgression(GameTestHelper helper) {
        var recipes = helper.getLevel().recipeAccess().recipeMap();
        var components = new java.util.HashSet<net.minecraft.world.item.Item>();
        for (var tier : java.util.List.of(OrbitalComputing.NICH, OrbitalComputing.GWCA, OrbitalComputing.STELLAR)) {
            components.add(tier.processor().asItem());
            components.add(tier.cooler().asItem());
        }
        for (var holder : recipes.byType(GTORecipeTypes.ASSEMBLER_RECIPES.get())) {
            var recipe = holder.value();
            if (!recipe.id.getPath().endsWith("_components")) continue;
            for (var output : RecipeHelper.getOutputItems(recipe)) {
                if (!components.remove(output.getItem())) continue;
                helper.assertTrue(RecipeHelper.getInputItems(recipe).stream().noneMatch(stack ->
                        stack.isEmpty() || stack.is(net.minecraft.world.item.Items.BARRIER)),
                        "Missing HPCA upgrade ingredient " + recipe.id);
            }
        }
        helper.assertTrue(components.isEmpty(), "Missing HPCA upgrade recipes " + components);
        for (var mode : SpaceResources.CollectionMode.values()) {
            var first = SpaceResources.collection(recipes, mode, 1,
                    mode == SpaceResources.CollectionMode.MINING ? 14 : 1);
            helper.assertTrue(first.size() == 2 && first.stream().allMatch(r -> r.duration == 400 || r.duration == 600),
                    "Expected two MK1 fuels for " + mode + ", found " + first.size());
        }
        helper.assertTrue(SpaceResources.collection(recipes, SpaceResources.CollectionMode.MINING, 6, 1).isEmpty(),
                "The old mixed ore cargoes must be absent even at MK6");
        helper.assertTrue(SpaceResources.collection(recipes, SpaceResources.CollectionMode.DRILLING, 6, 31).size() == 1 &&
                SpaceResources.collection(recipes, SpaceResources.CollectionMode.DRILLING, 1, 31).isEmpty(),
                "Stellar drilling must require MK6");
        helper.assertTrue(SpaceBody.EARTH.dysonDistance() == 4 && SpaceBody.MOON.dysonDistance() == 4 &&
                SpaceBody.MARS.launchTicks(200) == 300 && SpaceBody.PLUTO.receiverCWU(100000) == 1580000,
                "Stellar distances must use the parent planet for moons");
        var mods = ModList.get();
        boolean stellaris = mods.isLoaded("stellaris");
        boolean far = mods.isLoaded("stellaris_far_orbits");
        boolean planetaryOres = stellaris && far;
        boolean terralith = mods.isLoaded("terralith");
        if (terralith) PelaraTest.check(helper);
        if (far) ViridiaTest.check(helper, terralith);
        var assembler = helper.getLevel().getServer().getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE,
                dev.gtoceum.core.GtoceumCore.id("shaped/rocket_assembler")));
        var orbital = recipes.byType(GTORecipeTypes.ROCKET_ASSEMBLER_RECIPES.get());
        helper.assertTrue(assembler.isPresent() == stellaris && orbital.isEmpty() != stellaris,
                "Rocket Assembler recipes must follow the installed travel mod");
        if (stellaris) {
            var forge = orbital.stream().map(holder -> holder.value()).filter(recipe ->
                    recipe.id.getPath().endsWith("/orbital_fine_materials_factory")).findFirst().orElseThrow();
            helper.assertTrue(RecipeHelper.getOutputItems(forge).getFirst().is(SpaceInfrastructure.FORGE.asItem())
                            && RecipeHelper.getInputItems(forge).stream().anyMatch(stack -> stack.is(SpaceTravel.drive(6)))
                            && RecipeHelper.getInputFluids(forge).stream().anyMatch(stack ->
                                    stack.getFluid() == SpaceTravel.fuelFluid(6) && stack.getAmount() == 16000),
                    "The first fine materials factory must be buildable before the elevator");
        }
        helper.assertTrue(SpaceBody.EARTH.installed() == stellaris && SpaceBody.IO.installed() == far,
                "Installed planet records must match the staged mods");
        helper.assertTrue(SpaceBody.of(Level.OVERWORLD) == SpaceBody.EARTH &&
                SpaceBody.galaxyOf(SpaceBody.GLACIO.orbit()) == SpaceBody.Galaxy.PROXIMA_CENTAURI &&
                SpaceBody.galaxyOf(SpaceBody.BARNARDA_C.surface()) == SpaceBody.Galaxy.BARNARDA &&
                SpaceBody.solarPower(SpaceBody.GLACIO.orbit()).orElseThrow() == 256 &&
                SpaceBody.SATURN_RING.orbit() == null, "Planet and orbit metadata must remain distinct");
        helper.assertTrue(SpaceEnvironment.satisfiesGravity(SpaceBody.EARTH.orbit(), true) &&
                SpaceEnvironment.satisfiesGravity(SpaceBody.SOLAR_SURFACE.surface(), false) &&
                !SpaceEnvironment.satisfiesGravity(SpaceBody.MOON.surface(), true) &&
                !SpaceEnvironment.vacuum(helper.getLevel(), helper.absolutePos(net.minecraft.core.BlockPos.ZERO)),
                "GTO gravity applies to orbits and the solar surface only");
        for (var body : SpaceBody.values()) {
            helper.assertTrue(SpaceBody.of(body.surface()) == body && (body.orbit() == null ||
                    SpaceBody.of(body.orbit()) == body), "Dimension lookup failed for " + body);
            if (body.installed()) {
                helper.assertTrue(SpaceBody.solarPower(body.surface()).isPresent() &&
                        (body.orbit() == null || SpaceBody.solarPower(body.orbit()).isPresent()),
                        "Missing solar power for " + body);
                helper.assertTrue(SpaceEnvironment.gravity(body.surface()).isPresent(), "Missing live planet " + body);
                if (body.orbit() != null) helper.assertTrue(SpaceEnvironment.gravity(body.orbit()).isPresent(),
                        "Missing live orbit " + body);
            }
            var prefix = PlanetaryOres.prefix(body);
            var ores = HostMaterials.resolve(body.path());
            helper.assertTrue((prefix != null) == (planetaryOres && !ores.isEmpty()), "Unexpected prefix for " + body);
            if (prefix == null) continue;
            var stone = TagPrefix.ORES.get(prefix).stoneType().get();
            helper.assertTrue(!stone.isAir() && BuiltInRegistries.BLOCK.getKey(stone.getBlock())
                    .equals(body.surface().identifier().withSuffix("_stone")), "Wrong stone for " + body);
            // The installed planetary deposits determine the available host forms.
            helper.assertTrue(GTMaterialBlocks.MATERIAL_BLOCKS.row(prefix).keySet().equals(Set.copyOf(ores)),
                    "Wrong registered ores for " + body);
            helper.assertTrue(prefix.isIgnored(GTMaterials.Neutronium.get()), "Foreign ores must be excluded from " + body);
        }
        var veins = helper.getLevel().registryAccess().lookupOrThrow(GTRegistries.Keys.ORE_VEIN).listElements()
                .filter(entry -> entry.key().identifier().getNamespace().equals(Mineralogy.ID) &&
                        !(entry.value().layer() instanceof NativeLayer) &&
                        entry.value().dimensionFilter().stream()
                                .anyMatch(dim -> dim != Level.OVERWORLD && SpaceBody.of(dim) != null)).toList();
        int expectedVeins = planetaryOres ? 78 : 0;
        helper.assertTrue(veins.stream().anyMatch(v -> v.key().identifier().equals(CHEESE_VEIN)) == planetaryOres,
                "Mineralogy enables Moon Cheese with the planetary veins");
        helper.assertTrue(veins.size() == expectedVeins, "Expected " + expectedVeins + " veins, got " + veins.size());
        helper.assertValueEqual(veins.stream().filter(entry -> entry.value().dimensionFilter()
                        .contains(SpaceBody.BARNARDA_C.surface())).count(),
                planetaryOres ? 8L : 0L, "Viridia veins");
        // Every chunk in every dimension searches as far as the largest vein. The leyline must not widen that.
        int searchSize = com.gregtechceu.gtceu.common.data.GTOreVeins.getLargestVeinSize();
        helper.assertTrue(searchSize > 0 && searchSize <= 64, "Ore vein search size " + searchSize);
        var deepGlacio = Set.of("glacio/cleft", "glacio/ostrum", "glacio/platinum", "glacio/schist", "glacio/tungsten");
        var ops = helper.getLevel().registryAccess().createSerializationContext(JsonOps.INSTANCE);
        int samples = 0;
        for (var entry : veins) {
            var vein = entry.value();
            String path = entry.key().identifier().getPath();
            var dimension = vein.dimensionFilter().iterator().next();
            var body = SpaceBody.of(dimension);
            helper.assertTrue(body != null && body.installed() && dimension == body.surface() &&
                    vein.dimensionFilter().equals(Set.of(dimension)) && vein.layer().getLevels().equals(Set.of(dimension)) &&
                    path.startsWith(body.path() + "/"), "Wrong layer for " + entry.key());
            // The shared Glacio layer accepts both rocks. Each deposit selects just one of them.
            var prefix = body == SpaceBody.BARNARDA_C ? TagPrefix.ore.value() :
                    deepGlacio.contains(path) ? TagPrefix.oreDeepslate.value() : PlanetaryOres.prefix(body);
            var host = TagPrefix.ORES.get(prefix).stoneType().get();
            var target = vein.layer().getTarget();
            helper.assertTrue(target.test(host, helper.getLevel().getRandom()) &&
                    !target.test(Blocks.AIR.defaultBlockState(), helper.getLevel().getRandom()) &&
                    ChemicalHelper.getOrePrefix(host).orElseThrow() == prefix, "Wrong host " + entry.key());
            var hosts = VeinGenerator.DIRECT_CODEC.encodeStart(ops, vein.veinGenerator()).getOrThrow()
                    .getAsJsonObject().getAsJsonArray("hosts");
            helper.assertTrue(hosts.size() == 1 && hosts.get(0).getAsString().equals(prefix.name),
                    "Unexpected host restriction for " + entry.key());
            if (path.equals("moon/feldspar") || path.equals("glacio/celestine") || path.equals("glacio/platinum")) {
                var excluded = body == SpaceBody.MOON ? TagPrefix.ore.value() :
                        deepGlacio.contains(path) ? PlanetaryOres.prefix(body) : TagPrefix.oreDeepslate.value();
                placeSample(helper, vein, prefix, excluded);
                samples++;
            }
            if (entry.key().identifier().equals(CHEESE_VEIN)) {
                checkCheese(helper, vein, prefix);
                continue;
            }
            var blocks = vein.veinGenerator().getAllEntries();
            helper.assertTrue(!blocks.isEmpty(), "Empty vein " + entry.key());
            for (var block : blocks) {
                var material = block.vein().right().orElseThrow();
                var ore = ChemicalHelper.getBlock(prefix, material);
                helper.assertTrue(ore instanceof OreBlock placed && placed.tagPrefix == prefix && placed.material == material,
                        "Missing " + prefix.name + " " + material + " in " + entry.key());
            }
        }
        helper.assertValueEqual(samples, planetaryOres ? 3 : 0, "Lunar and Glacio placement samples");
        var registries = helper.getLevel().registryAccess();
        var deposits = registries.lookupOrThrow(GTRegistries.Keys.BEDROCK_FLUID);
        // Mineralogy ships all planetary reservoirs together. The eight base fields retain GT's IDs.
        var planetary = deposits.listElements().filter(entry ->
                entry.key().identifier().getNamespace().equals(Mineralogy.ID)).toList();
        int expected = planetaryOres ? 20 : 0;
        helper.assertTrue(planetary.size() == expected, "Expected " + expected + " planetary deposits, got " + planetary.size());
        for (var entry : planetary) {
            var deposit = entry.value();
            helper.assertTrue(deposit.dimensionFilter.size() == 1, "Expected one surface for " + entry.key());
            var dimension = deposit.dimensionFilter.iterator().next();
            var body = SpaceBody.of(dimension);
            helper.assertTrue(body != null && body != SpaceBody.EARTH && body.installed() && body.surface() == dimension &&
                    entry.key().identifier().getPath().startsWith(body.path() + "/") && deposit.getMinimumYield() > 0 &&
                    deposit.getMaximumYield() >= deposit.getMinimumYield() && deposit.getWeight() > 0,
                    "Invalid deposit " + entry.key());
            helper.assertTrue(Reservoirs.survey(registries, dimension).stream().anyMatch(field ->
                            field.id().equals(entry.key().identifier()) && field.fluid() == deposit.getStoredFluid()),
                    "Drilling survey missed " + entry.key());
        }
        if (planetaryOres) helper.assertTrue(planetary.stream().anyMatch(entry ->
                entry.value().dimensionFilter.contains(SpaceBody.MOON.surface()) &&
                entry.value().getStoredFluid() == GTMaterials.Helium3.getFluid() &&
                entry.value().getMaximumYield() == 180), "Moon must supply helium-3");
        var gas = recipes.byType(GTORecipeTypes.SPACE_GAS_COLLECTOR_RECIPES.get());
        if (far) {
            var circuits = SpaceResources.orbitalGases(recipes, SpaceBody.IO).stream().map(SpaceResources::circuit).toList();
            helper.assertTrue(circuits.equals(java.util.List.of(8, 9)), "Io gas circuits " + circuits);
            helper.assertTrue(SpaceEnvironment.gravity(SpaceBody.IO.surface()).orElseThrow() == 1.8,
                    "Io gravity must come from Far Orbits");
        }
        helper.assertTrue(gas.size() == (stellaris ? 6 : 0) + (far ? 7 : 0), "Orbital gas recipes " + gas.size());
        for (var holder : gas) {
            var recipe = holder.value();
            helper.assertTrue(recipe.conditions.stream().anyMatch(c -> c instanceof DimensionCondition dim &&
                    SpaceBody.isOrbit(dim.getDimension())) && RecipeHelper.getOutputFluids(recipe).getFirst().getAmount() == 256000,
                    "Wrong orbital gas condition or amount for " + recipe.id);
        }
        var debris = recipes.byType(GTORecipeTypes.SPACE_DEBRIS_COLLECTION_RECIPES.get());
        helper.assertTrue(debris.size() == 18, "Expected three galaxies and six drones, got " + debris.size());
        for (var galaxy : SpaceBody.Galaxy.values()) {
            int count = SpaceResources.debris(recipes, galaxy).size();
            helper.assertTrue(count == (galaxy == SpaceBody.Galaxy.NONE ? 0 : 6), "Wrong debris recipes for " + galaxy);
        }
        var team = UUID.randomUUID();
        var data = TeamResearch.CODEC.parse(JsonOps.INSTANCE, new JsonObject()).getOrThrow();
        helper.assertTrue(PlanetDiscovery.unlock(data, team, SpaceBody.IO) &&
                !PlanetDiscovery.unlock(data, team, SpaceBody.IO), "Discovery must be idempotent");
        var saved = TeamResearch.CODEC.encodeStart(JsonOps.INSTANCE, data).getOrThrow();
        var restored = TeamResearch.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow();
        helper.assertTrue(PlanetDiscovery.unlocked(restored, team, SpaceBody.of(SpaceBody.IO.orbit())) &&
                !PlanetDiscovery.unlocked(restored, UUID.randomUUID(), SpaceBody.IO), "Discovery must stay with the team");
        var engineering = dev.gtoceum.core.api.research.ResearchTag.INTERSTELLAR_ENGINEERING;
        helper.assertTrue(restored.points(team).get(engineering) == 32 &&
                        !PlanetDiscovery.unlock(restored, team, SpaceBody.IO) &&
                        !PlanetDiscovery.unlock(restored, team, SpaceBody.EARTH) &&
                        PlanetDiscovery.unlock(restored, team, SpaceBody.MOON) &&
                        restored.points(team).get(engineering) == 34 && restored.points(UUID.randomUUID()).get(engineering) == 0,
                "Credit each surveyed planet to its own team exactly once across save and reload");
        if (stellaris) SpaceTravelTest.check(helper);
        else helper.succeed();
    }
}
