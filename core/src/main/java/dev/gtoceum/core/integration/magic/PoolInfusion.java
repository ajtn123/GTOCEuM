// SPDX-License-Identifier: MIT
package dev.gtoceum.core.integration.magic;

import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import velrondevs.botania.api.item.ManaDissolvable;
import velrondevs.botania.common.block.block_entity.mana.ManaPoolBlockEntity;
import velrondevs.botania.common.helper.EntityHelper;
import velrondevs.botania.xplat.XplatAbstractions;

import java.util.List;

/** Botania's pool infusion for several items of a dropped stack at once. */
final class PoolInfusion {
    private PoolInfusion() {}

    static boolean infuse(ManaPoolBlockEntity pool, ItemEntity item, int rate) {
        var level = pool.getLevel();
        if (level == null || level.isClientSide()) return false;
        for (int i = 0; i < rate && item.isAlive() && item.getItem().getItem() instanceof ManaDissolvable dissolvable; i++)
            dissolvable.onDissolveTick(pool, item);
        var input = item.getItem();
        if (!item.isAlive() || input.isEmpty()
                || XplatAbstractions.INSTANCE.itemFlagsComponent(item).manaInfusionSpawned) return false;
        var pos = pool.getBlockPos();
        var holder = pool.getMatchingRecipeHolder(input, level.getBlockState(pos.below()));
        if (holder == null) return false;
        int cost = Math.max(0, holder.value().getManaToConsume());
        int count = Math.min(rate, input.getCount());
        if (cost > 0) count = Math.min(count, pool.getCurrentMana() / cost);
        if (count <= 0) return false;

        var output = holder.value().getRecipeOutput(level.registryAccess(), input);
        pool.receiveMana(-cost * count);
        if (item.getOwner() instanceof Player player) {
            player.triggerRecipeCrafted(holder, List.of(output));
            output.onCraftedBy(player, output.getCount() * count);
        }
        input.shrink(count);
        EntityHelper.syncItem(item);
        item.setOnGround(false);
        for (int left = output.getCount() * count; left > 0; left -= output.getMaxStackSize()) {
            var spawned = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 1.5, pos.getZ() + 0.5,
                    output.copyWithCount(Math.min(left, output.getMaxStackSize())));
            XplatAbstractions.INSTANCE.itemFlagsComponent(spawned).manaInfusionSpawned = true;
            level.addFreshEntity(spawned);
        }
        pool.craftingEffect(true);
        return true;
    }
}
