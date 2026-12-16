// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/item/misc/GrassHarvesterBehaviour.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use current grass IDs, fire the NeoForge break hook and charge only for real harvests.
package dev.gtoceum.core.common.item;

import com.gregtechceu.gtceu.api.item.component.IInteractionItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.CommonHooks;

import java.util.Map;
import java.util.Set;

public final class GrassHarvesterBehaviour implements IInteractionItem {
    private static final Set<Block> PLANTS = Set.of(Blocks.SHORT_GRASS, Blocks.TALL_GRASS,
            Blocks.SEAGRASS, Blocks.TALL_SEAGRASS, Blocks.FERN, Blocks.LARGE_FERN);
    private static final Map<Item, Float> SEEDS = Map.of(Items.WHEAT_SEEDS, 0.9F, Items.BEETROOT_SEEDS, 0.1F,
            Items.MELON_SEEDS, 0.005F, Items.PUMPKIN_SEEDS, 0.005F, Items.POTATO, 0.005F, Items.CARROT, 0.005F);

    @Override public InteractionResult useOn(UseOnContext context) {
        var level = context.getLevel();
        var pos = context.getClickedPos();
        var state = level.getBlockState(pos);
        if (!PLANTS.contains(state.getBlock())) return InteractionResult.PASS;
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (!(context.getPlayer() instanceof ServerPlayer player) || !level.mayInteract(player, pos) ||
                !player.mayUseItemAt(pos, context.getClickedFace(), context.getItemInHand()) ||
                CommonHooks.fireBlockBreak(level, player.gameMode.getGameModeForPlayer(), player, pos, state).isCanceled() ||
                level.getBlockState(pos) != state || !level.destroyBlock(pos, false, player)) return InteractionResult.FAIL;
        SEEDS.forEach((item, chance) -> {
            if (level.getRandom().nextFloat() < chance) Block.popResource(level, pos, new ItemStack(item));
        });
        context.getItemInHand().hurtAndBreak(1, player, context.getHand().asEquipmentSlot());
        return InteractionResult.SUCCESS;
    }
}
