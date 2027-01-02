// Adapted from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/integration/ae/SpeedCards.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Register transfer tiers against the current AE2 and ExtendedAE device IDs.
package dev.gtoceum.core.ae;

import java.util.List;
import java.util.function.Consumer;
import com.gregtechceu.gtceu.utils.FormattingUtil;
import appeng.api.upgrades.TransferSpeed;
import appeng.api.upgrades.Upgrades;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;
import appeng.items.materials.UpgradeCardItem;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.ItemLike;
import net.neoforged.fml.event.lifecycle.FMLLoadCompleteEvent;

public final class AccelerationCard extends UpgradeCardItem implements TransferSpeed.TieredCard {
    private final int tier;

    AccelerationCard(Properties properties, int tier) {
        super(properties);
        this.tier = tier;
    }

    @Override public int transferTier() { return tier; }

    static void register(FMLLoadCompleteEvent event) {
        event.enqueueWork(() -> {
            support(AEParts.IMPORT_BUS);
            support(AEParts.EXPORT_BUS);
            support(AEBlocks.IO_PORT);
            for (String name : List.of("ex_import_bus_part", "ex_export_bus_part", "tag_export_bus",
                    "mod_export_bus", "precise_export_bus", "threshold_export_bus", "ex_io_port")) {
                BuiltInRegistries.ITEM.getOptional(Identifier.fromNamespaceAndPath("extendedae", name))
                        .ifPresent(AccelerationCard::support);
            }
        });
    }

    private static void support(ItemLike device) {
        int limit = Upgrades.getMaxInstallable(AEItems.SPEED_CARD, device);
        if (limit > 0) for (var card : CoreAE.SPEED_CARDS) Upgrades.add(card.get(), device, limit);
    }

    @Override public void appendItemDetails(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                          Consumer<Component> lines, TooltipFlag flags) {
        lines.accept(Component.translatable("gtoceum_core.ae.card_rate",
                FormattingUtil.formatNumbers(TransferSpeed.multiplier(tier))));
        lines.accept(Component.translatable("gtoceum_core.ae.card_limit"));
        super.appendItemDetails(stack, context, display, lines, flags);
    }
}
