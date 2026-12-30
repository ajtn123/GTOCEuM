// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.pattern;

import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableElectricMultiblockMachine;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import com.gregtechceu.gtceu.common.data.machines.GCYMMachines;
import com.gregtechceu.gtceu.common.data.machines.GTMultiMachines;
import com.gregtechceu.gtceu.common.machine.multiblock.part.MufflerPartMachine;
import dev.gtoceum.core.MachinePortTest;
import dev.gtoceum.core.api.machine.multiblock.CoilMultiblockMachine;
import dev.gtoceum.core.api.machine.multiblock.IParallelMachine;
import dev.gtoceum.core.api.machine.multiblock.ProductionLineLogic;
import dev.gtoceum.core.common.chemistry.ProcessFitting;
import dev.gtoceum.core.common.data.GTOBlocks;
import dev.gtoceum.core.common.data.GTOMachines;
import dev.gtoceum.core.common.machine.multiblock.part.ProgrammableHatchPartMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import static com.gregtechceu.gtceu.api.GTValues.*;
import static dev.gtoceum.core.api.machine.multiblock.ProductionLineLogic.Layout.*;

/** Use the two GT8 controllers and the same layouts offered by their construction terminal. */
public final class ProductionLinesTest {
    private ProductionLinesTest() {}

    public static void hub(GameTestHelper test) { check(test, true); }
    public static void washing(GameTestHelper test) { check(test, false); }

    private static void check(GameTestHelper test, boolean cracking) {
        var level = test.getLevel();
        var def = (cracking ? GTMultiMachines.CRACKER : GCYMMachines.LARGE_CHEMICAL_BATH).get();
        var plain = (WorkableElectricMultiblockMachine) MachinePortTest.form(test, def, new BlockPos(10, 4, 12));
        var stock = (ProductionLineLogic) plain.getRecipeLogic();
        test.assertTrue(plain.isFormed() && stock.layout() == STANDARD && !stock.threaded(),
                "Standard layout changed");
        if (cracking) {
            plain.cycleActiveRecipeType();
            test.assertTrue(plain.getRecipeTypes().length == 1 && plain.getRecipeType() == GTRecipeTypes.CRACKING_RECIPES.get(),
                    "A standard cracker must never accept pyrolysis");
        }

        var program = GTOMachines.PROGRAMMABLEC_HATCH[IV].get().getBlock();
        var host = (WorkableElectricMultiblockMachine) new FactoryLines(level).formLayout(def,
                test.absolutePos(new BlockPos(23, cracking ? 5 : 14, 24)), cracking ? 2 : 1,
                cracking ? "cracker_hub" : "mega_bath_tank", cracking ? 'R' : 'H', cracking ? 'Q' : 'D',
                program, program, GTMachines.ENERGY_INPUT_HATCH[IV].get().getBlock(),
                GTMachines.AUTO_MAINTENANCE_HATCH.get().getBlock(), GTOMachines.THREAD_HATCH[UV].get().getBlock(),
                GTMachines.ITEM_EXPORT_BUS[IV].get().getBlock(), GTMachines.FLUID_EXPORT_HATCH_4X[IV].get().getBlock(),
                (cracking ? GTOBlocks.NAQUADAH_ALLOY_CASING : GTOBlocks.REINFORCED_STERILE_WATER_PLANT_CASING).get());
        for (var part : java.util.List.copyOf(host.getParts())) {
            if (part instanceof MufflerPartMachine vent && !vent.isFrontFaceFree()) {
                for (var side : Direction.values()) {
                    if (!level.isEmptyBlock(vent.getBlockPos().relative(side))) continue;
                    vent.setFrontFacing(side);
                    break;
                }
                test.assertTrue(vent.isFrontFaceFree(), "No access to exhaust");
            }
        }
        var logic = (ProductionLineLogic) host.getRecipeLogic();
        test.assertTrue(host.isFormed() && logic.layout() == (cracking ? HUB : WASHING)
                        && logic.threaded() && logic.threadLimit() == 4, "The entire paid structure must match");
        test.assertTrue(((IParallelMachine) host).getParallelLimit() ==
                (cracking ? ((CoilMultiblockMachine) host).getCoilParallel() : 1), "Wrong parallel limit");
        host.setBatchEnabled(false);
        host.setOverclockCountLimit(0);
        var hatches = host.getParts().stream().filter(ProgrammableHatchPartMachine.class::isInstance)
                .map(ProgrammableHatchPartMachine.class::cast).toList();
        test.assertTrue(hatches.size() == 2, "Both inputs must be individually programmable");
        var first = hatches.getFirst();
        var second = hatches.getLast();
        first.selectProgram(true);
        second.selectProgram(true);
        second.selectProgram(true);
        test.assertTrue(first.effectiveType(host) == host.getRecipeType() && second.effectiveType(host) ==
                (cracking ? GTRecipeTypes.PYROLYSE_RECIPES.get() : GTRecipeTypes.ORE_WASHER_RECIPES.get()),
                "Incorrect program assignments");
        if (cracking) {
            first.getCircuitSlot().setCurrentCircuit(1);
            first.tank.setFluidInTank(0, GTMaterials.BauxiteSlurry.getFluid(16000));
            first.tank.setFluidInTank(1, GTMaterials.Steam.getFluid(1000));
            second.getCircuitSlot().setCurrentCircuit(1);
            second.getInventory().storage.setStackInSlot(0, new ItemStack(Items.OAK_LOG, 16));
        } else {
            first.getInventory().storage.setStackInSlot(0, new ItemStack(Items.WHITE_CONCRETE_POWDER));
            first.tank.setFluidInTank(0, GTMaterials.Water.getFluid(1000));
            second.getInventory().storage.setStackInSlot(0, ChemicalHelper.get(TagPrefix.crushed, GTMaterials.Tin));
            second.tank.setFluidInTank(0, GTMaterials.DistilledWater.getFluid(100));
        }
        var power = host.getEnergyContainer();
        power.changeEnergy(power.getEnergyCapacity());
        logic.findAndHandleRecipe();
        logic.serverTick();
        test.assertTrue(logic.runningRecipes() == 2 && logic.runningJobs().stream().map(j -> j.getType()).distinct().count() == 2
                && first.tank.isEmpty() && second.tank.isEmpty()
                && first.getInventory().storage.getStackInSlot(0).isEmpty() && second.getInventory().storage.getStackInSlot(0).isEmpty(),
                "Both programs must pay for exactly one recipe, found " + logic.runningJobs().stream().map(j -> j.id).toList());
        var fitting = FactoryLines.part(host, ProcessFitting.class);
        var socket = fitting.getBlockPos();
        test.assertTrue(socket.equals(host.getBlockPos().relative(host.getFrontFacing().getOpposite())),
                "The original controller socket must sit directly behind the new one");
        var oldBlock = fitting.getBlockState();
        int elapsed = logic.getProgress();
        var lookup = level.registryAccess();
        var oldJobs = logic.getSyncDataHolder().serializeNBT(lookup);
        // A downgrade cannot finish the paid parallel jobs on a basic controller.
        stock.getSyncDataHolder().deserializeNBT(lookup, oldJobs.copy());
        stock.serverTick();
        test.assertTrue(stock.isWaiting() && stock.getProgress() == elapsed && stock.runningRecipes() == 2,
                "A basic layout must keep the paid batch paused");
        stock.resetRecipeLogic();
        if (!cracking) {
            // The old washer may have been saved with an incomplete shell. Serialize GT's actual
            // interrupted queue separately from the active Hub case and reload it through the fitting.
            host.invalidateStructure();
            oldJobs = logic.getSyncDataHolder().serializeNBT(lookup);
            test.assertFalse(oldJobs.getBooleanOr("isActive", false), "Interrupted job was still active");
            host.checkAndFormStructure();
            test.assertTrue(logic.runningRecipes() == 2, "A repaired legacy washer lost its interrupted queue");
        }
        oldJobs.remove("paid");
        logic.resetRecipeLogic();
        host.invalidateStructure();
        level.removeBlock(socket, false);
        host.checkAndFormStructure();
        test.assertFalse(host.isFormed(), "Removed fitting still granted upgraded capacity");
        level.setBlockAndUpdate(socket, oldBlock);
        if (host.isFormed()) host.invalidateStructure();
        var restored = (ProcessFitting) level.getBlockEntity(socket);
        var original = new CompoundTag();
        original.put("recipeLogic", oldJobs);
        restored.loadAdditional(original, lookup);
        var saved = restored.getSyncDataHolder().serializeNBT(lookup);
        test.assertTrue(!saved.getCompoundOrEmpty("formerJobs").isEmpty(), "A fitting must hold old paid jobs until reassembly");
        restored.loadAdditional(saved, lookup);
        host.checkAndFormStructure();
        test.assertTrue(host.isFormed() && logic.runningRecipes() == 2 && logic.getProgress() == elapsed
                && restored.getSyncDataHolder().serializeNBT(lookup).getCompoundOrEmpty("formerJobs").isEmpty(),
                "An existing controller must transfer both jobs and their progress exactly once");
        host.invalidateStructure();
        host.checkAndFormStructure();
        test.assertTrue(logic.runningRecipes() == 2 && logic.getProgress() == elapsed,
                "Repair must preserve the paid jobs without duplicate input");
        for (int i = 0; i < 800 && logic.runningRecipes() > 0; i++) {
            power.changeEnergy(power.getEnergyCapacity());
            logic.serverTick();
        }
        test.assertTrue(logic.runningRecipes() == 0, "Restored jobs did not finish");
        var bus = FactoryLines.bus(host, IV, com.gregtechceu.gtceu.api.capability.recipe.IO.OUT).getInventory().storage;
        int product = 0;
        int recovered = 0;
        for (int i = 0; i < bus.getSlots(); i++) {
            var stack = bus.getStackInSlot(i);
            if (stack.is(cracking ? Items.CHARCOAL : Items.WHITE_CONCRETE)) product += stack.getCount();
            if (stack.is(ChemicalHelper.get(TagPrefix.crushedPurified, GTMaterials.Tin).getItem())) recovered += stack.getCount();
        }
        test.assertTrue(cracking ? (product == 20 && FactoryLines.stored(host, GTMaterials.Creosote.getFluid(1)) == 4000
                        && FactoryLines.stored(host, GTMaterials.CrackedBauxiteSlurry.getFluid(1)) == 16000) :
                        (product == 1 && recovered == 1), "Missing or duplicated production");
        test.succeed();
    }
}
