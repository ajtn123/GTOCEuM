// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/recipe/custom/RecyclerLogic.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Adapt the weighted table from common/item/ItemMap.java with recoverable ZPM fragments,
// use GT silicon dust, fix the batch remainder and preserve rolls on backpressure.
package dev.gtoceum.core.common.machine.multiblock.electric;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.recipe.ActionResult;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import dev.gtoceum.core.api.machine.trait.CustomRecipeLogic;
import dev.gtoceum.core.common.data.GTOItems;
import dev.gtoceum.core.common.data.GTORecipeDataKeys;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.LinkedHashMap;
import java.util.TreeMap;

/** One weighted reward per scrap box. Rechecking a blocked output must not reroll the batch. */
public final class RecyclerMachine extends ElectricMultiblockMachine implements CustomRecipeLogic.Holder {
    @SaveField private long seed;

    public RecyclerMachine(BlockEntityCreationInfo info) {
        super(info, new RecyclingLogic(), m -> 1L << Math.max(0, 2 * (m.getTier() - 4)));
    }

    private static final class Rewards {
        private static final TreeMap<Integer, Item> TABLE = new TreeMap<>();

        static {
            add(ChemicalHelper.getItem(TagPrefix.dust, GTMaterials.Endstone), 9);
            add(ChemicalHelper.getItem(TagPrefix.dust, GTMaterials.Magnalium), 9);
            add(ChemicalHelper.getItem(TagPrefix.dust, GTMaterials.Titanium), 9);
            add(ChemicalHelper.getItem(TagPrefix.dust, GTMaterials.Chromium), 9);
            add(ChemicalHelper.getItem(TagPrefix.dust, GTMaterials.Tungsten), 9);
            add(ChemicalHelper.getItem(TagPrefix.dust, GTMaterials.Platinum), 9);
            add(ChemicalHelper.getItem(TagPrefix.gem, GTMaterials.Diamond), 15);
            add(ChemicalHelper.getItem(TagPrefix.gem, GTMaterials.Emerald), 15);
            add(ChemicalHelper.getItem(TagPrefix.gem, GTMaterials.Sapphire), 15);
            add(ChemicalHelper.getItem(TagPrefix.gem, GTMaterials.GreenSapphire), 15);
            add(ChemicalHelper.getItem(TagPrefix.gem, GTMaterials.Ruby), 15);
            add(ChemicalHelper.getItem(TagPrefix.gem, GTMaterials.Olivine), 15);
            add(Items.CAKE, 31);
            add(GTItems.ELECTRONIC_CIRCUIT_MV.asItem(), 62);
            add(ChemicalHelper.getItem(TagPrefix.dust, GTMaterials.Silicon), 62);
            add(ChemicalHelper.getItem(TagPrefix.wireGtSingle, GTMaterials.Gold), 124);
            add(GTItems.ELECTRONIC_CIRCUIT_LV.asItem(), 124);
            add(Items.COOKED_CHICKEN, 124);
            add(Items.COOKED_BEEF, 124);
            add(Items.COOKED_PORKCHOP, 124);
            add(Items.CLAY, 422);
            add(Items.STICK, 1124);
            add(ChemicalHelper.getItem(TagPrefix.gem, GTMaterials.GarnetYellow), 155);
            add(ChemicalHelper.getItem(TagPrefix.gem, GTMaterials.GarnetRed), 155);
            add(ChemicalHelper.getItem(TagPrefix.dust, GTMaterials.GarnetSand), 155);
            add(ChemicalHelper.getItem(TagPrefix.dust, GTMaterials.Steel), 155);
            add(ChemicalHelper.getItem(TagPrefix.dust, GTMaterials.Copper), 374);
            add(ChemicalHelper.getItem(TagPrefix.dust, GTMaterials.Brass), 155);
            add(ChemicalHelper.getItem(TagPrefix.dust, GTMaterials.Tin), 374);
            add(ChemicalHelper.getItem(TagPrefix.dust, GTMaterials.Iron), 311);
            add(ChemicalHelper.getItem(TagPrefix.dust, GTMaterials.Lead), 155);
            add(ChemicalHelper.getItem(TagPrefix.dust, GTMaterials.Aluminium), 155);
            add(ChemicalHelper.getItem(TagPrefix.dust, GTMaterials.Zinc), 155);
            add(ChemicalHelper.getItem(TagPrefix.dust, GTMaterials.Nickel), 155);
            add(ChemicalHelper.getItem(TagPrefix.dust, GTMaterials.Bauxite), 155);
            add(ChemicalHelper.getItem(TagPrefix.dust, GTMaterials.Electrum), 155);
            add(ChemicalHelper.getItem(TagPrefix.dust, GTMaterials.Silver), 155);
            add(ChemicalHelper.getItem(TagPrefix.dust, GTMaterials.Redstone), 280);
            add(ChemicalHelper.getItem(TagPrefix.dust, GTMaterials.Carbon), 249);
            add(ChemicalHelper.getItem(TagPrefix.dust, GTMaterials.Glowstone), 249);
            add(ChemicalHelper.getItem(TagPrefix.dust, GTMaterials.Lapis), 623);
            add(ChemicalHelper.getItem(TagPrefix.dust, GTMaterials.Pyrite), 623);
            add(ChemicalHelper.getItem(TagPrefix.dust, GTMaterials.Calcite), 623);
            add(ChemicalHelper.getItem(TagPrefix.dust, GTMaterials.Obsidian), 467);
            add(ChemicalHelper.getItem(TagPrefix.dust, GTMaterials.Sulfur), 467);
            add(ChemicalHelper.getItem(TagPrefix.dust, GTMaterials.Sodalite), 623);
            add(ChemicalHelper.getItem(TagPrefix.dust, GTMaterials.Charcoal), 779);
            add(ChemicalHelper.getItem(TagPrefix.dust, GTMaterials.Wood), 1184);
            add(ChemicalHelper.getItem(TagPrefix.dust, GTMaterials.Flint), 1246);
            add(ChemicalHelper.getItem(TagPrefix.dust, GTMaterials.Paper), 1184);
            add(GTOItems.SCRAP.asItem(), 2961);
            // Same weight as the rare metal dusts. A full module takes 64 recovered fragments.
            add(GTOItems.ZERO_POINT_MODULE_FRAGMENTS.asItem(), 9);
        }

        private static void add(Item item, int weight) {
            if (item != null && item != Items.AIR) TABLE.put((TABLE.isEmpty() ? 0 : TABLE.lastKey()) + weight, item);
        }

        static Item roll(RandomSource random) {
            return TABLE.higherEntry(random.nextInt(TABLE.lastKey())).getValue();
        }
    }

    public static GTRecipe unpack(int boxes, long seed) {
        if (boxes <= 0 || boxes > Integer.MAX_VALUE / 20) return null;
        var batch = GTRecipeBuilder.ofRaw().inputItems(GTOItems.SCRAP_BOX.asStack(boxes)).duration(20 * boxes).EUt(480);
        var rewards = new LinkedHashMap<Item, Integer>();
        var random = RandomSource.create(seed);
        int rolls = Math.min(boxes, 64);
        for (int i = 0; i < rolls; i++) {
            int count = boxes / rolls + (i < boxes % rolls ? 1 : 0);
            rewards.merge(Rewards.roll(random), count, Integer::sum);
        }
        rewards.forEach((item, count) -> batch.outputItems(new ItemStack(item, count)));
        var recipe = batch.build();
        recipe.data = recipe.data.copy();
        recipe.data.putBoolean(GTORecipeDataKeys.IS_CUSTOM, true);
        return recipe;
    }

    @Override public GTRecipe createCustomRecipe() {
        if (!isFormed()) return null;
        long[] boxes = {0};
        forEachInputItem(stack -> {
            if (stack.is(GTOItems.SCRAP_BOX.asItem())) boxes[0] += stack.getCount();
        });
        if (boxes[0] > 0) {
            if (seed == 0) {
                seed = getLevel().getRandom().nextLong() | 1;
                setChanged();
            }
            return unpack((int) Math.min(Integer.MAX_VALUE / 20, boxes[0]), seed);
        }
        var type = GTORecipeTypes.RECYCLER_RECIPES.get();
        if (getLevel() instanceof net.minecraft.server.level.ServerLevel level) {
            for (var holder : level.recipeAccess().recipeMap().byType(type)) {
                var recipe = holder.value();
                if (RecipeHelper.matchContents(this, recipe).isSuccess()) return recipe.copy();
            }
        }
        return null;
    }

    private static final class RecyclingLogic extends CustomRecipeLogic {
        @Override protected ActionResult handleRecipeIO(GTRecipe recipe, IO io) {
            var result = super.handleRecipeIO(recipe, io);
            if (io == IO.IN && result.isSuccess() && recipe.data.getBooleanOr(GTORecipeDataKeys.IS_CUSTOM, false)) {
                var machine = (RecyclerMachine) getMachine();
                machine.seed = 0;
                machine.setChanged();
            }
            return result;
        }
    }
}
