// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.pattern;

import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.machine.multiblock.CoilWorkableElectricMultiblockMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.PartAbility;
import com.gregtechceu.gtceu.common.block.CoilBlock;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.machines.GTMultiMachines;
import com.gregtechceu.gtceu.common.machine.multiblock.part.FluidHatchPartMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.MufflerPartMachine;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.MachinePortTest;
import dev.gtoceum.core.common.data.GTOBlocks;
import dev.gtoceum.core.common.data.machines.MultiBlockA;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Block;

import java.util.HashMap;
import java.util.Map;

import static com.gregtechceu.gtceu.api.GTValues.HV;
import static com.gregtechceu.gtceu.api.GTValues.IV;

/** Exercise both cracker modifiers and the blast furnace floor through the normal paid recipe path. */
public final class CoilPowerTest {
    private CoilPowerTest() {}

    public static void check(GameTestHelper test) {
        GtoceumCore.LOGGER.info("Testing coil power on the GT cracker");
        crack(test, (CoilWorkableElectricMultiblockMachine) MachinePortTest.form(test,
                GTMultiMachines.CRACKER.get(), new BlockPos(16, 3, 16)));
        GtoceumCore.LOGGER.info("Testing coil power on the Large Cracker");
        var large = new FactoryLines(test.getLevel()).form(MultiBlockA.LARGE_CRACKER.get(),
                test.absolutePos(new BlockPos(44, 4, 16)), "large_cracker", '~', 'a',
                GTMachines.ITEM_IMPORT_BUS[HV].get().getBlock(), GTMachines.FLUID_IMPORT_HATCH_4X[IV].get().getBlock(),
                GTMachines.FLUID_EXPORT_HATCH[HV].get().getBlock(), GTMachines.ENERGY_INPUT_HATCH[HV].get().getBlock(),
                GTMachines.AUTO_MAINTENANCE_HATCH.get().getBlock(), GTBlocks.CASING_STAINLESS_CLEAN.get());
        crack(test, (CoilWorkableElectricMultiblockMachine) large);

        GtoceumCore.LOGGER.info("Testing coil power on the Electric Blast Furnace");
        var blast = (CoilWorkableElectricMultiblockMachine) MachinePortTest.form(test,
                GTMultiMachines.ELECTRIC_BLAST_FURNACE.get(), new BlockPos(26, 3, 16));
        fit(test, blast);
        var feed = FactoryLines.input(blast).getInventory().storage;
        feed.setStackInSlot(0, ChemicalHelper.get(TagPrefix.dust, GTMaterials.Aluminium));
        run(test, blast, "gtceu:electric_blast_furnace/blast_aluminium", 120, 1);
        var ingot = FactoryLines.bus(blast, HV, IO.OUT).getInventory().storage.getStackInSlot(0);
        test.assertTrue(feed.getStackInSlot(0).isEmpty() && ingot.getCount() == 1 &&
                        ingot.is(ChemicalHelper.get(TagPrefix.ingot, GTMaterials.Aluminium).getItem()),
                "One aluminium dust must produce one ingot at the powered minimum");
    }

    private static void crack(GameTestHelper test, CoilWorkableElectricMultiblockMachine host) {
        fit(test, host);
        var tank = host.getParts().stream().filter(FluidHatchPartMachine.class::isInstance)
                .map(FluidHatchPartMachine.class::cast).filter(h -> h.tank.getHandlerIO() == IO.IN)
                .findFirst().orElseThrow().tank;
        tank.setFluidInTank(0, GTMaterials.BauxiteSlurry.getFluid(16000));
        tank.setFluidInTank(1, GTMaterials.Steam.getFluid(1000));
        run(test, host, "gtceu:cracker/cracked_bauxite_slurry", 480, 96);
        test.assertTrue(tank.isEmpty() && FactoryLines.stored(host, GTMaterials.CrackedBauxiteSlurry.getFluid(1)) == 16000,
                "Both crackers must retain the full 16,000 mB slurry charge");
    }

    /** Keep the preview's sockets. Give every controller the same coils, HV supply and no overclocks. */
    private static void fit(GameTestHelper test, CoilWorkableElectricMultiblockMachine host) {
        test.assertTrue(host.isFormed(), "Base structure " + host.getDefaultPatternState().getErrors());
        var ports = Map.of(PartAbility.INPUT_ENERGY, GTMachines.ENERGY_INPUT_HATCH[HV],
                PartAbility.IMPORT_FLUIDS, GTMachines.FLUID_IMPORT_HATCH_4X[IV],
                PartAbility.EXPORT_FLUIDS, GTMachines.FLUID_EXPORT_HATCH[HV],
                PartAbility.IMPORT_ITEMS, GTMachines.ITEM_IMPORT_BUS[HV],
                PartAbility.EXPORT_ITEMS, GTMachines.ITEM_EXPORT_BUS[HV],
                PartAbility.MAINTENANCE, GTMachines.AUTO_MAINTENANCE_HATCH);
        var changes = new HashMap<BlockPos, Block>();
        for (var cell : host.getDefaultPatternState().getCache().long2ObjectEntrySet()) {
            var old = cell.getValue().getBlockState().getBlock();
            var pos = BlockPos.of(cell.getLongKey());
            if (old instanceof CoilBlock) changes.put(pos, GTOBlocks.ETERNITY_COIL_BLOCK.get());
            else for (var port : ports.entrySet()) {
                if (!port.getKey().isApplicable(old)) continue;
                changes.put(pos, port.getValue().get().getBlock());
                break;
            }
        }
        host.invalidateStructure();
        var level = test.getLevel();
        changes.forEach((pos, block) -> level.setBlockAndUpdate(pos, block.defaultBlockState()));
        host.checkAndFormStructure();
        test.assertTrue(host.isFormed() && host.getCoilTier() > 8 && host.getCoilType().getCoilTemperature() == 96000,
                "Eternity coils must exceed the cracker discount cap and reach the blast floor");
        // Rotating a vent immediately rechecks the structure and sorts the controller's live parts list.
        var vents = host.getParts().stream().filter(MufflerPartMachine.class::isInstance)
                .map(MufflerPartMachine.class::cast).toList();
        for (var vent : vents) {
            if (vent.isFrontFaceFree()) continue;
            for (var side : Direction.values()) {
                if (!level.isEmptyBlock(vent.getBlockPos().relative(side))) continue;
                vent.setFrontFacing(side);
                break;
            }
            test.assertTrue(vent.isFrontFaceFree(), "The muffler requires open air");
        }
        test.assertTrue(host.isFormed(), "Opening the muffler broke " + host.getDefinition().getId());
        host.setOverclockCountLimit(0);
        host.setBatchEnabled(false);
        FactoryLines.input(host).getCircuitSlot().setCurrentCircuit(1);
    }

    private static void run(GameTestHelper test, CoilWorkableElectricMultiblockMachine host, String id,
                            int rated, int expected) {
        var logic = host.getRecipeLogic();
        var power = host.getEnergyContainer();
        logic.findAndHandleRecipe();
        test.assertTrue(power.getEnergyStored() == 0 && logic.isIdle(), id + " started without power");
        power.changeEnergy(power.getEnergyCapacity());
        logic.findAndHandleRecipe();
        var source = logic.getLastOriginRecipe();
        test.assertTrue(logic.isWorking() && source != null && source.id.toString().equals(id) &&
                        source.getInputEUt().getTotalEU() == rated && logic.getMaxProgress() == source.duration &&
                        logic.getLastRecipe().getInputEUt().getTotalEU() == expected,
                host.getDefinition().getId() + " must run " + id + " at " + expected + " EU/t");
        for (int tick = 1; tick <= source.duration; tick++) {
            power.changeEnergy(power.getEnergyCapacity());
            long before = power.getEnergyStored();
            logic.serverTick();
            long spent = before - power.getEnergyStored();
            if (spent != expected) test.fail(id + " tick " + tick + " charged " + spent + " EU");
        }
        test.assertTrue(logic.isIdle(), id + " must finish in " + source.duration + " paid ticks");
    }
}
