// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.machine.game;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.SimpleTieredMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.PartAbility;
import com.gregtechceu.gtceu.api.machine.multiblock.part.MultiblockPartMachine;
import com.gregtechceu.gtceu.api.mui.factory.MachineUIFactory;
import com.gregtechceu.gtceu.api.transfer.item.CustomItemStackHandler;
import com.gregtechceu.gtceu.common.blockentity.OpticalPipeBlockEntity;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.machines.GTResearchMachines;
import com.gregtechceu.gtceu.common.machine.multiblock.part.FluidHatchPartMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.ItemBusPartMachine;
import com.gregtechceu.gtceu.common.machine.storage.CreativeComputationProviderMachine;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.MEGridFixture;
import dev.gtoceum.core.MachinePortTest;
import dev.gtoceum.core.api.data.tag.GTOTagPrefix;
import dev.gtoceum.core.common.data.ArcadeItems;
import dev.gtoceum.core.common.data.GTOEffects;
import dev.gtoceum.core.common.data.machines.ArcadeMachines;
import dev.gtoceum.core.common.effect.BoostJump;
import dev.gtoceum.core.common.machine.multiblock.electric.VirtualCoinMiner;
import dev.gtoceum.core.common.machine.multiblock.storage.WirelessEnergySubstationMachine;
import dev.gtoceum.core.common.trade.Currency;
import dev.gtoceum.core.common.trade.MembershipCard;
import dev.gtoceum.core.common.trade.PalmSizedBank;
import dev.gtoceum.core.common.trade.Shops;
import dev.gtoceum.core.common.trade.Trade;
import dev.gtoceum.core.common.trade.TradingStationMachine;
import dev.gtoceum.core.common.trade.VirtualCoins;
import dev.gtoceum.core.common.trade.Wallets;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.neoforged.neoforge.registries.RegisterEvent;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.stream.IntStream;

import static dev.gtoceum.core.common.machine.game.ArcadeTest.equal;
import static dev.gtoceum.core.common.machine.game.ArcadeTest.player;

/** The bank, the Trading Station, the Virtual Coin Miner and the jump after an Overseer Coke. */
@EventBusSubscriber(modid = GtoceumCore.ID)
public final class TradeTest {
    private static final String KEY = "gtoceum_core.trade.";
    private static final BlockPos STATION = new BlockPos(20, 2, 20);

    @SubscribeEvent
    public static void register(RegisterEvent event) {
        event.register(Registries.TEST_FUNCTION, tests -> {
            tests.register(GtoceumCore.id("gto_trade_bank"), TradeTest::bank);
            tests.register(GtoceumCore.id("gto_trade_station"), TradeTest::station);
            tests.register(GtoceumCore.id("gto_trade_energy"), TradeTest::energy);
            tests.register(GtoceumCore.id("gto_trade_coin_miner"), TradeTest::miner);
            tests.register(GtoceumCore.id("gto_trade_boost_jump"), TradeTest::jump);
            tests.register(GtoceumCore.id("gto_trade_supply"), TradeTest::supply);
        });
    }

    // Tools

    private static String name() { return "t-" + UUID.randomUUID().toString().substring(0, 8); }

    private static Wallets wallets(GameTestHelper helper) { return Wallets.get(helper.getLevel().getServer()); }

    private static MembershipCard.Member member(ServerPlayer player) {
        return new MembershipCard.Member(player.getUUID(), player.getName().getString());
    }

    private static ItemStack card(ServerPlayer owner, ServerPlayer... shared) {
        return MembershipCard.issue(ArcadeItems.MEMBERSHIP_CARD.asStack(), new MembershipCard.Account(member(owner),
                java.util.Arrays.stream(shared).map(TradeTest::member).toList()));
    }

    private static TradingStationMachine place(GameTestHelper helper, int tier) {
        var pos = helper.absolutePos(STATION);
        helper.getLevel().setBlockAndUpdate(pos, ArcadeMachines.TRADING_STATION[tier].getBlock().defaultBlockState());
        return (TradingStationMachine) MetaMachine.getMachine(helper.getLevel(), pos);
    }

    private static Trade trade(GameTestHelper helper, String shop, Predicate<Trade> wanted) {
        return Shops.all(helper.getLevel().registryAccess()).stream().filter(s -> s.name().equals(shop))
                .flatMap(s -> s.shelves().stream()).flatMap(s -> s.trades().stream()).filter(wanted).findFirst()
                .orElseThrow(() -> helper.assertionException("No such trade in " + shop));
    }

    private static Trade sale(GameTestHelper helper, Item item) {
        return trade(helper, "goods", trade -> trade.gain.items.stream().anyMatch(stack -> stack.is(item)));
    }

    private static int count(CustomItemStackHandler goods, Item item) {
        int count = 0;
        for (int slot = 0; slot < goods.getSlots(); slot++) {
            if (goods.getStackInSlot(slot).is(item)) count += goods.getStackInSlot(slot).getCount();
        }
        return count;
    }

    private static void fill(List<WirelessEnergySubstationMachine> towers, long... amounts) {
        for (int i = 0; i < amounts.length; i++) towers.get(i).store(BigInteger.valueOf(amounts[i]));
    }

    private static long stored(List<WirelessEnergySubstationMachine> towers) {
        return towers.stream().map(WirelessEnergySubstationMachine::stored).reduce(BigInteger.ZERO, BigInteger::add).longValueExact();
    }

    // Tests

    private static void bank(GameTestHelper helper) {
        var owner = player(helper, name());
        var friend = player(helper, name());
        var wallets = wallets(helper);
        var held = new ItemStack[] {ArcadeItems.PALM_SIZED_BANK.asStack()};
        var counter = new PalmSizedBank.Counter(owner, () -> held[0]);
        var view = new GameWindow.View(owner);
        helper.assertTrue(counter.allows(owner), "The bank works in the hand");
        helper.assertTrue(ArcadeTest.press(counter.page(view), owner, KEY + "bank.open"), "Open a wallet");
        equal(helper, 37, wallets.amount(owner.getUUID(), Currency.TECH), "Welcome coins");
        wallets.open(owner);
        equal(helper, 37, wallets.amount(owner.getUUID(), Currency.TECH), "A second opening gives nothing");
        wallets.open(friend);

        view.tab = 1;
        helper.assertFalse(ArcadeTest.press(counter.page(view), owner, "10"), "Sending needs somebody to send to");
        helper.assertTrue(ArcadeTest.press(counter.page(view), owner, friend.getName().getString()), "Choose the friend");
        helper.assertTrue(ArcadeTest.press(counter.page(view), owner, "10"), "Send 10");
        helper.assertFalse(ArcadeTest.press(counter.page(view), owner, "100"), "Nobody can send more than they have");
        equal(helper, 27, wallets.amount(owner.getUUID(), Currency.TECH), "Left after sending");
        equal(helper, 47, wallets.amount(friend.getUUID(), Currency.TECH), "Received");

        view.tab = 2;
        helper.assertTrue(ArcadeTest.press(counter.page(view), owner, friend.getName().getString()), "Share the card");
        helper.assertTrue(ArcadeTest.press(counter.page(view), owner, KEY + "bank.issue"), "Issue a card");
        helper.assertFalse(ArcadeTest.press(counter.page(view), owner, KEY + "bank.issue"), "12 coins do not buy a card");
        equal(helper, 12, wallets.amount(owner.getUUID(), Currency.TECH), "Left after the card");
        var issued = owner.getInventory().getNonEquipmentItems().stream()
                .filter(stack -> stack.is(ArcadeItems.MEMBERSHIP_CARD.get())).findFirst().orElseThrow();
        var account = MembershipCard.account(issued);
        helper.assertTrue(account != null && account.owner().equals(member(owner)) && account.shared().equals(List.of(member(friend))),
                "The card names its holder and the friend");
        var ops = helper.getLevel().registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
        var saved = ItemStack.CODEC.encodeStart(ops, issued).getOrThrow();
        helper.assertTrue(ItemStack.isSameItemSameComponents(issued, ItemStack.CODEC.parse(ops, saved).getOrThrow()), "The card survives saving");
        held[0] = ItemStack.EMPTY;
        helper.assertFalse(counter.allows(owner), "Putting the bank away closes it");

        // The wallets are written to the world in a form that reads back.
        wallets.mark(owner.getUUID(), Trade.voltage(1));
        wallets.use(owner.getUUID(), "limit", 3, 0, 1000);
        var codec = Wallets.codec();
        var copy = codec.parse(ops, codec.encodeStart(ops, wallets).getOrThrow()).getOrThrow();
        equal(helper, 12, copy.amount(owner.getUUID(), Currency.TECH), "Saved money");
        equal(helper, 3, copy.uses(owner.getUUID(), "limit", 999), "Saved limits");
        equal(helper, 0, copy.uses(owner.getUUID(), "limit", 1000), "Limits end");
        helper.assertTrue(copy.marked(owner.getUUID(), Trade.voltage(1)), "Saved unlocks");
        helper.succeed();
    }

    private static void station(GameTestHelper helper) {
        var owner = player(helper, name());
        var friend = player(helper, name());
        var stranger = player(helper, name());
        var id = owner.getUUID();
        var wallets = wallets(helper);
        wallets.open(owner);
        var station = place(helper, GTValues.LV);
        equal(helper, 32, station.input().getSlots(), "LV slots");
        helper.assertTrue(station.context(owner) == null, "No trade without a card");
        helper.assertFalse(station.card().insertItem(0, new ItemStack(Items.STONE), false).isEmpty(), "Only cards fit the card slot");
        helper.assertTrue(station.card().insertItem(0, card(owner, friend), false).isEmpty(), "The card fits");
        helper.assertTrue(station.context(friend) != null && station.context(stranger) == null, "Only players on the card may trade");
        var context = station.context(owner);

        MachineUIFactory.INSTANCE.open(owner, station);
        helper.assertTrue(owner.containerMenu != owner.inventoryMenu, "The station opens its window");
        owner.doCloseContainer();

        // Every page can be sent and read back.
        var view = new GameWindow.View(owner);
        int trades = 0;
        for (view.tab = 0; view.tab < station.tabs().size(); view.tab++) {
            var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess(), ConnectionType.NEOFORGE);
            station.page(view).write(buf);
            for (var section : Sheet.read(buf).sections) trades += (int) section.cells.stream().filter(cell -> cell.button).count();
            equal(helper, 0, buf.readableBytes(), "Unread bytes of page " + view.tab);
        }
        equal(helper, Shops.all(helper.getLevel().registryAccess()).stream().flatMap(shop -> shop.shelves().stream())
                .mapToInt(shelf -> shelf.trades().size()).sum(), trades, "Trades on all pages");

        helper.assertTrue(Shops.all(helper.getLevel().registryAccess()).stream().flatMap(shop -> shop.shelves().stream())
                .flatMap(shelf -> shelf.trades().stream()).flatMap(trade -> trade.gain.items.stream())
                .noneMatch(stack -> BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().endsWith("_concrete")),
                "Concrete belongs in limited quest rewards");
        for (var good : List.of("botania:mana_cookie", "botania:white_mystical_flower", "stellaris:space_suit_oxygen_module_tier_1",
                "apotheosis:gem_dust", "apotheosis:godforged_pearl", "jumbofurnace:jumbo_furnace")) {
            var wanted = Identifier.parse(good);
            if (!ModList.get().isLoaded(wanted.getNamespace())) continue;
            helper.assertTrue(Shops.all(helper.getLevel().registryAccess()).stream().flatMap(shop -> shop.shelves().stream())
                    .flatMap(sold -> sold.trades().stream()).flatMap(trade -> trade.gain.items.stream())
                    .anyMatch(stack -> BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(wanted)), good + " is not on sale");
        }
        if (ModList.get().isLoaded("apothic_enchanting")) {
            var shield = sale(helper, Items.SHIELD).gain.items.stream().filter(stack -> stack.is(Items.SHIELD)).findFirst().orElseThrow();
            equal(helper, 2, shield.getTagEnchantments().size(), "Enchantments on the shield");
        }

        // Coins go in and out of the wallet, through the window.
        var copper = Coins.TECH.item(0);
        station.input().setStackInSlot(0, new ItemStack(copper, 5));
        view.tab = 1;
        var page = station.page(view);
        int shelf = page.sections.size() - 3;
        var deposit = page.sections.get(shelf).cells.getFirst();
        helper.assertFalse(page.click(stranger, shelf, 0, deposit.token, 10) && wallets.amount(id, Currency.TECH) != 37,
                "A stranger's click does nothing");
        equal(helper, 5, count(station.input(), copper), "The stranger took no coins");
        helper.assertTrue(page.click(friend, shelf, 0, deposit.token, 10), "A friend can deposit");
        equal(helper, 42, wallets.amount(id, Currency.TECH), "Deposited");
        equal(helper, 0, count(station.input(), copper), "Coins left in the input");
        equal(helper, 3, trade(helper, "exchange", t -> t.gain.items.stream().anyMatch(s -> s.is(copper))).run(context, 3), "Withdrawals");
        equal(helper, 3, count(station.output(), copper), "Withdrawn coins");
        equal(helper, 39, wallets.amount(id, Currency.TECH), "Left after the withdrawal");

        // A voltage unlocks its goods.
        wallets.add(id, Currency.TECH, 961);
        var tank = sale(helper, GTMachines.SUPER_TANK[GTValues.LV].asItem());
        equal(helper, 0, tank.run(context, 1), "A locked trade");
        station.input().setStackInSlot(0, GTMachines.HULL[GTValues.LV].asStack(2));
        var unlock = trade(helper, "account", t -> t.icon().is(GTMachines.HULL[GTValues.LV].asItem()));
        equal(helper, 1, unlock.run(context, 100), "Unlock once");
        equal(helper, 0, unlock.run(context, 1), "Unlock again");
        equal(helper, 1, station.input().getStackInSlot(0).getCount(), "Hulls left");
        equal(helper, 1, tank.run(context, 1), "The unlocked trade");
        equal(helper, 976, wallets.amount(id, Currency.TECH), "Left after the tank");

        // Stations turn into better ones, and other trades keep to their limits.
        station.input().setStackInSlot(0, ArcadeMachines.TRADING_STATION[GTValues.LV].asStack());
        var better = ArcadeMachines.TRADING_STATION[GTValues.MV].asItem();
        equal(helper, 1, trade(helper, "members", t -> t.icon().is(better)).run(context, 10), "Upgrades");
        equal(helper, 1, count(station.output(), better), "The MV station");
        equal(helper, 944, wallets.amount(id, Currency.TECH), "Left after the upgrade");
        var checkIn = trade(helper, "members", t -> t.icon().is(Items.CLOCK));
        equal(helper, 1, checkIn.run(context, 10), "Check-ins");
        equal(helper, 0, checkIn.run(context, 1), "Second check-in of a week");
        wallets.add(id, Currency.GAME, 60);
        var convert = trade(helper, "exchange", t -> t.cost.money.containsKey(Currency.GAME) && t.gain.money.containsKey(Currency.TECH));
        equal(helper, 50, convert.run(context, 100), "Converted game coins");
        equal(helper, 0, convert.run(context, 1), "More than the limit");

        // A lottery always pays something. Goods that do not fit land beside the station.
        int before = count(station.output(), copper);
        equal(helper, 1, sale(helper, Items.CLAY).run(context, 1), "Clay");
        equal(helper, 64, count(station.output(), Items.CLAY), "Delivered clay");
        var lottery = trade(helper, "goods", t -> t.icon().is(copper));
        equal(helper, 4, lottery.run(context, 4), "Lottery tickets");
        helper.assertTrue(count(station.output(), copper) >= before + 64, "Each ticket wins at least 16 coins");
        for (int slot = 0; slot < station.output().getSlots(); slot++) {
            if (station.output().getStackInSlot(slot).isEmpty()) station.output().setStackInSlot(slot, new ItemStack(Items.DIRT, 64));
        }
        equal(helper, 1, sale(helper, Items.ENDER_PEARL).run(context, 1), "Pearls");
        var around = new AABB(station.getBlockPos()).inflate(3);
        helper.assertTrue(helper.getLevel().getEntitiesOfClass(ItemEntity.class, around, e -> e.getItem().is(Items.ENDER_PEARL)).size() == 1,
                "Pearls that do not fit are dropped");

        helper.getLevel().destroyBlock(station.getBlockPos(), false);
        helper.assertTrue(helper.getLevel().getEntitiesOfClass(ItemEntity.class, around)
                .stream().anyMatch(e -> MembershipCard.account(e.getItem()) != null), "Breaking the station returns the card");
        helper.succeed();
    }

    private static void energy(GameTestHelper helper) {
        var level = helper.getLevel();
        var owner = player(helper, name());
        var id = owner.getUUID();
        var wallets = wallets(helper);
        wallets.open(owner);
        wallets.mark(id, Trade.voltage(GTValues.LV));
        var station = place(helper, GTValues.LV);
        station.setOwnerUUID(id);
        station.card().setStackInSlot(0, card(owner));
        long hour = GTValues.V[GTValues.LV] * 72000;
        var sell = trade(helper, "energy", t -> t.cost.energy == hour);
        var sellMore = trade(helper, "energy", t -> t.cost.energy == 6 * hour);
        var buy = trade(helper, "energy", t -> t.gain.energy == hour);
        equal(helper, 0, sell.run(station.context(owner), 1), "Energy needs a network");

        // Each tower holds four hours, so the larger trades need several.
        var towers = IntStream.of(8, 14, 26)
                .mapToObj(x -> MachinePortTest.buildTower(level, helper.absolutePos(new BlockPos(x, 2, 8)), id)).toList();
        var root = MEGridFixture.power(level, towers.getFirst());
        towers.stream().skip(1).forEach(tower -> MEGridFixture.join(root, tower));
        MEGridFixture.join(root, station);
        fill(towers, 4 * hour, 4 * hour, 0);
        var context = station.context(owner);
        helper.assertTrue(context.power() != null, "The owner's network");
        equal(helper, 1, sell.run(context, 1), "Sold an hour");
        equal(helper, 7 * hour, stored(towers), "Energy after the sale");
        equal(helper, 4, wallets.amount(id, Currency.ENERGY), "Energy coins");
        equal(helper, 1, sellMore.run(context, 10), "Sold six hours once");
        equal(helper, hour, stored(towers), "Energy after both sales");
        equal(helper, 8, wallets.amount(id, Currency.ENERGY), "Six hours pay as much as one");
        equal(helper, 2, buy.run(context, 10), "Bought as many hours as the coins allow");
        equal(helper, 3 * hour, stored(towers), "Energy after buying");
        equal(helper, 3, sell.run(context, 100), "Sold everything");
        equal(helper, 0, stored(towers), "Nothing left");
        fill(towers, 4 * hour, 4 * hour, 4 * hour);
        equal(helper, 6, sell.run(context, 100), "Ten LV hours in each period");
        fill(towers, 4 * hour, 4 * hour, 4 * hour);
        equal(helper, 0, buy.run(context, 1), "Full towers take no energy");
        helper.succeed();
    }

    private static void miner(GameTestHelper helper) {
        var level = helper.getLevel();
        var owner = UUID.randomUUID();
        var definition = ArcadeMachines.VIRTUAL_COIN_MINER.get();
        var miner = (VirtualCoinMiner) MachinePortTest.form(helper, definition, new BlockPos(26, 5, 26));
        helper.assertTrue(miner.isFormed(), "The Virtual Coin Miner must form from its own pattern");
        miner.setOwnerUUID(owner);
        miner.setLimit(16);
        // The preview's hatches are too weak for 30720 EU/t and need repairs first.
        replace(helper, miner, PartAbility.INPUT_ENERGY, GTMachines.ENERGY_INPUT_HATCH[GTValues.LuV].getBlock());
        replace(helper, miner, PartAbility.MAINTENANCE, GTMachines.AUTO_MAINTENANCE_HATCH.getBlock());
        miner.checkAndFormStructure();
        helper.assertTrue(miner.isFormed(), "The structure forms with other hatches");
        var receiver = miner.getParts().stream().map(MultiblockPartMachine.class::cast)
                .filter(part -> part.getDefinition() == GTResearchMachines.COMPUTATION_HATCH_RECEIVER.get()).findFirst().orElseThrow();
        var side = Direction.stream().filter(d -> level.isEmptyBlock(receiver.getBlockPos().relative(d))
                && level.isEmptyBlock(receiver.getBlockPos().relative(d, 2))).findFirst().orElseThrow();
        receiver.setFrontFacing(side);
        var pipe = receiver.getBlockPos().relative(side);
        level.setBlockAndUpdate(pipe, GTBlocks.OPTICAL_PIPES[0].get().defaultBlockState());
        var tank = part(miner, FluidHatchPartMachine.class).tank;
        var bus = part(miner, ItemBusPartMachine.class).getInventory();
        tank.setFluidInTank(0, GTMaterials.PCBCoolant.getFluid(100));
        helper.onEachTick(() -> {
            var power = miner.getEnergyContainer();
            if (power != null) power.changeEnergy(power.getEnergyCapacity());
        });
        var coin = ChemicalHelper.get(GTOTagPrefix.COIN, GTMaterials.Osmium).getItem();
        helper.runAfterDelay(50, () -> {
            equal(helper, 100, tank.getFluidInTank(0).getAmount(), "Coolant spent without computation");
            var source = pipe.relative(side);
            level.setBlockAndUpdate(source, GTMachines.CREATIVE_COMPUTATION_PROVIDER.getBlock().defaultBlockState());
            var provider = (CreativeComputationProviderMachine) MetaMachine.getMachine(level, source);
            try {
                var rate = CreativeComputationProviderMachine.class.getDeclaredField("maxCWUt");
                rate.setAccessible(true);
                rate.setInt(provider, 64);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
            provider.setWorkingEnabled(true);
            var cable = (OpticalPipeBlockEntity) level.getBlockEntity(pipe);
            cable.setConnection(side, true, false);
            cable.setConnection(side.getOpposite(), true, false);
        });
        // 5 runs of 20 ticks with 16 CWU/t each give 1600. The coins cost 0, 500 and 1500.
        helper.runAfterDelay(300, () -> {
            var team = dev.gtoceum.core.api.research.TeamResearch.team(owner);
            var coins = VirtualCoins.get(level.getServer());
            equal(helper, 0, tank.getFluidInTank(0).getAmount(), "Coolant left, with status " + miner.getRecipeLogic().getStatus() + ", "
                    + miner.getRecipeLogic().getBestFailureReason());
            equal(helper, 2, coins.mined(team), "Mined coins");
            equal(helper, 400, coins.missing(team), "Work missing for the next coin");
            equal(helper, 2, count(bus.storage, coin), "Osmium coins in the output bus");
            helper.succeed();
        });
    }

    private static void replace(GameTestHelper helper, VirtualCoinMiner miner, PartAbility ability, Block hatch) {
        var level = helper.getLevel();
        var pos = miner.getParts().stream().map(MultiblockPartMachine.class::cast).map(MetaMachine::getBlockPos)
                .filter(at -> ability.isApplicable(level.getBlockState(at).getBlock())).findFirst().orElseThrow();
        level.setBlockAndUpdate(pos, hatch.defaultBlockState());
    }

    private static <P> P part(VirtualCoinMiner miner, Class<P> type) {
        return miner.getParts().stream().filter(type::isInstance).map(type::cast).findFirst().orElseThrow();
    }

    /** The new items can be made or found. */
    private static void supply(GameTestHelper helper) {
        var level = helper.getLevel();
        var made = level.getServer().getRecipeManager().getRecipes().stream().map(recipe -> recipe.id().identifier())
                .filter(id -> id.getNamespace().equals(GtoceumCore.ID)).map(Identifier::getPath).toList();
        var wanted = new ArrayList<>(List.of("palm_sized_bank", "lv_trading_station", "virtual_coin_miner"));
        if (ModList.get().isLoaded("farmersdelight") && ModList.get().isLoaded("stellaris_far_orbits")) {
            wanted.addAll(List.of("golden_apple_flavoring", "enchanted_golden_apple_flavoring", "gto_exclusive_cola_lactic_acid"));
            for (int tier = 0; tier < ArcadeItems.COKE.length; tier++) wanted.add("gto_overseer_coke_" + tier);
        }
        for (var name : wanted) {
            helper.assertTrue(made.stream().anyMatch(path -> path.equals(name) || path.endsWith("/" + name)), "No recipe " + name);
        }
        var params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, helper.absolutePos(STATION).getCenter())
                .create(LootContextParamSets.CHEST);
        for (var key : List.of(BuiltInLootTables.SIMPLE_DUNGEON, BuiltInLootTables.JUNGLE_TEMPLE)) {
            var table = level.getServer().reloadableRegistries().getLootTable(key);
            var found = new HashSet<Item>();
            for (int i = 0; i < 2000; i++) table.getRandomItems(params).forEach(stack -> found.add(stack.getItem()));
            for (int tier = 0; tier < 3; tier++) {
                helper.assertTrue(found.contains(ArcadeItems.COKE[tier].get()) && found.contains(ArcadeItems.LARGE_COKE[tier].get()),
                        "No tier " + tier + " coke in " + key.identifier());
            }
        }
        helper.succeed();
    }

    private static void jump(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(STATION);
        level.setBlockAndUpdate(pos, GTMachines.MACERATOR[GTValues.LV].getBlock().defaultBlockState());
        var machine = (SimpleTieredMachine) MetaMachine.getMachine(level, pos);
        machine.importItems.setStackInSlot(0, ChemicalHelper.get(com.gregtechceu.gtceu.api.data.tag.TagPrefix.ore, GTMaterials.Iron, 1));
        var player = player(helper, name());
        player.setPos(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5);
        player.setOnGround(true);
        helper.onEachTick(() -> machine.energyContainer.changeEnergy(machine.energyContainer.getEnergyCapacity()));
        helper.runAfterDelay(30, () -> {
            var logic = machine.getRecipeLogic();
            helper.assertTrue(logic.isWorking(), "The macerator works");
            int before = logic.getProgress();
            BoostJump.jumped(new LivingEvent.LivingJumpEvent(player));
            equal(helper, before, logic.getProgress(), "Progress after a jump without a drink");
            var drink = ArcadeItems.COKE[GTValues.LV].asStack();
            drink.finishUsingItem(level, player);
            var effect = player.getEffect(GTOEffects.MYSTERIOUS_BOOST);
            helper.assertTrue(effect != null && effect.getAmplifier() == GTValues.LV && effect.getDuration() == 6 * 60 * 20,
                    "The LV coke works for 6 minutes");
            BoostJump.jumped(new LivingEvent.LivingJumpEvent(player));
            helper.assertTrue(player.getEffect(GTOEffects.MYSTERIOUS_BOOST).getDuration() < 6 * 60 * 20, "A jump uses up some of the boost");
        });
        int[] progress = {0};
        helper.runAfterDelay(29, () -> progress[0] = machine.getRecipeLogic().getProgress());
        helper.runAfterDelay(34, () -> {
            helper.assertTrue(machine.getRecipeLogic().getProgress() - progress[0] > 10, "The jump must advance the recipe, not only time: "
                    + progress[0] + " to " + machine.getRecipeLogic().getProgress());
            helper.succeed();
        });
    }
}
