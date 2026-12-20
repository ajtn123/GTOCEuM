// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/common/data/GTOItems.java
// Source: src/main/java/com/gtocore/common/item/misc/OverseerCoke.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: The game coins, the bank, the membership card and the Overseer Cokes, with our own models.
package dev.gtoceum.core.common.data;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.item.ComponentItem;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.utils.FormattingUtil;
import com.tterrag.registrate.util.entry.ItemEntry;
import dev.gtoceum.core.api.registry.CoreItems;
import dev.gtoceum.core.api.lang.ItemTooltips;
import dev.gtoceum.core.common.trade.MembershipCard;
import dev.gtoceum.core.common.trade.PalmSizedBank;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import net.neoforged.bus.api.IEventBus;

import java.util.Locale;

import static dev.gtoceum.core.CoreRegistration.REGISTRATE;

/** The items that the arcade machines and the Trading Station use. */
public final class ArcadeItems {
    private ArcadeItems() {}

    private static final String[] COIN_IDS = {"1", "10", "100", "1k", "10k", "100k", "1m", "10m"};

    /** Worth 1, 10, 100 and so on. */
    public static final ItemEntry<Item>[] GAME_COINS = coins();

    @SuppressWarnings("unchecked")
    private static ItemEntry<Item>[] coins() {
        var coins = new ItemEntry[COIN_IDS.length];
        long value = 1;
        for (int i = 0; i < coins.length; i++, value *= 10) {
            long worth = value;
            coins[i] = CoreItems.item("game_coins_" + COIN_IDS[i], () -> Component.translatable(
                    "gtoceum_core.game.coin_value", FormattingUtil.formatNumbers(worth)));
        }
        return coins;
    }

    public static final ItemEntry<ComponentItem> PALM_SIZED_BANK = REGISTRATE.item("palm_sized_bank", ComponentItem::new)
            .properties(properties -> properties.stacksTo(1))
            .onRegister(GTItems.attach(new PalmSizedBank()))
            .onRegister(item -> ItemTooltips.add(item, () -> Component.translatable("gtoceum_core.trade.bank.tip")))
            .register();

    public static final ItemEntry<MembershipCard> MEMBERSHIP_CARD = REGISTRATE.item("greg_membership_card", MembershipCard::new)
            .properties(properties -> properties.stacksTo(1)).register();

    /** After drinking one, a jump advances the recipe of the machine below, or of all machines around. One for each tier. */
    public static final ItemEntry<Item>[] COKE = cokes(false), LARGE_COKE = cokes(true);

    @SuppressWarnings("unchecked")
    private static ItemEntry<Item>[] cokes(boolean large) {
        var cokes = new ItemEntry[GTValues.TIER_COUNT];
        for (int i = 0; i < cokes.length; i++) {
            int tier = i, minutes = large ? 10 + 2 * tier : 5 + tier;
            String name = (large ? "gto_large_overseer_coke_" : "gto_overseer_coke_") + GTValues.VN[tier].toLowerCase(Locale.ROOT);
            cokes[i] = CoreItems.builder(name)
                    .properties(properties -> properties.food(new FoodProperties.Builder().alwaysEdible().nutrition(tier)
                            .saturationModifier(tier / 10f).build(), Consumables.defaultDrink()
                            .onConsume(new ApplyStatusEffectsConsumeEffect(new MobEffectInstance(
                                    large ? GTOEffects.LARGE_MYSTERIOUS_BOOST : GTOEffects.MYSTERIOUS_BOOST,
                                    minutes * 60 * 20, tier), 1)).build()))
                    .onRegister(item -> ItemTooltips.add(item, () -> Component.translatable(
                            large ? "gtoceum_core.coke.large" : "gtoceum_core.coke.small")))
                    .onRegister(item -> ItemTooltips.add(item, () -> Component.translatable(
                            "gtoceum_core.coke.tier", GTValues.VNF[tier], minutes)))
                    .register();
        }
        return cokes;
    }

    public static void init(IEventBus bus) { MembershipCard.register(bus); }
}
