// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.storage.StorageCells;
import appeng.core.definitions.AEItems;
import appeng.items.tools.powered.PortableCellItem;
import appeng.menu.locator.MenuLocators;
import appeng.recipes.game.StorageCellDisassemblyRecipe;
import com.mojang.authlib.GameProfile;
import com.mojang.serialization.JsonOps;
import dev.gtoceum.core.ae.CoreAE;
import java.util.List;
import java.util.UUID;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

public final class PortableCellTest {
    private static final IActionSource SOURCE = IActionSource.empty();

    private static void checkDetails(GameTestHelper helper, Item item, String... keys) {
        var lines = new ItemStack(item).getTooltipLines(Item.TooltipContext.of(helper.getLevel()), null, TooltipFlag.NORMAL);
        for (var key : keys) {
            long count = lines.stream().filter(line -> line.getContents() instanceof TranslatableContents text
                    && key.equals(text.getKey())).count();
            helper.assertTrue(count == 1, key + " added " + count + " times");
        }
    }

    static void check(GameTestHelper h) {
        checkDetails(h, CoreAE.ISSUE_SPATIAL_CELL.get(), "gtoceum_core.ae.mirror_cell.use",
                "gtoceum_core.ae.mirror_cell.contents");
        checkDetails(h, CoreAE.SPEED_CARDS.getFirst().get(), "gtoceum_core.ae.card_rate", "gtoceum_core.ae.card_limit");
        issued(h, AEItems.ISSUE_ITEM_CELL.get(), AEItems.PORTABLE_ITEM_CELL1K.get(), AEItemKey.of(Items.STONE), 64);
        issued(h, AEItems.ISSUE_FLUID_CELL.get(), AEItems.PORTABLE_FLUID_CELL1K.get(), AEFluidKey.of(Fluids.WATER), 1000);
        var cells = List.of(AEItems.PORTABLE_ITEM_CELL1K, AEItems.PORTABLE_ITEM_CELL4K,
                AEItems.PORTABLE_ITEM_CELL16K, AEItems.PORTABLE_ITEM_CELL64K, AEItems.PORTABLE_ITEM_CELL256K,
                AEItems.PORTABLE_ITEM_CELL1M, AEItems.PORTABLE_ITEM_CELL4M);
        int[] caps = {54, 90, 126, 180, 256, 512, 1024};
        for (int i = 0; i < caps.length; i++) {
            var cell = cells.get(i).get();
            var stack = new ItemStack(cell);
            h.assertTrue(cell.getUpgrades(stack).size() == i + 2, "Powered upgrade count " + i);
            var storage = StorageCells.getCellInventory(stack, null);
            for (int n = 0; n <= caps[i]; n++) {
                var item = new ItemStack(Items.STONE);
                item.set(DataComponents.CUSTOM_NAME, Component.literal("stone-" + n));
                long inserted = storage.insert(AEItemKey.of(item), 1, Actionable.MODULATE, SOURCE);
                h.assertTrue(inserted == (n < caps[i] ? 1 : 0), "Tier " + i + " type " + n);
            }
            h.assertTrue(StorageCells.getCellInventory(stack.copy(), null).getAvailableStacks().size() == caps[i],
                    "Distinct types persist " + i);
            if (i >= 4 && i < 6) {
                var next = cells.get(i + 1).get();
                var recipe = recipe(h, i == 4 ? "upgrade_1m" : "upgrade_4m");
                cell.getUpgrades(stack).setItemDirect(0, new ItemStack(AEItems.ENERGY_CARD.asItem()));
                cell.injectAEPower(stack, 37, Actionable.MODULATE);
                var input = pair(stack, new ItemStack(next.getTier().componentSupplier().get()));
                var output = recipe.assemble(input);
                h.assertTrue(recipe.matches(input, h.getLevel()) && output.is(next)
                        && next.getUpgrades(output).isInstalled(AEItems.ENERGY_CARD)
                        && next.getAECurrentPower(output) == 37
                        && StorageCells.getCellInventory(output, null).getAvailableStacks().size() == caps[i]
                        && recipe.getRemainingItems(input).get(0).is(cell.getTier().componentSupplier().get()),
                        "Powered upgrade lost contents, charge, card or old component " + i);
            }
        }
        rewards(h);
        h.succeed();
    }

    private static ServerPlayer recruit(ServerLevel level, int index) {
        var player = new ServerPlayer(level.getServer(), level,
                new GameProfile(UUID.randomUUID(), "Recruit-" + index), ClientInformation.createDefault());
        // NeoForge suppresses advancement triggers on FakePlayer. Only borrow its packet sink.
        player.connection = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "Reward-Sink")).connection;
        return player;
    }

    private static void rewards(GameTestHelper h) {
        var level = h.getLevel();
        for (int i = 0; i < 2; i++) {
            var player = recruit(level, i);
            var inv = player.getInventory();
            var trigger = CriteriaTriggers.INVENTORY_CHANGED;
            for (var id : List.of("minecraft:crafting_table", "minecraft:leather", "gtceu:bronze_ingot",
                    "gtceu:lp_steam_macerator", "gtoceum_core:brick_kiln", "gtceu:mv_electric_motor")) {
                var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(
                        net.minecraft.resources.Identifier.parse(id));
                var stack = new ItemStack(item);
                inv.setItem(8, stack);
                if (item == Items.LEATHER) {
                    stack.setCount(3);
                    trigger.trigger(player, inv, stack);
                    h.assertTrue(inv.countItem(AEItems.ISSUE_ITEM_CELL.asItem()) == 1, "Leather reward was early");
                    stack.setCount(4);
                }
                trigger.trigger(player, inv, stack);
                trigger.trigger(player, inv, stack);
            }
            h.assertTrue(player.getInventory().countItem(AEItems.ISSUE_ITEM_CELL.asItem()) == 4
                    && inv.countItem(CoreAE.ISSUE_TERMINAL.get()) == 1
                    && inv.countItem(CoreAE.ISSUE_SPATIAL_CELL.get()) == 1
                    && player.getInventory().countItem(AEItems.ISSUE_FLUID_CELL.asItem()) == 1,
                    "Incorrect personal reward count " + i);

            var terminal = CoreAE.ISSUE_TERMINAL.get();
            var warranty = level.getServer().getAdvancements().get(dev.gtoceum.core.ae.CoreAE.id("issue/warranty_void"));
            h.assertTrue(warranty != null, "Missing warranty advancement");
            inv.setItem(0, new ItemStack(terminal));
            var powered = i == 0 ? AEItems.PORTABLE_ITEM_CELL1K.stack() : AEItems.PORTABLE_FLUID_CELL1K.stack();
            inv.setItem(9, powered);
            trigger.trigger(player, inv, powered);
            var host = terminal.getMenuHost(player, MenuLocators.forInventorySlot(0), null);
            var menu = new appeng.menu.me.items.CraftingTermMenu(1, inv, host);
            var slots = menu.getSlots(appeng.menu.SlotSemantics.STORAGE_CELL);
            slots.get(0).set(AEItems.ISSUE_ITEM_CELL.stack());
            slots.get(1).set(AEItems.ISSUE_FLUID_CELL.stack());
            h.assertFalse(player.getAdvancements().getOrStartProgress(warranty).isDone(), "Carrying or issued cells voided warranty");
            slots.get(4).set(inv.removeItemNoUpdate(9));
            h.assertTrue(player.getAdvancements().getOrStartProgress(warranty).isDone(), "Installing a powered cell did not void warranty");
            player.getAdvancements().revoke(warranty, "install");
            var reopened = terminal.getMenuHost(player, MenuLocators.forInventorySlot(0), null);
            reopened.getPortableCells().extractItem(4, 1, false);
            h.assertFalse(player.getAdvancements().getOrStartProgress(warranty).isDone(), "Reopening or removal voided warranty");
            h.assertFalse(breedChickens(player), "Chickens bred outside the Mirror earned the advancement");
        }
    }

    private static boolean breedChickens(ServerPlayer player) {
        var level = player.level();
        var birds = level.getServer().getAdvancements().get(dev.gtoceum.core.ae.CoreAE.id("mirror/birds"));
        if (birds == null) throw new AssertionError("Missing advancement for birds in the Mirror");
        var chicken = EntityType.CHICKEN.create(level, EntitySpawnReason.BREEDING);
        if (chicken == null) throw new AssertionError("Could not create a chicken in " + level.dimension().identifier());
        CriteriaTriggers.BRED_ANIMALS.trigger(player, chicken, chicken, chicken);
        return player.getAdvancements().getOrStartProgress(birds).isDone();
    }

    /** GameTestServer's flat preset omits datapack dimensions. Check both sides on the dedicated server. */
    public static void mirrorBirds(ServerLevel home, ServerLevel mirror) {
        for (int i = 0; i < 2; i++) {
            var player = recruit(home, i);
            if (breedChickens(player)) throw new AssertionError("Chickens bred on Pelara earned the advancement");
            player.setServerLevel(mirror);
            if (!breedChickens(player)) throw new AssertionError("Chickens bred in the Mirror did not earn the advancement");
            player.setServerLevel(home);
        }
    }

    private static void issued(GameTestHelper h, PortableCellItem item, PortableCellItem powered, AEKey key, int count) {
        var level = h.getLevel();
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "Cell-Tester"));
        var stack = new ItemStack(item);
        var other = stack.copy();
        disassembly(h, item, powered);
        player.getInventory().setItem(0, stack);
        var host = item.getMenuHost(player, MenuLocators.forInventorySlot(0), null);
        h.assertTrue(host.getLinkStatus().connected() && host.insert(player, key, count, Actionable.MODULATE) == count,
                "Issued terminal unavailable " + item);
        h.assertTrue(item.getUpgrades(stack).size() == 0 && item.injectAEPower(stack, 32, Actionable.MODULATE) == 32
                && item.extractAEPower(stack, 32, Actionable.MODULATE) == 0
                && StorageCellDisassemblyRecipe.getDisassemblyResult(level, item).isEmpty()
                && StorageCells.getCellInventory(other, null).getAvailableStacks().isEmpty(), "Issued cell isolation");
        item.getConfigInventory(stack).setStack(0, new GenericStack(key, 1));
        var ops = level.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        var saved = ItemStack.CODEC.parse(ops, ItemStack.CODEC.encodeStart(ops, stack).getOrThrow()).getOrThrow();
        var recipe = recipe(h, "convert_issue_cell");
        var target = new ItemStack(powered);
        var input = pair(saved, target);
        var output = recipe.assemble(input);
        h.assertTrue(recipe.matches(input, level) && output.is(powered)
                && key.equals(powered.getConfigInventory(output).getKey(0))
                && StorageCells.getCellInventory(output, null).extract(key, Long.MAX_VALUE, Actionable.SIMULATE, SOURCE) == count,
                "Conversion lost filters or resources " + item);
        player.getInventory().setItem(0, output);
        h.assertTrue(!powered.getMenuHost(player, MenuLocators.forInventorySlot(0), null).getLinkStatus().connected(),
                "Powered version retained internal power");
        powered.injectAEPower(target, 10, Actionable.MODULATE);
        h.assertTrue(!recipe.matches(pair(saved, target), level) && recipe.assemble(pair(saved, output)).isEmpty()
                && !recipe.matches(pair(saved, other), level), "Conversion accepted unsafe destination");
    }

    private static void disassembly(GameTestHelper h, PortableCellItem issued, PortableCellItem powered) {
        var level = h.getLevel();
        var pos = h.absolutePos(new BlockPos(2, 2, 2));
        var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        for (boolean onBlock : new boolean[]{true, false}) {
            for (var item : List.of(issued, powered)) {
                var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "Dismantle"));
                var cell = new ItemStack(item);
                var hand = InteractionHand.MAIN_HAND;
                player.setItemInHand(hand, cell);
                player.setShiftKeyDown(true);
                var inventory = player.getInventory();
                var drops = StorageCellDisassemblyRecipe.getDisassemblyResult(level, item);
                h.assertTrue(drops.isEmpty() == (item == issued), "Unexpected disassembly recipe for " + item);
                if (onBlock) {
                    var outcome = item.onItemUseFirst(cell, new UseOnContext(player, hand, hit));
                    h.assertTrue(outcome == (item == issued ? InteractionResult.PASS : InteractionResult.SUCCESS),
                            "Incorrect secondary use on a block " + item);
                } else {
                    item.use(level, player, hand);
                    player.closeContainer();
                }
                if (item == issued) {
                    h.assertTrue(player.getItemInHand(hand) == cell && cell.getCount() == 1 &&
                                    inventory.getNonEquipmentItems().stream().filter(s -> !s.isEmpty()).count() == 1,
                            "Empty issued cell gave back an AE component, block=" + onBlock);
                } else {
                    h.assertTrue(inventory.countItem(item) == 0 && drops.stream()
                                    .allMatch(s -> inventory.countItem(s.getItem()) >= s.getCount()),
                            "Powered cell disassembly failed, block=" + onBlock);
                }
            }
        }
    }

    private static CraftingInput pair(ItemStack a, ItemStack b) {
        return CraftingInput.of(2, 1, List.of(a, b));
    }

    private static CraftingRecipe recipe(GameTestHelper h, String id) {
        return (CraftingRecipe) h.getLevel().getServer().getRecipeManager()
                .byKey(ResourceKey.create(Registries.RECIPE, GtoceumCore.id("portable/" + id))).orElseThrow().value();
    }
}
