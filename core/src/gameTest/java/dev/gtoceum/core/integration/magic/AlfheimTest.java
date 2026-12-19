// SPDX-License-Identifier: MIT
package dev.gtoceum.core.integration.magic;

import com.gregtechceu.gtceu.api.capability.IControllable;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.capability.recipe.ManaRecipeCapability;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableItemStackHandler;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableManaContainer;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.common.machine.multiblock.part.ItemBusPartMachine;
import com.gregtechceu.gtceu.common.machine.trait.ProgrammableCircuitSlotTrait;
import com.mojang.authlib.GameProfile;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.MachinePortTest;
import dev.gtoceum.core.api.recipe.CoreRecipes;
import dev.gtoceum.core.common.data.machines.MagicMultiblocks;
import dev.gtoceum.core.common.data.machines.MagicPorts;
import dev.gtoceum.core.common.machine.mana.ElfExchangeMachine;
import io.netty.channel.ChannelFutureListener;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;
import org.jspecify.annotations.Nullable;
import velrondevs.botania.api.BotaniaCapabilities;
import velrondevs.botania.api.recipe.ElvenTradeRecipe;
import velrondevs.botania.common.entity.GaiaGuardianEntity;
import velrondevs.botania.registry.BotaniaBlocks;
import velrondevs.botania.registry.BotaniaEntities;
import velrondevs.masterfulbotany.common.helper.MasterfulPlayerData;
import velrondevs.masterfulbotany.common.world.alfheim.Alfheim;
import velrondevs.masterfulbotany.common.world.alfheim.AlfheimPortalHandler;
import velrondevs.masterfulbotany.common.world.alfheim.AlfheimTeleporter;

import java.util.List;
import java.util.UUID;

import static dev.gtoceum.core.integration.magic.AlfheimGate.OPENING;
import static dev.gtoceum.core.integration.magic.AlfheimGate.UPKEEP;

/** The elven portal machines and the rules for entering Alfheim. */
public final class AlfheimTest {
    private AlfheimTest() {}

    /** The gate spends whole amounts from everything it can reach, or nothing. */
    public static void gate(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(1, 90, 1)); // Above the structures that neighbouring tests build
        force(level, pos);
        helper.startSequence().thenIdle(2).thenExecute(() -> {
            portal(level, pos);
            for (int side : new int[] {-3, 3}) {
                level.setBlockAndUpdate(pos.offset(side, 0, 2), BotaniaBlocks.manaPool.defaultBlockState());
                level.setBlockAndUpdate(pos.offset(side, 1, 2), BotaniaBlocks.naturaPylon.defaultBlockState());
            }
        }).thenIdle(3).thenExecute(() -> { // A pool holds nothing until its first tick
            var machine = MetaMachine.getMachine(level, pos);
            var gate = machine.getTraitOrThrow(AlfheimGate.class);
            var buffer = machine.getTraitOrThrow(NotifiableManaContainer.class);
            var left = level.getCapability(BotaniaCapabilities.MANA_RECEIVER, pos.offset(-3, 0, 2), Direction.UP);
            var right = level.getCapability(BotaniaCapabilities.MANA_RECEIVER, pos.offset(3, 0, 2), Direction.UP);

            buffer.insert(50_000, false);
            left.receiveMana(OPENING - 50_001);
            gate.tick(true);
            helper.assertFalse(gate.isOpen(), "The gate stays closed one mana short");
            helper.assertTrue(buffer.getStored() == 50_000 && left.getCurrentMana() == OPENING - 50_001 &&
                    right.getCurrentMana() == 0, "A gate that cannot open takes nothing from any supplier");

            right.receiveMana(1 + UPKEEP + 250);
            gate.tick(true);
            helper.assertTrue(gate.isOpen(), "Three suppliers open the gate together");
            helper.assertValueEqual(total(buffer, left, right), (long) UPKEEP + 250, "Opening costs exactly 200,000 mana");
            gate.tick(false);
            helper.assertTrue(gate.isOpen(), "One tick's upkeep keeps the gate open");
            helper.assertValueEqual(total(buffer, left, right), 250L, "Upkeep costs exactly 500 mana");
            gate.tick(false);
            helper.assertFalse(gate.isOpen(), "The gate closes when its suppliers run out");
            helper.assertValueEqual(total(buffer, left, right), 250L, "Upkeep it cannot pay takes nothing");

            buffer.insert(10L * OPENING, false);
            ((IControllable) machine).setWorkingEnabled(false);
            long held = total(buffer, left, right);
            for (int tick = 0; tick < 20; tick++) gate.tick(true);
            helper.assertTrue(!gate.isOpen() && total(buffer, left, right) == held, "A switched-off gate uses no mana");
            ((IControllable) machine).setWorkingEnabled(true);
            gate.tick(true);
            helper.assertTrue(gate.isOpen() && total(buffer, left, right) == held - OPENING, "The switch opens it again");
            ((IControllable) machine).setWorkingEnabled(false);
            gate.tick(false);
            helper.assertTrue(!gate.isOpen() && total(buffer, left, right) == held - OPENING, "The switch closes it at once");
            ((IControllable) machine).setWorkingEnabled(true);

            level.setBlockAndUpdate(pos.above(4), BotaniaBlocks.livingwood.defaultBlockState());
            gate.tick(true);
            helper.assertTrue(!gate.isOpen() && total(buffer, left, right) == held - OPENING, "A broken frame opens no gate");
            clear(level, pos);
        }).thenSucceed();
    }

    private static long total(NotifiableManaContainer buffer, velrondevs.botania.api.mana.ManaReceiver... pools) {
        long sum = buffer.getStored();
        for (var pool : pools) sum += pool.getCurrentMana();
        return sum;
    }

    /** The mead and the relics guard every way in, and the relics only once. */
    public static void entry(GameTestHelper helper) {
        for (var relic : AlfheimEntry.RELICS) {
            helper.assertTrue(CoreRecipes.optionalItem(relic) != null, "The pack has the relic " + relic);
        }
        var player = player(helper.getLevel(), helper.absoluteVec(new Vec3(1.5, 2, 1.5)), "Alfheim-Entry");
        helper.assertTrue(AlfheimEntry.refusal(player) != null && !travels(player), "Nobody enters without the mead");
        MasterfulPlayerData.getData(player).putBoolean("KvasirKnowledge", true);
        helper.assertTrue(AlfheimEntry.refusal(player) != null && !travels(player), "The mead alone is not enough");
        for (var relic : AlfheimEntry.RELICS.subList(1, AlfheimEntry.RELICS.size())) {
            player.getInventory().add(new ItemStack(CoreRecipes.modItem(relic)));
        }
        helper.assertTrue(AlfheimEntry.refusal(player) != null && !travels(player), "Eleven relics are not enough");
        player.getInventory().setItem(net.minecraft.world.entity.player.Inventory.SLOT_OFFHAND,
                new ItemStack(CoreRecipes.modItem(AlfheimEntry.RELICS.getFirst())));
        helper.assertTrue(AlfheimEntry.refusal(player) == null && travels(player), "All twelve relics, one of them in the offhand");
        player.getInventory().clearContent();
        helper.assertTrue(AlfheimEntry.refusal(player) == null && travels(player), "The relics are only needed once");
        MasterfulPlayerData.getData(player).remove("KvasirKnowledge");
        helper.assertTrue(AlfheimEntry.refusal(player) != null && !travels(player), "The mead is always needed");
        helper.succeed();
    }

    private static boolean travels(ServerPlayer player) {
        return CommonHooks.onTravelToDimension(player, Alfheim.DIMENSION);
    }

    /** The machines run the pack's own elven trades and the Hero Medal trades. */
    public static void trades(GameTestHelper helper) {
        var level = helper.getLevel();
        var recipes = level.getServer().getRecipeManager().getRecipes();
        int checked = 0;
        for (var holder : recipes) {
            if (!(holder.value() instanceof ElvenTradeRecipe trade) || trade.isReturnRecipe() || trade.getIngredients().isEmpty()) continue;
            var id = holder.id().identifier();
            var recipe = recipe(level, "elven_portal/" + id.getNamespace() + "/" + id.getPath());
            helper.assertTrue(recipe != null, "The machines know the trade " + id);
            helper.assertValueEqual(mana(recipe) * recipe.duration, 500L, "Mana for " + id);
            helper.assertTrue(ItemStack.matches(RecipeHelper.getOutputItems(recipe).getFirst(), trade.getOutputs().getFirst()),
                    "The elves give the same for " + id);
            checked++;
        }
        helper.assertTrue(checked >= 8, "The pack has elven trades, found " + checked);
        var bags = recipe(level, "elven_portal/eins");
        helper.assertValueEqual(RecipeHelper.getOutputItems(bags).getFirst().getCount(), 4000, "Reward bags for a Hero Medal");

        var exchange = (ElfExchangeMachine) MachinePortTest.form(helper, MagicMultiblocks.ELF_EXCHANGE.get(), new BlockPos(24, 26, 24));
        helper.assertTrue(exchange.isFormed(), "The Elf Exchange forms from its structure");
        input(exchange).storage.setStackInSlot(0, stack("botania:manasteel_ingot", 2));
        mana(exchange).insert(500, false);
        var found = exchange.createCustomRecipe();
        helper.assertTrue(found != null && RecipeHelper.getOutputItems(found).getFirst().is(CoreRecipes.modItem("botania:elementium_ingot")),
                "The exchange trades Manasteel for Elementium");
        input(exchange).storage.setStackInSlot(0, ItemStack.EMPTY);

        var pos = helper.absolutePos(new BlockPos(1, 2, 1));
        level.setBlockAndUpdate(pos, MagicPorts.ELVEN_PORTAL_STATION.getBlock().defaultBlockState());
        var station = MetaMachine.getMachine(level, pos);
        var items = station.getTraits(NotifiableItemStackHandler.class);
        items.stream().filter(slot -> slot.getHandlerIO() == IO.IN).findFirst().orElseThrow()
                .storage.setStackInSlot(0, stack("botania:manasteel_ingot", 2));
        var buffer = station.getTraitOrThrow(NotifiableManaContainer.class);
        buffer.insert(750, false);
        ((IRecipeLogicMachine) station).getRecipeLogic().findAndHandleRecipe();
        var output = items.stream().filter(slot -> slot.getHandlerIO() == IO.OUT).findFirst().orElseThrow().storage;
        helper.startSequence().thenWaitUntil(() -> {
            helper.assertTrue(output.getStackInSlot(0).is(CoreRecipes.modItem("botania:elementium_ingot")), "The station finishes the trade");
            helper.assertValueEqual(buffer.getStored(), 250L, "The station spends 500 mana");
        }).thenExecute(() -> level.removeBlock(pos, false)).thenSucceed();
    }

    /** Everyone who fights the Guardian gets their own spirits, and nobody else does. */
    public static void guardian(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(1, 120, 1));
        force(level, pos);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(level.isPositionEntityTicking(pos), "The arena loads"))
        .thenExecute(() -> {
            var fighters = List.of(player(level, Vec3.atCenterOf(pos.offset(-4, 0, 0)), "Guardian-One"),
                    player(level, Vec3.atCenterOf(pos.offset(4, 0, 0)), "Guardian-Two"));
            var watcher = player(level, Vec3.atCenterOf(pos.offset(0, 0, 4)), "Guardian-Watcher");
            fighters.forEach(level::addNewPlayer);
            level.addNewPlayer(watcher);
            var guardian = new GaiaGuardianEntity(BotaniaEntities.DOPPLEGANGER, level);
            guardian.snapTo(Vec3.atCenterOf(pos));
            for (var fighter : fighters) guardian.hurtServer(level, level.damageSources().playerAttack(fighter), 1);
            guardian.setHealth(0);
            guardian.die(level.damageSources().playerAttack(fighters.getFirst()));
            try {
                for (var fighter : fighters) helper.assertTrue(spirits(level, fighter) > 0, fighter.getScoreboardName() + " gets Gaia Spirits");
                helper.assertValueEqual(spirits(level, watcher), 0, "Spirits for a player who did not fight");
            } finally {
                fighters.forEach(player -> level.removePlayerImmediately(player, Entity.RemovalReason.DISCARDED));
                level.removePlayerImmediately(watcher, Entity.RemovalReason.DISCARDED);
                level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(8)).forEach(Entity::discard);
            }
        }).thenSucceed();
    }

    private static int spirits(ServerLevel level, ServerPlayer player) {
        return level.getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(1.5)).stream().map(ItemEntity::getItem)
                .filter(stack -> stack.is(CoreRecipes.modItem("botania:life_essence"))).mapToInt(ItemStack::getCount).sum();
    }

    /** Travels for real on a dedicated server. GameTestServer loads only the three vanilla dimensions. */
    public static void worlds(MinecraftServer server) {
        var earth = server.overworld();
        require(server.getLevel(Alfheim.DIMENSION) != null, "Missing Alfheim");
        var pos = new BlockPos(134, 200, 134);
        force(earth, pos);
        var machine = portal(earth, pos);
        machine.getTraitOrThrow(NotifiableManaContainer.class).insert(10L * OPENING, false);
        var gate = machine.getTraitOrThrow(AlfheimGate.class);
        // Clear of the gate's own column, so that the frame's log is the only floor here.
        var stood = new Vec3(pos.getX() + 1.5, pos.getY() + 1, pos.getZ() + 0.5);
        var stranger = player(earth, stood, "Alfheim-Stranger");
        for (int tick = 0; tick < 200; tick++) gate.admit(earth, stranger);
        AlfheimTeleporter.teleportToAlfheim(stranger, pos);
        require(stranger.level() == earth && stranger.position().equals(stood), "A player without the mead stays");

        var player = player(earth, stood, "Alfheim-Traveller");
        MasterfulPlayerData.getData(player).putBoolean("KvasirKnowledge", true);
        for (var relic : AlfheimEntry.RELICS) player.getInventory().add(new ItemStack(CoreRecipes.modItem(relic)));
        gate.tick(true);
        require(gate.isOpen(), "The gate opens on the dedicated server");
        // With nobody in a portal, Masterful Botany looks only every fourth tick. This check runs within a single one.
        // The stranger is on a portal cooldown since their refused trip, so someone else starts the count.
        AlfheimPortalHandler.setInPortal(earth, player(earth, stood, "Alfheim-Bystander"));
        require(AlfheimPortalHandler.shouldCheck(earth), "Masterful Botany counts players in portals");
        int crossings = 0;
        for (int tick = 0; tick < 400; tick++) {
            var before = player.level();
            gate.admit(earth, player);
            if (player.level() != before) crossings++;
            require(crossings == 0 || tick >= 119, "The gate waits for Masterful Botany's six seconds");
        }
        require(crossings == 1 && player.level().dimension().equals(Alfheim.DIMENSION), "One crossing, not " + crossings);
        require(player.blockPosition().getX() == pos.getX() && player.blockPosition().getZ() == pos.getZ(),
                "Landed at " + player.blockPosition());
        AlfheimTeleporter.teleportToOverworld(player, pos);
        require(player.level() == earth && player.position().distanceTo(stood) < 0.01, "Returned to " + player.position());

        for (boolean covered : new boolean[] {true, false}) {
            AlfheimTeleporter.teleportToAlfheim(player, pos);
            AlfheimEntry.remember(player, pos, stood, 0);
            if (covered) earth.setBlockAndUpdate(BlockPos.containing(stood), Blocks.STONE.defaultBlockState());
            else {
                // Terrain can reach the bottom of the frame, so dig out everything the player could land on.
                for (int depth = 0; depth <= 4; depth++) earth.removeBlock(BlockPos.containing(stood).below(depth), false);
            }
            AlfheimTeleporter.teleportToOverworld(player, pos);
            require(player.level() == earth && player.blockPosition().equals(pos.above(5)),
                    "A " + (covered ? "covered" : "missing") + " floor falls back to the top of the frame, not " + player.blockPosition() + " above " +
                            java.util.stream.IntStream.rangeClosed(0, 4).mapToObj(depth ->
                                    earth.getBlockState(BlockPos.containing(stood).below(depth)).toString()).toList());
        }
        earth.removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
        barter(server.getLevel(Level.NETHER));
        GtoceumCore.LOGGER.info("Alfheim round trip and piglin barter passed");
    }

    private static void barter(ServerLevel nether) {
        var pos = new BlockPos(134, 90, 134);
        force(nether, pos);
        nether.setBlockAndUpdate(pos, MagicMultiblocks.ELF_EXCHANGE.getBlock().defaultBlockState());
        var exchange = (ElfExchangeMachine) MachinePortTest.formPlaced(nether, MagicMultiblocks.ELF_EXCHANGE.get(), pos, false);
        require(exchange.isFormed(), "The Elf Exchange forms in the Nether");
        var input = input(exchange).storage;
        mana(exchange).insert(Long.MAX_VALUE, false);
        input.setStackInSlot(0, new ItemStack(Items.GOLD_INGOT, 64));
        require(exchange.createCustomRecipe() == null, "Piglins need a circuit");
        for (int circuit : new int[] {1, 2}) {
            inputBus(exchange).getTrait(ProgrammableCircuitSlotTrait.class).setCurrentCircuit(circuit);
            for (int roll = 0; roll < 200; roll++) {
                var recipe = exchange.createCustomRecipe();
                require(recipe != null && recipe.duration == 120 && mana(recipe) == 10, "One barter at 10 mana/t");
                require(exchange.fullModifyRecipe(recipe).duration == 120, "Parallel limits apply only once");
                for (var stack : RecipeHelper.getOutputItems(recipe)) {
                    require(circuit == 1 || stack.getComponentsPatch().isEmpty(), "Circuit 2 turns away " + stack);
                }
            }
        }
    }

    // Helpers

    private static void force(ServerLevel level, BlockPos pos) {
        for (int x = (pos.getX() - 8) >> 4; x <= (pos.getX() + 8) >> 4; x++) {
            for (int z = (pos.getZ() - 8) >> 4; z <= (pos.getZ() + 8) >> 4; z++) {
                level.setChunkForced(x, z, true);
                level.getChunk(x, z);
            }
        }
    }

    /** The station inside Botania's frame, along the x axis. */
    private static MetaMachine portal(ServerLevel level, BlockPos pos) {
        var log = BotaniaBlocks.livingwoodLog.defaultBlockState();
        var glimmering = BotaniaBlocks.livingwoodLogGlimmering.defaultBlockState();
        for (int side = -2; side <= 2; side++) {
            for (int y = 0; y <= 4; y++) {
                boolean edge = Math.abs(side) == 2, end = y == 0 || y == 4;
                level.setBlockAndUpdate(pos.offset(side, y, 0), edge == end ? Blocks.AIR.defaultBlockState()
                        : side == 0 || y == 2 ? glimmering : log);
            }
        }
        level.setBlockAndUpdate(pos, MagicPorts.ELVEN_PORTAL_STATION.getBlock().defaultBlockState());
        return MetaMachine.getMachine(level, pos);
    }

    private static void clear(ServerLevel level, BlockPos pos) {
        BlockPos.betweenClosed(pos.offset(-3, 0, 0), pos.offset(3, 4, 2)).forEach(at -> level.removeBlock(at, false));
    }

    /** Unlike a fake player, this one teleports, and Botania counts it as a fighter. Nothing is sent to it. */
    private static ServerPlayer player(ServerLevel level, Vec3 pos, String name) {
        var cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), name), false);
        var player = new ServerPlayer(level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        var connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        player.connection = new ServerGamePacketListenerImpl(level.getServer(), connection, player, cookie) {
            @Override public void send(Packet<?> packet) {}
            @Override public void send(Packet<?> packet, @Nullable ChannelFutureListener listener) {}
        };
        player.setGameMode(GameType.SURVIVAL);
        player.snapTo(pos);
        return player;
    }

    private static ItemBusPartMachine inputBus(MultiblockControllerMachine machine) {
        return machine.getParts().stream().filter(ItemBusPartMachine.class::isInstance).map(ItemBusPartMachine.class::cast)
                .filter(bus -> bus.getInventory().getHandlerIO() == IO.IN).findFirst().orElseThrow();
    }

    private static NotifiableItemStackHandler input(MultiblockControllerMachine machine) {
        return inputBus(machine).getInventory();
    }

    private static NotifiableManaContainer mana(MultiblockControllerMachine machine) {
        return machine.getParts().stream().flatMap(part -> part.self().getTraits(NotifiableManaContainer.class).stream())
                .findFirst().orElseThrow();
    }

    private static long mana(GTRecipe recipe) {
        return recipe.getTickInputContents(ManaRecipeCapability.CAP).stream().mapToLong(content -> (long) content.content()).sum();
    }

    private static @Nullable GTRecipe recipe(ServerLevel level, String path) {
        return level.getServer().getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE, GtoceumCore.id(path)))
                .map(holder -> (GTRecipe) holder.value()).orElse(null);
    }

    private static ItemStack stack(String id, int count) { return new ItemStack(CoreRecipes.modItem(id), count); }

    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }
}
