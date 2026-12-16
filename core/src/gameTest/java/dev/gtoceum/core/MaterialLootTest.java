// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.api.block.OreBlock;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Dynamic material and machine loot must exist before the very first datapack reload. */
public final class MaterialLootTest {
    /** Return only the guaranteed product. Host rock dust is a random bonus. */
    public static Item primaryDrop(ServerLevel level, BlockPos pos, OreBlock ore) {
        var item = ChemicalHelper.getItem(TagPrefix.rawOre, ore.material);
        if (item == null) item = ChemicalHelper.getItem(TagPrefix.gem, ore.material);
        if (item == null) item = ChemicalHelper.getItemOrThrow(TagPrefix.dust, ore.material);
        var drops = Block.getDrops(ore.defaultBlockState(), level, pos, null, null, new ItemStack(Items.DIAMOND_PICKAXE));
        for (var drop : drops) if (drop.is(item)) return item;
        throw new AssertionError("Missing " + item + " in " + ore + " loot " + drops);
    }

    static void check(GameTestHelper helper) {
        var pickaxe = new ItemStack(Items.DIAMOND_PICKAXE);
        check(helper, "tin_ore", "gtceu:raw_tin", pickaxe);
        check(helper, "iron_ore", "minecraft:raw_iron", pickaxe);
        check(helper, "lv_macerator", "gtceu:lv_macerator", pickaxe);
        pickaxe.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(Enchantments.SILK_TOUCH), 1);
        check(helper, "tin_ore", "gtceu:tin_ore", pickaxe);
        var params = new LootParams.Builder(helper.getLevel()).withParameter(LootContextParams.ORIGIN, Vec3.ZERO)
                .create(LootContextParamSets.CHEST);
        var coin = BuiltInRegistries.ITEM.getOptional(Identifier.parse("gtceu:copper_coin")).orElseThrow();
        for (var key : List.of(BuiltInLootTables.SIMPLE_DUNGEON, BuiltInLootTables.IGLOO_CHEST,
                BuiltInLootTables.SHIPWRECK_TREASURE)) {
            var table = helper.getLevel().getServer().reloadableRegistries().getLootTable(key);
            boolean found = false;
            for (int seed = 1; seed <= 256 && !found; seed++) {
                for (var stack : table.getRandomItems(params, seed)) {
                    if (!stack.is(coin)) continue;
                    helper.assertTrue(stack.getCount() <= (key == BuiltInLootTables.SIMPLE_DUNGEON ? 12 : 8),
                            "Incorrect copper coin roll in " + key);
                    found = true;
                }
            }
            helper.assertTrue(found, "No copper coin drops in " + key);
        }
    }

    private static void check(GameTestHelper helper, String name, String id, ItemStack tool) {
        var state = BuiltInRegistries.BLOCK.getOptional(Identifier.fromNamespaceAndPath("gtceu", name))
                .orElseThrow().defaultBlockState();
        var drops = Block.getDrops(state, helper.getLevel(), helper.absolutePos(BlockPos.ZERO), null, null, tool);
        var expected = BuiltInRegistries.ITEM.getOptional(Identifier.parse(id)).orElseThrow();
        helper.assertTrue(drops.stream().filter(stack -> stack.is(expected)).mapToInt(ItemStack::getCount).sum() == 1,
                "Missing or duplicated " + id + " in " + name + " loot " + drops + " with " + tool);
    }
}
