// Adapted from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/{common/data/GTOItems,api/data/GTOFoodProperties}.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use native consumable components and the medical conditions present in Modern.
package dev.gtoceum.core.integration.magic;

import com.gregtechceu.gtceu.api.item.ComponentItem;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.item.behavior.AntidoteBehavior;
import com.tterrag.registrate.util.entry.ItemEntry;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;

import static com.gregtechceu.gtceu.common.data.GTMedicalConditions.*;
import static dev.gtoceum.core.CoreRegistration.REGISTRATE;

public final class MagicFoods {
    private MagicFoods() {}

    public static ItemEntry<ComponentItem> register(String id) {
        var item = REGISTRATE.item(id, ComponentItem::new);
        var food = new FoodProperties.Builder().nutrition(1).alwaysEdible();
        var effects = Consumables.defaultFood();
        if (id.equals("wreath")) {
            food.saturationModifier(0.2F);
            effects.consumeSeconds(0.8F)
                    .onConsume(new ApplyStatusEffectsConsumeEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1), 0.9F))
                    .onConsume(new ApplyStatusEffectsConsumeEffect(new MobEffectInstance(MobEffects.LUCK, 100, 1), 0.2F));
            item.onRegister(GTItems.attach(new AntidoteBehavior(10, CHEMICAL_BURNS, POISON, WEAK_POISON, IRRITANT,
                    NAUSEA, CARCINOGEN, ASBESTOSIS, ARSENICOSIS, METHANOL_POISONING, CARBON_MONOXIDE_POISONING)));
        } else {
            food.saturationModifier(2);
            effects.onConsume(new ApplyStatusEffectsConsumeEffect(new MobEffectInstance(MobEffects.SATURATION, 2400), 1));
        }
        return item.properties(p -> p.food(food.build(), effects.build())).register();
    }
}
