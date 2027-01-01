// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.pattern;

import cc.aoii.chemistry.machine.ChamberRecipeLogic;
import cc.aoii.chemistry.machine.ChamberSchedule.State;
import cc.aoii.chemistry.material.IndustrialGases;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.common.block.CoilBlock;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.machine.multiblock.part.DualHatchPartMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.FluidHatchPartMachine;
import dev.gtoceum.core.FluidTransfers;
import dev.gtoceum.core.common.chemistry.ChamberCharge;
import dev.gtoceum.core.common.chemistry.ChamberInformation;
import dev.gtoceum.core.common.chemistry.ChamberStock;
import dev.gtoceum.core.common.chemistry.ChemicalPlantMachine;
import dev.gtoceum.core.common.data.GTOMachines;
import dev.gtoceum.core.common.data.machines.MultiBlockA;
import dev.gtoceum.core.common.machine.steam.SteamVacuumPumpMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.Arrays;

import static com.gregtechceu.gtceu.api.GTValues.*;

/** Run the actual recipe manager and physical hatches in the headless reactor room. */
public final class ChamberAcceptanceTest {
    private static final DyeColor[] COLORS = {DyeColor.BLUE, DyeColor.ORANGE, DyeColor.LIME, DyeColor.PURPLE,
            DyeColor.RED, DyeColor.YELLOW, DyeColor.GREEN, DyeColor.MAGENTA};
    private final GameTestHelper test;
    private final ChemicalPlantMachine host;
    private final ChamberRecipeLogic logic;
    private final DualHatchPartMachine[] in = new DualHatchPartMachine[16];
    private final FluidHatchPartMachine[] out = new FluidHatchPartMachine[16];
    private final FluidHatchPartMachine reservoir;

    public static void check(GameTestHelper test) {
        var factory = new FactoryLines(test.getLevel());
        var suite = new ChamberAcceptanceTest(test, factory);
        // The 29×23×13 Complex occupies the back of the room. The 5³ Plant fits in front of it.
        var pos = suite.host.getBlockPos().relative(suite.host.getFrontFacing(), 8);
        factory.plantChambers(factory.startPlant(pos));
        suite.hatchLimit();
        suite.scale();
        suite.ambiguousFeed();
        suite.sharedPower();
        suite.sustained();
        suite.retries();
        suite.externalExtraction();
        if (net.neoforged.fml.ModList.get().isLoaded("ae2")) {
            PlantPatternTest.wildcard(test, suite.host, suite.in[0].getBlockPos());
        }
        test.succeed();
    }

    private ChamberAcceptanceTest(GameTestHelper test, FactoryLines factory) {
        this.test = test;
        var level = test.getLevel();
        // Template sockets 0–19 are at depth 12, 38–56 at depth 0. Distinct tiers identify
        // the two physical banks independently of the address logic being tested.
        Block[] ports = new Block[55];
        Arrays.fill(ports, GTBlocks.CASING_PTFE_INERT.get());
        Arrays.fill(ports, 0, 8, GTMachines.DUAL_IMPORT_HATCH[UV].get().getBlock());
        Arrays.fill(ports, 8, 16, GTMachines.FLUID_EXPORT_HATCH[ZPM].get().getBlock());
        ports[16] = GTMachines.FLUID_IMPORT_HATCH[LuV].get().getBlock();
        ports[17] = GTMachines.ENERGY_INPUT_HATCH[LV].get().getBlock();
        ports[18] = GTMachines.AUTO_MAINTENANCE_HATCH.get().getBlock();
        ports[19] = GTOMachines.THREAD_HATCH[UHV].get().getBlock();
        ports[20] = GTMachines.ITEM_EXPORT_BUS[IV].get().getBlock();
        Arrays.fill(ports, 38, 46, GTMachines.DUAL_IMPORT_HATCH[ZPM].get().getBlock());
        Arrays.fill(ports, 46, 54, GTMachines.FLUID_EXPORT_HATCH[LuV].get().getBlock());
        host = (ChemicalPlantMachine) factory.form(MultiBlockA.CHEMICAL_COMPLEX.get(),
                test.absolutePos(new BlockPos(16, 3, 16)), "chemical_complex", 'L', 'B', ports);
        var coils = new ArrayList<BlockPos>();
        for (var cell : host.getDefaultPatternState().getCache().long2ObjectEntrySet()) {
            if (cell.getValue().getBlockState().getBlock() instanceof CoilBlock)
                coils.add(BlockPos.of(cell.getLongKey()));
        }
        host.invalidateStructure();
        for (var coil : coils) level.setBlockAndUpdate(coil, GTBlocks.COIL_NAQUADAH.get().defaultBlockState());
        host.checkAndFormStructure();
        host.setOverclockCountLimit(0);
        host.setBatchEnabled(false);
        logic = host.chambers();
        test.assertTrue(host.isFormed() && logic.installed() == 16 && logic.totalParallels() == 256,
                "UHV thread hatch and 7,200 K coils must give 16 addresses and 256 parallels");
        int frontIn = 0, rearIn = 8, frontOut = 0, rearOut = 8;
        FluidHatchPartMachine service = null;
        for (var part : host.getParts()) {
            if (part instanceof DualHatchPartMachine dual) in[dual.getTier() == ZPM ? frontIn++ : rearIn++] = dual;
            if (part instanceof FluidHatchPartMachine hatch) {
                if (hatch.tank.getHandlerIO() == IO.IN) service = hatch;
                else out[hatch.getTier() == LuV ? frontOut++ : rearOut++] = hatch;
            }
        }
        test.assertTrue(frontIn == 8 && rearIn == 16 && frontOut == 8 && rearOut == 16 && service != null,
                "Each bank requires eight dedicated pairs plus a common pressure reservoir");
        reservoir = service;
        service.setPaintingColor(DyeColor.CYAN.getMapColor().col);
        for (int slot = 0; slot < 16; slot++) {
            int paint = COLORS[slot % 8].getMapColor().col;
            in[slot].setPaintingColor(paint);
            out[slot].setPaintingColor(paint);
            logic.setSharedInputs(slot, false);
            logic.setSharedOutputs(slot, false);
            logic.setEnabled(slot, false);
        }
        var power = host.getEnergyContainer();
        power.changeEnergy(power.getEnergyCapacity());
    }

    /** Compare the scheduler's published draw to the real energy loss, including the last paid tick. */
    private void run(int ticks, long draw) {
        var power = host.getEnergyContainer();
        for (int tick = 1; tick <= ticks; tick++) {
            power.changeEnergy(power.getEnergyCapacity());
            long before = power.getEnergyStored();
            logic.serverTick();
            long spent = before - power.getEnergyStored();
            if (spent != draw || logic.usedPower() != draw)
                test.fail("Tick " + tick + " of " + ticks + " expected " + draw + " EU, spent " + spent +
                        ", controller reported " + logic.usedPower());
        }
    }

    private void forward(int slot, int count) {
        logic.setMode(slot, 1);
        logic.setKelvin(slot, 293);
        logic.setKpa(slot, 600);
        logic.setRequested(slot, count);
        in[slot].getCircuitSlot().setCurrentCircuit(2);
        in[slot].tank.setFluidInTank(0, GTMaterials.NitrogenDioxide.getFluid(2000 * count));
        logic.setEnabled(slot, true);
    }

    private void collect(int slot, FluidStack expected) {
        var tank = out[slot].tank;
        var actual = FluidTransfers.drain(tank, tank.getFluidInTank(0).copy(), false);
        test.assertTrue(actual.is(expected.getFluid()) && actual.getAmount() == expected.getAmount() &&
                        out[slot].tank.isEmpty() && in[slot].tank.isEmpty() && logic.batch(slot) == null,
                "Chamber " + (char) ('A' + slot) + " expected " + expected + " once, received " + actual);
    }

    /** A full LV hatch can fund two 30 EU/t chambers, even with enough energy stored for many ticks. */
    private void hatchLimit() {
        var power = host.getEnergyContainer();
        long full = power.getEnergyStored();
        test.assertTrue(power.getInputVoltage() == 32 && power.getInputAmperage() == 2 &&
                        full == power.getEnergyCapacity() && full > 90,
                "One full LV hatch must supply 64 EU/t");
        forward(0, 1);
        forward(2, 1);
        forward(4, 1);
        logic.findAndHandleRecipe();
        var a = logic.batch(0);
        var c = logic.batch(2);
        test.assertTrue(a != null && c != null && in[0].tank.isEmpty() && in[2].tank.isEmpty() &&
                        logic.state(4) == State.POWER && logic.batch(4) == null && power.getEnergyStored() == full,
                "A and C may pay, but E must wait for nominal power, got " + logic.state(4));
        run(20, 60);
        logic.findAndHandleRecipe();
        test.assertTrue(logic.elapsed(0) == 20 && logic.elapsed(2) == 20 && logic.batch(4) == null &&
                        logic.state(4) == State.POWER && in[4].tank.getFluidInTank(0).getAmount() == 2000 &&
                        out[4].tank.isEmpty(), "A fresh lookup cannot spend E's feed against a 4 EU/t remainder");

        logic.setEnabled(0, false);
        long before = power.getEnergyStored();
        logic.findAndHandleRecipe();
        var e = logic.batch(4);
        test.assertTrue(logic.state(0) == State.PAUSED && logic.batch(0) == a && logic.batch(2) == c &&
                        e != null && logic.elapsed(4) == 0 && in[4].tank.isEmpty() && power.getEnergyStored() == before,
                "Pausing A must admit E once without advancing a job or drawing power");
        run(620, 60);
        collect(2, GTMaterials.DinitrogenTetroxide.getFluid(1000));
        test.assertTrue(logic.batch(0) == a && logic.elapsed(0) == 20 && out[0].tank.isEmpty() &&
                        logic.batch(4) == e && logic.elapsed(4) == 620 && out[4].tank.isEmpty(),
                "Only C should have finished while A was paused");
        logic.setEnabled(0, true);
        run(20, 60);
        collect(4, GTMaterials.DinitrogenTetroxide.getFluid(1000));
        run(600, 30);
        collect(0, GTMaterials.DinitrogenTetroxide.getFluid(1000));
        run(2, 0);
        for (int slot : new int[]{0, 2, 4}) {
            test.assertTrue(out[slot].tank.isEmpty() && logic.batch(slot) == null, "No duplicate delivery after recovery");
            logic.setEnabled(slot, false);
        }

        // The later 256-parallel run requires the normal IV supply.
        var socket = host.getParts().stream().filter(p -> p.getDefinition() == GTMachines.ENERGY_INPUT_HATCH[LV].get())
                .findFirst().orElseThrow().getBlockPos();
        host.invalidateStructure();
        test.getLevel().setBlockAndUpdate(socket, GTMachines.ENERGY_INPUT_HATCH[IV].get().getBlock().defaultBlockState());
        host.checkAndFormStructure();
        test.assertTrue(host.isFormed() && host.getMaxVoltage() == V[IV], "Restore the IV supply for the mixed loads");
        power = host.getEnergyContainer();
        power.changeEnergy(power.getEnergyCapacity());
    }

    private void scale() {
        var nitrogen = IndustrialGases.HighPressureNitrogen;
        reservoir.tank.setFluidInTank(0, nitrogen.getFluid(255000));
        for (int count : new int[] {1, 16, 256}) {
            forward(0, count);
            logic.findAndHandleRecipe();
            var job = logic.batch(0);
            test.assertTrue(job != null && job.parallels == count && job.duration == 640 &&
                            job.data.getIntOr("vessel_kelvin", 0) == 293 && job.data.getIntOr("vessel_kpa", 0) == 600 &&
                            logic.reservedNitrogen() == 1000 * (count - 1) && in[0].tank.isEmpty(),
                    "Fixed operating point, exact feed and one built-in pressure allowance for " + count);
            run(640, 30L * count);
            collect(0, GTMaterials.DinitrogenTetroxide.getFluid(1000 * count));
            test.assertTrue(logic.reservedNitrogen() == 0 && reservoir.tank.getFluidInTank(0).getAmount() == 255000,
                    "The working volume must be released intact after " + count + " charges");
        }
    }

    /** Circuit 2 can dimerize the gas, but the acid route accepts the same gas without any circuit. */
    private void ambiguousFeed() {
        forward(0, 1);
        var tank = in[0].tank;
        tank.setFluidInTank(0, GTMaterials.NitrogenDioxide.getFluid(3000));
        tank.setFluidInTank(1, GTMaterials.NitricAcid.getFluid(1000));
        long energy = host.getEnergyContainer().getEnergyStored();
        logic.findAndHandleRecipe();
        test.assertTrue(logic.state(0) == State.AMBIGUOUS && logic.batch(0) == null && logic.lock(0).isEmpty()
                        && tank.getFluidInTank(0).getAmount() == 3000 && tank.getFluidInTank(1).getAmount() == 1000
                        && host.getEnergyContainer().getEnergyStored() == energy && logic.reservedNitrogen() == 0,
                "An ambiguous inlet must wait without reserving service, power or either liquid, got " + logic.state(0));
        logic.selectRecipe(0, false);
        String dimer = logic.lock(0);
        logic.selectRecipe(0, false);
        String acid = logic.lock(0);
        logic.selectRecipe(0, false);
        test.assertTrue(dimer.endsWith("/dinitrogen_tetroxide_from_dioxide") && acid.endsWith("/fuming_nitric_acid")
                        && logic.lock(0).equals(dimer), "Expected a stable two-recipe cycle, got " + dimer + " and " + acid);
        var gas = GTMaterials.NitrogenDioxide.getFluid(1).getHoverName();
        var residue = Component.translatable("gtoceum_core.chamber.fluid", "1,000", gas);
        test.assertTrue(ChamberStock.describe(logic, 0).contains(
                        Component.translatable("gtoceum_core.chamber.residual", "1", residue)),
                "The locked reaction must leave one bucket of its limiting feed");
        in[0].setPaintingColor(logic.color(1).getMapColor().col);
        test.assertTrue(ChamberStock.describe(logic, 0).contains(
                        Component.translatable("gtoceum_core.chamber.feed_limit", gas, "0")),
                "A repaint must immediately remove another chamber's feed from the quote");
        in[0].setPaintingColor(logic.color(0).getMapColor().col);
        logic.findAndHandleRecipe();
        var paid = logic.batch(0);
        test.assertTrue(paid != null && paid.id.toString().equals(dimer) && logic.elapsed(0) == 0
                        && tank.getFluidInTank(0).getAmount() == 1000 && tank.getFluidInTank(1).getAmount() == 1000,
                "Locking dimerization must take just two buckets of gas");
        run(1, 30);
        modePreview(dimer);
        logic.setRequested(0, 2);
        logic.setKelvin(0, 340);
        logic.setKpa(0, 250);
        test.assertTrue(Component.translatable("gtoceum_core.chamber.requested_cost", "2", "960", "30", "28,800")
                        .equals(ChamberInformation.requestedCost(logic, 0)) &&
                        Component.translatable("gtoceum_core.chamber.job_cost", "1", "640", "19,200")
                                .equals(ChamberInformation.paidCost(logic.batch(0))) && logic.reservedNitrogen() == 0,
                "Editing the next setpoint must not reprice the paid charge or reserve service gas");
        logic.setRequested(0, 1);
        logic.setKelvin(0, 293);
        logic.setKpa(0, 600);
        logic.selectRecipe(0, false);
        test.assertTrue(logic.lock(0).equals(acid) && logic.batch(0) == paid && logic.elapsed(0) == 1,
                "Changing the next selection rewrote the paid batch");
        // Remove both unpaid feeds. The current batch still owes exactly one bucket of tetroxide.
        tank.setFluidInTank(0, FluidStack.EMPTY);
        tank.setFluidInTank(1, FluidStack.EMPTY);
        run(639, 30);
        collect(0, GTMaterials.DinitrogenTetroxide.getFluid(1000));
        test.assertTrue(logic.lock(0).equals(acid), "The new lock must survive delivery of the old batch");
        logic.selectRecipe(0, true);
    }

    /** A paid reactor job can finish after a mode change, but it is no polymerizer preview. */
    private void modePreview(String dimer) {
        var paid = logic.batch(0);
        var charge = new ChamberCharge(logic, 0);
        var lines = charge.get();
        var cost = ChamberInformation.paidCost(paid);
        long energy = host.getEnergyContainer().getEnergyStored();
        test.assertTrue(!lines.isEmpty() && logic.preview(0) != null, "Quote the selected reactor charge");
        logic.setMode(0, 2);
        var stock = ChamberStock.describe(logic, 0);
        test.assertTrue(logic.lock(0).equals(dimer) && logic.nextTemplate(0) == null && logic.preview(0) == null &&
                        charge.get().isEmpty() && ChamberInformation.requestedCost(logic, 0) == null &&
                        stock.size() == 1 && stock.contains(Component.translatable("gtoceum_core.chamber.state.unavailable")),
                "Keep the reactor lock but hide its feed, yield and operating point in polymerizer mode");
        logic.setEnabled(0, false);
        logic.findAndHandleRecipe();
        logic.selectRecipe(0, true);
        test.assertTrue(logic.state(0) == State.PAUSED && logic.lock(0).isEmpty() && logic.nextTemplate(0) == null &&
                        charge.get().isEmpty() && ChamberStock.describe(logic, 0).isEmpty() &&
                        ChamberInformation.requestedCost(logic, 0) == null,
                "Automatic selection must not report a missing lock or quote the old paid recipe");
        logic.setMode(0, 1);
        test.assertTrue(logic.lock(0).isEmpty() && lines.equals(charge.get()) && logic.preview(0) != null,
                "Restoring reactor mode should recover the paused preview without creating a lock");
        logic.selectRecipe(0, false);
        logic.setEnabled(0, true);
        test.assertTrue(logic.lock(0).equals(dimer) && logic.batch(0) == paid && logic.elapsed(0) == 1 &&
                        cost.equals(ChamberInformation.paidCost(logic.batch(0))) &&
                        host.getEnergyContainer().getEnergyStored() == energy,
                "Changing modes and restoring the lock must preserve the original paid job and power");
    }

    /** A and C have both paid. A depleted hatch can supply just one of their 30 EU ticks at a time. */
    private void sharedPower() {
        forward(0, 1);
        forward(2, 1);
        logic.findAndHandleRecipe();
        test.assertTrue(logic.batch(0) != null && logic.batch(2) != null &&
                        in[0].tank.isEmpty() && in[2].tank.isEmpty(),
                "Both charges must be paid before the power cut");
        var power = host.getEnergyContainer();
        power.changeEnergy(-power.getEnergyStored());
        int last = -1;
        for (int tick = 1; tick <= 8; tick++) {
            int a = logic.elapsed(0), c = logic.elapsed(2);
            power.changeEnergy(30);
            logic.serverTick();
            int winner = logic.elapsed(0) == a + 1 ? 0 : 2;
            test.assertTrue(power.getEnergyStored() == 0 && logic.usedPower() == 30 &&
                            logic.elapsed(0) == a + (winner == 0 ? 1 : 0) &&
                            logic.elapsed(2) == c + (winner == 2 ? 1 : 0) &&
                            logic.state(winner) == State.RUNNING && logic.state(2 - winner) == State.POWER &&
                            winner != last, "One paid chamber must advance in turn on shared power tick " + tick);
            last = winner;
        }
        run(636, 60);
        collect(0, GTMaterials.DinitrogenTetroxide.getFluid(1000));
        collect(2, GTMaterials.DinitrogenTetroxide.getFluid(1000));
        run(1, 0);
    }

    private static boolean polymer(int slot) {
        // The same color on the far wall runs the other recipe map.
        return (slot < 8) == (slot % 2 != 0);
    }

    /** Four consecutive polymer cycles must finish alongside one longer dimerization in each paired color. */
    private void sustained() {
        for (int slot = 0; slot < 16; slot++) {
            int count = slot + 1;
            if (polymer(slot)) {
                logic.setMode(slot, 2);
                logic.setRequested(slot, count);
                in[slot].getCircuitSlot().setCurrentCircuit(1);
                in[slot].tank.setFluidInTank(0, GTMaterials.Oxygen.getFluid(4000 * count));
                in[slot].tank.setFluidInTank(1, GTMaterials.Ethylene.getFluid(576 * count));
                logic.setEnabled(slot, true);
            } else forward(slot, count);
            logic.selectRecipe(slot, false);
        }
        logic.findAndHandleRecipe();
        for (int slot = 0; slot < 16; slot++) {
            var batch = logic.batch(slot);
            String path = polymer(slot) ? "/polyethylene_from_oxygen" : "/dinitrogen_tetroxide_from_dioxide";
            test.assertTrue(batch != null && batch.parallels == slot + 1 && logic.lock(slot).endsWith(path),
                    "Dedicated mode and parallel count for " + (char) ('A' + slot) + " in state " + logic.state(slot));
        }
        // 68 reactor charges across eight regulators and 68 simultaneous polymer charges.
        ChemistryLoadTest.sizes("mixed_16", host);
        var start = ChemistryLoadTest.Sample.now();
        for (int cycle = 1; cycle <= 4; cycle++) {
            test.assertTrue(logic.reservedNitrogen() == 60000, "Active pressure demand before cycle " + cycle);
            run(160, 4080);
            for (int slot = 0; slot < 16; slot++) {
                int expected = polymer(slot) ? cycle * 216 * (slot + 1) : cycle == 4 ? 1000 * (slot + 1) : 0;
                test.assertTrue(out[slot].tank.getFluidInTank(0).getAmount() == expected,
                        "Output of " + (char) ('A' + slot) + " after cycle " + cycle);
            }
        }
        start.report("mixed_16", 640, 640L * 4080);
        for (int slot = 0; slot < 16; slot++) {
            collect(slot, polymer(slot) ? GTMaterials.Polyethylene.getFluid(864 * (slot + 1))
                    : GTMaterials.DinitrogenTetroxide.getFluid(1000 * (slot + 1)));
            logic.setEnabled(slot, false);
            logic.selectRecipe(slot, true);
        }
        test.assertTrue(logic.reservedNitrogen() == 0 && logic.scopedHandlers() == null && logic.scopedType() == null,
                "Completed mixed load leaked pressure or a temporary recipe view");
    }

    /** Two pressurized chambers share one remaining regulator volume while a third loses its pump. */
    private void retries() {
        var level = test.getLevel();
        var pos = host.getBlockPos().relative(host.getFrontFacing());
        test.assertTrue(level.isEmptyBlock(pos), "Vacuum pump requires a free controller face");
        level.setBlockAndUpdate(pos, GTOMachines.STEAM_VACUUM_PUMP.first().get().getBlock().defaultBlockState());
        try {
            var pump = (SteamVacuumPumpMachine) MetaMachine.getMachine(level, pos);
            var nitrogen = IndustrialGases.HighPressureNitrogen;
            reservoir.tank.setFluidInTank(0, nitrogen.getFluid(2000));
            forward(0, 2);
            forward(8, 2);
            logic.setMode(1, 1);
            logic.setKelvin(1, 510);
            logic.setKpa(1, 80);
            logic.setRequested(1, 1);
            in[1].getCircuitSlot().setCurrentCircuit(22);
            in[1].tank.setFluidInTank(0, GTMaterials.DinitrogenTetroxide.getFluid(1000));
            logic.setEnabled(1, true);
            logic.findAndHandleRecipe();
            test.assertTrue(logic.state(1) == State.VACUUM && in[1].tank.getFluidInTank(0).getAmount() == 1000 &&
                            logic.reservedNitrogen() == 2000, "A cold pump must block only the vacuum order");
            for (int i = 0; i < 60; i++) pump.updateVacuum(true);
            logic.findAndHandleRecipe();
            run(1, 150);
            test.assertTrue(logic.reservedVacuum() == 20 && logic.elapsed(1) == 1, "Start the assisted reverse order");

            pump.updateVacuum(false);
            reservoir.tank.setFluidInTank(0, nitrogen.getFluid(1000));
            run(8, 60);
            test.assertTrue(logic.elapsed(0) == 5 && logic.elapsed(8) == 5 && logic.reservedNitrogen() == 1000 &&
                            logic.state(1) == State.VACUUM && logic.elapsed(1) == 1,
                    "Rotate scarce pressure between A and I while B waits for its own pump");
            var power = host.getEnergyContainer();
            power.changeEnergy(-power.getEnergyStored());
            logic.serverTick();
            test.assertTrue(logic.elapsed(0) == 5 && logic.elapsed(8) == 5 && logic.usedPower() == 0 &&
                            logic.state(0) == State.POWER && logic.state(8) == State.POWER,
                    "An empty energy hatch must pause both paid charges");

            var snapshot = logic.getSyncDataHolder().serializeNBT(level.registryAccess());
            host.invalidateStructure();
            logic.getSyncDataHolder().deserializeNBT(level.registryAccess(), snapshot);
            host.checkAndFormStructure();
            test.assertTrue(host.isFormed() && logic.requiredVacuum(1) == 20 && logic.requiredNitrogen(8) == 1000,
                    "A re-formed controller must recover the charged services");
            out[0].tank.setFluidInTank(0, GTMaterials.Oxygen.getFluid(1));
            reservoir.tank.setFluidInTank(0, nitrogen.getFluid(2000));
            pump.updateVacuum(true);
            pump.updateVacuum(true);
            logic.setEnabled(8, false);
            run(3, 90);
            test.assertTrue(logic.reservedNitrogen() == 1000 && logic.elapsed(8) == 5 && logic.state(8) == State.PAUSED,
                    "Paused I must release its pressure without losing its paid feed");
            logic.setEnabled(8, true);
            run(110, 150); // B has now run exactly 114 assisted ticks.
            collect(1, GTMaterials.NitrogenDioxide.getFluid(2000));
            run(522, 120); // A has run 640 ticks. Its outlet was filled after payment.
            test.assertTrue(logic.finished(0) && logic.state(0) == State.OUTPUT && logic.reservedNitrogen() == 1000 &&
                            logic.reservedVacuum() == 0, "Only I may still require service");
            run(3, 60);
            collect(8, GTMaterials.DinitrogenTetroxide.getFluid(2000));
            for (int retry = 0; retry < 3; retry++) {
                logic.markLastRecipeDirty();
                run(1, 0);
                test.assertTrue(logic.state(0) == State.OUTPUT && logic.reservedNitrogen() == 0 &&
                                out[0].tank.getFluidInTank(0).getAmount() == 1,
                        "Retrying a full destination must leave the stored products and blocker intact");
            }
            FluidTransfers.drain(out[0].tank, out[0].tank.getFluidInTank(0).copyWithAmount(1), false);
            logic.markLastRecipeDirty();
            run(2, 0);
            test.assertTrue(logic.batch(0) == null && out[0].tank.getFluidInTank(0).getAmount() == 2000 &&
                            reservoir.tank.getFluidInTank(0).getAmount() == 2000,
                    "A must export its paid products once without consuming service gas");
        } finally {
            level.removeBlock(pos, false);
        }
    }

    /** An external pipe takes A's product between B's simulated selection and the committing lookup. */
    private void externalExtraction() {
        logic.setSource(1, 1);
        logic.setKpa(1, 100);
        logic.setRequested(1, 2);
        logic.selectRecipe(1, false);
        test.assertTrue(logic.lock(1).endsWith("/nitrogen_dioxide_from_tetroxide"), "Link B to A's paid product");
        var feed = GTMaterials.DinitrogenTetroxide.getFluid(1).getHoverName();
        test.assertTrue(ChamberStock.describe(logic, 1).contains(
                        Component.translatable("gtoceum_core.chamber.feed_limit", feed, "2")),
                "B must count A's linked product exactly once");
        collect(0, GTMaterials.DinitrogenTetroxide.getFluid(2000));
        test.assertTrue(ChamberStock.describe(logic, 1).contains(
                        Component.translatable("gtoceum_core.chamber.feed_limit", feed, "0")),
                "B must no longer see the product withdrawn by the pipe");
        logic.findAndHandleRecipe();
        test.assertTrue(logic.batch(1) == null && out[1].tank.isEmpty(), "The pipe already owns the first batch");
        forward(0, 2);
        logic.findAndHandleRecipe();
        run(640, 60);
        test.assertTrue(out[0].tank.isEmpty() && logic.batch(1) != null && logic.batch(1).parallels == 2,
                "Transfer only the replacement batch over the physical link");
        run(120, 60);
        collect(1, GTMaterials.NitrogenDioxide.getFluid(4000));
        run(2, 0);
        test.assertTrue(out[0].tank.isEmpty() && out[1].tank.isEmpty(), "A completed link cannot deliver twice");
    }
}
