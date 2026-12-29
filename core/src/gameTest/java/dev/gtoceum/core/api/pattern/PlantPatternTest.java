// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.pattern;

import appeng.api.config.Actionable;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import cc.aoii.chemistry.material.InorganicCompounds;
import com.gregtechceu.gtceu.api.blockentity.IPaintable;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.machines.GTAEMachines;
import com.gregtechceu.gtceu.common.fluid.potion.PotionFluidHelper;
import com.gregtechceu.gtceu.common.item.behavior.IntCircuitBehaviour;
import com.gregtechceu.gtceu.common.machine.multiblock.part.FluidHatchPartMachine;
import com.gregtechceu.gtceu.integration.ae2.machine.MEPatternBufferPartMachine;
import com.gregtechceu.gtceu.integration.ae2.machine.MEPatternBufferProxyPartMachine;
import dev.gtoceum.core.ae.CoreAE;
import dev.gtoceum.core.common.chemistry.ChemicalPlantMachine;
import dev.gtoceum.core.common.data.GTOMaterials;
import dev.gtoceum.core.common.data.machines.MultiBlockA;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.Potions;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;

import static com.gregtechceu.gtceu.api.GTValues.IV;
import static com.gregtechceu.gtceu.api.GTValues.MV;

/** A blue ME order and the orange bus supply the same recipe, but pay for independent charges. */
public final class PlantPatternTest {
    private static final IActionSource SOURCE = IActionSource.empty();
    private static final List<GenericStack> FEED = List.of(
            new GenericStack(AEItemKey.of(ChemicalHelper.get(TagPrefix.dust, GTMaterials.SodiumHydroxide)), 2),
            new GenericStack(AEItemKey.of(ChemicalHelper.get(TagPrefix.dust, GTMaterials.Silicon)), 1),
            new GenericStack(AEFluidKey.of(GTMaterials.Water.getFluid()), 288));

    private static ItemStack pattern(int runs) {
        return PatternDetailsHelper.encodeProcessingPattern(
                FEED.stream().map(stack -> new GenericStack(stack.what(), runs * stack.amount())).toList(),
                List.of(new GenericStack(AEFluidKey.of(GTOMaterials.SilicaSol.getFluid(1)), 144L * runs),
                        new GenericStack(AEFluidKey.of(GTMaterials.Hydrogen.getFluid()), 288L * runs)));
    }

    public static void check(GameTestHelper h) {
        var level = h.getLevel();
        var plant = (ChemicalPlantMachine) new FactoryLines(level).form(MultiBlockA.CHEMICAL_PLANT.get(),
                h.absolutePos(new BlockPos(22, 7, 22)), "chemical_plant", 'a', 'b',
                GTAEMachines.ME_PATTERN_BUFFER.getBlock(), GTMachines.ITEM_IMPORT_BUS[MV].get().getBlock(),
                GTMachines.FLUID_IMPORT_HATCH[MV].get().getBlock(), GTMachines.ITEM_EXPORT_BUS[IV].get().getBlock(),
                GTMachines.FLUID_EXPORT_HATCH_4X[IV].get().getBlock(), GTMachines.ENERGY_INPUT_HATCH[IV].get().getBlock(),
                GTMachines.AUTO_MAINTENANCE_HATCH.get().getBlock(), GTBlocks.CASING_PTFE_INERT.get());
        plant.setBatchEnabled(false);
        plant.setOverclockCountLimit(0);
        var logic = plant.chambers();
        logic.setEnabled(0, false);
        logic.setEnabled(1, false);
        logic.setSharedInputs(0, false);
        logic.setSharedInputs(1, false);
        var buffer = FactoryLines.part(plant, MEPatternBufferPartMachine.class);
        buffer.setPaintingColor(DyeColor.BLUE.getMapColor().col);
        FactoryLines.bus(plant, MV, IO.IN).setPaintingColor(DyeColor.ORANGE.getMapColor().col);
        water(plant).setPaintingColor(DyeColor.ORANGE.getMapColor().col);

        // The first socket is on the back wall. Keep this grid separate from the assembler's.
        buffer.setFrontFacing(plant.getFrontFacing().getOpposite());
        var cell = buffer.getBlockPos().relative(buffer.getFrontFacing());
        h.assertTrue(level.isEmptyBlock(cell) && level.isEmptyBlock(cell.below()), "Free face for the Plant's ME grid");
        level.setBlockAndUpdate(cell, AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
        level.setBlockAndUpdate(cell.below(), AEBlocks.DRIVE.block().defaultBlockState());
        var drive = (DriveBlockEntity) level.getBlockEntity(cell.below());
        drive.getInternalInventory().setItemDirect(0, AEItems.ITEM_CELL_1K.stack());
        drive.getInternalInventory().setItemDirect(1, AEItems.FLUID_CELL_1K.stack());
        buffer.getTerminalPatternInventory().setItemDirect(0, pattern(1));
        h.runAfterDelay(40, () -> queue(h, plant, buffer));
    }

    private static FluidHatchPartMachine water(ChemicalPlantMachine plant) {
        return plant.getParts().stream().filter(FluidHatchPartMachine.class::isInstance)
                .map(FluidHatchPartMachine.class::cast).filter(p -> p.tank.getHandlerIO() == IO.IN)
                .findFirst().orElseThrow();
    }

    private static KeyCounter[] withdraw(GameTestHelper h, MEStorage storage, List<GenericStack> feed) {
        var inputs = new KeyCounter[feed.size()];
        for (int i = 0; i < inputs.length; i++) {
            var stack = feed.get(i);
            long taken = storage.extract(stack.what(), stack.amount(), Actionable.MODULATE, SOURCE);
            h.assertTrue(taken == stack.amount(), "Missing pattern feed " + stack);
            inputs[i] = new KeyCounter();
            inputs[i].add(stack.what(), taken);
        }
        return inputs;
    }

    private static void stock(GameTestHelper h, MEStorage storage, int orders) {
        for (var stack : FEED) {
            long stored = storage.extract(stack.what(), Long.MAX_VALUE, Actionable.SIMULATE, SOURCE);
            h.assertTrue(stored == stack.amount() * orders, "Expected " + orders + " orders in ME storage for " + stack);
        }
    }

    private static void run(ChemicalPlantMachine plant, int ticks) {
        var power = plant.getEnergyContainer();
        for (int i = 0; i < ticks; i++) {
            power.changeEnergy(power.getEnergyCapacity());
            plant.chambers().serverTick();
        }
    }

    private static void queue(GameTestHelper h, ChemicalPlantMachine plant, MEPatternBufferPartMachine buffer) {
        h.assertTrue(plant.isFormed() && buffer.getMainNode().isActive(), "The Plant's ME pattern buffer is online");
        var storage = buffer.getGrid().getStorageService().getInventory();
        var original = buffer.getAvailablePatterns().getFirst();
        for (var stack : FEED) {
            long quantity = stack.amount() * 2;
            h.assertTrue(storage.insert(stack.what(), quantity, Actionable.MODULATE, SOURCE) == quantity,
                    "Stock two silica sol orders in the drive");
        }
        for (int i = 0; i < 2; i++) {
            h.assertTrue(buffer.pushPattern(original, withdraw(h, storage, FEED)), "Queue silica sol order " + i);
        }
        stock(h, storage, 0);

        var logic = plant.chambers();
        var dust = FactoryLines.bus(plant, MV, IO.IN).getInventory().storage;
        dust.insertItem(0, ChemicalHelper.get(TagPrefix.dust, GTMaterials.Silicon), false);
        water(plant).tank.setFluidInTank(0, GTMaterials.Water.getFluid(288));
        plant.getEnergyContainer().changeEnergy(plant.getEnergyContainer().getEnergyCapacity());
        logic.setEnabled(1, true);
        logic.findAndHandleRecipe();
        h.assertTrue(logic.batch(1) == null && buffer.canRefund(), "B cannot take A's queued ingredients");
        logic.setEnabled(1, false);
        // A matching spare charge in the buffer's shared slots must not leave the same dispatch payable twice.
        var spare = buffer.getShareInventory().storage;
        spare.insertItem(0, ChemicalHelper.get(TagPrefix.dust, GTMaterials.Silicon), false);
        spare.insertItem(1, ChemicalHelper.get(TagPrefix.dust, GTMaterials.SodiumHydroxide, 2), false);
        buffer.getShareTank().setFluidInTank(0, GTMaterials.Water.getFluid(288));
        logic.setEnabled(0, true);
        logic.selectRecipe(0, false);
        logic.findAndHandleRecipe();
        var paid = logic.batch(0);
        h.assertTrue(paid != null && paid.parallels == 1 && logic.lock(0).endsWith("/silicasol") && buffer.canRefund(),
                "A must consume exactly one of its two queued silica sol orders");
        h.assertTrue(spare.getStackInSlot(0).getCount() == 1 && spare.getStackInSlot(1).getCount() == 2
                        && buffer.getShareTank().getFluidInTank(0).getAmount() == 288,
                "Dispatch must spend its own feed before touching matching shared items or fluids");
        logic.setSharedOutputs(0, false);
        run(plant, paid.duration + 1);
        h.assertTrue(logic.finished(0) && logic.usedPower() == 0, "Hold the completed order behind a closed outlet");
        FactoryLines.checkProducts(plant, 0);

        // Changing only the batch size retires the old request while its predecessor is still paid.
        buffer.getTerminalPatternInventory().setItemDirect(0, pattern(2));
        stock(h, storage, 1);
        var stale = withdraw(h, storage, FEED);
        h.assertTrue(!buffer.canRefund() && !buffer.pushPattern(original, stale),
                "The changed buffer cannot accept the old request");
        for (int i = 0; i < stale.length; i++) {
            var stack = FEED.get(i);
            long retained = stale[i].get(stack.what());
            h.assertTrue(retained == stack.amount()
                    && storage.insert(stack.what(), retained, Actionable.MODULATE, SOURCE) == retained,
                    "The rejected request stays with the provider");
        }
        dust.insertItem(1, ChemicalHelper.get(TagPrefix.dust, GTMaterials.SodiumHydroxide, 2), false);
        PlantRecoveryTest.reload(h, plant, loaded -> release(h, loaded));
    }

    private static void release(GameTestHelper h, ChemicalPlantMachine plant) {
        var buffer = FactoryLines.part(plant, MEPatternBufferPartMachine.class);
        var logic = plant.chambers();
        h.assertTrue(logic.finished(0) && !logic.sharedOutputs(0) && !logic.enabled(1) &&
                ItemStack.isSameItemSameComponents(buffer.getAvailablePatterns().getFirst().getDefinition().toStack(), pattern(2)),
                "The replacement pattern and the held order must survive controller reload independently");
        FactoryLines.checkProducts(plant, 0);
        logic.setSharedOutputs(0, true);
        run(plant, 2);
        logic.findAndHandleRecipe();
        var dust = FactoryLines.bus(plant, MV, IO.IN).getInventory().storage;
        h.assertTrue(logic.batch(0) == null && logic.usedPower() == 0 && dust.getStackInSlot(0).getCount() == 1 &&
                dust.getStackInSlot(1).getCount() == 2 && water(plant).tank.getFluidInTank(0).getAmount() == 288,
                "Releasing A must not charge the complete orange order");
        FactoryLines.checkProducts(plant, 1);
        logic.setEnabled(1, true);
        logic.findAndHandleRecipe();
        h.assertTrue(logic.batch(1) != null && dust.getStackInSlot(0).isEmpty() && dust.getStackInSlot(1).isEmpty()
                && water(plant).tank.isEmpty(), "B must own the remaining charge");
        run(plant, logic.batch(1).duration + 2);
        FactoryLines.checkProducts(plant, 2);
        buffer.refundAll();
        stock(h, buffer.getGrid().getStorageService().getInventory(), 1);
        logic.setEnabled(1, false);
        changeLock(h, plant, buffer);
        checkYield(h, plant, buffer);
        logic.setEnabled(0, false);
        fluidOrders(h, buffer);
    }

    /** Distinct AE keys can carry the same fluid. Repeated pushes must merge only matching components. */
    private static void fluidOrders(GameTestHelper h, MEPatternBufferPartMachine buffer) {
        var brief = PotionFluidHelper.getFluidFromPotion(Potions.SWIFTNESS, 125);
        var lasting = PotionFluidHelper.getFluidFromPotion(Potions.LONG_SWIFTNESS, 250);
        var feed = List.of(new GenericStack(AEFluidKey.of(brief), 125), new GenericStack(AEFluidKey.of(lasting), 250));
        var storage = buffer.getGrid().getStorageService().getInventory();
        for (var stack : feed) {
            long amount = 2 * stack.amount();
            h.assertTrue(storage.insert(stack.what(), amount, Actionable.MODULATE, SOURCE) == amount,
                    "Stock two orders of " + stack);
        }
        queue(h, buffer, feed, new GenericStack(AEFluidKey.of(GTMaterials.Water.getFluid()), 375));
        h.assertTrue(buffer.pushPattern(buffer.getAvailablePatterns().getFirst(), withdraw(h, storage, feed)),
                "Queue a second pair of potion variants");
        var fluids = buffer.mergeInternalSlots().fluids();
        h.assertTrue(brief.getFluid() == lasting.getFluid() && fluids.size() == 2 &&
                        fluids.getLong(brief.copyWithAmount(1)) == 250 && fluids.getLong(lasting.copyWithAmount(1)) == 500,
                "Each paired order must retain its potion components and full quantity");
        buffer.refundAll();
        buffer.refundAll();
        for (var stack : feed) {
            h.assertTrue(storage.extract(stack.what(), Long.MAX_VALUE, Actionable.SIMULATE, SOURCE) == 2 * stack.amount(),
                    "Refund " + stack + " exactly once");
        }
    }

    private static void queue(GameTestHelper h, MEPatternBufferPartMachine buffer, List<GenericStack> feed,
                              GenericStack product) {
        queue(h, buffer, 0, feed, product);
    }

    private static void queue(GameTestHelper h, MEPatternBufferPartMachine buffer, int slot, List<GenericStack> feed,
                              GenericStack product) {
        buffer.getTerminalPatternInventory().setItemDirect(slot,
                PatternDetailsHelper.encodeProcessingPattern(feed, List.of(product)));
        var inventory = buffer.getGrid().getStorageService().getInventory();
        h.assertTrue(buffer.pushPattern(buffer.getAvailablePatterns().get(slot), withdraw(h, inventory, feed)),
                "Dispatch " + product + " from the drive");
    }

    /** A real lock must not take the two buckets of gas from a different, doubled processing order. */
    private static void changeLock(GameTestHelper h, ChemicalPlantMachine plant, MEPatternBufferPartMachine buffer) {
        var logic = plant.chambers();
        logic.setEnabled(0, false);
        logic.selectRecipe(0, true);
        buffer.getCircuitSlot().setCurrentCircuit(2);
        var storage = buffer.getGrid().getStorageService().getInventory();
        var gas = new GenericStack(AEFluidKey.of(GTMaterials.NitrogenDioxide.getFluid()), 2000);
        var acid = new GenericStack(AEFluidKey.of(GTMaterials.NitricAcid.getFluid()), 2000);
        for (var stack : List.of(gas, acid)) {
            h.assertTrue(storage.insert(stack.what(), stack.amount(), Actionable.MODULATE, SOURCE) == stack.amount(),
                    "Stock " + stack + " for the acid order");
        }
        queue(h, buffer, List.of(gas), new GenericStack(AEFluidKey.of(GTMaterials.DinitrogenTetroxide.getFluid()), 1000));
        logic.selectRecipe(0, false);
        var lock = logic.lock(0);
        h.assertTrue(lock.endsWith("/dinitrogen_tetroxide_from_dioxide"), "Select the gas-only order, got " + lock);

        // Replacing the pattern returns the original gas to the drive. No additional stock is supplied.
        var product = InorganicCompounds.FumingNitricAcid.getFluid(1);
        queue(h, buffer, List.of(gas, acid), new GenericStack(AEFluidKey.of(product), 2000));
        logic.setEnabled(0, true);
        long energy = plant.getEnergyContainer().getEnergyStored();
        logic.findAndHandleRecipe();
        h.assertTrue(logic.batch(0) == null && buffer.canRefund() && logic.lock(0).equals(lock)
                        && plant.getEnergyContainer().getEnergyStored() == energy,
                "The old gas lock must leave the queued acid ingredients untouched");
        logic.selectRecipe(0, false);
        logic.findAndHandleRecipe();
        var paid = logic.batch(0);
        h.assertTrue(paid != null && paid.parallels == 1 && logic.lock(0).endsWith("/fuming_nitric_acid")
                        && buffer.canRefund(), "Restoring the matching lock must start half of the doubled acid order");
        run(plant, 2 * paid.duration + 2);
        h.assertTrue(logic.batch(0) == null && !buffer.canRefund() && FactoryLines.stored(plant, product) == 2000
                        && FactoryLines.stored(plant, GTMaterials.DinitrogenTetroxide.getFluid(1)) == 0,
                "Both acid batches must finish without a second dispatch");
    }

    /** The polymerizer promises 216 mB for the same feed that circuit 4 converts to 144 mB in this reactor. */
    private static void checkYield(GameTestHelper h, ChemicalPlantMachine plant, MEPatternBufferPartMachine buffer) {
        var logic = plant.chambers();
        logic.selectRecipe(0, true);
        buffer.getCircuitSlot().setCurrentCircuit(4);
        var storage = buffer.getGrid().getStorageService().getInventory();
        var feed = List.of(new GenericStack(AEFluidKey.of(GTMaterials.Oxygen.getFluid()), 1000),
                new GenericStack(AEFluidKey.of(GTMaterials.Ethylene.getFluid()), 144));
        for (var stack : feed) {
            h.assertTrue(storage.insert(stack.what(), stack.amount(), Actionable.MODULATE, SOURCE) == stack.amount(),
                    "Stock " + stack + " for one polymer order");
        }
        var resin = AEFluidKey.of(GTMaterials.Polyethylene.getFluid());
        queue(h, buffer, feed, new GenericStack(resin, 216));
        logic.selectRecipe(0, false);
        logic.findAndHandleRecipe();
        h.assertTrue(logic.lock(0).isEmpty() && logic.batch(0) == null && buffer.canRefund(),
                "Matching output keys cannot justify a short delivery");
        // Both lanes have enough pressure and power. Stock in the shared tanks is no second order.
        logic.setKpa(0, 100);
        logic.setRequested(0, 2);
        var spare = buffer.getShareTank();
        spare.setFluidInTank(1, GTMaterials.Oxygen.getFluid(1000));
        spare.setFluidInTank(2, GTMaterials.Ethylene.getFluid(144));
        queue(h, buffer, feed, new GenericStack(resin, 144));
        logic.findAndHandleRecipe();
        var paid = logic.batch(0);
        h.assertTrue(paid != null && paid.id.getPath().endsWith("/polyethylene_from_oxygen")
                        && paid.getTotalRuns() == 1 && !buffer.canRefund()
                        && spare.getFluidInTank(1).getAmount() == 1000 && spare.getFluidInTank(2).getAmount() == 144,
                "One order plus spare feed must pay for only one reactor charge, got " + logic.state(0));
        run(plant, paid.duration + 1);
        h.assertTrue(logic.batch(0) == null && FactoryLines.stored(plant, GTMaterials.Polyethylene.getFluid(1)) == 144,
                "Deliver exactly the promised reactor yield");

        for (var stack : feed) {
            long amount = stack.amount() * 2;
            h.assertTrue(storage.insert(stack.what(), amount, Actionable.MODULATE, SOURCE) == amount,
                    "Stock two polymer orders");
        }
        var pattern = buffer.getAvailablePatterns().getFirst();
        for (int i = 0; i < 2; i++) {
            h.assertTrue(buffer.pushPattern(pattern, withdraw(h, storage, feed)), "Dispatch polymer order " + i);
        }
        logic.findAndHandleRecipe();
        var both = logic.batch(0);
        h.assertTrue(both != null && both.parallels == 2 && !buffer.canRefund(),
                "The same Plant must accept two genuinely dispatched orders in parallel");
        run(plant, both.duration + 1);
        h.assertTrue(logic.batch(0) == null && FactoryLines.stored(plant, GTMaterials.Polyethylene.getFluid(1)) == 432
                        && spare.getFluidInTank(1).getAmount() == 1000 && spare.getFluidInTank(2).getAmount() == 144,
                "Three dispatched charges must deliver exactly 432 mB and leave the spare untouched");
        workers(h, plant, buffer, feed, resin);
    }

    /** A proxy gives the same powered buffer a second, independently dispatched worker. */
    private static void workers(GameTestHelper h, ChemicalPlantMachine plant, MEPatternBufferPartMachine buffer,
                                List<GenericStack> feed, AEFluidKey resin) {
        var pos = new BlockPos(8, 4, 8);
        h.setBlock(pos, GTAEMachines.ME_PATTERN_BUFFER_PROXY.getBlock());
        var proxy = (MEPatternBufferProxyPartMachine) h.getLevel().getBlockEntity(h.absolutePos(pos));
        proxy.setBuffer(buffer.getBlockPos());
        var logic = plant.chambers();
        var storage = buffer.getGrid().getStorageService().getInventory();
        var product = new GenericStack(resin, 144);
        var oxygen = feed.getFirst();
        var ethylene = feed.getLast();
        // Both workers together advertise two charges. Only the first can spend the shared ethylene.
        var spare = buffer.getShareTank();
        spare.setFluidInTank(1, FluidStack.EMPTY);
        h.assertTrue(storage.insert(oxygen.what(), 2000, Actionable.MODULATE, SOURCE) == 2000 &&
                        storage.insert(ethylene.what(), 144, Actionable.MODULATE, SOURCE) == 144,
                "Stock complementary partial orders");
        queue(h, buffer, 0, List.of(new GenericStack(oxygen.what(), 2000)), new GenericStack(resin, 288));
        queue(h, buffer, 1, List.of(ethylene), product);
        logic.findAndHandleRecipe();
        var partial = logic.batch(0);
        h.assertTrue(partial != null && partial.getTotalRuns() == 1 && spare.getFluidInTank(2).isEmpty(),
                "The one payable order must run despite a second worker's incompatible stock, got " + logic.state(0));
        run(plant, partial.duration + 1);
        h.assertTrue(logic.batch(0) == null && FactoryLines.stored(plant, GTMaterials.Polyethylene.getFluid(1)) == 576,
                "Two incomplete workers cannot pay each other's remaining order");
        buffer.refundAll();

        // Neither the circuit slot nor the first worker has circuit 4. Only the second order can start.
        logic.setRequested(0, 1);
        buffer.getCircuitSlot().setCurrentCircuit(0);
        var circuit = AEItemKey.of(IntCircuitBehaviour.stack(4));
        for (var stack : feed) {
            h.assertTrue(storage.extract(stack.what(), Long.MAX_VALUE, Actionable.SIMULATE, SOURCE) == stack.amount() &&
                            storage.insert(stack.what(), stack.amount(), Actionable.MODULATE, SOURCE) == stack.amount(),
                    "Recover one unused charge and add a second for " + stack);
        }
        h.assertTrue(storage.insert(circuit, 1, Actionable.MODULATE, SOURCE) == 1, "Stock the reusable selector");
        queue(h, buffer, 0, feed, product);
        queue(h, buffer, 1, List.of(oxygen, ethylene, new GenericStack(circuit, 1)), product);
        logic.findAndHandleRecipe();
        var selected = logic.batch(0);
        h.assertTrue(selected != null && selected.getTotalRuns() == 1, "Only the order carrying circuit 4 can start");
        buffer.getTerminalPatternInventory().setItemDirect(1, ItemStack.EMPTY);
        h.assertTrue(storage.extract(circuit, Long.MAX_VALUE, Actionable.SIMULATE, SOURCE) == 1 &&
                        feed.stream().allMatch(s -> storage.extract(s.what(), Long.MAX_VALUE, Actionable.SIMULATE, SOURCE) == 0),
                "Removing the paid order must return its circuit alone and leave the other worker's feeds untouched");
        run(plant, selected.duration + 1);
        h.assertTrue(logic.batch(0) == null && buffer.canRefund(), "The first worker still lacks its selector");
        buffer.getCircuitSlot().setCurrentCircuit(4);
        logic.findAndHandleRecipe();
        var remaining = logic.batch(0);
        h.assertTrue(remaining != null && !buffer.canRefund(), "The shared circuit releases the unpaid order");
        run(plant, remaining.duration + 1);
        h.assertTrue(logic.batch(0) == null && FactoryLines.stored(plant, GTMaterials.Polyethylene.getFluid(1)) == 864,
                "Exactly six polymer charges must have finished");
        proxy.setBuffer(null);
    }

    /** Reuse the empty front inlet of the formed Complex after its pressure and link tests. */
    static void wildcard(GameTestHelper h, ChemicalPlantMachine plant, BlockPos inlet) {
        plant.invalidateStructure();
        var block = BuiltInRegistries.BLOCK.getOptional(CoreAE.id("me_wildcard_pattern_buffer_v2")).orElseThrow();
        h.getLevel().setBlockAndUpdate(inlet, block.defaultBlockState());
        plant.checkAndFormStructure();
        h.assertTrue(plant.isFormed(), "The Complex accepts a wildcard pattern buffer");
        var buffer = FactoryLines.part(plant, MEPatternBufferPartMachine.class);
        var logic = plant.chambers();
        logic.setEnabled(0, false);
        logic.setMode(0, 2);
        logic.setMode(1, 1);
        logic.setMode(8, 1);
        buffer.setPaintingColor(DyeColor.BLUE.getMapColor().col);
        var feed = List.of(new GenericStack(AEFluidKey.of(GTMaterials.Oxygen.getFluid()), 1000),
                new GenericStack(AEFluidKey.of(GTMaterials.Ethylene.getFluid()), 144));
        var wildcard = List.of(new GenericStack(AEItemKey.of(CoreAE.WILDCARD.get()), 1));
        buffer.getTerminalPatternInventory().setItemDirect(0, PatternDetailsHelper.encodeProcessingPattern(feed, wildcard));
        yields(h, buffer, List.of(216L));
        logic.setMode(0, 1);
        yields(h, buffer, List.of(144L));
        logic.setMode(0, 2);
        buffer.setPaintingColor(DyeColor.ORANGE.getMapColor().col);
        yields(h, buffer, List.of(144L));
        buffer.setPaintingColor(IPaintable.UNPAINTED_COLOR);
        yields(h, buffer, List.of());
        logic.setSharedInputs(0, true);
        logic.setSharedInputs(1, true);
        yields(h, buffer, List.of(144L, 216L));
        logic.setSharedInputs(1, false);
        yields(h, buffer, List.of(216L));
    }

    private static void yields(GameTestHelper h, MEPatternBufferPartMachine buffer, List<Long> expected) {
        var patterns = buffer.getAvailablePatterns();
        var resin = AEFluidKey.of(GTMaterials.Polyethylene.getFluid());
        var amounts = patterns.stream().flatMap(pattern -> pattern.getOutputs().stream())
                .filter(stack -> stack.what().equals(resin)).map(GenericStack::amount).sorted().toList();
        h.assertTrue(amounts.equals(expected) && patterns == buffer.getAvailablePatterns(),
                "Expected cached polymer yields " + expected + " from connected chambers, got " + amounts);
    }
}
