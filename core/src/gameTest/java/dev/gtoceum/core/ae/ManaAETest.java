// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import appeng.api.behaviors.ContainerItemStrategies;
import appeng.api.config.AccessRestriction;
import appeng.api.config.Actionable;
import appeng.api.config.Settings;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.crafting.CalculationStrategy;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.storage.StorageCells;
import appeng.blockentity.misc.InterfaceBlockEntity;
import appeng.blockentity.networking.CableBusBlockEntity;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;
import appeng.helpers.patternprovider.PatternProviderTarget;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableManaContainer;
import com.mojang.serialization.JsonOps;
import dev.gtoceum.core.common.data.machines.ManaMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.item.Items;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import velrondevs.botania.api.BotaniaCapabilities;

import java.util.List;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicReference;

public final class ManaAETest {
    private static final ManaKey KEY = ManaKey.INSTANCE;
    private static final IActionSource ACTION = IActionSource.empty();

    public static void check(GameTestHelper helper) {
        var level = helper.getLevel();
        var ops = RegistryOps.create(JsonOps.INSTANCE, level.registryAccess());
        helper.assertTrue(AEKey.CODEC.parse(ops, AEKey.CODEC.encodeStart(ops, KEY).getOrThrow()).getOrThrow() == KEY,
                "Mana decodes to the same singleton key");
        helper.assertTrue(GenericStack.unwrapItemStack(KEY.wrapForDisplayOrFilter()).what() == KEY,
                "GUI filter and stock slots retain the mana key, not a mana powder item");
        var item = ManaAE.starterCell().getDefaultInstance();
        var cell = StorageCells.getCellInventory(item, null);
        helper.assertTrue(cell != null, "The ME Drive recognizes the mana cell");
        helper.assertValueEqual(cell.insert(KEY, Long.MAX_VALUE, Actionable.SIMULATE, ACTION), 511_500L,
                "1k cell uses one byte of type overhead and 500 mana/byte");
        helper.assertValueEqual(cell.insert(AEItemKey.of(Items.STONE), 1, Actionable.MODULATE, ACTION), 0L,
                "A mana cell is not an item cell");
        helper.assertValueEqual(cell.insert(KEY, 123L, Actionable.MODULATE, ACTION), 123L, "The cell accepts exact amounts");
        cell.persist();
        helper.assertValueEqual(StorageCells.getCellInventory(item.copy(), null).getAvailableStacks().get(KEY), 123L,
                "Mana survives a storage cell save/load");
        if (!ModList.get().isLoaded("botania")) {
            helper.succeed();
            return;
        }
        interop(helper);
    }

    private static void interop(GameTestHelper helper) {
        var level = helper.getLevel();
        var base = helper.absolutePos(new BlockPos(1, 2, 1));
        var cellPos = base.west();
        level.setBlockAndUpdate(cellPos, AEBlocks.DRIVE.block().defaultBlockState());
        var drive = (DriveBlockEntity) level.getBlockEntity(cellPos);
        drive.getInternalInventory().setItemDirect(0, ManaAE.starterCell().getDefaultInstance());
        drive.getInternalInventory().setItemDirect(1, AEItems.ITEM_CELL_1K.stack());
        level.setBlockAndUpdate(cellPos.below(), AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
        cable(helper, base);
        level.setBlockAndUpdate(base.above(), AEBlocks.CRAFTING_STORAGE_1K.block().defaultBlockState());
        cable(helper, base.east());
        var north = cable(helper, base.east(2));
        var bend = cable(helper, base.east().south());
        cable(helper, base.east(3));
        var exportHost = cable(helper, base.east(4));
        var poolPos = base.east(2).south();
        var poolBlock = BuiltInRegistries.BLOCK.getOptional(Identifier.parse("botania:mana_pool")).orElseThrow();
        level.setBlockAndUpdate(poolPos, poolBlock.defaultBlockState());
        var pool = level.getCapability(BotaniaCapabilities.MANA_RECEIVER, poolPos, Direction.UP);
        var a = north.addPart(AEParts.STORAGE_BUS.get(), Direction.SOUTH, null);
        var b = bend.addPart(AEParts.STORAGE_BUS.get(), Direction.EAST, null);
        var outputPos = base.east(4).south();
        level.setBlockAndUpdate(outputPos, ManaMachine.MANA_INPUT_HATCH[GTValues.LV].getBlock().defaultBlockState());
        var hatch = MetaMachine.getMachine(level, outputPos).getTraitOrThrow(NotifiableManaContainer.class);
        var exporter = exportHost.addPart(AEParts.EXPORT_BUS.get(), Direction.SOUTH, null);
        var interfacePos = base.east(3).north();
        level.setBlockAndUpdate(interfacePos, AEBlocks.INTERFACE.block().defaultBlockState());
        var iface = (InterfaceBlockEntity) level.getBlockEntity(interfacePos);
        var ifaceMana = level.getCapability(BotaniaCapabilities.MANA_RECEIVER, interfacePos, Direction.UP);
        helper.assertTrue(ifaceMana != null, "The stock ME Interface exposes a Botania receiver");

        var result = AEItemKey.of(Items.STONE);
        var plan = new AtomicReference<Future<ICraftingPlan>>();
        var player = FakePlayerFactory.getMinecraft(level);
        var requester = IActionSource.ofPlayer(player, drive);
        var tablet = BuiltInRegistries.ITEM.getOptional(Identifier.parse("botania:mana_tablet")).orElseThrow()
                .getDefaultInstance();
        var emptying = ContainerItemStrategies.getEmptyingAction(tablet);
        helper.assertTrue(emptying != null && emptying.what() == KEY && emptying.maxAmount() == 0,
                "An empty mana tablet can set a mana filter through AE2's phantom slots");
        var manaFilter = new GenericStack(emptying.what(), 1);
        player.containerMenu.setCarried(tablet);
        var tabletContext = ContainerItemStrategies.findCarriedContextForKey(KEY, player, player.containerMenu);
        helper.assertValueEqual(tabletContext.insert(KEY, 29, Actionable.SIMULATE), 29L, "Tablet can simulate filling");
        helper.assertValueEqual(tablet.getCapability(BotaniaCapabilities.MANA_ITEM).getMana(), 0,
                "Simulated filling does not modify the tablet");
        helper.assertValueEqual(tabletContext.insert(KEY, 29, Actionable.MODULATE), 29L, "Tablet fills with exact mana");
        var patternInput = ContainerItemStrategies.getContainedStack(player.containerMenu.getCarried());
        helper.assertTrue(patternInput != null && patternInput.what() == KEY && patternInput.amount() == 29,
                "A charged tablet specifies both the mana key and amount in a processing pattern");
        helper.assertValueEqual(tabletContext.extract(KEY, 29, Actionable.MODULATE), 29L, "Tablet drains exact mana");
        helper.assertValueEqual(ContainerItemStrategies.getContainedStack(player.containerMenu.getCarried()).amount(),
                0L, "Tablet drained to zero");
        player.containerMenu.setCarried(net.minecraft.world.item.ItemStack.EMPTY);
        helper.startSequence()
                .thenIdle(3)
                .thenExecute(() -> pool.receiveMana(731))
                .thenWaitUntil(() -> {
                    helper.assertTrue(a.isActive() && b.isActive() && exporter.isActive(), "Both storage buses and the exporter are online");
                    var store = drive.getMainNode().getGrid().getStorageService().getInventory();
                    helper.assertTrue(store.getAvailableStacks().get(KEY) >= 731L,
                            "The storage bus finds the native pool (held=" + pool.getCurrentMana() + ")");
                }).thenExecute(() -> {
                    var store = drive.getMainNode().getGrid().getStorageService().getInventory();
                    helper.assertValueEqual(store.getAvailableStacks().get(KEY), 731L, "Two buses must not count one pool twice");
                    helper.assertValueEqual(store.extract(KEY, 2_000L, Actionable.SIMULATE, ACTION), 731L,
                            "Two buses must not simulate two withdrawals from one pool");
                    helper.assertValueEqual(pool.getCurrentMana(), 731, "Scanning and simulation do not debit the pool");
                    helper.assertValueEqual(store.extract(KEY, 101, Actionable.MODULATE, ACTION), 101L,
                            "A real storage bus withdrawal returns the requested mana once");
                    helper.assertValueEqual(pool.getCurrentMana(), 630, "The real withdrawal debits the native pool");
                    helper.assertValueEqual(store.getAvailableStacks().get(KEY), 630L,
                            "The network immediately sees the same remaining balance");
                    helper.assertValueEqual(store.insert(KEY, 101, Actionable.MODULATE, ACTION), 101L,
                            "Return the withdrawn amount to the mounted pool");
                    helper.assertValueEqual(pool.getCurrentMana(), 731, "Returning the mana restores the pool");
                    a.getConfigManager().putSetting(Settings.ACCESS, AccessRestriction.WRITE);
                }).thenWaitUntil(() -> helper.assertValueEqual(b.getInternalHandler().getAvailableStacks().get(KEY), 731L,
                        "A readable bus wins over an otherwise eligible write-only face"))
                .thenExecute(() -> {
                    var store = drive.getMainNode().getGrid().getStorageService().getInventory();
                    helper.assertValueEqual(store.getAvailableStacks().get(KEY), 731L, "Write-only access does not hide the pool");
                    a.getConfigManager().putSetting(Settings.ACCESS, AccessRestriction.READ_WRITE);
                    a.getConfig().setStack(0, new GenericStack(result, 1));
                }).thenWaitUntil(() -> helper.assertValueEqual(b.getInternalHandler().getAvailableStacks().get(KEY), 731L,
                        "A bus excluding mana lets the other face take over the pool"))
                .thenExecute(() -> {
                    north.removePartFromSide(Direction.SOUTH);
                    north.addPart(AEParts.IMPORT_BUS.get(), Direction.SOUTH, null);
                }).thenIdle(50)
                .thenExecute(() -> {
                    helper.assertValueEqual(pool.getCurrentMana(), 731,
                            "An unfiltered import bus must not drain its own network's mounted pool");
                    b.getConfig().setStack(0, new GenericStack(result, 1));
                }).thenWaitUntil(() -> {
                    var store = drive.getMainNode().getGrid().getStorageService().getInventory();
                    helper.assertTrue(pool.getCurrentMana() == 0 && store.getAvailableStacks().get(KEY) == 731L,
                            "Import bus moves the pool's exact balance into the cell");
                }).thenExecute(() -> exporter.getConfig().setStack(0, manaFilter))
                .thenWaitUntil(() -> helper.assertValueEqual(hatch.getStored(), 731L, "Export bus fills a real GT input hatch"))
                .thenExecute(() -> {
                    var store = drive.getMainNode().getGrid().getStorageService().getInventory();
                    helper.assertValueEqual(store.getAvailableStacks().get(KEY), 0L, "The exported balance leaves the cell");
                    exporter.getConfig().setStack(0, null);
                    var pattern = PatternDetailsHelper.encodeProcessingPattern(List.of(patternInput),
                            List.of(new GenericStack(result, 1)));
                    helper.assertTrue(PatternDetailsHelper.decodePattern(pattern, level) != null, "AE2 encodes mana as a processing input");
                    // A processing provider facing the hatch uses the external storage strategy too.
                    exportHost.removePartFromSide(Direction.SOUTH);
                    var target = PatternProviderTarget.get(level, outputPos, level.getBlockEntity(outputPos), Direction.NORTH, ACTION);
                    helper.assertTrue(target != null, "A processing provider can target a mana input hatch");
                    helper.assertValueEqual(target.insert(KEY, 29L, Actionable.SIMULATE), 29L, "Provider simulation accepts mana");
                    helper.assertValueEqual(hatch.getStored(), 731L, "Provider simulation changes nothing");
                    var provider = exportHost.addPart(AEParts.PATTERN_PROVIDER.get(), Direction.SOUTH, null);
                    provider.getLogic().getPatternInv().addItems(pattern);
                    ifaceMana.receiveMana(211);
                }).thenWaitUntil(() -> helper.assertValueEqual(
                        drive.getMainNode().getGrid().getStorageService().getInventory().getAvailableStacks().get(KEY), 211L,
                        "The ME Interface forwards native mana to the cell"))
                .thenWaitUntil(() -> {
                    var crafting = drive.getMainNode().getGrid().getCraftingService();
                    helper.assertTrue(crafting.isCraftable(result) && !crafting.getCpus().isEmpty(),
                            "The network sees the mana pattern and an idle CPU");
                }).thenExecute(() -> {
                    var crafting = drive.getMainNode().getGrid().getCraftingService();
                    plan.set(crafting.beginCraftingCalculation(level, () -> requester, result, 1,
                            CalculationStrategy.REPORT_MISSING_ITEMS));
                }).thenWaitUntil(() -> helper.assertTrue(plan.get().isDone(), "The mana crafting plan is ready"))
                .thenExecute(() -> {
                    var crafting = drive.getMainNode().getGrid().getCraftingService();
                    var job = plan.get().resultNow();
                    helper.assertFalse(job.simulation(), "The CPU can reserve the mana from the cell; missing " + job.missingItems().keySet());
                    var submission = crafting.submitJob(job, null, null, true, requester);
                    helper.assertTrue(submission.successful(), "Processing job accepted: " + submission.errorCode());
                }).thenWaitUntil(() -> helper.assertValueEqual(hatch.getStored(), 760L,
                        "The real processing provider sends 29 mana to the GT hatch"))
                .thenExecute(() -> {
                    var store = drive.getMainNode().getGrid().getStorageService().getInventory();
                    helper.assertValueEqual(store.getAvailableStacks().get(KEY), 182L, "The CPU debits exactly 29 mana");
                    // Stand in for the processor's item output; the test is about AE2's processing dispatch.
                    helper.assertValueEqual(store.insert(result, 1, Actionable.MODULATE, ACTION), 1L,
                            "The processor returns the crafted item to the grid");
                }).thenWaitUntil(() -> helper.assertFalse(drive.getMainNode().getGrid().getCraftingService().isRequesting(result),
                        "The processing job receives its requested output"))
                .thenExecute(() -> iface.getConfig().setStack(0, new GenericStack(manaFilter.what(), 117)))
                .thenWaitUntil(() -> helper.assertValueEqual(ifaceMana.getCurrentMana(), 117, "Configured ME Interface stocks mana"))
                .thenExecute(() -> {
                    var store = drive.getMainNode().getGrid().getStorageService().getInventory();
                    helper.assertValueEqual(store.getAvailableStacks().get(KEY), 65L, "Interface stock is debited from the cell");
                    ifaceMana.receiveMana(-117);
                    helper.assertValueEqual(ifaceMana.getCurrentMana(), 0, "Botania can withdraw the stocked balance");
                    iface.getConfig().setStack(0, null);
                    helper.assertValueEqual(store.extract(KEY, 65L, Actionable.MODULATE, ACTION), 65L, "Clear the earlier cell balance");
                    level.setBlockAndUpdate(poolPos, ManaMachine.MANA_OUTPUT_HATCH[GTValues.LV].getBlock().defaultBlockState());
                    level.setBlockAndUpdate(outputPos, poolBlock.defaultBlockState());
                    exportHost.removePartFromSide(Direction.SOUTH);
                    var exportToPool = exportHost.addPart(AEParts.EXPORT_BUS.get(), Direction.SOUTH, null);
                    exportToPool.getConfig().setStack(0, manaFilter);
                    MetaMachine.getMachine(level, poolPos).getTraitOrThrow(NotifiableManaContainer.class).insert(53, false);
                }).thenWaitUntil(() -> {
                    var receiver = level.getCapability(BotaniaCapabilities.MANA_RECEIVER, outputPos, Direction.UP);
                    helper.assertValueEqual(receiver.getCurrentMana(), 53, "GT output hatch → ME cell → native pool is lossless");
                    var store = drive.getMainNode().getGrid().getStorageService().getInventory();
                    helper.assertValueEqual(store.getAvailableStacks().get(KEY), 0L, "None of the reverse transfer remains in the cell");
                }).thenSucceed();
    }

    private static CableBusBlockEntity cable(GameTestHelper helper, BlockPos pos) {
        var level = helper.getLevel();
        level.setBlockAndUpdate(pos, AEBlocks.CABLE_BUS.block().defaultBlockState());
        var cable = (CableBusBlockEntity) level.getBlockEntity(pos);
        cable.addPart(AEParts.GLASS_CABLE.item(appeng.api.util.AEColor.TRANSPARENT), null, null);
        return cable;
    }
}
