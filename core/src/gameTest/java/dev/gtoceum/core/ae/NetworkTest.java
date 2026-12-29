// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import appeng.api.config.Actionable;
import appeng.api.config.Settings;
import appeng.api.features.GridLinkables;
import appeng.api.networking.IFacility;
import appeng.api.networking.WirelessTerminalAccessEvent;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.KeyCounter;
import appeng.api.stacks.GenericStack;
import appeng.api.crafting.PatternDetailsHelper;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.machine.multiblock.part.ItemBusPartMachine;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.crafting.CraftingPlan;
import appeng.menu.locator.MenuLocators;
import com.mojang.authlib.GameProfile;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.common.data.GTOBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.registries.RegisterEvent;

@EventBusSubscriber(modid = GtoceumCore.ID)
public final class NetworkTest {
    private static BlockPos stockPosition(net.minecraft.server.level.ServerPlayer player) {
        // Leave the pilot's view of the overhead storage controller clear.
        return player.blockPosition().above(3).east(2);
    }

    public static void prepareStock(net.minecraft.server.level.ServerPlayer player) {
        player.level().setBlockAndUpdate(stockPosition(player),
                CoreAE.INTERFACES.get(3).get().defaultBlockState().setValue(TieredInterface.PAGE, 3));
    }

    public static void stockScreen(net.minecraft.server.level.ServerPlayer player, boolean open) {
        var level = player.level();
        var pos = stockPosition(player);
        var oak = AEItemKey.of(Items.OAK_PLANKS);
        if (open) {
            var tile = (TieredInterface.Entity) level.getBlockEntity(pos);
            tile.getConfig().setStack(35, new appeng.api.stacks.GenericStack(oak, 3_000_000_000L));
            appeng.menu.implementations.SetStockAmountMenu.open(player, appeng.menu.locator.MenuLocators.forBlockEntity(tile),
                    35, oak, 3_000_000_000L);
        } else {
            var tile = (TieredInterface.Entity) level.getBlockEntity(pos);
            if (tile.getConfig().getStack(35).amount() != 5_000_000_000L || tile.getStorage().getStack(35) != null)
                throw new IllegalStateException("Long stock request was lost or created inventory");
            player.closeContainer();
            level.setBlockAndUpdate(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
            GtoceumCore.LOGGER.info("Tier V interface stock menu passed");
        }
    }
    @SubscribeEvent
    public static void register(RegisterEvent event) {
        event.register(Registries.TEST_FUNCTION, tests -> {
            tests.register(CoreAE.id("ae_hatch_storage"), MEHatchesTest::storage);
            tests.register(CoreAE.id("ae_hatch_limits"), MEHatchesTest::limits);
            tests.register(CoreAE.id("ae_hatch_inputs"), MEHatchesTest::inputs);
            tests.register(CoreAE.id("ae_hatch_requests"), MEHatchesTest::requests);
            tests.register(CoreAE.id("ae_hatch_input_buffer"), MEHatchesTest::inputBuffer);
            tests.register(CoreAE.id("ae_hatch_outputs"), MEHatchesTest::outputs);
            tests.register(CoreAE.id("ae_hatch_patterns"), MEHatchesTest::patterns);
            tests.register(CoreAE.id("ae_pattern_recovery"), MEHatchesTest::patternRecovery);
            tests.register(CoreAE.id("ae_hatch_void"), MEHatchesTest::voidBox);
            tests.register(CoreAE.id("ae_hatch_provider"), helper -> {
                if (net.neoforged.fml.ModList.get().isLoaded("extendedae")) MEHatchesTest.Provider.check(helper);
                else helper.succeed();
            });
            tests.register(CoreAE.id("ae_hatch_energy"), MEHatchesTest::energy);
            tests.register(CoreAE.id("ae_storage"), NetworkTest::disk);
            tests.register(CoreAE.id("ae_mana"), ManaAETest::check);
            tests.register(CoreAE.id("ae_supply"), PortableSupplyTest::check);
            tests.register(CoreAE.id("ae_array"), NetworkTest::array);
            tests.register(CoreAE.id("ae_computer"), NetworkTest::computer);
            tests.register(CoreAE.id("ae_restock"), LiveCraftingTest::check);
            tests.register(CoreAE.id("ae_routing"), NetworkTest::routing);
            tests.register(CoreAE.id("ae_patterns"), NetworkTest::patterns);
            tests.register(CoreAE.id("ae_interfaces"), NetworkTest::interfaces);
            tests.register(CoreAE.id("ae_archaeology"), ProgressionTest::archaeology);
            tests.register(CoreAE.id("ae_progression"), ProgressionTest::recipes);
            tests.register(CoreAE.id("ae_addons"), ProgressionTest::addons);
            tests.register(CoreAE.id("ae_assembler"), helper -> {
                if (net.neoforged.fml.ModList.get().isLoaded("extendedae")) AssemblerTest.check(helper);
                else helper.succeed();
            });
            tests.register(CoreAE.id("ae_quantum"), helper -> {
                if (CoreAE.hasWirelessPages()) WirelessPageTest.quantum(helper);
                else helper.succeed();
            });
        });
    }

    private static NetworkMachine place(GameTestHelper helper, BlockPos pos, NetworkBlock block) {
        helper.setBlock(pos.below(), AEBlocks.CREATIVE_ENERGY_CELL.block());
        helper.setBlock(pos, block);
        return (NetworkMachine) helper.getLevel().getBlockEntity(helper.absolutePos(pos));
    }

    private static void interfaces(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = FakePlayerFactory.getMinecraft(level);
        var oak = AEItemKey.of(Items.OAK_PLANKS);
        var water = AEFluidKey.of(Fluids.WATER);
        TerminalTest.check(helper);
        TransferSpeedTest.check(helper);
        boolean extended = net.neoforged.fml.ModList.get().isLoaded("extendedae");
        if (extended) ExtendedTransferTest.check(helper);
        long[] scale = {4096L, 262144L, 16777216L, 1073741824L};
        for (int i = 0; i < scale.length; i++) {
            var pos = new BlockPos(3 + i * 3, 4, 5);
            var block = CoreAE.INTERFACES.get(i).get();
            helper.setBlock(pos, block.defaultBlockState().setValue(TieredInterface.PAGE, i));
            var tile = (TieredInterface.Entity) level.getBlockEntity(helper.absolutePos(pos));
            helper.assertTrue(tile.getConfig().size() == 36 && tile.getStorage().size() == 36 &&
                    tile.getConfig().getMaxAmount(oak) == 64 * scale[i] &&
                    tile.getStorage().getMaxAmount(water) == 4000 * scale[i], "Interface scale " + i);
            var menu = new appeng.menu.implementations.InterfaceMenu(appeng.menu.implementations.InterfaceMenu.TYPE,
                    1, player.getInventory(), tile);
            var slots = menu.getSlots(appeng.menu.SlotSemantics.CONFIG);
            helper.assertTrue(slots.size() == 9 && slots.getFirst().getSlotIndex() == 9 * i &&
                    menu.getSlots(appeng.menu.SlotSemantics.STORAGE).getLast().getSlotIndex() == 9 * i + 8,
                    "Menu maps the selected page " + i);
            var inventory = tile.getInterfaceLogic().getStorage();
            long count = 64 * scale[i];
            if (i == 3) {
                tile.getConfig().setStack(35, new appeng.api.stacks.GenericStack(oak, 1));
                helper.assertTrue(appeng.menu.implementations.SetStockAmountMenu.setStock(tile, 35, oak, count) && tile.getConfig().getStack(35).amount() == count &&
                        inventory.getStack(35) == null, "Editing stock must not create items");
                helper.assertTrue(!appeng.menu.implementations.SetStockAmountMenu.setStock(tile, 35, oak, Long.MAX_VALUE) &&
                        !appeng.menu.implementations.SetStockAmountMenu.setStock(tile, 35, water, 500) && !appeng.menu.implementations.SetStockAmountMenu.setStock(tile, 35, oak, -1),
                        "Reject excess quantities and stale stock edits");
                helper.assertTrue(appeng.menu.implementations.SetStockAmountMenu.setStock(tile, 35, oak, 0) && tile.getConfig().getStack(35) == null, "Clear stock");
            }
            inventory.setStack(35, new appeng.api.stacks.GenericStack(oak, count));
            helper.assertTrue(inventory.getStack(35).amount() == count, "Long stock count " + i);
            if (i == 3) {
                inventory.setStack(20, new appeng.api.stacks.GenericStack(water, 4000 * scale[i]));
                var drops = new java.util.ArrayList<ItemStack>();
                tile.addAdditionalDrops(level, tile.getBlockPos(), drops);
                tile.clearContent();
                helper.assertTrue(drops.size() == 1 && drops.getFirst().is(CoreAE.DRIVE.get()), "One recovery disk");
                var bay = place(helper, new BlockPos(16, 4, 5), CoreAE.DISK.get());
                bay.interact(player, drops.getFirst());
                helper.assertTrue(bay.disk.extract(oak, Long.MAX_VALUE, Actionable.MODULATE, IActionSource.empty()) == count &&
                        bay.disk.extract(water, Long.MAX_VALUE, Actionable.MODULATE, IActionSource.empty()) == 4000 * scale[i] &&
                        bay.disk.extract(oak, 1, Actionable.MODULATE, IActionSource.empty()) == 0, "Exact mixed recovery");
            }
            helper.setBlock(pos.below(), appeng.core.definitions.AEBlocks.CREATIVE_ENERGY_CELL.block());
        }
        helper.runAfterDelay(30, () -> {
            var tile = (TieredInterface.Entity) level.getBlockEntity(helper.absolutePos(new BlockPos(3, 4, 5)));
            helper.assertTrue(tile.getMainNode().isActive(), "Interface joins an AE grid");
            if (extended) ExtendedTransferTest.active(helper);
            TerminalTest.active(helper);
        });
    }

    private static void disk(GameTestHelper helper) {
        var player = FakePlayerFactory.getMinecraft(helper.getLevel());
        var machine = place(helper, new BlockPos(2, 2, 2), CoreAE.DISK.get());
        var cell = AEItems.ITEM_CELL_1K.stack();
        helper.assertTrue(AEItems.ITEM_CELL_1K.get().getBytes(cell) == 2048, "Cell capacity");
        helper.assertTrue(AEItems.FLUID_CELL_1K.get().getBytes(AEItems.FLUID_CELL_1K.stack()) == 2048, "Fluid capacity");
        var component = BuiltInRegistries.ITEM.getValue(CoreAE.id("cell_component_256m"));
        machine.interact(player, new ItemStack(component, 2));
        helper.assertTrue(machine.disk.capacity() == 1L << 30, "Capacity should include both components");
        helper.runAfterDelay(40, () -> {
            var grid = machine.getMainNode().getGrid();
            var storage = grid.getStorageService().getInventory();
            var source = IActionSource.empty();
            var key = AEItemKey.of(Items.DIAMOND);
            var fluid = AEFluidKey.of(Fluids.WATER);
            long count = 1L << 32;
            helper.assertTrue(storage.insert(key, count, Actionable.SIMULATE, source) == count, "Simulate");
            helper.assertTrue(storage.extract(key, count, Actionable.SIMULATE, source) == 0, "Simulation inserted");
            helper.assertTrue(storage.insert(key, count, Actionable.MODULATE, source) == count, "Large insertion");
            helper.assertTrue(storage.insert(fluid, 1000, Actionable.MODULATE, source) == 1000, "Fluid insertion");
            var needed = new KeyCounter();
            needed.add(key, 10);
            needed.add(fluid, 3000);
            var deficits = TerminalAction.deficits(grid, source, needed, true);
            helper.assertTrue(deficits.size() == 1 && deficits.getFirst().what().equals(fluid)
                    && deficits.getFirst().amount() == 2000, "Raw order must subtract stock in native units");
            var drops = new ArrayList<ItemStack>();
            machine.disk.drop(drops);
            helper.assertTrue(drops.size() == 2, "Expected drive and components");
            for (var drop : drops) machine.interact(player, drop);
            helper.assertTrue(storage.extract(key, count, Actionable.MODULATE, source) == count, "Drive move lost items");
            helper.assertTrue(storage.extract(fluid, 1000, Actionable.MODULATE, source) == 1000, "Drive move lost fluid");
            helper.succeed();
        });
    }

    private static void array(GameTestHelper helper) {
        var pos = new BlockPos(2, 2, 2);
        var access = place(helper, pos.west(), CoreAE.ACCESS.get());
        helper.setBlock(pos, CoreAE.ARRAY.get());
        helper.setBlock(pos.above(), GTBlocks.HERMETIC_CASING_HV.get());
        helper.setBlock(pos.east(), GTMachines.ITEM_IMPORT_BUS[1].getBlock());
        var bus = (ItemBusPartMachine) helper.getLevel().getBlockEntity(helper.absolutePos(pos.east()));
        bus.getInventory().setStackInSlot(0, AEItems.CELL_COMPONENT_1K.stack(2));
        bus.getInventory().setStackInSlot(1, AEItems.CELL_COMPONENT_4K.stack());
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(access.disk.capacity() == 6 * 1024 * 4, "HV multiplier or component sum");
            var inventory = access.getMainNode().getGrid().getStorageService().getInventory();
            var key = AEItemKey.of(Items.EMERALD);
            var source = IActionSource.empty();
            helper.assertTrue(inventory.insert(key, 16, Actionable.MODULATE, source) == 16, "Array insertion");
            helper.setBlock(pos.above(), Blocks.AIR);
            access.disk.refreshArray();
            helper.assertTrue(inventory.insert(key, 16, Actionable.MODULATE, source) == 0, "Invalid array accepted items");
            helper.assertTrue(inventory.extract(key, 16, Actionable.MODULATE, source) == 16, "Array lost stored items");
            helper.succeed();
        });
    }

    private static void computer(GameTestHelper helper) {
        var pos = new BlockPos(2, 2, 2);
        var cpu = place(helper, pos, CoreAE.CPU.get());
        helper.setBlock(pos.east(), CoreAE.SUPER.get());
        helper.setBlock(pos.east().above(), CoreAE.CORES.getFirst().get());
        helper.setBlock(pos.east().south(), GTOBlocks.BOROSILICATE_GLASS.get());
        var security = place(helper, pos.west(), CoreAE.SECURITY.get());
        boolean cards = net.neoforged.fml.ModList.get().isLoaded("ae2importexportcard");
        if (cards) TerminalTransferTest.place(helper, pos.north());
        helper.setBlock(pos.above(), AEBlocks.WIRELESS_ACCESS_POINT.block().defaultBlockState()
                .setValue(BlockStateProperties.FACING, Direction.UP));
        security.owner = UUID.randomUUID();
        helper.runAfterDelay(40, () -> {
            var grid = cpu.getMainNode().getGrid();
            var service = grid.getCraftingService();
            var source = IActionSource.empty();
            helper.assertTrue(service.canOfferCpu(1L << 28, source), "No machine capacity");
            helper.assertFalse(service.canOfferCpu((1L << 28) + 1, source), "Excess capacity");
            var specs = MachineCpus.Specs.scan(helper.getLevel(), cpu.getBlockPos());
            helper.assertTrue(specs.threads() == 8 && specs.processors() == 0, "HV glass and one core");
            var plan = new CraftingPlan(new GenericStack(AEItemKey.of(Items.STICK), 1), 32, false, false,
                    new KeyCounter(), new KeyCounter(), new KeyCounter(), Map.of());
            for (int i = 0; i < specs.threads(); ++i) {
                helper.assertTrue(cpu.cpus.offerCpu(plan, source) != null, "Failed to allocate a CPU");
            }
            helper.assertTrue(cpu.cpus.offerCpu(plan, source) == null, "CPU thread limit ignored");
            var player = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "AE2-Wireless"));
            var access = helper.absolutePos(pos.above());
            player.setPos(Vec3.atCenterOf(access.east()));
            var radio = (appeng.blockentity.networking.WirelessAccessPointBlockEntity) helper.getLevel().getBlockEntity(access);
            radio.getMainNode().setOwningPlayer(player);
            var terminal = CoreAE.WIRELESS.get();
            var stack = new ItemStack(terminal);
            terminal.injectAEPower(stack, Double.MAX_VALUE, Actionable.MODULATE);
            GridLinkables.get(terminal).link(stack, GlobalPos.of(helper.getLevel().dimension(), access));
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            var host = terminal.getMenuHost(player, MenuLocators.forHand(player, InteractionHand.MAIN_HAND), null);
            helper.assertTrue(host.getActionableNode() == null, "Unauthorized wireless terminal connected");
            var denied = NeoForge.EVENT_BUS.post(new WirelessTerminalAccessEvent(player, grid));
            helper.assertTrue(denied.getDenialReason() != null, "Wireless access should be denied");
            security.owner = player.getUUID();
            helper.assertTrue(NeoForge.EVENT_BUS.post(new WirelessTerminalAccessEvent(player, grid))
                    .getDenialReason() == null, "Owner denied");
            host.tick();
            helper.assertTrue(host.getActionableNode() != null, "Owner cannot reconnect to facility terminal");
            helper.assertTrue(dev.gtoceum.core.integration.jade.WirelessStock.count(player, AEItemKey.of(Items.DIAMOND)) == 0,
                    "A connected terminal should distinguish zero stock from a denied query");
            var readings = dev.gtoceum.core.integration.jade.GridReadings.read(player, access, Direction.UP);
            helper.assertTrue(readings.getIntOr("nodes", 0) == grid.size() && readings.contains("mounts")
                    && (!cards || readings.getIntOr("mounts", 0) > 0), "Missing authorized ME diagnostics " + readings);
            if (cards) TerminalTransferTest.check(helper, player, access, security);
            security.owner = UUID.randomUUID();
            host.tick();
            helper.assertTrue(host.getActionableNode() == null, "Access revocation left facility terminal connected");
            helper.assertTrue(dev.gtoceum.core.integration.jade.GridReadings.read(player, access, Direction.UP).isEmpty(),
                    "Jade retained native grid diagnostics after revocation");
            helper.assertTrue(dev.gtoceum.core.integration.jade.WirelessStock.count(player, AEItemKey.of(Items.DIAMOND)) < 0,
                    "Jade retained a revoked wireless connection");
            helper.setBlock(pos.east().above(), Blocks.AIR);
            cpu.cpus.refresh();
            helper.assertTrue(cpu.cpus.getCraftingCpus().isEmpty(), "Removed core retained idle CPUs");
            helper.assertFalse(service.canOfferCpu(1, source), "Removed core still accepting jobs");
            security.owner = player.getUUID();
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            var water = AEFluidKey.of(Fluids.WATER);
            if (cards) helper.assertTrue(grid.getStorageService().getInventory().insert(
                    water, 1500, Actionable.MODULATE, source) == 1500, "Missing Jade fluid fixture");
            helper.runAfterDelay(8, () -> {
                var sample = dev.gtoceum.core.integration.jade.GridReadings.read(player, access, Direction.UP);
                helper.assertTrue(sample.getLongOr("nanos", -1L) >= 0, "No device sample after observing a grid");
                if (cards) helper.assertTrue(dev.gtoceum.core.integration.jade.WirelessStock.count(player, water) == 1500,
                        "Jade must report the authorized grid's cached fluid volume");
                helper.succeed();
            });
        });
    }

    private static void patterns(GameTestHelper helper) {
        var recipe = GTRecipeTypes.ASSEMBLER_RECIPES.get().recipeBuilder(CoreAE.id("ae_pattern_check"))
                .inputItems(Items.STONE, 3).notConsumable(Items.STICK).outputItems(Items.LEVER, 2)
                .duration(20).EUt(8).build();
        var wildcard = List.of(new GenericStack(AEItemKey.of(CoreAE.WILDCARD.get()), 1));
        var output = List.of(new GenericStack(AEItemKey.of(Items.LEVER), 2));
        var encoded = PatternHatches.expand(recipe, wildcard, output);
        helper.assertTrue(encoded != null, "Wildcard failed to match output");
        var pattern = PatternDetailsHelper.decodePattern(encoded, helper.getLevel());
        helper.assertTrue(pattern != null && pattern.getInputs().length == 1
                && pattern.getInputs()[0].getPossibleInputs()[0].what().equals(AEItemKey.of(Items.STONE))
                && pattern.getOutputs().equals(output), "Catalyst leaked into encoded inputs");
        helper.assertTrue(PatternHatches.expand(recipe, wildcard,
                List.of(new GenericStack(AEItemKey.of(Items.LEVER), 3))) == null, "Wrong output quantity matched");
        var alternatives = GTRecipeTypes.ASSEMBLER_RECIPES.get().recipeBuilder(CoreAE.id("ae_pattern_variants"))
                .inputItems(net.minecraft.world.item.crafting.Ingredient.of(Items.STONE, Items.GRANITE), 3)
                .notConsumable(Items.STICK).outputItems(Items.LEVER, 2).duration(20).EUt(8).build();
        var granite = List.of(new GenericStack(AEItemKey.of(Items.GRANITE), 3));
        var expanded = PatternHatches.expand(alternatives, granite, wildcard);
        helper.assertTrue(expanded != null && PatternDetailsHelper.decodePattern(expanded, helper.getLevel())
                .getInputs()[0].getPossibleInputs()[0].what().equals(granite.getFirst().what()),
                "Keep an explicit alternative instead of substituting the first ingredient");
        helper.assertTrue(PatternHatches.expand(alternatives,
                List.of(new GenericStack(AEItemKey.of(Items.GRANITE), 2)), wildcard) == null,
                "Ingredient alternatives cannot change the input amount");
        var models = List.of(wildcard.getFirst(), new GenericStack(AEItemKey.of(Items.COPPER_INGOT), 1));
        var plate = List.of(new GenericStack(AEItemKey.of(ChemicalHelper.get(TagPrefix.plate, GTMaterials.Copper)), 1));
        var iron = GTRecipeTypes.ASSEMBLER_RECIPES.get().recipeBuilder(CoreAE.id("ae_pattern_family"))
                .inputItems(Items.IRON_INGOT).outputItems(TagPrefix.plate, GTMaterials.Iron).duration(8).EUt(8).build();
        var family = PatternHatches.expand(iron, models, plate);
        helper.assertTrue(family != null && PatternDetailsHelper.decodePattern(family, helper.getLevel())
                .getOutputs().getFirst().what().equals(AEItemKey.of(ChemicalHelper.get(TagPrefix.plate, GTMaterials.Iron))),
                "An ingot-to-plate template can substitute another material consistently");
        var excluded = new net.minecraft.nbt.CompoundTag();
        excluded.putBoolean(GTMaterials.Iron.get().getResourceLocation().toString(), true);
        helper.assertTrue(PatternHatches.expand(iron, models, plate, excluded) == null, "Exclude iron from the family");
        var mismatch = GTRecipeTypes.ASSEMBLER_RECIPES.get().recipeBuilder(CoreAE.id("ae_pattern_mismatch"))
                .inputItems(Items.IRON_INGOT).outputItems(TagPrefix.plate, GTMaterials.Copper).duration(8).EUt(8).build();
        helper.assertTrue(PatternHatches.expand(mismatch, models, plate) == null,
                "An unrelated material conversion cannot match the same template");
        var pos = new BlockPos(2, 2, 2);
        helper.setBlock(pos, BuiltInRegistries.BLOCK.getValue(CoreAE.id("me_catalyst_pattern_buffer_v2")));
        var hatch = (PatternHatches.Buffer) helper.getLevel().getBlockEntity(helper.absolutePos(pos));
        var shared = hatch.getShareInventory();
        shared.setStackInSlot(0, new ItemStack(Items.STICK));
        shared.setStackInSlot(1, new ItemStack(Items.STONE, 3));
        var inputs = recipe.getInputContents(ItemRecipeCapability.CAP).stream()
                .map(content -> (SizedIngredient) content.content()).toList();
        var missing = shared.handleRecipeInner(IO.IN, recipe, new ArrayList<>(inputs), true);
        helper.assertTrue(missing.size() == 1 && missing.getFirst().ingredient().test(new ItemStack(Items.STONE)),
                "Shared slots must supply only catalysts");
        shared.handleRecipeInner(IO.IN, recipe, new ArrayList<>(inputs), false);
        helper.assertTrue(shared.getStackInSlot(0).getCount() == 1 && shared.getStackInSlot(1).getCount() == 3,
                "Consumed the shared catalyst or a regular input");
        helper.succeed();
    }

    private static void routing(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "AE2-Tester"));
        var router = place(helper, new BlockPos(2, 2, 2), CoreAE.ROUTER.get());
        var card = new ItemStack(CoreAE.MARKER.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, card);
        for (int x = 3; x <= 4; x++) {
            var pos = new BlockPos(x, 2, 2);
            helper.setBlock(pos, Blocks.BARREL);
            var target = helper.absolutePos(pos);
            var hit = new BlockHitResult(Vec3.atCenterOf(target), Direction.UP, target, false);
            card.getItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
        }
        router.interact(player, card);
        var targets = router.router.destinations(IActionSource.empty());
        helper.assertTrue(targets.size() == 2, "Expected two remote barrels");
        var key = AEItemKey.of(Items.APPLE);
        helper.assertTrue(targets.getFirst().storage().insert(key, 1, Actionable.MODULATE, IActionSource.empty()) == 1,
                "Remote delivery");
        var items = level.getCapability(Capabilities.Item.BLOCK, router.getBlockPos(), Direction.UP);
        helper.assertTrue(items != null && items.size() == 54, "Missing routed item slots");
        try (var tx = Transaction.open(null)) {
            helper.assertTrue(items.extract(ItemResource.of(Items.APPLE), 1, tx) == 1, "Pipe cannot extract delivery");
        }
        try (var tx = Transaction.open(null)) {
            helper.assertTrue(items.extract(ItemResource.of(Items.APPLE), 1, tx) == 1, "Rollback lost delivery");
            tx.commit();
        }
        helper.setBlock(new BlockPos(3, 2, 2), Blocks.AIR);
        helper.assertTrue(items.size() == 27, "Cached pipe still sees removed target");
        helper.assertTrue(router.router.destinations(IActionSource.empty()).size() == 1, "Removed target still active");
        helper.assertTrue(GridLinkables.get(CoreAE.WIRELESS.get()) != null, "Wireless terminal cannot be linked");
        var wireless = CoreAE.WIRELESS.get();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(wireless));
        var locator = MenuLocators.forHand(player, InteractionHand.MAIN_HAND);
        var host = (WirelessFacility.View) wireless.getMenuHost(player, locator, null);
        helper.assertTrue(host.getActionableNode() == null, "Unlinked wireless terminal granted access");
        var view = Set.of(new IFacility.Address(GlobalPos.of(level.dimension(), router.getBlockPos()),
                Optional.of(Direction.NORTH)));
        host.saveView(view);
        var reopened = (WirelessFacility.View) wireless.getMenuHost(player, locator, null);
        helper.assertTrue(reopened.getView().equals(view), "Lost wireless view");
        var terminal = CoreAE.DUAL.get().createPart();
        helper.assertTrue(terminal.getConfigManager().getSetting(Settings.TERMINAL_SHOW_PATTERN_PROVIDERS) != null,
                "Dual terminal lacks provider settings");
        helper.succeed();
    }
}
