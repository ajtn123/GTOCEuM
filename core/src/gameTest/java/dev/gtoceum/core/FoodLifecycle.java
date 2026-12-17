// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.cazsius.solcarrot.tracking.FoodList;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import team.creative.solonion.api.SOLOnionAPI;

import java.util.List;

/** Exercises the two installed food trackers across the disposable login's real respawns. */
final class FoodLifecycle {
    private static final List<Item> FOODS = List.of(
            Items.APPLE, Items.BREAD, Items.BAKED_POTATO, Items.CARROT, Items.COOKED_BEEF,
            Items.COOKED_CHICKEN, Items.COOKED_PORKCHOP, Items.COOKIE, Items.MELON_SLICE, Items.BEETROOT);

    private FoodLifecycle() {}

    static void eat(ServerPlayer player) {
        var carrot = FoodList.get(player);
        var onion = SOLOnionAPI.getFoodCapability(player);
        for (var food : FOODS) {
            var stack = food.getDefaultInstance();
            var result = stack.copy().finishUsingItem(player.level(), player);
            net.neoforged.neoforge.event.EventHooks.onItemUseFinish(player, stack, 0, result);
        }
        var modifier = player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH)
                .getModifier(net.minecraft.resources.Identifier.parse("solcarrot:health_gained"));
        if (modifier == null || modifier.amount() <= 0) throw new AssertionError("Missing first food milestone");
        if (carrot.getEatenFoodCount() != FOODS.size() || FOODS.stream().anyMatch(food -> !carrot.hasEaten(food)))
            throw new AssertionError("Carrot did not record ten unique foods");
        if (FOODS.stream().anyMatch(food -> !onion.hasEaten(player, food.getDefaultInstance())))
            throw new AssertionError("Onion did not record ten unique foods");
    }

    static void respawn(ServerPlayer player) {
        var carrot = FoodList.get(player);
        var onion = SOLOnionAPI.getFoodCapability(player);
        if (carrot.getEatenFoodCount() != FOODS.size() || FOODS.stream().anyMatch(food -> !carrot.hasEaten(food)))
            throw new AssertionError("Carrot food history did not persist through death");
        if (FOODS.stream().anyMatch(food -> onion.hasEaten(player, food.getDefaultInstance())))
            throw new AssertionError("Onion food history did not reset on death");
    }
}
