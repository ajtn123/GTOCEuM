// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.util.AEColor;
import appeng.blockentity.networking.CableBusBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;
import appeng.parts.automation.ExportBusPart;
import appeng.parts.encoding.EncodingMode;
import appeng.parts.encoding.PatternEncodingTerminalPart;
import appeng.parts.misc.InterfacePart;
import dev.gtoceum.core.GtoceumCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import velrondevs.botania.api.BotaniaCapabilities;

/** Server-side checks of what the three real client menus persisted. */
final class ManaMenuFixture {
    static final int CHARGE = 29;
    private final ExportBusPart export;
    private final InterfacePart iface;
    private final PatternEncodingTerminalPart encoder;
    private int phase;

    ManaMenuFixture(ServerPlayer player, BlockPos pos) {
        var level = player.level();
        level.setBlockAndUpdate(pos, AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
        pos = pos.above();
        level.setBlockAndUpdate(pos, AEBlocks.CABLE_BUS.block().defaultBlockState());
        var cable = (CableBusBlockEntity) level.getBlockEntity(pos);
        cable.addPart(AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT), null, null);
        export = cable.addPart(AEParts.EXPORT_BUS.get(), Direction.WEST, player);
        iface = cable.addPart(AEParts.INTERFACE.get(), Direction.NORTH, player);
        encoder = cable.addPart(AEParts.PATTERN_ENCODING_TERMINAL.get(), Direction.SOUTH, player);
        encoder.getLogic().setMode(EncodingMode.PROCESSING);
        encoder.getLogic().getBlankPatternInv().setItemDirect(0, AEItems.BLANK_PATTERN.stack());
    }

    boolean tick(ServerPlayer player) {
        if (phase == 4) return true;
        switch (phase++) {
            case 0 -> {
                var tablet = BuiltInRegistries.ITEM.getOptional(Identifier.parse("botania:mana_tablet"))
                        .orElseThrow().getDefaultInstance();
                tablet.getCapability(BotaniaCapabilities.MANA_ITEM).addMana(CHARGE);
                if (!player.addItem(tablet) || !player.addItem(Items.STONE.getDefaultInstance())) {
                    throw new IllegalStateException("No room for mana menu test inputs");
                }
                export.onUseWithoutItem(player, Vec3.ZERO);
            }
            case 1 -> {
                if (export.getConfig().getKey(0) != ManaKey.INSTANCE) throw new IllegalStateException("Export bus filter lost Mana");
                iface.onUseWithoutItem(player, Vec3.ZERO);
            }
            case 2 -> {
                var stock = iface.getInterfaceLogic().getConfig().getStack(0);
                if (stock == null || stock.what() != ManaKey.INSTANCE || stock.amount() != CHARGE) {
                    throw new IllegalStateException("Interface stock lost the Mana key or its amount: " + stock);
                }
                encoder.onUseWithoutItem(player, Vec3.ZERO);
            }
            case 3 -> {
                var encoded = PatternDetailsHelper.decodePattern(encoder.getLogic().getEncodedPatternInv().getStackInSlot(0),
                        player.level());
                if (encoded == null || encoded.getInputs().length != 1
                        || encoded.getInputs()[0].getPossibleInputs()[0].what() != ManaKey.INSTANCE
                        || encoded.getInputs()[0].getMultiplier() != CHARGE) {
                    throw new IllegalStateException("Encoding terminal lost the Mana input or its amount");
                }
                GtoceumCore.LOGGER.info("Mana bus, interface and processing pattern menus passed for {}", player.getGameProfile().name());
                return true;
            }
            default -> throw new IllegalStateException();
        }
        return false;
    }
}
