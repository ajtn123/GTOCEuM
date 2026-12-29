// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import java.math.BigInteger;
import java.util.HashMap;
import java.util.List;

import appeng.api.config.Actionable;
import appeng.api.config.PowerMultiplier;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.IManagedGridNode;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.capability.recipe.RecipeCapability;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.api.recipe.content.Content;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.machines.GTAEMachines;
import com.gregtechceu.gtceu.common.data.machines.GTMultiMachines;
import com.gregtechceu.gtceu.common.item.behavior.IntCircuitBehaviour;
import com.gregtechceu.gtceu.common.machine.multiblock.part.FluidHatchPartMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.ItemBusPartMachine;
import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;
import com.gregtechceu.gtceu.integration.ae2.machine.MEPatternBufferPartMachine;
import com.gregtechceu.gtceu.integration.ae2.machine.MEPatternBufferProxyPartMachine;
import dev.gtoceum.core.MachinePortTest;
import dev.gtoceum.core.api.pattern.PlantPatternTest;
import dev.gtoceum.core.common.data.GTOBlocks;
import dev.gtoceum.core.common.data.GTOItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

final class MEHatchesTest {
    private static final BlockPos CELL = new BlockPos(5, 4, 5);
    private static final AEItemKey DIAMOND = AEItemKey.of(Items.DIAMOND);
    private static final AEItemKey EMERALD = AEItemKey.of(Items.EMERALD);
    private static final AEItemKey IRON = AEItemKey.of(Items.IRON_INGOT);
    private static final AEItemKey COPPER = AEItemKey.of(Items.COPPER_INGOT);
    private static final AEItemKey GOLD = AEItemKey.of(Items.GOLD_INGOT);
    private static final AEFluidKey WATER = AEFluidKey.of(Fluids.WATER);
    private static final AEFluidKey LAVA = AEFluidKey.of(Fluids.LAVA);

    private MEHatchesTest() {}

    /** A powered network with a drive for items and fluids below the power cell. */
    private static DiskBay network(GameTestHelper h) {
        h.setBlock(CELL, AEBlocks.CREATIVE_ENERGY_CELL.block());
        return attachDrive(h);
    }

    private static DiskBay attachDrive(GameTestHelper h) {
        h.setBlock(CELL.below(), CoreAE.DISK.get());
        var disk = ((NetworkMachine) entity(h, CELL.below())).disk;
        disk.use(FakePlayerFactory.getMinecraft(h.getLevel()), AEItems.CELL_COMPONENT_256K.stack(64));
        return disk;
    }

    private static Object entity(GameTestHelper h, BlockPos pos) {
        return h.getLevel().getBlockEntity(h.absolutePos(pos));
    }

    /** Places a hatch beside the power cell, facing it. */
    @SuppressWarnings("unchecked")
    private static <T> T hatch(GameTestHelper h, String id, Direction side) {
        h.setBlock(CELL.relative(side), MEHatches.block(id).defaultBlockState()
                .setValue(BlockStateProperties.FACING, side.getOpposite()));
        return (T) entity(h, CELL.relative(side));
    }

    private static long insert(MEStorage storage, AEKey key, long amount) {
        return storage.insert(key, amount, Actionable.MODULATE, IActionSource.empty());
    }

    private static long extract(MEStorage storage, AEKey key, long amount) {
        return storage.extract(key, amount, Actionable.MODULATE, IActionSource.empty());
    }

    private static MEStorage store(IManagedGridNode node) {
        return node.getGrid().getStorageService().getInventory();
    }

    /** Opens each window in its own tick, because a player has one window per tick. */
    private static int windows(GameTestHelper h, int delay, MetaMachine... machines) {
        for (var machine : machines) h.runAfterDelay(delay++, () -> MachinePortTest.openWindow(h, machine));
        return delay;
    }

    private static InteractionResult replace(GameTestHelper h, BlockPos pos, String item) {
        var player = FakePlayerFactory.getMinecraft(h.getLevel());
        var stack = new ItemStack(item(item));
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        var target = h.absolutePos(pos);
        var old = new ItemStack(h.getBlockState(pos).getBlock());
        var result = stack.getItem().useOn(new UseOnContext(h.getLevel(), player, InteractionHand.MAIN_HAND, stack,
                new BlockHitResult(target.getCenter(), Direction.UP, target, false)));
        if (result.consumesAction()) {
            h.assertTrue(player.getInventory().contains(old), "The old block must return");
            player.getInventory().clearContent();
        }
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        return result;
    }

    private static Item item(String id) {
        return BuiltInRegistries.ITEM.getValue(CoreAE.id(id));
    }

    private static ItemStack processing(List<GenericStack> inputs, GenericStack output) {
        return PatternDetailsHelper.encodeProcessingPattern(inputs, List.of(output));
    }

    private static GenericStack stack(AEKey key, long amount) {
        return new GenericStack(key, amount);
    }

    static void storage(GameTestHelper h) {
        var drive = network(h);
        var pos = CELL.north();
        var controller = pos.north();
        h.setBlock(controller, CoreAE.ARRAY.get());
        for (int i = 1; i <= 15; i++) h.setBlock(controller.east(i), CoreAE.STORAGE.get(4).get());
        h.setBlock(controller.west(), GTMachines.ITEM_IMPORT_BUS[GTValues.LV].getBlock());
        var bus = (ItemBusPartMachine) entity(h, controller.west());
        StorageHatch.Big big = hatch(h, "me_big_storage_access_hatch", Direction.NORTH);
        h.runAfterDelay(40, () -> {
            h.assertValueEqual(big.disk.capacity(), 15L << 36, "fifteen tier five cores");
            bus.getInventory().setStackInSlot(0, new ItemStack(GTOItems.INFINITE_CELL_COMPONENT.get(), 64));
            big.disk.refreshArray();
            h.assertValueEqual(big.disk.capacity(), DiskBay.UNLIMITED, "capacity with infinite components");
            for (int i = 0; i < 3; i++) {
                h.assertValueEqual(insert(big, DIAMOND, Long.MAX_VALUE), Long.MAX_VALUE, "unbounded insertion");
            }
            var three = BigInteger.valueOf(Long.MAX_VALUE).multiply(BigInteger.valueOf(3));
            h.assertValueEqual(big.disk.beyondLong().get(DIAMOND), three, "amount beyond 64 bits");
            h.assertTrue(store(big.getMainNode()).getAvailableStacks().get(DIAMOND) == Long.MAX_VALUE,
                    "The network must see the largest long");
            h.assertValueEqual(extract(big, DIAMOND, Long.MAX_VALUE), Long.MAX_VALUE, "extraction");
            h.assertValueEqual(big.disk.stored(DIAMOND), Long.MAX_VALUE, "refill from the excess");
            var ops = h.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
            var contents = new DiskBay.Contents();
            contents.change(WATER, Long.MAX_VALUE);
            contents.change(WATER, Long.MAX_VALUE);
            var saved = DiskBay.Contents.CODEC.encodeStart(ops, contents).getOrThrow();
            var loaded = DiskBay.Contents.CODEC.parse(ops, saved).getOrThrow();
            h.assertValueEqual(loaded.total(WATER), BigInteger.valueOf(Long.MAX_VALUE).multiply(BigInteger.TWO), "saved amount");
            h.assertValueEqual(loaded.bytes, contents.bytes, "saved bytes");

            h.assertValueEqual(insert(drive, EMERALD, 100), 100L, "network stock");
            big.absorbNetwork();
            h.assertTrue(drive.stored(EMERALD) == 0 && big.disk.stored(EMERALD) == 100, "Transfer from network");
            MachinePortTest.openWindow(h, big);

            h.assertTrue(replace(h, pos, "me_io_port_storage_access_hatch_replacer").consumesAction(), "Replace the hatch");
            var port = (StorageHatch.Port) entity(h, pos);
            h.assertTrue(port.disk.stored(EMERALD) == 100
                    && port.disk.beyondLong().get(DIAMOND).equals(three.subtract(BigInteger.valueOf(Long.MAX_VALUE))),
                    "Replacement lost contents");
            h.runAfterDelay(40, () -> {
                extract(port.disk, DIAMOND, Long.MAX_VALUE);
                extract(port.disk, DIAMOND, Long.MAX_VALUE);
                MachinePortTest.openWindow(h, port);
                port.setRunning(true);
                h.assertTrue(insert(port, IRON, 1) == 0 && extract(port, EMERALD, 1) == 1, "Export blocks insertion only");
                h.runAfterDelay(10, () -> {
                    h.assertTrue(!port.isRunning() && port.disk.stored(EMERALD) == 0 && drive.stored(EMERALD) == 99,
                            "Export " + port.disk.stored(EMERALD) + " / " + drive.stored(EMERALD));
                    port.setImporting(true);
                    port.setRate(10);
                    port.setRunning(true);
                    h.runAfterDelay(5, () -> h.assertTrue(port.isRunning() && port.disk.stored(EMERALD) < 99,
                            "The rate must limit each tick"));
                    h.runAfterDelay(30, () -> {
                        h.assertTrue(!port.isRunning() && port.disk.stored(EMERALD) == 99 && drive.stored(EMERALD) == 0,
                                "Import " + port.disk.stored(EMERALD) + " / " + drive.stored(EMERALD));
                        h.assertTrue(replace(h, pos, "me_storage_access_hatch_replacer").consumesAction(), "Restore the hatch");
                        h.assertTrue(((NetworkMachine) entity(h, pos)).disk.stored(EMERALD) == 99, "Plain hatch contents");
                        h.succeed();
                    });
                });
            });
        });
    }

    static void limits(GameTestHelper h) {
        network(h);
        var controller = CELL.north(2);
        h.setBlock(controller, CoreAE.ARRAY.get());
        h.setBlock(controller.above(), CoreAE.STORAGE.getFirst().get());
        StorageHatch.Configurable hatch = hatch(h, "me_configurable_storage_access_hatch", Direction.NORTH);
        hatch.setPriority(10);
        h.runAfterDelay(40, () -> {
            h.assertValueEqual(hatch.disk.capacity(), 1L << 28, "one core");
            hatch.inputs.items.setStackInSlot(0, new ItemStack(Items.DIAMOND));
            hatch.inputs.items.setStackInSlot(1, new ItemStack(Items.EMERALD));
            hatch.inputs.setAmount(0, 50);
            h.assertValueEqual(insert(hatch, DIAMOND, 80), 80L, "limits start off");
            hatch.setLimitInput(true);
            h.assertTrue(insert(hatch, DIAMOND, 1) == 0 && insert(hatch, EMERALD, 1) == 0
                    && insert(hatch, IRON, 500) == 500, "Input limits");
            hatch.outputs.items.setStackInSlot(5, new ItemStack(Items.IRON_INGOT));
            hatch.outputs.setAmount(5, 200);
            hatch.setLimitOutput(true);
            var network = store(hatch.getMainNode());
            h.assertValueEqual(network.getAvailableStacks().get(IRON), 300L, "visible stock");
            h.assertValueEqual(extract(network, IRON, 1000), 300L, "stock above the reserve");
            h.assertValueEqual(extract(network, DIAMOND, 40), 40L, "unlimited extraction");
            h.assertValueEqual(insert(hatch, DIAMOND, 80), 10L, "room below the limit");
            var saved = hatch.inputs.serializeNBT(h.getLevel().registryAccess());
            var copy = new KeyTable(81, () -> {});
            copy.deserializeNBT(h.getLevel().registryAccess(), saved);
            h.assertTrue(copy.amount(DIAMOND, -1) == 50 && copy.contains(EMERALD) && !copy.contains(IRON), "Saved limits");
            MachinePortTest.openWindow(h, hatch);
            h.succeed();
        });
    }

    private static long count(net.neoforged.neoforge.items.IItemHandler inventory, Item item) {
        long total = 0;
        for (int i = 0; i < inventory.getSlots(); i++) {
            var stack = inventory.getStackInSlot(i);
            if (stack.is(item)) total += stack.getCount();
        }
        return total;
    }

    private static long amount(FluidHatchPartMachine hatch, net.minecraft.world.level.material.Fluid fluid) {
        long total = 0;
        for (int i = 0; i < hatch.tank.getTanks(); i++) {
            var stack = hatch.tank.getFluidInTank(i);
            if (stack.is(fluid)) total += stack.getAmount();
        }
        return total;
    }

    static void inputs(GameTestHelper h) {
        var drive = network(h);
        insert(drive, IRON, 1000);
        insert(drive, COPPER, 1000);
        insert(drive, GOLD, 1000);
        insert(drive, WATER, 200_000);
        insert(drive, LAVA, 200_000);
        TagFilterHatches.InputBus bus = hatch(h, "me_tag_filter_input_bus_v2", Direction.NORTH);
        TagFilterHatches.InputHatch hatch = hatch(h, "me_tag_filter_input_hatch_v2", Direction.EAST);
        TagFilterHatches.StockBus stock = hatch(h, "me_tag_filter_stock_bus_v2", Direction.SOUTH);
        TagFilterHatches.StockHatch tanks = hatch(h, "me_tag_filter_stock_hatch_v2", Direction.WEST);
        // Stocking parts choose their contents once they belong to a multiblock.
        var controller = new BlockPos(14, 4, 14);
        h.setBlock(controller, dev.gtoceum.core.common.data.machines.MultiBlockA.INTEGRATED_ASSEMBLER.get().getBlock());
        var machine = (MultiblockControllerMachine) entity(h, controller);
        stock.addedToController(machine, MultiblockControllerMachine.DEFAULT_STRUCTURE);
        tanks.addedToController(machine, MultiblockControllerMachine.DEFAULT_STRUCTURE);
        bus.filter.set("c:ingots/*", "c:ingots/copper");
        bus.filter.setAmount(32);
        hatch.filter.set("c:water", "");
        stock.filter.set("c:ingots/iron | c:ingots/copper", "");
        tanks.filter.set("c:lava", "");
        h.runAfterDelay(100, () -> {
            var items = bus.getInventory();
            h.assertTrue(count(items, Items.IRON_INGOT) == 32 && count(items, Items.GOLD_INGOT) == 32
                    && count(items, Items.COPPER_INGOT) == 0, "Filtered bus " + count(items, Items.IRON_INGOT) + ", "
                            + count(items, Items.COPPER_INGOT));
            h.assertTrue(amount(hatch, Fluids.WATER) == 64_000 && amount(hatch, Fluids.LAVA) == 0,
                    "Filtered hatch " + amount(hatch, Fluids.WATER));
            var stocked = stock.getInventory();
            h.assertTrue(count(stocked, Items.IRON_INGOT) > 0 && count(stocked, Items.COPPER_INGOT) > 0
                    && count(stocked, Items.GOLD_INGOT) == 0, "Filtered stock bus");
            h.assertTrue(amount(tanks, Fluids.LAVA) > 0 && amount(tanks, Fluids.WATER) == 0, "Filtered stock hatch");
            h.assertTrue(drive.stored(IRON) == 968, "Only the input bus takes items out");
            bus.filter.set("c:ingots/copper", "");
            int end = windows(h, 100, bus, hatch, stock, tanks);
            h.runAfterDelay(end, () -> {
                h.assertTrue(count(items, Items.COPPER_INGOT) == 32 && count(items, Items.IRON_INGOT) == 0
                        && drive.stored(IRON) == 1000, "A new filter must return the old stock");
                h.succeed();
            });
        });
    }

    static void requests(GameTestHelper h) {
        var drive = network(h);
        insert(drive, IRON, 1000);
        // One thread of the core CPU, and a pattern provider that pushes iron into a barrel.
        h.setBlock(CELL.west(), CoreAE.CPU.get());
        h.setBlock(CELL.west(2), CoreAE.SUPER.get());
        h.setBlock(CELL.west(2).above(), CoreAE.CORES.getFirst().get());
        h.setBlock(CELL.west(2).south(), GTOBlocks.BOROSILICATE_GLASS.get());
        h.setBlock(CELL.above(), AEBlocks.PATTERN_PROVIDER.block());
        h.setBlock(CELL.above(2), Blocks.BARREL);
        var provider = (PatternProviderBlockEntity) entity(h, CELL.above());
        provider.getLogic().getPatternInv().setItemDirect(0, processing(List.of(stack(IRON, 1)), stack(GOLD, 1)));
        provider.getLogic().getPatternInv().setItemDirect(1, processing(List.of(stack(IRON, 1)), stack(WATER, 1000)));
        RequestHatches.Bus bus = hatch(h, "me_requestable_input_bus_machine_v2", Direction.NORTH);
        RequestHatches.Hatch hatch = hatch(h, "me_requestable_input_hatch_machine_v2", Direction.EAST);
        ((com.gregtechceu.gtceu.integration.ae2.slot.ExportOnlyAEItemList) bus.getInventory()).getInventory()[0]
                .setConfig(stack(GOLD, 16));
        ((com.gregtechceu.gtceu.integration.ae2.slot.ExportOnlyAEFluidList) hatch.tank).getInventory()[0]
                .setConfig(stack(WATER, 4000));
        h.runAfterDelay(180, () -> {
            h.assertTrue(bus.requests.getRequestedJobs().size() == 1 && hatch.requests.getRequestedJobs().size() == 1,
                    "Missing crafting jobs: " + bus.requests.getRequestedJobs().size() + ", "
                            + hatch.requests.getRequestedJobs().size() + ", CPUs "
                            + bus.getMainNode().getGrid().getCraftingService().getCpus().size());
            var network = store(bus.getMainNode());
            h.assertTrue(insert(network, GOLD, 16) == 16 && insert(network, WATER, 4000) == 4000, "Crafted products");
            int end = windows(h, 60, bus, hatch);
            h.runAfterDelay(end, () -> {
                h.assertTrue(count(bus.getInventory(), Items.GOLD_INGOT) == 16 && amount(hatch, Fluids.WATER) == 4000,
                        "The parts must collect the products");
                h.assertTrue(bus.requests.getRequestedJobs().isEmpty(), "The finished job must end");
                h.succeed();
            });
        });
    }

    static void inputBuffer(GameTestHelper h) {
        var drive = network(h);
        insert(drive, IRON, 1000);
        insert(drive, WATER, 100_000);
        insert(drive, COPPER, 50);
        InputBuffer buffer = hatch(h, "me_input_buffer_part_machine_v2", Direction.NORTH);
        var circuit = AEItemKey.of(IntCircuitBehaviour.stack(7));
        buffer.patterns.setStackInSlot(0, processing(List.of(stack(IRON, 4), stack(circuit, 1), stack(WATER, 250)),
                stack(GOLD, 1)));
        buffer.patterns.setStackInSlot(1, processing(List.of(stack(COPPER, 5)), stack(DIAMOND, 1)));
        var slot = buffer.slots[0];
        slot.setMultiplier(8);
        var second = buffer.slots[1];
        second.setEmitter(true);
        h.assertTrue(buffer.getEmitableItems().equals(java.util.Set.of(DIAMOND)), "Advertised product");
        h.runAfterDelay(100, () -> {
            h.assertTrue(count(slot.items, Items.IRON_INGOT) == 32 && slot.circuit() == 7
                    && slot.fluids.getInventory()[0].getStock().amount() == 2000 && drive.stored(IRON) == 968,
                    "Stock for eight crafts " + count(slot.items, Items.IRON_INGOT));
            h.assertTrue(second.state() == InputBuffer.STOPPED && drive.stored(COPPER) == 50,
                    "An unrequested product must not restock");
            second.setEmitter(false);
            slot.setThreshold(10);
            insert(drive, GOLD, 10);
            var handlers = buffer.getRecipeHandlers();
            h.assertTrue(handlers.size() == InputBuffer.PATTERNS && handlers.getFirst().isDistinct(), "Separate inputs");

            var saved = slot.serializeNBT(h.getLevel().registryAccess());
            var other = buffer.slots[8];
            other.deserializeNBT(h.getLevel().registryAccess(), saved);
            h.assertTrue(other.multiplier == 8 && other.threshold == 10 && other.circuit() == 7
                    && count(other.items, Items.IRON_INGOT) == 32, "Saved slot");
            // The copied stock is not from the network. Remove it and what it asks for.
            for (var copied : List.of(other.items.getInventory()[0], other.fluids.getInventory()[0])) {
                copied.setConfig(null);
                copied.setStock(null);
            }
            int end = windows(h, 90, buffer);
            h.runAfterDelay(end, () -> {
                h.assertTrue(slot.state() == InputBuffer.STOPPED && drive.stored(IRON) == 1000
                        && drive.stored(WATER) == 100_000, "Enough product must stop the slot and return its stock "
                                + drive.stored(IRON) + ", " + drive.stored(WATER) + ", state " + slot.state());
                h.assertTrue(count(second.items, Items.COPPER_INGOT) == 5, "A second pattern must stock on its own");
                extract(drive, GOLD, 1);
                buffer.syncNow();
                h.assertTrue(slot.state() == InputBuffer.RESTOCKING && count(slot.items, Items.IRON_INGOT) == 32, "Restart");
                buffer.patterns.setStackInSlot(0, ItemStack.EMPTY);
                buffer.syncNow();
                h.assertTrue(slot.state() == InputBuffer.EMPTY && drive.stored(IRON) == 1000, "Removed pattern");
                h.destroyBlock(CELL.north());
                h.assertValueEqual(drive.stored(COPPER), 50L, "stock returned on removal");
                h.succeed();
            });
        });
    }

    static void outputs(GameTestHelper h) {
        var drive = network(h);
        ExportBuffer buffer = hatch(h, "me_export_buffer_v2", Direction.NORTH);
        MufflerHatch muffler = hatch(h, "me_muffler_hatch_v2", Direction.EAST);
        buffer.buffer.storage.put(IRON, 300);
        buffer.buffer.storage.put(WATER, 5000);
        buffer.buffer.onChanged();
        h.assertValueEqual(muffler.getRecoveryChance(), 60, "LuV chance");
        muffler.muffler.setStackInSlot(0, GTMachines.MUFFLER_HATCH[GTValues.UV].asStack());
        h.assertTrue(muffler.getTier() == GTValues.UV && muffler.getRecoveryChance() == 80, "UV chance");
        muffler.cores.setStackInSlot(0, new ItemStack(GTOItems.INTEGRATED_CONTROL_CORE_UHV.get(), 16));
        h.assertValueEqual(muffler.getRecoveryChance(), 80, "cores of another tier");
        muffler.cores.setStackInSlot(0, new ItemStack(GTOItems.INTEGRATED_CONTROL_CORE_UV.get(), 16));
        h.assertValueEqual(muffler.getRecoveryChance(), 640, "sixteen matching cores");
        muffler.recoverItemsTable(new ItemStack(Items.GOLD_INGOT, 2));
        h.assertTrue(muffler.isFrontFaceFree(), "A cable must not block the muffler");
        h.runAfterDelay(100, () -> {
            h.assertTrue(buffer.buffer.isEmpty() && drive.stored(IRON) == 300 && drive.stored(WATER) == 5000, "Export");
            long gold = drive.stored(GOLD);
            h.assertTrue(muffler.buffer.isEmpty() && (gold == 12 || gold == 14), "Recovered " + gold);
            h.runAfterDelay(windows(h, 1, buffer, muffler), h::succeed);
        });
    }

    static void patterns(GameTestHelper h) {
        var drive = network(h);
        var pos = CELL.north();
        h.setBlock(pos, GTAEMachines.ME_PATTERN_BUFFER.getBlock().defaultBlockState()
                .setValue(BlockStateProperties.FACING, Direction.SOUTH));
        var old = (MEPatternBufferPartMachine) entity(h, pos);
        h.setBlock(pos.above(), GTAEMachines.ME_PATTERN_BUFFER_PROXY.getBlock());
        var proxy = (MEPatternBufferProxyPartMachine) entity(h, pos.above());
        proxy.setBuffer(h.absolutePos(pos));
        old.getTerminalPatternInventory().setItemDirect(26, processing(List.of(stack(IRON, 1)), stack(GOLD, 1)));
        old.getShareInventory().storage.setStackInSlot(3, new ItemStack(Items.STICK, 5));
        old.getCircuitSlot().setCurrentCircuit(9);
        old.setCustomName("Smelter");
        h.assertTrue(replace(h, pos, "ex_pattern_buffer_upgrader").consumesAction(), "First upgrade");
        h.runAfterDelay(40, () -> {
            var extended = (MEPatternBufferPartMachine) entity(h, pos);
            h.assertTrue(extended instanceof ExtendedPatternBuffer && extended.getPatternInventory().getSlots() == 108
                    && extended.getAvailablePatterns().size() == 1 && extended.getCustomName().equals("Smelter")
                    && extended.getCircuitSlot().getCurrentCircuit() == 9
                    && extended.getShareInventory().storage.getStackInSlot(3).getCount() == 5
                    && proxy.getBuffer() == extended, "Upgraded buffer contents");
            h.assertTrue(replace(h, pos, "ex_pattern_buffer_upgrader") == InteractionResult.PASS, "No downgrade or repeat");
            extended.getTerminalPatternInventory().setItemDirect(107, processing(List.of(stack(IRON, 1)), stack(DIAMOND, 1)));
            h.runAfterDelay(10, () -> {
                h.assertTrue(extended.getMainNode().getGrid().getCraftingService().isCraftable(DIAMOND),
                        "The last slot must reach the network");
                MachinePortTest.openWindow(h, extended);
                h.assertTrue(replace(h, pos, "ex_pattern_buffer_ultra_upgrader").consumesAction(), "Second upgrade");
                var ultra = (MEPatternBufferPartMachine) entity(h, pos);
                h.assertTrue(ultra.getPatternInventory().getSlots() == 324 && ultra.getAvailablePatterns().size() == 2,
                        "Ultra buffer patterns " + ultra.getAvailablePatterns().size());
                h.runAfterDelay(1, () -> {
                    MachinePortTest.openWindow(h, ultra);
                    h.succeed();
                });
            });
        });
    }

    /** An accepted processing request belongs to its encoded pattern until payment or refund. */
    static void patternRecovery(GameTestHelper h) {
        // Start with power but no storage. The first refund must fail without destroying either input.
        h.setBlock(CELL, AEBlocks.CREATIVE_ENERGY_CELL.block());
        var pos = CELL.north();
        h.setBlock(pos, GTAEMachines.ME_PATTERN_BUFFER.getBlock().defaultBlockState()
                .setValue(BlockStateProperties.FACING, Direction.SOUTH));
        var controller = new BlockPos(14, 4, 14);
        h.setBlock(controller, dev.gtoceum.core.common.data.machines.MultiBlockA.INTEGRATED_ASSEMBLER.get().getBlock());
        var machine = (MultiblockControllerMachine) entity(h, controller);
        var buffer = (MEPatternBufferPartMachine) entity(h, pos);
        buffer.addedToController(machine, MultiblockControllerMachine.DEFAULT_STRUCTURE);
        h.setBlock(controller.west(), GTMultiMachines.LARGE_CHEMICAL_REACTOR.getBlock());
        var reactor = (MultiblockControllerMachine) entity(h, controller.west());
        var wildcardBlock = BuiltInRegistries.BLOCK.getOptional(CoreAE.id("me_wildcard_pattern_buffer_v2")).orElseThrow();
        h.setBlock(CELL.south(), wildcardBlock.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.NORTH));
        var wildcard = (MEPatternBufferPartMachine) entity(h, CELL.south());
        h.setBlock(pos.above(), GTAEMachines.ME_PATTERN_BUFFER_PROXY.getBlock());
        var proxy = (MEPatternBufferProxyPartMachine) entity(h, pos.above());
        proxy.setBuffer(buffer.getBlockPos());
        // Controllers keep the original handler list for the entire time the proxy remains formed.
        var proxyHandler = proxy.getRecipeHandlers().getFirst();
        var recipe = GTRecipeBuilder.ofRaw().inputItems(IRON.toStack(4)).inputFluids(WATER.toStack(250))
                .outputItems(GOLD.toStack(1)).duration(1).build();
        var needs = new HashMap<RecipeCapability<?>, List<Object>>();
        recipe.inputs.forEach((cap, rows) -> needs.put(cap, rows.stream().map(Content::content).toList()));
        var encoded = processing(List.of(stack(IRON, 4), stack(WATER, 250)), stack(GOLD, 1));
        buffer.getTerminalPatternInventory().setItemDirect(26, encoded.copy());
        h.runAfterDelay(40, () -> {
            hideWildcardOrder(h, wildcard, reactor);
            var hidden = reloadBuffer(h, wildcard);
            h.assertTrue(pushIronAndWater(buffer) && takeIronAndWater(buffer, true), "Queue one mixed processing order");
            h.assertTrue(proxyHandler.orderedRuns(recipe) == 1, "A live proxy sees its buffer's order");
            var loaded = reloadBuffer(h, buffer);
            h.assertTrue(!takeIronAndWater(buffer, false) && !buffer.getProxies().contains(proxy),
                    "A removed buffer must lose its proxies and cannot spend the saved order");
            h.runAfterDelay(40, () -> {
                loaded.addedToController(machine, MultiblockControllerMachine.DEFAULT_STRUCTURE);
                h.assertTrue(proxy.getBuffer() == loaded && loaded.getProxies().contains(proxy) &&
                                takeIronAndWater(loaded, true) && pushIronAndWater(loaded) && proxyHandler.orderedRuns(recipe) == 2,
                        "A restored request must retain its pattern and accept a second matching order");
                h.assertTrue(proxyHandler.handleOrderedInput(recipe, needs, false).isEmpty() && proxyHandler.orderedRuns(recipe) == 1 &&
                                loaded.mergeInternalSlots().fluids().getLong(WATER.toStack(1)) == 250,
                        "The original proxy handler must charge the restored buffer exactly once");
                proxy.setBuffer(null);
                h.assertTrue(proxy.getBufferPos() == null && loaded.getProxies().isEmpty() &&
                                proxyHandler.orderedRuns(recipe) == 0 && !proxyHandler.handleOrderedInput(recipe, needs, false).isEmpty() &&
                                takeIronAndWater(loaded, true),
                        "Unlinking a proxy must leave the remaining order in its buffer");
                var terminal = loaded.getTerminalPatternInventory();
                terminal.setItemDirect(26, ItemStack.EMPTY);
                terminal.setItemDirect(26, encoded.copy());
                h.assertTrue(loaded.canRefund() && !pushIronAndWater(loaded) && !takeIronAndWater(loaded, false),
                        "Reinstalling the pattern cannot spend or enlarge an unsuccessful refund");
                var held = reloadBuffer(h, loaded);
                var drive = attachDrive(h);
                h.runAfterDelay(40, () -> {
                    held.addedToController(machine, MultiblockControllerMachine.DEFAULT_STRUCTURE);
                    h.assertTrue(held.canRefund() && !takeIronAndWater(held, true) &&
                            held.getRecipeHandlers().getFirst().getHandlersFlat().stream()
                                    .flatMap(handler -> handler.getContents().stream())
                                    .noneMatch(value -> value instanceof ItemStack item && item.is(Items.IRON_INGOT)
                                            || value instanceof net.neoforged.neoforge.fluids.FluidStack fluid &&
                                                    fluid.is(Fluids.WATER)),
                            "Refund-only ingredients must stay out of recipe searches after a second save");
                    held.refundAll();
                    held.refundAll();
                    h.assertTrue(!held.canRefund() && drive.stored(IRON) == 4 && drive.stored(WATER) == 250,
                            "Return only the unpaid request, exactly once");
                    h.assertTrue(pushIronAndWater(held) && takeIronAndWater(held, false) && !held.canRefund(),
                            "A fully refunded slot accepts a new request");
                    refundWildcardOrder(h, hidden, drive, 1);
                    hideWildcardOrder(h, hidden, reactor);
                    refundWildcardOrder(h, hidden, drive, 2);
                    PlantPatternTest.check(h);
                });
            });
        });
    }

    private static void hideWildcardOrder(GameTestHelper h, MEPatternBufferPartMachine buffer,
            MultiblockControllerMachine reactor) {
        buffer.addedToController(reactor, MultiblockControllerMachine.DEFAULT_STRUCTURE);
        var oxygen = AEFluidKey.of(GTMaterials.Oxygen.getFluid());
        var ethylene = AEFluidKey.of(GTMaterials.Ethylene.getFluid());
        var feed = List.of(stack(oxygen, 1000), stack(ethylene, 144));
        var template = processing(feed, stack(AEItemKey.of(CoreAE.WILDCARD.get()), 1));
        var terminal = buffer.getTerminalPatternInventory();
        terminal.setItemDirect(1, template.copy());
        terminal.setItemDirect(2, template.copy());
        var resin = stack(AEFluidKey.of(GTMaterials.Polyethylene.getFluid()), 144);
        var order = buffer.getAvailablePatterns().stream().filter(p -> p.getOutputs().contains(resin)).findFirst().orElseThrow();
        var gas = new KeyCounter();
        gas.add(oxygen, 1000);
        var monomer = new KeyCounter();
        monomer.add(ethylene, 144);
        h.assertTrue(buffer.pushPattern(order, new KeyCounter[]{gas, monomer}), "Queue an expanded polymer order");
        var recipe = GTRecipeBuilder.ofRaw().inputFluids(oxygen.toStack(1000)).inputFluids(ethylene.toStack(144))
                .outputFluids(GTMaterials.Polyethylene.getFluid(144)).duration(1).build();
        var handler = buffer.getRecipeHandlers().getFirst();
        // A second source of the same order sorts first. Its addition or removal cannot change ownership.
        terminal.setItemDirect(0, order.getDefinition().toStack());
        h.assertTrue(buffer.getAvailablePatterns().stream().filter(order::equals).count() == 1 &&
                        handler.orderedRuns(recipe) == 1,
                "A direct pattern must not shadow an earlier wildcard request");
        terminal.setItemDirect(0, ItemStack.EMPTY);
        h.assertTrue(handler.orderedRuns(recipe) == 1, "Removing the direct pattern must leave the wildcard order queued");
        buffer.removedFromController(reactor);
        h.assertTrue(buffer.getAvailablePatterns().isEmpty() && handler.orderedRuns(recipe) == 0 && buffer.canRefund(),
                "An unavailable wildcard expansion must hold its ingredients without supplying a recipe");
    }

    private static void refundWildcardOrder(GameTestHelper h, MEPatternBufferPartMachine buffer, DiskBay drive, int orders) {
        var terminal = buffer.getTerminalPatternInventory();
        h.assertTrue(buffer.getAvailablePatterns().isEmpty() && buffer.canRefund(), "The hidden order must remain refundable");
        terminal.setItemDirect(1, ItemStack.EMPTY);
        h.assertTrue(buffer.canRefund(), "One installed copy of a template must retain the order");
        terminal.setItemDirect(2, ItemStack.EMPTY);
        h.assertTrue(!buffer.canRefund(), "Removing the last template must refund the hidden order");
        buffer.refundAll();
        h.assertTrue(drive.stored(AEFluidKey.of(GTMaterials.Oxygen.getFluid())) == 1000L * orders &&
                        drive.stored(AEFluidKey.of(GTMaterials.Ethylene.getFluid())) == 144L * orders,
                "Return the two feed fluids exactly once per cancelled wildcard order");
    }

    private static MEPatternBufferPartMachine reloadBuffer(GameTestHelper h, MEPatternBufferPartMachine old) {
        var level = h.getLevel();
        var pos = old.getBlockPos();
        var saved = old.saveWithFullMetadata(level.registryAccess());
        var state = old.getBlockState();
        level.removeBlockEntity(pos);
        var loaded = (MEPatternBufferPartMachine) BlockEntity.loadStatic(pos, state, saved, level.registryAccess());
        h.assertTrue(loaded != null && loaded != old, "Restore a fresh pattern buffer from saved data");
        level.setBlockEntity(loaded);
        return loaded;
    }

    private static boolean pushIronAndWater(MEPatternBufferPartMachine buffer) {
        var items = new KeyCounter();
        items.add(IRON, 4);
        var fluids = new KeyCounter();
        fluids.add(WATER, 250);
        return buffer.pushPattern(buffer.getAvailablePatterns().getFirst(), new KeyCounter[]{items, fluids});
    }

    private static boolean takeIronAndWater(MEPatternBufferPartMachine buffer, boolean simulate) {
        var recipe = GTRecipeBuilder.ofRaw().inputItems(IRON.toStack(4)).inputFluids(WATER.toStack(250))
                .duration(1).build();
        var needs = new HashMap<RecipeCapability<?>, List<Object>>();
        recipe.inputs.forEach((cap, rows) -> needs.put(cap, rows.stream().map(Content::content).toList()));
        return buffer.getRecipeHandlers().getFirst().handleRecipe(IO.IN, recipe, needs, simulate).isEmpty();
    }

    static void voidBox(GameTestHelper h) {
        network(h);
        VoidBox box = hatch(h, "me_void_box", Direction.NORTH);
        h.runAfterDelay(40, () -> {
            var network = store(box.getMainNode());
            h.assertTrue(insert(box, IRON, 10) == 10, "An unmarked box takes everything");
            box.marks.items.setStackInSlot(40, new ItemStack(Items.IRON_INGOT));
            box.marks.fluids[3].setFluid(new net.neoforged.neoforge.fluids.FluidStack(Fluids.WATER, 1000));
            h.assertTrue(insert(box, DIAMOND, 1) == 0 && insert(box, WATER, 1000) == 1000, "Marked resources only");
            h.assertTrue(network.getAvailableStacks().get(IRON) == 0, "Destroyed items must not appear");
            box.setMode(VoidBox.MATTER_BALLS);
            int ball = appeng.api.config.CondenserOutput.MATTER_BALLS.requiredPower;
            insert(box, IRON, 3L * ball);
            var balls = AEItemKey.of(AEItems.MATTER_BALL);
            h.assertTrue(network.getAvailableStacks().get(balls) == 3 && extract(network, balls, 2) == 2, "Matter balls");
            box.setMode(VoidBox.SINGULARITIES);
            insert(box, IRON, appeng.api.config.CondenserOutput.SINGULARITY.requiredPower);
            h.assertValueEqual(network.getAvailableStacks().get(AEItemKey.of(AEItems.SINGULARITY)), 1L, "singularity");
            MachinePortTest.openWindow(h, box);
            h.succeed();
        });
    }

    /** Kept apart, because its classes need ExtendedAE. */
    static final class Provider {
        static void check(GameTestHelper h) {
            network(h);
            InfiniteProvider provider = hatch(h, "infinite_resource_provider", Direction.NORTH);
            provider.cells.setStackInSlot(4, new ItemStack(item("infinity_white_concrete_cell")));
            var concrete = AEItemKey.of(Items.WHITE_CONCRETE);
            h.runAfterDelay(40, () -> {
                var network = store(provider.getMainNode());
                h.assertTrue(network.isInfinite(concrete) && extract(network, concrete, 1L << 40) == 1L << 40
                        && insert(provider, concrete, 1L << 40) == 1L << 40 && insert(provider, IRON, 1) == 0, "Supply");
                provider.setEnabled(4, false);
                h.assertTrue(extract(network, concrete, 1) == 0, "A disabled slot must not supply");
                MachinePortTest.openWindow(h, provider);
                h.succeed();
            });
        }
    }

    static void energy(GameTestHelper h) {
        var definition = (MultiblockMachineDefinition) GTRegistries.MACHINES.getValue(CoreAE.id("me_energy_substation"));
        var tower = MachinePortTest.form(h, definition, new BlockPos(6, 3, 3));
        h.assertTrue(tower.isFormed(), "Substation " + tower.getDefaultPatternState().getErrors());
        var extended = MachinePortTest.formExtended(h, definition, new BlockPos(24, 6, 3));
        h.assertTrue(extended.isFormed(), "Extended substation " + extended.getDefaultPatternState().getErrors());
        var hatch = part(tower);
        var larger = part(extended);
        for (var multiblock : List.of(tower, extended)) {
            var energy = ((com.gregtechceu.gtceu.api.machine.multiblock.WorkableElectricMultiblockMachine) multiblock)
                    .getEnergyContainer();
            energy.changeEnergy(100_000);
        }
        hatch.refresh();
        larger.refresh();
        double stored = hatch.getAECurrentPower();
        h.assertTrue(stored > 0, "Stored power");
        h.assertTrue(larger.ratio() == 2 * hatch.ratio(), "The module must raise the ratio");
        // Expose the hatch to a network that has no other power.
        var face = java.util.Arrays.stream(Direction.values()).filter(side -> h.getLevel()
                .isEmptyBlock(hatch.getBlockPos().relative(side))).findFirst().orElseThrow();
        hatch.setFrontFacing(face);
        h.getLevel().setBlockAndUpdate(hatch.getBlockPos().relative(face), CoreAE.DISK.get().defaultBlockState());
        var container = ((com.gregtechceu.gtceu.api.machine.multiblock.WorkableElectricMultiblockMachine) tower)
                .getEnergyContainer();
        // The drive draws more than the small hatch holds, so keep it charged like a cable would.
        for (int i = 1; i <= 60; i++) h.runAfterDelay(i, () -> container.changeEnergy(container.getEnergyCapacity()));
        h.runAfterDelay(61, () -> {
            var service = hatch.getMainNode().getGrid().getEnergyService();
            h.assertTrue(service.isNetworkPowered(), "The substation must power the network, " + hatch.getAECurrentPower()
                    + " AE, idle " + service.getIdlePowerUsage());
            h.assertTrue(service.getMaxStoredPower() >= hatch.getAEMaxPower(), "Capacity " + service.getMaxStoredPower());
            long before = container.getEnergyStored();
            h.assertTrue(before < container.getEnergyCapacity(), "The network's idle use must drain EU");
            double taken = hatch.extractAEPower(100, Actionable.MODULATE, PowerMultiplier.ONE);
            h.assertTrue(taken == 100 && container.getEnergyStored() < before, "Extraction must remove EU");
            hatch.setWorking(false);
            h.assertTrue(hatch.getAECurrentPower() == 0, "A switched off hatch must supply nothing");
            MachinePortTest.openWindow(h, hatch);
            h.succeed();
        });
    }

    private static EnergyAccessHatch part(MultiblockControllerMachine machine) {
        return machine.getParts().stream().filter(EnergyAccessHatch.class::isInstance)
                .map(EnergyAccessHatch.class::cast).findFirst().orElseThrow();
    }
}
