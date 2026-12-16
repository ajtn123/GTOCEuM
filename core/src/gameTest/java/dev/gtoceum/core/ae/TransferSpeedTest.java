// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import appeng.api.upgrades.TransferSpeed;
import appeng.api.upgrades.Upgrades;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;
import appeng.blockentity.storage.IOPortBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

public final class TransferSpeedTest {
    private TransferSpeedTest() {}

    static void check(GameTestHelper h) {
        var player = FakePlayerFactory.get(h.getLevel(), new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "Card-Test"));
        BlockPos pos = new BlockPos(12, 4, 11);
        var cablePos = h.absolutePos(pos);
        h.setBlock(pos, AEBlocks.CABLE_BUS.block());
        var host = (appeng.api.parts.IPartHost) h.getLevel().getBlockEntity(cablePos);
        host.addPart(AEParts.GLASS_CABLE.item(appeng.api.util.AEColor.TRANSPARENT), null, null);
        var bus = host.addPart(AEParts.IMPORT_BUS.get(), Direction.UP, player);
        h.assertTrue(bus != null, "Placed import bus on cable");
        var upgrades = bus.getUpgrades();
        var cards = CoreAE.SPEED_CARDS;
        int limit = upgrades.getMaxInstalled(AEItems.SPEED_CARD);
        h.assertTrue(limit == 4, "Import bus has multiple speed slots");
        upgrades.setItemDirect(0, AEItems.SPEED_CARD.stack());
        upgrades.setItemDirect(1, cards.get(0).get().getDefaultInstance());
        var speed = TransferSpeed.of(upgrades);
        h.assertTrue(speed.count() == 2 && speed.weight() == 9 && speed.operations(appeng.parts.automation.IOBusPart::getOperationsForSpeedCards) == 144,
                "Mixed tier-I and tier-II weight");
        upgrades.setItemDirect(2, cards.get(3).get().getDefaultInstance());
        upgrades.setItemDirect(3, AEItems.SPEED_CARD.stack());
        h.assertFalse(upgrades.isItemValid(4, cards.get(2).get().getDefaultInstance()), "Bypassed shared slot limit");
        upgrades.setItemDirect(4, cards.get(1).get().getDefaultInstance());
        speed = TransferSpeed.of(upgrades);
        h.assertTrue(speed.count() == 4 && speed.weight() == 4096 + 64 + 8 + 1,
                "Higher tier cards take precedence at the shared limit");

        upgrades.setItemDirect(4, net.minecraft.world.item.ItemStack.EMPTY);
        var export = host.addPart(AEParts.EXPORT_BUS.get(), Direction.DOWN, player);
        var exportUpgrades = export.getUpgrades();
        exportUpgrades.setItemDirect(0, cards.get(1).get().getDefaultInstance());
        h.assertTrue(TransferSpeed.of(exportUpgrades).operations(appeng.parts.automation.IOBusPart::getOperationsForSpeedCards) == 512,
                "Export bus uses tier-III weight");

        var portPos = pos.east();
        h.setBlock(portPos, AEBlocks.IO_PORT.block());
        var port = (IOPortBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(portPos));
        port.getUpgrades().setItemDirect(0, cards.get(2).get().getDefaultInstance());
        h.assertTrue(TransferSpeed.of(port.getUpgrades()).operations(n -> 256L << n) == 262144,
                "IO port uses tier-IV weight");
        h.assertTrue(Upgrades.getMaxInstallable(cards.get(0).get(), AEBlocks.MOLECULAR_ASSEMBLER) == 0,
                "Tiered transfer cards are rejected by non-transfer devices");

        var hit = new BlockHitResult(Vec3.atCenterOf(cablePos).add(0, .49, 0), Direction.UP, cablePos, false);
        player.setShiftKeyDown(true);
        player.setItemInHand(InteractionHand.MAIN_HAND, cards.get(3).get().getDefaultInstance());
        var context = new UseOnContext(player, InteractionHand.MAIN_HAND, hit);
        var result = player.getItemInHand(InteractionHand.MAIN_HAND).getItem().onItemUseFirst(
                player.getItemInHand(InteractionHand.MAIN_HAND), context);
        h.assertTrue(result.consumesAction() && upgrades.getInstalledUpgrades(cards.get(3).get()) == 2
                && player.getInventory().countItem(AEItems.SPEED_CARD.asItem()) == 1,
                "Sneak-use replaces the lowest-tier installed card on a placed bus");

        if (net.neoforged.fml.ModList.get().isLoaded("extendedae")) {
            for (String name : new String[] { "ex_import_bus_part", "ex_export_bus_part", "tag_export_bus",
                    "mod_export_bus", "precise_export_bus", "threshold_export_bus", "ex_io_port" }) {
                var device = BuiltInRegistries.ITEM.getOptional(Identifier.fromNamespaceAndPath("extendedae", name));
                h.assertTrue(device.isPresent() && Upgrades.getMaxInstallable(cards.get(0).get(), device.get()) > 0,
                        "Tiered card registered on ExtendedAE " + name);
            }
        }
    }
}
