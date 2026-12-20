// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/data/loot/DungeonLoot.java
// Source: src/main/java/com/gtocore/data/recipe/gtm/misc/CraftingRecipeLoader.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Append the three normal copper coin entries and the Overseer Cokes to native chest pools and use Modern item IDs.
package dev.gtoceum.core.common.recipe;

import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.core.mixins.LootPoolAccessor;
import com.gregtechceu.gtceu.core.mixins.LootTableAccessor;
import com.gregtechceu.gtceu.data.recipe.VanillaRecipeHelper;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.api.recipe.CoreRecipes;
import dev.gtoceum.core.common.data.ArcadeItems;
import dev.gtoceum.core.common.data.GTOMaterials;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryContainer;
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction;
import net.minecraft.world.level.storage.loot.providers.number.UniformGenerator;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.LootTableLoadEvent;

import java.util.ArrayList;
import java.util.List;

import static dev.gtoceum.core.api.data.tag.GTOTagPrefix.COIN;

@EventBusSubscriber(modid = GtoceumCore.ID)
public final class ExplorationCoins {
    private ExplorationCoins() {}

    @SubscribeEvent
    public static void chest(LootTableLoadEvent event) {
        var key = event.getKey();
        boolean dungeon = key == BuiltInLootTables.SIMPLE_DUNGEON;
        boolean temple = key == BuiltInLootTables.JUNGLE_TEMPLE;
        if (!dungeon && !temple && key != BuiltInLootTables.IGLOO_CHEST && key != BuiltInLootTables.SHIPWRECK_TREASURE) return;
        // Vanilla no longer names the main pool. Preserve the table's other entries, rolls and conditions.
        var pools = ((LootTableAccessor) event.getTable()).getPools();
        if (pools.isEmpty()) return;
        var pool = (LootPoolAccessor) pools.getFirst();
        var entries = new ArrayList<>(pool.getEntries());
        if (!temple) entries.add(entry(ChemicalHelper.getItemOrThrow(COIN, GTMaterials.Copper), dungeon ? 12 : 8, dungeon ? 6 : 3));
        if (dungeon || temple) {
            int[] small = dungeon ? new int[] {5, 4, 3} : new int[] {4, 3, 2};
            int[] large = dungeon ? new int[] {3, 2, 1} : new int[] {2, 2, 1};
            for (int tier = 0; tier < small.length; tier++) {
                entries.add(entry(ArcadeItems.COKE[tier], 4 - tier, small[tier]));
                entries.add(entry(ArcadeItems.LARGE_COKE[tier], 4 - tier, large[tier]));
            }
        }
        pool.setEntries(List.copyOf(entries));
    }

    private static LootPoolEntryContainer entry(ItemLike item, int most, int weight) {
        return LootItem.lootTableItem(item).setWeight(weight)
                .apply(SetItemCountFunction.setCount(UniformGenerator.between(1, most))).build();
    }

    static void recipes() {
        var tiers = List.of(GTMaterials.Copper, GTMaterials.Cupronickel, GTMaterials.Silver, GTMaterials.Gold,
                GTMaterials.Osmium, GTMaterials.Naquadah, GTOMaterials.Amprosium, GTOMaterials.Adamantine,
                GTOMaterials.Infinity, GTOMaterials.Neutron);
        for (int i = 1; i < tiers.size(); i++) {
            var low = tiers.get(i - 1);
            var high = tiers.get(i);
            var coin = ChemicalHelper.getItemOrThrow(COIN, low);
            VanillaRecipeHelper.addShapelessRecipe(CoreRecipes.output(),
                    CoreRecipes.id("coin_upgrade_" + low.getName() + "_to_" + high.getName()),
                    ChemicalHelper.get(COIN, high), coin, coin, coin, coin, coin, coin, coin, coin);
            VanillaRecipeHelper.addShapelessRecipe(CoreRecipes.output(),
                    CoreRecipes.id("coin_downgrade_" + high.getName() + "_to_" + low.getName()),
                    ChemicalHelper.get(COIN, low, 8), ChemicalHelper.getItemOrThrow(COIN, high));
        }
    }
}
