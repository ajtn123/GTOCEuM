// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import appeng.api.config.Actionable;
import appeng.api.networking.IFacility;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.blockentity.qnb.QuantumBridgeBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.helpers.IPatternTerminalLogicHost;
import appeng.menu.locator.MenuLocators;
import com.mojang.authlib.GameProfile;
import de.mari_023.ae2wtlib.api.AE2wtlibComponents;
import de.mari_023.ae2wtlib.api.StackWrapper;
import de.mari_023.ae2wtlib.api.registration.WTDefinition;
import de.mari_023.ae2wtlib.api.terminal.ItemWT;
import de.mari_023.ae2wtlib.api.terminal.WUTHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

final class WirelessPageTest {
    // No access point in this structure. The entangled pair is the only possible connection.
    static void quantum(GameTestHelper helper) {
        var level = helper.getLevel();
        var center = new BlockPos(2, 2, 2);
        for (int x = -1; x <= 1; x++) {
            for (int y = -1; y <= 1; y++) {
                helper.setBlock(center.offset(x, y, 0), x == 0 && y == 0
                        ? AEBlocks.QUANTUM_LINK.block() : AEBlocks.QUANTUM_RING.block());
            }
        }
        helper.setBlock(center.below(2), AEBlocks.CREATIVE_ENERGY_CELL.block());
        helper.setBlock(center.west(2), CoreAE.SECURITY.get());
        helper.setBlock(center.east(2), CoreAE.DISK.get());
        var control = (NetworkMachine) level.getBlockEntity(helper.absolutePos(center.west(2)));
        var disk = (NetworkMachine) level.getBlockEntity(helper.absolutePos(center.east(2)));
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "Quantum-Test"));
        control.owner = player.getUUID();
        disk.interact(player, AEItems.CELL_COMPONENT_1K.stack());
        var pair = AEItems.QUANTUM_ENTANGLED_SINGULARITY.stack();
        QuantumBridgeBlockEntity.assignFrequency(pair);
        helper.runAfterDelay(25, () -> {
            var link = (QuantumBridgeBlockEntity) level.getBlockEntity(helper.absolutePos(center));
            helper.assertTrue(link.isFormed(), "Quantum bridge did not form");
            link.getInternalInventory().setItemDirect(0, pair.copy());
        });
        helper.runAfterDelay(65, () -> {
            var stack = WTDefinition.of("pattern_encoding").universalTerminalStack();
            var item = (ItemWT) stack.getItem();
            var card = BuiltInRegistries.ITEM.getOptional(Identifier.parse("ae2wtlib:quantum_bridge_card")).orElseThrow();
            helper.assertTrue(item.getUpgrades(stack).addItems(new ItemStack(card)).isEmpty(), "Cannot install bridge card");
            stack.set(AE2wtlibComponents.SINGULARITY, new StackWrapper(pair));
            item.injectAEPower(stack, Double.MAX_VALUE, Actionable.MODULATE);
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            var host = item.getMenuHost(player, MenuLocators.forHand(player, InteractionHand.MAIN_HAND), null);
            host.tick();
            helper.assertTrue(host.getActionableNode() != null, "Quantum owner failed to connect " + host.getLinkStatus());
            var inventory = host.getInventory();
            var key = AEItemKey.of(Items.EMERALD);
            var source = IActionSource.empty();
            helper.assertTrue(inventory.insert(key, 5, Actionable.MODULATE, source) == 5, "Quantum deposit failed");
            control.owner = UUID.randomUUID();
            helper.assertTrue(inventory.extract(key, 5, Actionable.SIMULATE, source) == 0, "Same-tick cached storage bypass");
            host.tick();
            helper.assertTrue(host.getActionableNode() == null && !host.getLinkStatus().connected(), "Quantum link bypass");
            helper.assertTrue(inventory.extract(key, 5, Actionable.MODULATE, source) == 0, "Cached storage bypass");
            control.owner = player.getUUID();
            host.tick();
            helper.assertTrue(inventory.extract(key, 5, Actionable.MODULATE, source) == 5, "Quantum reconnect failed");
            helper.succeed();
        });
    }

    private static ItemStack craft(GameTestHelper helper, String name, ItemStack other) {
        var level = helper.getLevel();
        var id = CoreAE.id("wireless/facility_" + name);
        var recipe = (CraftingRecipe) level.getServer().getRecipeManager()
                .byKey(ResourceKey.create(Registries.RECIPE, id)).orElseThrow().value();
        var input = CraftingInput.of(2, 1, List.of(new ItemStack(CoreAE.WIRELESS.get()), other));
        helper.assertTrue(recipe.matches(input, level), "Cannot craft " + name);
        var result = recipe.assemble(input);
        helper.assertTrue(WUTHandler.hasTerminal(result, WTDefinition.of("gto_facility")), "Missing Facility page");
        return result;
    }

    static void check(GameTestHelper helper) {
        for (var name : List.of("crafting", "pattern_access", "pattern_encoding", "requester", "ex_pattern_access")) {
            if (!WTDefinition.exists(name)) continue;
            var page = WTDefinition.of(name);
            var result = craft(helper, name, new ItemStack(page.item()));
            helper.assertTrue(WUTHandler.hasTerminal(result, page), "Missing " + name);
        }
        var level = helper.getLevel();
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "AE2-Pages"));
        var encoding = WTDefinition.of("pattern_encoding");
        var access = WTDefinition.of("pattern_access");
        var combined = encoding.universalTerminalStack();
        combined.set(access.componentType(), com.mojang.datafixers.util.Unit.INSTANCE);
        var stack = craft(helper, "upgrade", combined);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        var locator = MenuLocators.forHand(player, InteractionHand.MAIN_HAND);
        var item = (ItemWT) stack.getItem();
        var facility = WTDefinition.of("gto_facility");
        WUTHandler.setCurrentTerminal(player, locator, stack, facility);
        var host = item.getMenuHost(player, locator, null);
        helper.assertTrue(WirelessPages.canSwitch(host), "Cannot leave Facility page");
        var view = Set.of(new IFacility.Address(GlobalPos.of(level.dimension(), player.blockPosition()), Optional.empty()));
        var page = (WirelessFacility.View) host;
        helper.assertTrue(page.getView().isEmpty(), "New Facility terminal started frozen");
        page.saveView(view);
        helper.assertTrue(page.getView().equals(view), "Facility view cache did not refresh");
        WUTHandler.setCurrentTerminal(player, locator, stack, encoding);
        var encoder = item.getMenuHost(player, locator, null);
        helper.assertTrue(encoder instanceof IPatternTerminalLogicHost && WirelessPages.canSwitch(encoder),
                "Cannot use dual terminal actions from encoding");
        WirelessPages.switchPage(player, encoder);
        helper.assertTrue(WTDefinition.of(stack) == access, "Cannot switch to pattern access");
        WirelessPages.switchPage(player, item.getMenuHost(player, locator, null));
        helper.assertTrue(WTDefinition.of(stack) == encoding, "Cannot switch back to encoding");
        WUTHandler.setCurrentTerminal(player, locator, stack, facility);
        helper.assertTrue(((WirelessFacility.View) item.getMenuHost(player, locator, null)).getView().equals(view),
                "Universal terminal lost its frozen facilities");
    }
}
