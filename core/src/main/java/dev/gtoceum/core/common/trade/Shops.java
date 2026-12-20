// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/data/transaction/data/trade/UnlockTrade.java
// Source: src/main/java/com/gtocore/data/transaction/data/trade/WelcomeGroup.java
// Source: src/main/java/com/gtocore/data/transaction/data/trade/WelfareGroup.java
// Source: src/main/java/com/gtocore/data/transaction/data/trade/EnergyGroup.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Goods of mods that are not installed are left out, and so is the mana prospector, which the core does not have.
// - GTO's quests unlock three trades. Here the LV unlock and the discovery of the Moon do.
// - An oxygen module for the space suit replaces Ad Astra's gas tank, and Apotheosis' Godforged Pearl its mythic material.
package dev.gtoceum.core.common.trade;

import appeng.api.config.Actionable;
import appeng.api.implementations.items.IAEItemPowerStorage;
import appeng.core.definitions.AEItems;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.item.tool.GTToolType;
import com.gregtechceu.gtceu.api.item.tool.ToolHelper;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import dev.gtoceum.core.api.recipe.CoreRecipes;
import dev.gtoceum.core.api.research.TeamResearch;
import dev.gtoceum.core.api.space.PlanetDiscovery;
import dev.gtoceum.core.api.space.SpaceBody;
import dev.gtoceum.core.common.data.ArcadeItems;
import dev.gtoceum.core.common.data.GTOItems;
import dev.gtoceum.core.common.data.machines.ArcadeMachines;
import dev.gtoceum.core.common.machine.game.Coins;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;

import java.util.ArrayList;
import java.util.List;

/** Everything that the Trading Station sells and buys. */
public final class Shops {
    private static final int WEEK = 140;
    /** The energy that one energy coin stands for: 1200 ticks for 60 minutes at 8 EU. */
    private static final long COIN_ENERGY = 1200 * 60 * 8, COMPACT_COINS = 131072;
    private static final ResourceKey<Enchantment> REFLECTIVE = ResourceKey.create(Registries.ENCHANTMENT,
            Identifier.fromNamespaceAndPath("apothic_enchanting", "reflective_defenses"));

    public record Shelf(Component title, List<Trade> trades) {}

    public record Shop(String name, List<Shelf> shelves) {
        public Component title() { return Trade.text("shop." + name); }
    }

    private static List<Shop> shops;
    private static RegistryAccess source;

    /** Enchantments belong to the world, so each world gets its own list. */
    public static List<Shop> all(RegistryAccess registries) {
        if (source != registries) {
            shops = new Shops(registries).list;
            source = registries;
        }
        return shops;
    }

    private final RegistryAccess registries;
    private final List<Shop> list = new ArrayList<>();
    private Shop shop;
    private Shelf shelf;

    private Shops(RegistryAccess registries) {
        this.registries = registries;
        unlocks();
        exchange();
        members();
        goods();
        supplies();
        energy();
    }

    private void shop(String name) { list.add(shop = new Shop(name, new ArrayList<>())); }

    private void shelf(String name) {
        shop.shelves.add(shelf = new Shelf(Trade.text("shelf." + name), new ArrayList<>()));
    }

    /** Leaves out trades with goods that this pack does not have. */
    private void add(Trade trade) {
        if (trade.icon().isEmpty() || trade.gain.items.stream().anyMatch(ItemStack::isEmpty)) return;
        shelf.trades.add(trade);
    }

    private static ItemStack item(String id, int count) {
        var item = CoreRecipes.optionalItem(id);
        return item == null ? ItemStack.EMPTY : new ItemStack(item, count);
    }

    private static Trade sale(ItemStack stack, int price) {
        return new Trade(stack).takes(Currency.TECH, price).gives(stack);
    }

    private static Trade gift(ItemStack stack) { return new Trade(stack).gives(stack); }

    private ItemStack enchant(ItemStack stack, ResourceKey<Enchantment> key, int level) {
        registries.lookupOrThrow(Registries.ENCHANTMENT).get(key).ifPresent(enchantment -> stack.enchant(enchantment, level));
        return stack;
    }

    private static ItemStack named(String name, int repairCost, ItemStack stack) {
        stack.set(DataComponents.CUSTOM_NAME, Trade.text("item." + name));
        stack.set(DataComponents.REPAIR_COST, repairCost);
        return stack;
    }

    private static ItemStack charged(ItemStack stack) {
        if (stack.getItem() instanceof IAEItemPowerStorage cell) cell.injectAEPower(stack, 20000, Actionable.MODULATE);
        return stack;
    }

    private void unlocks() {
        shop("account");
        shelf("voltages");
        for (int tier = 0; tier < 14; tier++) {
            var hull = GTMachines.HULL[tier].asStack();
            add(new Trade(hull).note("unlocks", GTValues.VNF[tier]).takes(hull).once(Trade.voltage(tier)));
        }
    }

    private void exchange() {
        shop("exchange");
        coins("tech", Coins.TECH, Currency.TECH);
        coins("game", Coins.GAME, Currency.GAME);
        shelf("convert");
        add(new Trade(new ItemStack(Coins.GAME.item(0))).note("game_to_tech")
                .takes(Currency.GAME, 1).gives(Currency.TECH, 5).limited("game_to_tech", 50, WEEK));
    }

    private void coins(String name, Coins coins, Currency currency) {
        shelf(name);
        for (int tier = 0; tier < coins.count(); tier++) {
            var coin = new ItemStack(coins.item(tier));
            add(new Trade(coin).note("deposit").takes(coin).gives(currency, coins.value(tier)));
            add(new Trade(coin).note("withdraw").takes(currency, coins.value(tier)).gives(coin));
        }
    }

    private void members() {
        shop("members");
        shelf("members");
        add(new Trade(new ItemStack(Items.CLOCK)).note("check_in").oncePer("check_in", WEEK)
                .then((context, times) -> context.wallets().add(context.customer(), Currency.TECH,
                        context.level().getRandom().nextInt() & 100)));
        for (int tier = GTValues.LV; tier < GTValues.UV; tier++) {
            var next = ArcadeMachines.TRADING_STATION[tier + 1].asStack();
            add(new Trade(next).note("upgrade").takes(ArcadeMachines.TRADING_STATION[tier].asStack())
                    .takes(Currency.TECH, 4L << tier * 3).gives(next));
        }
        shelf("games");
        for (var game : ArcadeMachines.ALL) add(sale(game.asStack(), 25));
    }

    private void goods() {
        shop("goods");
        shelf("starter");
        var cookie = item("botania:mana_cookie", 1);
        var bronze = ChemicalHelper.get(TagPrefix.ingot, GTMaterials.Bronze, 64);
        var welcome = new Trade(cookie.isEmpty() ? bronze : cookie).note("welcome").once("welcome").gives(bronze);
        add(cookie.isEmpty() ? welcome : welcome.gives(cookie));
        add(sale(item("botania:mana_cookie", 64), 16).once("mana_cookies"));
        add(sale(ChemicalHelper.get(TagPrefix.block, GTMaterials.Bronze, 8), 10));
        add(sale(GTOItems.PRECISION_STEAM_MECHANISM.asStack(), 128).note("steam_mechanism"));
        add(sale(GTItems.STICKY_RESIN.asStack(128), 16));
        add(sale(charged(AEItems.PORTABLE_ITEM_CELL16K.stack()), 128));
        add(sale(charged(AEItems.PORTABLE_FLUID_CELL16K.stack()), 128));
        add(sale(GTMachines.SUPER_TANK[GTValues.LV].asStack(), 24).unlock(GTValues.LV));
        add(sale(GTMachines.SUPER_CHEST[GTValues.LV].asStack(), 16).unlock(GTValues.LV));
        add(sale(ToolHelper.get(GTToolType.MINING_HAMMER, GTMaterials.DamascusSteel), 48));
        var smelter = sale(new ItemStack(Items.BLAST_FURNACE, 4), 24).note("smelter").gives(new ItemStack(Items.COAL, 128));
        var jumbo = item("jumbofurnace:jumbo_furnace", 8);
        add(jumbo.isEmpty() ? smelter : smelter.gives(jumbo));
        add(sale(ChemicalHelper.get(TagPrefix.ingot, GTMaterials.Steel, 32), 64));
        add(sale(new ItemStack(Items.ENDER_PEARL, 4), 8));
        add(sale(new ItemStack(Items.CLAY, 64), 16));
        add(sale(enchant(new ItemStack(Items.ENCHANTED_BOOK), Enchantments.MENDING, 1), 128));
        add(hunter());
        add(sale(item("stellaris:space_suit_oxygen_module_tier_1", 1), 64).limit(new Trade.Limit() {
            @Override public int left(Trade.Context context) {
                return PlanetDiscovery.unlocked(TeamResearch.get(context.level()), TeamResearch.team(context.customer()),
                        SpaceBody.MOON) ? Integer.MAX_VALUE : 0;
            }

            @Override public Component describe(int left) { return Trade.text(left > 0 ? "moon" : "moon_missing"); }
        }));

        shelf("lotteries");
        var copper = Coins.TECH.item(0);
        add(new Trade(new ItemStack(copper)).note("lottery").takes(Currency.TECH, 32)
                .prize(1, new ItemStack(copper, 6400)).prize(10, new ItemStack(copper, 640))
                .prize(5000, new ItemStack(copper, 64)).prize(34459, new ItemStack(copper, 32))
                .prize(60530, new ItemStack(copper, 16)));
        coke(0, 8);
        coke(3, 256);

        shelf("materials");
        for (var ore : List.of(GTMaterials.Iron, GTMaterials.Copper, GTMaterials.Tin, GTMaterials.Coal)) {
            add(sale(ChemicalHelper.get(TagPrefix.ore, ore, 64), 24));
        }
        for (var stack : List.of(new ItemStack(Items.HONEYCOMB, 16), new ItemStack(Items.CHORUS_FRUIT),
                new ItemStack(Items.RABBIT_FOOT, 16), item("apotheosis:gem_dust", 64), new ItemStack(Items.GLOW_INK_SAC, 8),
                item("apotheosis:godforged_pearl", 1))) add(sale(stack, 32));
        add(sale(ChemicalHelper.get(TagPrefix.ingot, GTMaterials.Titanium, 3), 64).note("titanium")
                .takes(ChemicalHelper.get(TagPrefix.ingot, GTMaterials.Nichrome, 32)));
        add(sale(GTItems.FIELD_GENERATOR_HV.asStack(), 64).note("field_generator").takes(GTItems.FIELD_GENERATOR_MV.asStack(8)));
    }

    private Trade hunter() {
        var sword = new ItemStack(Items.NETHERITE_SWORD);
        enchant(sword, Enchantments.SMITE, 7);
        enchant(sword, Enchantments.LOOTING, 3);
        enchant(sword, Enchantments.MENDING, 1);
        enchant(sword, Enchantments.SHARPNESS, 7);
        var shield = new ItemStack(Items.SHIELD);
        enchant(shield, Enchantments.UNBREAKING, 5);
        enchant(shield, REFLECTIVE, 7);
        var bow = new ItemStack(Items.BOW);
        enchant(bow, Enchantments.POWER, 8);
        enchant(bow, Enchantments.INFINITY, 1);
        enchant(bow, Enchantments.FLAME, 1);
        enchant(bow, Enchantments.PUNCH, 3);
        return sale(named("sword", 31, sword), 64).note("hunter").gives(named("shield", 3, shield))
                .gives(named("bow", 15, bow)).gives(new ItemStack(Items.ARROW));
    }

    private void coke(int tier, int price) {
        add(new Trade(ArcadeItems.COKE[tier].asStack()).note("coke").takes(Currency.TECH, price)
                .prize(25, ArcadeItems.COKE[tier + 2].asStack()).prize(75, ArcadeItems.COKE[tier + 1].asStack())
                .prize(900, ArcadeItems.COKE[tier].asStack()));
    }

    private void supplies() {
        shop("supplies");
        shelf("free");
        add(gift(item("factory_blocks:factory", 64)).note("free_blocks"));
        for (var color : DyeColor.values()) add(gift(item("minecraft:" + color.getName() + "_concrete", 64)).note("free_blocks"));
        shelf("flowers");
        for (var color : DyeColor.values()) add(sale(item("botania:" + color.getName() + "_mystical_flower", 16), 16));
    }

    private void energy() {
        shop("energy");
        for (boolean buy : new boolean[] {false, true}) {
            shelf(buy ? "buy" : "sell");
            for (int tier = 1; tier < 14; tier++) {
                energy(tier, 1, buy);
                energy(tier, 6, buy);
            }
        }
    }

    /** One ampere for some hours. Selling six hours pays as much as one, but is not limited. */
    private void energy(int tier, int hours, boolean buy) {
        boolean compact = tier > 8;
        var currency = compact ? Currency.COMPACT_ENERGY : Currency.ENERGY;
        long hour = GTValues.V[tier] * 1200 * 60, coins = hour / COIN_ENERGY / (compact ? COMPACT_COINS : 1);
        var trade = new Trade((hours == 1 ? GTMachines.ENERGY_INPUT_HATCH : GTMachines.HULL)[tier].asStack())
                .note(buy ? "buy_energy" : "sell_energy", GTValues.VNF[tier], hours * 60).unlock(tier);
        if (buy) {
            add(trade.takes(currency, coins * hours).givesEnergy(hour * hours));
            return;
        }
        trade.takesEnergy(hour * hours).gives(currency, coins);
        add(hours == 1 ? trade.limited("sell_energy", 10 * tier, 360) : trade);
    }
}
