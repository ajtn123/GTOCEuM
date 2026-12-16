// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import appeng.api.networking.energy.IAEPowerStorage;
import appeng.blockentity.networking.CreativeEnergyCellBlockEntity;
import appeng.core.definitions.AEBlocks;
import com.gregtechceu.gtceu.common.data.GTItems;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;

final class CraftedEnergyCellTest {
    static void check(GameTestHelper helper) {
        var level = helper.getLevel();
        var recipes = level.getServer().getRecipeManager();
        var recipe = (ShapedRecipe) recipes.byKey(ResourceKey.create(Registries.RECIPE,
                GtoceumCore.id("shaped/creative_energy_cell"))).orElseThrow().value();
        var slots = new ArrayList<ItemStack>();
        for (int i = 0; i < 9; i++) slots.add(i == 4 ? GTItems.FIELD_GENERATOR_UV.asStack() :
                new ItemStack(AEBlocks.DENSE_ENERGY_CELL.block()));
        var input = CraftingInput.of(3, 3, slots);
        helper.assertTrue(recipe.matches(input, level), "Original UV cell pattern");
        var crafted = recipe.assemble(input);
        var original = new ItemStack(AEBlocks.CREATIVE_ENERGY_CELL.block());
        helper.assertTrue(crafted.is(original.getItem()) && !ItemStack.isSameItemSameComponents(crafted, original),
                "Only the crafted copy should carry the inert state");
        var assembly = recipes.recipeMap().byType(GTORecipeTypes.ASSEMBLY_LINE_RECIPES.get()).stream()
                .map(h -> h.value()).filter(r -> r.id.getPath().endsWith("/infinite_cell_component"))
                .findFirst().orElseThrow();
        helper.assertTrue(assembly.getInputContents(ItemRecipeCapability.CAP).stream()
                .map(entry -> ItemRecipeCapability.CAP.of(entry.content()))
                .anyMatch(i -> i.test(crafted.copyWithCount(64))), "Assembly must accept crafted cells");
        if (!GtoceumCore.hasAE2Fork()) return;
        var pos = helper.absolutePos(new BlockPos(16, 3, 16));
        var inert = place(helper, pos, crafted.copy());
        var creative = place(helper, pos.east(3), original);
        var drops = Block.getDrops(inert.getBlockState(), level, pos, inert);
        helper.assertTrue(drops.size() == 1 && ItemStack.isSameItemSameComponents(drops.getFirst(), crafted),
                "Dismantling must retain the crafted cell marker");
        var replaced = place(helper, pos.south(3), drops.getFirst());
        helper.runAfterDelay(25, () -> {
            for (var cell : java.util.List.of(inert, replaced))
                helper.assertTrue(cell.getMainNode().getNode().getService(IAEPowerStorage.class) == null &&
                        cell.getAECurrentPower() == 0 && !cell.getMainNode().isPowered(),
                        "Crafted cell supplied AE power");
            helper.assertTrue(creative.getMainNode().isPowered() && creative.getAECurrentPower() > 0,
                    "Unmarked creative cell must still supply power");
        });
    }

    private static CreativeEnergyCellBlockEntity place(GameTestHelper helper, BlockPos pos, ItemStack stack) {
        var level = helper.getLevel();
        level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
        var hit = new BlockHitResult(Vec3.atBottomCenterOf(pos), Direction.UP, pos.below(), false);
        var context = new BlockPlaceContext(level, null, InteractionHand.MAIN_HAND, stack, hit);
        helper.assertTrue(((BlockItem) stack.getItem()).place(context).consumesAction(), "Place cell at " + pos);
        return (CreativeEnergyCellBlockEntity) level.getBlockEntity(pos);
    }
}
