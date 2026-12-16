// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import java.util.Arrays;

import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.implementations.blockentities.ICraftingMachine;
import appeng.api.inventories.InternalInventory;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.KeyCounter;
import appeng.crafting.RecipeAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public final class AssemblerTest {
    private static final BlockPos SAVED = new BlockPos(568, 263, 568);

    public static void load(net.minecraft.server.level.ServerLevel level) {
        for (int x = 34; x <= 36; x++) for (int z = 34; z <= 36; z++) {
            level.setChunkForced(x, z, true);
            level.getChunk(x, z);
        }
    }

    public static void place(net.minecraft.server.level.ServerLevel level) {
        var definition = dev.gtoceum.core.common.data.machines.MultiBlockG.SUPER_MOLECULAR_ASSEMBLER.get();
        level.setBlockAndUpdate(SAVED, definition.getBlock().defaultBlockState());
        var machine = dev.gtoceum.core.MachinePortTest.formPlaced(level, definition, SAVED, false);
        if (!machine.isFormed()) throw new IllegalStateException("Restart assembler structure");
        install(level, part(machine));
    }

    static CraftPatternHatch part(com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine machine) {
        return machine.getParts().stream().filter(CraftPatternHatch.class::isInstance)
                .map(CraftPatternHatch.class::cast).findFirst().orElseThrow();
    }

    public static void restart(net.minecraft.server.level.ServerLevel level, boolean restored) {
        var machine = (dev.gtoceum.core.common.machine.multiblock.electric.SuperMolecularAssemblerMachine)
                com.gregtechceu.gtceu.api.machine.MetaMachine.getMachine(level, SAVED);
        if (machine == null || !machine.isFormed()) throw new IllegalStateException("Missing saved assembler");
        var hatch = part(machine);
        if (!hatch.getMainNode().isActive() || hatch.getAvailablePatterns().size() != 1)
            throw new IllegalStateException("Missing powered pattern");
        if (restored) {
            if (!hatch.isBusy()) throw new IllegalStateException("Lost pending result on restart");
            connectDrive(level, hatch);
        } else {
            var stock = new KeyCounter();
            stock.add(AEItemKey.of(Items.OAK_PLANKS), 4);
            var energy = machine.getEnergyContainer();
            energy.changeEnergy(100);
            long before = energy.getEnergyStored();
            if (!hatch.pushPattern(hatch.getAvailablePatterns().getFirst(), new KeyCounter[]{stock}) ||
                    !stock.isEmpty() || !hatch.isBusy() || energy.getEnergyStored() != before - 1)
                throw new IllegalStateException("Expected one paid craft pending at shutdown");
        }
    }

    public static void verifyDelivery(net.minecraft.server.level.ServerLevel level) {
        var hatch = part((com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine)
                com.gregtechceu.gtceu.api.machine.MetaMachine.getMachine(level, SAVED));
        if (hatch.isBusy() || hatch.getMainNode().getGrid().getStorageService().getInventory().getAvailableStacks()
                .get(AEItemKey.of(Items.CRAFTING_TABLE)) != 1)
            throw new IllegalStateException("Expected exactly one craft after restart and storage reconnect");
    }

    static void connectDrive(net.minecraft.server.level.ServerLevel level, CraftPatternHatch hatch) {
        var pos = hatch.getBlockPos().relative(hatch.getFrontFacing(), 2);
        level.setBlockAndUpdate(pos, appeng.core.definitions.AEBlocks.DRIVE.block().defaultBlockState());
        var drive = (appeng.blockentity.storage.DriveBlockEntity) level.getBlockEntity(pos);
        drive.getInternalInventory().setItemDirect(0, appeng.core.definitions.AEItems.ITEM_CELL_1K.stack());
    }

    public static void hatch(GameTestHelper helper) {
        var level = helper.getLevel();
        var machine = (dev.gtoceum.core.common.machine.multiblock.electric.SuperMolecularAssemblerMachine)
                dev.gtoceum.core.MachinePortTest.form(helper,
                        dev.gtoceum.core.common.data.machines.MultiBlockG.SUPER_MOLECULAR_ASSEMBLER.get(),
                        new BlockPos(32, 12, 28));
        helper.assertTrue(machine.isFormed(), "Assembler structure " + machine.getDefaultPatternState().getErrors());
        var hatch = part(machine);
        install(level, hatch);
        helper.runAfterDelay(30, () -> checkSubmission(helper, machine, hatch));
    }

    static void install(net.minecraft.server.level.ServerLevel level, CraftPatternHatch hatch) {
        var facing = Arrays.stream(net.minecraft.core.Direction.values())
                .filter(d -> d.getAxis().isHorizontal() && level.isEmptyBlock(hatch.getBlockPos().relative(d))
                        && level.isEmptyBlock(hatch.getBlockPos().relative(d, 2))).findFirst().orElseThrow();
        hatch.setFrontFacing(facing);
        var power = hatch.getBlockPos().relative(facing);
        level.setBlockAndUpdate(power, appeng.core.definitions.AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
        var slots = new ItemStack[9];
        Arrays.fill(slots, ItemStack.EMPTY);
        for (int slot : new int[]{0, 1, 3, 4}) slots[slot] = new ItemStack(Items.OAK_PLANKS);
        var input = CraftingInput.of(3, 3, Arrays.asList(slots));
        var recipe = RecipeAccess.getRecipeFor(level, RecipeType.CRAFTING, input);
        var pattern = PatternDetailsHelper.encodeCraftingPattern(recipe, slots, recipe.value().assemble(input), false, false);
        hatch.getTerminalPatternInventory().setItemDirect(0, pattern);
    }

    private static void checkSubmission(GameTestHelper helper,
            dev.gtoceum.core.common.machine.multiblock.electric.SuperMolecularAssemblerMachine machine,
            CraftPatternHatch hatch) {
            helper.assertTrue(hatch.getMainNode().isActive() && hatch.getAvailablePatterns().size() == 1,
                    "Powered craft hatch exposes its installed pattern");
            var plan = hatch.getAvailablePatterns().getFirst();
            var oak = AEItemKey.of(Items.OAK_PLANKS);
            var stock = new KeyCounter();
            stock.add(oak, 4);
            var inputs = new KeyCounter[]{stock};
            helper.assertTrue(!hatch.pushPattern(plan, inputs) && stock.get(oak) == 4, "No free unpowered craft");
            var energy = machine.getEnergyContainer();
            energy.changeEnergy(100);
            long before = energy.getEnergyStored();
            helper.assertTrue(hatch.pushPattern(plan, inputs) && stock.isEmpty() && hatch.isBusy()
                    && energy.getEnergyStored() == before - 1, "One paid craft waits for storage");
            stock.add(oak, 4);
            helper.assertTrue(!hatch.pushPattern(plan, inputs) && stock.get(oak) == 4, "Busy hatch refuses a second craft");
            connectDrive(helper.getLevel(), hatch);
            helper.runAfterDelay(45, () -> {
                helper.assertTrue(!hatch.isBusy(), "Pending craft drains after storage reconnects");
                var stored = hatch.getMainNode().getGrid().getStorageService().getInventory().getAvailableStacks();
                helper.assertTrue(stored.get(AEItemKey.of(Items.CRAFTING_TABLE)) == 1, "Exactly one result");
                CraftingLoadTest.start(helper, hatch, energy);
            });
    }

    public static void factory(GameTestHelper helper) {
        var level = helper.getLevel();
        var machine = (dev.gtoceum.core.common.machine.multiblock.electric.MolecularAssemblyFactoryMachine)
                dev.gtoceum.core.MachinePortTest.form(helper,
                        dev.gtoceum.core.common.data.machines.MultiBlockG.MOLECULAR_ASSEMBLY_FACTORY.get(),
                        new BlockPos(30, 12, 30));
        helper.assertTrue(machine.isFormed() && machine.getThreads() >= 1,
                "Factory formation " + machine.getDefaultPatternState().getErrors());
        var regular = (FactoryPatternHatch) machine.getParts().stream()
                .filter(p -> p.getDefinition() == CraftPatternHatch.FACTORY.get()).findFirst().orElseThrow();
        var pull = (FactoryPatternHatch) machine.getParts().stream()
                .filter(p -> p.getDefinition() == CraftPatternHatch.PULL.get()).findFirst().orElseThrow();
        install(level, regular);
        install(level, pull);
        connectDrive(level, pull);
        var oak = AEItemKey.of(Items.OAK_PLANKS);
        var table = AEItemKey.of(Items.CRAFTING_TABLE);
        helper.runAfterDelay(30, () -> {
            helper.assertTrue(regular.getTerminalPatternInventory().size() == 18 && pull.getAvailablePatterns().isEmpty()
                    && regular.getAvailablePatterns().size() == 1, "Only regular slots accept AE jobs");
            var power = machine.getEnergyContainer();
            power.changeEnergy(500);
            long before = power.getEnergyStored();
            var pattern = regular.getAvailablePatterns().getFirst();
            var input = new KeyCounter();
            for (int i = 0; i < 18; i++) {
                input.add(oak, 4);
                helper.assertTrue(regular.pushPattern(pattern, new KeyCounter[]{input}) && input.isEmpty(), "Queue paid output " + i);
            }
            input.add(oak, 4);
            helper.assertTrue(regular.isBusy() && !regular.pushPattern(pattern, new KeyCounter[]{input}) && input.get(oak) == 4
                    && power.getEnergyStored() == before - 18, "No consumption or charge beyond 18 queued slots");
            connectDrive(level, regular);
        });
        helper.runAfterDelay(85, () -> {
            var stored = regular.getMainNode().getGrid().getStorageService().getInventory().getAvailableStacks();
            helper.assertTrue(stored.get(table) == 18 && regular.space() == 18, "All 18 paid results delivered exactly once");
            var inventory = pull.getMainNode().getGrid().getStorageService().getInventory();
            helper.assertTrue(inventory.insert(oak, 12, appeng.api.config.Actionable.MODULATE,
                    appeng.api.networking.security.IActionSource.empty()) == 12, "Supply pull pattern");
            pull.setThreshold(0, (int) inventory.getAvailableStacks().get(table) + 2);
        });
        helper.runAfterDelay(220, () -> {
            var items = pull.getMainNode().getGrid().getStorageService().getInventory().getAvailableStacks();
            boolean shared = regular.getMainNode().getGrid() == pull.getMainNode().getGrid();
            helper.assertTrue(items.get(table) == (shared ? 20 : 2) && items.get(oak) == 4,
                    "Pull hatch stops at target stock. Tables " + items.get(table) + ", planks " + items.get(oak));
            helper.succeed();
        });
    }

    public static void connector(GameTestHelper helper) {
        var owner = java.util.UUID.randomUUID();
        var other = java.util.UUID.randomUUID();
        var tool = new ItemStack(CoreAE.CONFIGURATOR.get());
        var a = connectorAt(helper, owner, 7);
        var b = connectorAt(helper, other, 14);
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(a.getMainNode().getGrid() != b.getMainNode().getGrid(), "Unpaired grids must stay separate");
            helper.assertTrue(!a.configure(other, tool, true) && a.configure(owner, tool, true)
                    && !b.configure(other, tool, false), "Only a member of both teams can pair");
            b.setOwnerUUID(owner);
            helper.assertTrue(a.getMainNode().getGrid() != b.getMainNode().getGrid() && b.configure(owner, tool, false)
                    && a.getMainNode().getGrid() == b.getMainNode().getGrid(), "Only explicit pairing creates an AE cable");
            b.setOwnerUUID(other);
        });
        helper.runAfterDelay(25, () -> {
            helper.assertTrue(a.getMainNode().getGrid() != b.getMainNode().getGrid(), "A change of ownership must revoke membership");
            b.setOwnerUUID(owner);
        });
        helper.runAfterDelay(50, () -> {
            helper.assertTrue(a.getMainNode().getGrid() == b.getMainNode().getGrid(), "An authorized saved pair reconnects");
            helper.assertTrue(a.configure(owner, ItemStack.EMPTY, false) && !b.configure(owner, tool, false)
                    && a.getMainNode().getGrid() != b.getMainNode().getGrid(), "Clearing the anchor retires its old address");
            helper.succeed();
        });
    }

    private static MeWirelessConnectMachine connectorAt(GameTestHelper helper, java.util.UUID owner, int x) {
        var pos = new BlockPos(x, 6, 8);
        helper.setBlock(pos, dev.gtoceum.core.common.data.GTOMachines.ME_WIRELESS_CONNECTION_MACHINE.get().getBlock());
        helper.setBlock(pos.above(), appeng.core.definitions.AEBlocks.CREATIVE_ENERGY_CELL.block());
        var machine = (MeWirelessConnectMachine) com.gregtechceu.gtceu.api.machine.MetaMachine
                .getMachine(helper.getLevel(), helper.absolutePos(pos));
        machine.setOwnerUUID(owner);
        return machine;
    }

    static void check(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = new BlockPos(2, 2, 2);
        helper.setBlock(pos, BuiltInRegistries.BLOCK.getOptional(Identifier.parse("extendedae:ex_molecular_assembler"))
                .orElseThrow());
        var machine = (ICraftingMachine) level.getBlockEntity(helper.absolutePos(pos));
        var slots = new ItemStack[9];
        Arrays.fill(slots, ItemStack.EMPTY);
        for (int slot : new int[]{0, 1, 3, 4}) slots[slot] = new ItemStack(Items.OAK_PLANKS);
        var input = CraftingInput.of(3, 3, Arrays.asList(slots));
        var recipe = RecipeAccess.getRecipeFor(level, RecipeType.CRAFTING, input);
        helper.assertTrue(recipe != null, "No crafting-table recipe");
        var pattern = PatternDetailsHelper.encodeCraftingPattern(recipe, slots, recipe.value().assemble(input), false, false);
        var details = PatternDetailsHelper.decodePattern(pattern, level);
        var stone = AEItemKey.of(Items.STONE);
        var bad = new KeyCounter();
        bad.add(stone, 4);
        helper.assertTrue(CraftPatternHatch.plan(level, details, new KeyCounter[]{bad}).isEmpty() &&
                bad.get(stone) == 4, "Rejected super assembler inputs stay with the requester");
        var oak = AEItemKey.of(Items.OAK_PLANKS);
        var valid = new KeyCounter();
        valid.add(oak, 4);
        var products = CraftPatternHatch.plan(level, details, new KeyCounter[]{valid});
        helper.assertTrue(products.size() == 1 && products.getFirst().is(Items.CRAFTING_TABLE)
                && valid.get(oak) == 4, "Quote an AE2 crafting plan without taking its ingredients");
        helper.assertFalse(machine.pushPattern(details, new KeyCounter[]{bad}, Direction.UP),
                "Extended assembler accepted stone for a plank pattern");
        helper.assertTrue(bad.get(stone) == 4, "Rejected push consumed inputs");
        var good = new KeyCounter();
        good.add(AEItemKey.of(Items.OAK_PLANKS), 4);
        helper.assertTrue(machine.pushPattern(details, new KeyCounter[]{good}, Direction.UP), "Next valid push blocked");
        good.removeZeros();
        helper.assertTrue(good.isEmpty(), "Accepted push left duplicate inputs");

        // Exercise the add-on's own serialization path with a mismatched saved grid.
        try {
            var threads = machine.getClass().getDeclaredField("threads");
            threads.setAccessible(true);
            var thread = ((Object[]) threads.get(machine))[0];
            var type = thread.getClass();
            var grid = (InternalInventory) type.getMethod("getInternalInventory").invoke(thread);
            var saved = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
            type.getMethod("writeNBT", ValueOutput.class).invoke(thread, saved);
            var tag = saved.buildResult();
            var read = type.getMethod("readNBT", ValueInput.class);
            read.invoke(thread, TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag));
            helper.assertTrue(type.getMethod("getCurrentPattern").invoke(thread) != null, "Valid plan discarded");
            grid.clear();
            grid.setItemDirect(0, new ItemStack(Items.STONE, 4));
            read.invoke(thread, TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag));
            helper.assertTrue(type.getMethod("getCurrentPattern").invoke(thread) == null,
                    "Saved plan survived a grid mismatch");
            helper.assertTrue(grid.getStackInSlot(0).isEmpty() && grid.getStackInSlot(9).is(Items.STONE)
                    && grid.getStackInSlot(9).getCount() == 4, "Stranded inputs did not reach the return slot");
        } catch (ReflectiveOperationException ex) {
            throw new AssertionError(ex);
        }
        ExtendedTransferTest.assemblers(helper, details);
    }
}
