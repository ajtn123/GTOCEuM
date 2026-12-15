// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70.
// Source: src/main/java/com/gtocore/common/machine/multiblock/electric/BlockConversionRoomMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Run powered GT8 cycles, use a removable card and enforce per-pass bus capacity.
package dev.gtoceum.core.common.machine.multiblock.electric;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;
import com.gregtechceu.gtceu.utils.ExtendedUseOnContext;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import dev.gtoceum.core.api.machine.trait.CustomRecipeLogic;
import dev.gtoceum.core.common.data.GTOBlocks;
import dev.gtoceum.core.common.data.GTOItems;
import dev.gtoceum.core.common.machine.multiblock.part.BlockBusPartMachine;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class BlockConversionRoomMachine extends ElectricMultiblockMachine implements CustomRecipeLogic.Holder {
    private final boolean large;
    @SaveField private boolean card;

    public static final Map<Block, Block> COV_RECIPE = conversions();

    private static Map<Block, Block> conversions() {
        var recipes = new LinkedHashMap<Block, Block>();
        recipes.put(Blocks.BONE_BLOCK, GTOBlocks.ESSENCE_BLOCK.get());
        recipes.put(Blocks.OAK_LOG, Blocks.CRIMSON_STEM);
        recipes.put(Blocks.BIRCH_LOG, Blocks.WARPED_STEM);
        var calcium = ChemicalHelper.getBlock(TagPrefix.block, GTMaterials.Calcium);
        if (calcium != Blocks.AIR) recipes.put(calcium, Blocks.BONE_BLOCK);
        recipes.put(Blocks.MOSS_BLOCK, Blocks.SCULK);
        recipes.put(Blocks.GRASS_BLOCK, Blocks.MOSS_BLOCK);
        recipes.put(GTOBlocks.INFUSED_OBSIDIAN.get(), GTOBlocks.DRACONIUM_BLOCK_CHARGED.get());
        var blocks = BuiltInRegistries.BLOCK;
        blocks.getOptional(Identifier.parse("farmersdelight:organic_compost")).ifPresent(compost ->
                blocks.getOptional(Identifier.parse("farmersdelight:rich_soil")).ifPresent(soil -> recipes.put(compost, soil)));
        return Map.copyOf(recipes);
    }

    public BlockConversionRoomMachine(BlockEntityCreationInfo info, boolean large) {
        super(info, new CustomRecipeLogic(), machine -> 1);
        this.large = large;
        getRecipeLogic().setKeepSubscribing(true);
    }

    public static int budget(boolean large, int tier) {
        if (!large) return Math.max(0, tier * 4 - 7);
        return Math.max(0, (Math.min(tier, GTValues.UHV) - 1) * 64) << Math.max(0, tier - GTValues.UHV);
    }

    @Override
    public GTRecipe createCustomRecipe() {
        if (!isFormed() || budget(large, getTier()) == 0) return null;
        return GTRecipeBuilder.ofRaw().duration(400).EUt(GTValues.V[getTier()]).build();
    }

    @Override
    public boolean onWorking() {
        if (!super.onWorking()) return false;
        if ((getRecipeLogic().getProgress() + 1) % 20 != 0) return true;
        int remaining = budget(large, getTier());
        boolean bus = false;
        if (card) for (var part : getParts()) {
            if (part instanceof BlockBusPartMachine storage) {
                bus = true;
                remaining = storage.convert(COV_RECIPE, remaining);
                if (remaining == 0) break;
            }
        }
        if (!bus) {
            var level = getLevel();
            int side = large ? 9 : 5;
            int volume = side * side * (large ? 7 : 5);
            int previous = -1;
            for (int i = 0; i < remaining; i++) {
                int index;
                do index = level.getRandom().nextInt(volume); while (index == previous);
                previous = index;
                var pos = getBlockPos().offset(index % side - side / 2, -1 - index / (side * side),
                        (index / side) % side - side / 2);
                var result = COV_RECIPE.get(level.getBlockState(pos).getBlock());
                if (result != null) level.setBlockAndUpdate(pos, result.defaultBlockState());
            }
        }
        return true;
    }

    @Override
    public InteractionResult onUse(ExtendedUseOnContext context) {
        var held = context.getItemInHand();
        var player = context.getPlayer();
        if (player == null || (card ? !held.isEmpty() || !player.isShiftKeyDown() :
                !held.is(GTOItems.CONVERSION_SIMULATE_CARD.get()))) return super.onUse(context);
        if (!isRemote()) {
            if (card) player.setItemInHand(context.getHand(), GTOItems.CONVERSION_SIMULATE_CARD.asStack());
            else held.shrink(1);
            card = !card;
            setChanged();
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void modifyDrops(List<ItemStack> drops) {
        super.modifyDrops(drops);
        if (card) drops.add(GTOItems.CONVERSION_SIMULATE_CARD.asStack());
    }
}
