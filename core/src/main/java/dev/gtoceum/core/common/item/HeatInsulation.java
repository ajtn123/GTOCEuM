// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/item/armor/HeatInsulationArmorItem.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Apply the four slot checks in one NeoForge damage event. Use native armor durability.
package dev.gtoceum.core.common.item;

import com.gregtechceu.gtceu.common.data.GTDamageTypes;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.common.data.GTODamageTypes;
import dev.gtoceum.core.common.data.GTOItems;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import com.tterrag.registrate.util.entry.ItemEntry;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.Map;

@EventBusSubscriber(modid = GtoceumCore.ID)
public final class HeatInsulation {
    private HeatInsulation() {}

    private static final Map<EquipmentSlot, ItemEntry<Item>> PIECES =
            Map.of(EquipmentSlot.HEAD, GTOItems.HEAT_INSULATION_HELMET,
                    EquipmentSlot.CHEST, GTOItems.HEAT_INSULATION_CHESTPLATE,
                    EquipmentSlot.LEGS, GTOItems.HEAT_INSULATION_LEGGINGS,
                    EquipmentSlot.FEET, GTOItems.HEAT_INSULATION_BOOTS);

    @SubscribeEvent
    public static void protect(LivingIncomingDamageEvent event) {
        var entity = event.getEntity();
        if (entity.level().isClientSide() || !(event.getAmount() > 0)) return;
        int reduction = event.getSource().is(GTDamageTypes.HEAT) ? 25 :
                event.getSource().is(GTODamageTypes.MACHINE_HEAT_WAVE) ? 15 : 0;
        if (reduction == 0) return;
        int remaining = 100;
        for (var piece : PIECES.entrySet()) {
            var stack = entity.getItemBySlot(piece.getKey());
            if (!stack.is(piece.getValue().asItem())) continue;
            remaining -= reduction;
            stack.hurtAndBreak(1, entity, piece.getKey());
        }
        if (remaining == 0) event.setCanceled(true);
        else if (remaining < 100) event.setAmount(event.getAmount() * remaining / 100f);
    }
}
