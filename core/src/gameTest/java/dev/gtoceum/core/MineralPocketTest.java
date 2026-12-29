// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import cc.aoii.mineralogy.MineralCatalog;
import cc.aoii.mineralogy.Mineralogy;
import com.gregtechceu.gtceu.api.block.OreBlock;
import com.gregtechceu.gtceu.api.data.worldgen.GTOreDefinition;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.BulkSectionAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;

import java.util.HashSet;
import java.util.Set;

/** Exercise actual placement closures against a disposable section, including a negative chunk boundary. */
final class MineralPocketTest {
    private static final BlockPos CENTER = new BlockPos(-17, 36, 31);

    private MineralPocketTest() {}

    static void check(GameTestHelper helper, boolean alfheim) {
        check(helper, "taaffeite", "overworld/sapphire", Blocks.DEEPSLATE.defaultBlockState(), 128);
        check(helper, "red_beryl", "nether/beryl", Blocks.NETHERRACK.defaultBlockState(), 64);
        if (alfheim) check(helper, "grandidierite", "alfheim/mana",
                BuiltInRegistries.BLOCK.getValue(Identifier.parse("botania:livingrock")).defaultBlockState(), 256);
    }

    private static void check(GameTestHelper helper, String name, String path, BlockState host, int odds) {
        var registry = helper.getLevel().registryAccess().lookupOrThrow(GTRegistries.Keys.ORE_VEIN);
        var vein = registry.getValue(Identifier.fromNamespaceAndPath(Mineralogy.ID, path));
        var material = GTRegistries.MATERIALS.getValue(Identifier.fromNamespaceAndPath(Mineralogy.ID, name));
        var sites = MineralCatalog.pockets(material);
        helper.assertTrue(MineralCatalog.isSpecimen(material) && sites.size() == 1 &&
                        sites.getFirst().vein().equals(path) && sites.getFirst().oneIn() == odds &&
                        sites.getFirst().minBlocks() == 2 && sites.getFirst().maxBlocks() == 4,
                "Wrong collectible location or rarity for " + name);
        helper.assertTrue(!vein.veinGenerator().getAllMaterials().contains(material),
                "A pocket cannot be a regular ore or miner target in " + path);

        // Fixed seeds exercise a miss and all three sizes without brute-forcing veins in the test server.
        helper.assertTrue(find(helper, vein, name, host, 42).isEmpty(), "Unexpected guaranteed pocket " + name);
        for (int size = 2; size <= 4; size++) {
            long seed = size == 2 ? 351 : size == 3 ? 1230 : 1886;
            var cluster = find(helper, vein, name, host, seed);
            helper.assertTrue(cluster.size() == size && cluster.equals(find(helper, vein, name, host, seed)),
                    "Wrong size or unstable pocket for " + name + " with seed " + seed);
            // Seed 1886 straddles x = -16 for all three deposits.
            if (size == 4) {
                helper.assertTrue(cluster.stream().mapToInt(pos -> pos.getX() >> 4).distinct().count() == 2,
                        "Expected one pocket across two chunk columns in " + path);
            }
            var connected = new HashSet<BlockPos>();
            connected.add(cluster.iterator().next());
            for (int i = 1; i < size; i++) {
                for (var pos : cluster) {
                    if (connected.stream().anyMatch(other -> other.distManhattan(pos) == 1)) connected.add(pos);
                }
            }
            helper.assertTrue(connected.equals(cluster), "Detached collectible blocks in " + path);
        }
        helper.assertTrue(find(helper, vein, name, Blocks.BEDROCK.defaultBlockState(), 1886).isEmpty(),
                "A pocket must respect host restrictions in " + path);
    }

    private static Set<BlockPos> find(GameTestHelper helper, GTOreDefinition vein, String name, BlockState host, long seed) {
        var level = helper.getLevel();
        // A copied section skips Lithium's random-tick counters. Use the normal empty-section constructor.
        var scratch = new LevelChunkSection(level.palettedContainerFactory());
        var found = new HashSet<BlockPos>();
        var plan = vein.veinGenerator().generate(level, new XoroshiroRandomSource(seed), vein, CENTER);
        try (var access = new BulkSectionAccess(level)) {
            plan.forEach((pos, place) -> {
                int x = pos.getX() & 15, y = pos.getY() & 15, z = pos.getZ() & 15;
                scratch.setBlockState(x, y, z, host, false);
                place.placeBlock(access, scratch);
                if (scratch.getBlockState(x, y, z).getBlock() instanceof OreBlock ore &&
                        ore.material.getName().equals(name)) found.add(pos);
            });
        }
        return found;
    }
}
