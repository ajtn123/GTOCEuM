// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import brachy.modularui.widgets.slot.ModularSlot;
import com.gregtechceu.gtceu.api.transfer.item.CustomItemStackHandler;
import dev.ftb.mods.ftbultimine.shape.ShapeRegistry;
import net.blay09.mods.inventoryessentials.InventoryOperations;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;

final class IntegrationChecks {
    static void inventory(GameTestHelper helper) {
        var transfers = new InventoryOperations((menu, slot, button, type) -> {}, InventoryOperations.SlotPolicy.always());
        var slot = new ModularSlot(new CustomItemStackHandler(1), 0);
        helper.assertTrue(transfers.isValidSlot(slot), "Ordinary machine slot rejected");
        var view = new appeng.menu.slot.RestrictedInputSlot(
                appeng.menu.slot.RestrictedInputSlot.PlacableItemType.VIEW_CELL,
                new appeng.util.inv.AppEngInternalInventory(1), 0);
        helper.assertTrue(!transfers.isValidSlot(view), "View cell accepted");
        slot.setEnabled(false);
        helper.assertTrue(!transfers.isValidSlot(slot), "Hidden slot accepted");
        slot.setEnabled(true);
        slot.initialize(null, true);
        helper.assertTrue(!transfers.isValidSlot(slot), "Ghost slot accepted");
    }

    static void cutting(GameTestHelper helper) {
        var pos = new BlockPos(1, 2, 1);
        var items = net.minecraft.core.registries.BuiltInRegistries.ITEM;
        var blocks = net.minecraft.core.registries.BuiltInRegistries.BLOCK;
        helper.setBlock(pos.below(), net.minecraft.world.level.block.Blocks.OBSIDIAN);
        helper.setBlock(pos, blocks.getValue(net.minecraft.resources.Identifier.parse("farmersdelight:cutting_board")));
        var board = (vectorwing.farmersdelight.common.block.entity.CuttingBoardBlockEntity)
                helper.getLevel().getBlockEntity(helper.absolutePos(pos));
        var onion = items.getValue(net.minecraft.resources.Identifier.parse("farmersdelight:onion"));
        var knife = items.getValue(net.minecraft.resources.Identifier.parse("farmersdelight:iron_knife"));
        board.addItem(onion.getDefaultInstance());
        helper.assertTrue(!board.processStoredItemUsingTool(net.minecraft.world.item.ItemStack.EMPTY, null),
                "Cut onion without knife");
        helper.assertTrue(board.processStoredItemUsingTool(knife.getDefaultInstance(), null)
                && board.getStoredItem().isEmpty(), "Cutting did not consume onion");
    }

    static void cooking(GameTestHelper helper) {
        var pos = new BlockPos(2, 2, 1);
        var items = net.minecraft.core.registries.BuiltInRegistries.ITEM;
        var level = helper.getLevel();
        helper.setBlock(pos.below(), net.minecraft.world.level.block.Blocks.MAGMA_BLOCK);
        helper.setBlock(pos, net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(
                net.minecraft.resources.Identifier.parse("farmersdelight:cooking_pot")));
        var pot = (vectorwing.farmersdelight.common.block.entity.CookingPotBlockEntity)
                level.getBlockEntity(helper.absolutePos(pos));
        var rice = items.getValue(net.minecraft.resources.Identifier.parse("farmersdelight:rice"));
        var cooked = items.getValue(net.minecraft.resources.Identifier.parse("farmersdelight:cooked_rice"));
        var inventory = pot.getInventory();
        inventory.set(0, net.neoforged.neoforge.transfer.item.ItemResource.of(rice.getDefaultInstance()), 1);
        inventory.set(7, net.neoforged.neoforge.transfer.item.ItemResource.of(
                net.minecraft.world.item.Items.BOWL.getDefaultInstance()), 1);
        for (int tick = 0; tick < 101; tick++) {
            vectorwing.farmersdelight.common.block.entity.CookingPotBlockEntity.cookingTick(
                    level, pot.getBlockPos(), pot.getBlockState(), pot);
        }
        helper.assertTrue(inventory.getAmountAsInt(0) == 0 && inventory.getAmountAsInt(8) == 1
                && inventory.getResource(8).toStack(1).is(cooked), "Rice did not cook and serve in a heated cooking pot");
        pot.clearContent();
        helper.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR);
    }

    static void ultimine(GameTestHelper helper) {
        var player = net.neoforged.neoforge.common.util.FakePlayerFactory.get(helper.getLevel(),
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "Ultimine-Tester"));
        var origin = helper.absolutePos(new BlockPos(1, 1, 1));
        var context = new dev.ftb.mods.ftbultimine.api.shape.ShapeContext(player, origin,
                net.minecraft.core.Direction.UP, helper.getLevel().getBlockState(origin), (a, b) -> a == b, 128);
        helper.assertTrue(context.maxBlocks() == 1, "Ultimine empty hand limit");
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,
                net.minecraft.world.item.Items.IRON_PICKAXE.getDefaultInstance());
        helper.assertTrue(context.maxBlocks() == 16, "Ultimine vanilla tool limit");
        if (net.neoforged.fml.ModList.get().isLoaded("apotheosis"))
            dev.gtoceum.core.integration.apotheosis.MiningTest.check(helper, player, context, origin);
        var cable = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.BLOCK,
                net.minecraft.resources.Identifier.parse("ftbultimine:excluded_blocks"));
        helper.assertTrue(appeng.core.definitions.AEBlocks.CABLE_BUS.block().defaultBlockState().is(cable),
                "Ultimine must exclude cable buses");
        var registry = ShapeRegistry.getInstance(false);
        boolean shapeless = false;
        for (int i = 0; i < registry.shapeCount(); i++) {
            var name = registry.getShape(i).getName();
            helper.assertTrue(!name.equals(GtoceumCore.id("area")), "Ultimine must not jump across gaps");
            if (name.toString().equals("ftbultimine:shapeless")) shapeless = true;
        }
        helper.assertTrue(shapeless, "Keep FTB Ultimine's connected shapeless mode");
    }
}
