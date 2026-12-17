// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import appeng.core.definitions.AEItems;
import appeng.integration.modules.curios.CuriosIntegration;
import de.maxhenkel.corpse.entities.CorpseEntity;
import dev.gigaherz.toolbelt.belt.ToolBeltItem;
import dev.gigaherz.toolbelt.slot.BeltAttachment;
import dev.gtoceum.core.ae.CoreAE;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.gamerules.GameRules;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Real client respawns after the disposable login, reload, crafting and reconnect checks finish. */
final class DeathLifecycle {
    private final UUID subject;
    private final ItemStack belt = ToolBeltItem.of(2);
    private final boolean previousKeep;
    private final List<ItemStack> expected;
    private ServerPlayer original;
    private int wait;
    private boolean keep = true;

    DeathLifecycle(MinecraftServer server) {
        var player = server.getPlayerList().getPlayers().stream()
                .filter(p -> p.getGameProfile().name().equals("GridEast")).findFirst().orElseThrow();
        subject = player.getUUID();
        previousKeep = player.level().getGameRules().get(GameRules.KEEP_INVENTORY);
        belt.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(Items.IRON_PICKAXE.getDefaultInstance())));
        BeltAttachment.get(player).setContents(belt.copy());
        FoodLifecycle.eat(player);
        expected = equipment(player);
        verifyEquipment(player);
        die(player);
    }

    private void die(ServerPlayer player) {
        original = player;
        wait = 0;
        var level = player.level();
        level.getGameRules().set(GameRules.KEEP_INVENTORY, keep, level.getServer());
        player.kill(level);
        if (player.isAlive()) throw new AssertionError("Expected a survival death");
        dev.gtoceum.core.integration.ftb.QuestLogin.claimWhileDead(player);
        if (!keep) {
            var bodies = level.getEntitiesOfClass(CorpseEntity.class, player.getBoundingBox().inflate(5),
                    corpse -> subject.equals(corpse.getPlayerUuid()) && !corpse.getDeath().getAllItems().isEmpty());
            if (bodies.size() != 1) throw new AssertionError("Expected a single loaded corpse, found " + bodies.size());
            var drops = bodies.getFirst().getDeath().getAllItems();
            compare(drops);
        }
    }

    private static boolean tracked(ItemStack stack) {
        return stack.is(CoreAE.ISSUE_TERMINAL.get()) || stack.is(AEItems.ISSUE_ITEM_CELL.asItem())
                || stack.is(AEItems.ISSUE_FLUID_CELL.asItem()) || stack.getItem() instanceof ToolBeltItem;
    }

    // A crafting-table advancement can award a second terminal in addition to the one supplied by the fixture.
    private static List<ItemStack> equipment(ServerPlayer player) {
        var result = new ArrayList<ItemStack>();
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            var stack = inventory.getItem(i);
            if (tracked(stack)) result.add(stack.copy());
        }
        CuriosIntegration.forEachStack(player, (type, index, stack) -> {
            if (tracked(stack)) result.add(stack.copy());
        });
        var belt = BeltAttachment.get(player).getContents();
        if (!belt.isEmpty()) result.add(belt.copy());
        return result;
    }

    private void compare(List<ItemStack> actual) {
        var unmatched = new ArrayList<>(expected);
        for (var stack : actual) {
            if (!tracked(stack)) continue;
            var match = unmatched.stream().filter(candidate -> ItemStack.matches(candidate, stack)).findFirst();
            if (match.isEmpty()) throw new AssertionError("Changed or duplicated " + stack + ", expected " + expected);
            unmatched.remove(match.get());
        }
        if (!unmatched.isEmpty()) throw new AssertionError("Missing equipment " + unmatched);
    }

    private void verifyEquipment(ServerPlayer player) {
        GridLoginTest.checkEquipped(player);
        compare(equipment(player));
        if (!ItemStack.isSameItemSameComponents(belt, BeltAttachment.get(player).getContents())
                || !player.getInventory().getItem(6).is(CoreAE.ISSUE_TERMINAL.get()))
            throw new AssertionError("Belt contents or terminal lost after keepInventory respawn");
    }

    boolean tick(MinecraftServer server) {
        if (++wait > 600) throw new AssertionError("Missing respawn with keepInventory=" + keep);
        var player = server.getPlayerList().getPlayer(subject);
        if (player == null || player == original || !player.isAlive() || player.tickCount < 30
                || !player.connection.hasClientLoaded()) return false;
        dev.gtoceum.core.integration.ftb.QuestLogin.checkDelivery(player);
        if (keep) {
            verifyEquipment(player);
            keep = false;
            die(player);
            return false;
        }
        FoodLifecycle.respawn(player);
        if (!equipment(player).isEmpty()) throw new AssertionError("Duplicated equipment on respawn");
        player.level().getGameRules().set(GameRules.KEEP_INVENTORY, previousKeep, server);
        GtoceumCore.LOGGER.info("Both respawns passed with Curios, Tool Belt, inventory and Corpse");
        return true;
    }
}
