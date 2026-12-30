// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.pattern;

import cc.aoii.chemistry.machine.ChamberRecipeLogic;
import cc.aoii.chemistry.machine.ChamberSchedule.State;
import cc.aoii.chemistry.material.IndustrialGases;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic;
import com.gregtechceu.gtceu.api.sync_system.ClassSyncData;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.machine.multiblock.part.ControlPartMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.FluidHatchPartMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.ItemBusPartMachine;
import dev.gtoceum.core.common.chemistry.ChemicalPlantMachine;
import dev.gtoceum.core.common.data.machines.MultiBlockA;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.List;
import java.util.function.Consumer;

import static com.gregtechceu.gtceu.api.GTValues.*;

/** The same two paid orders must survive a fresh controller and a full server restart. */
public final class PlantRecoveryTest {
    private final ServerLevel level;
    private final ChemicalPlantMachine plant;
    private final ChamberRecipeLogic logic;
    private final ControlPartMachine control;
    private final FluidHatchPartMachine gas, water, service;
    private final ItemBusPartMachine dust;

    public static void check(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(8, 4, 8));
        reload(test, prepare(level, pos), loaded -> verify(level, pos, true));
    }

    static void reload(GameTestHelper test, ChemicalPlantMachine old, Consumer<ChemicalPlantMachine> check) {
        var level = test.getLevel();
        var pos = old.getBlockPos();
        var saved = old.saveWithFullMetadata(level.registryAccess());
        var state = old.getBlockState();
        level.removeBlockEntity(pos);
        var loaded = (ChemicalPlantMachine) BlockEntity.loadStatic(pos, state, saved, level.registryAccess());
        require(loaded != null && loaded != old, "Could not restore the Chemical Plant");
        require(!attached(loaded), "A deserialized Plant cannot already have live chamber ports");
        level.setBlockEntity(loaded);
        // Let normal onLoad and the delayed multiblock check rebuild the live port views.
        test.runAfterDelay(6, () -> {
            require(MetaMachine.getMachine(level, pos) == loaded, "Replaced controller disappeared");
            check.accept(loaded);
            test.succeed();
        });
    }

    public static ChemicalPlantMachine prepare(ServerLevel level, BlockPos pos) {
        var plant = (ChemicalPlantMachine) new FactoryLines(level).form(MultiBlockA.CHEMICAL_PLANT.get(), pos,
                "chemical_plant", 'a', 'b', GTMachines.CONTROL_HATCH.getBlock(),
                GTMachines.ITEM_IMPORT_BUS[IV].get().getBlock(), GTMachines.ITEM_EXPORT_BUS[IV].get().getBlock(),
                GTMachines.FLUID_IMPORT_HATCH[IV].get().getBlock(), GTMachines.FLUID_IMPORT_HATCH[HV].get().getBlock(),
                GTMachines.FLUID_IMPORT_HATCH[MV].get().getBlock(), GTMachines.FLUID_EXPORT_HATCH_4X[IV].get().getBlock(),
                GTMachines.ENERGY_INPUT_HATCH[IV].get().getBlock(), GTMachines.AUTO_MAINTENANCE_HATCH.get().getBlock(),
                GTBlocks.CASING_PTFE_INERT.get());
        plant.setOverclockCountLimit(0);
        plant.setBatchEnabled(false);
        new PlantRecoveryTest(level, plant).start();
        return plant;
    }

    // GT saves the formed flag. Only the server's structure check attaches the new hatches
    // and reconstructs the working chamber views from the paid orders.
    static boolean attached(ChemicalPlantMachine plant) {
        return plant.isFormed() && plant.chambers().installed() > 0;
    }

    public static void verify(ServerLevel level, BlockPos pos, boolean restart) {
        var plant = (ChemicalPlantMachine) MetaMachine.getMachine(level, pos);
        require(plant != null && attached(plant), "Saved plant failed to reform and attach its chamber ports");
        var suite = new PlantRecoveryTest(level, plant);
        suite.stopped();
        if (restart) suite.resume();
    }

    private PlantRecoveryTest(ServerLevel level, ChemicalPlantMachine plant) {
        this.level = level;
        this.plant = plant;
        logic = plant.chambers();
        control = FactoryLines.part(plant, ControlPartMachine.class);
        dust = FactoryLines.input(plant);
        gas = inlet(IV);
        water = inlet(HV);
        service = inlet(MV);
    }

    private FluidHatchPartMachine inlet(int tier) {
        return plant.getParts().stream().filter(FluidHatchPartMachine.class::isInstance)
                .map(FluidHatchPartMachine.class::cast)
                .filter(p -> p.tank.getHandlerIO() == IO.IN && p.getTier() == tier).findFirst().orElseThrow();
    }

    private static void require(boolean valid, String problem) {
        if (!valid) throw new IllegalStateException(problem);
    }

    private void signal(boolean high) {
        var pos = control.getBlockPos().relative(control.getFrontFacing());
        if (high) {
            require(level.isEmptyBlock(pos), "The control hatch must face outwards");
            level.setBlockAndUpdate(pos, Blocks.REDSTONE_BLOCK.defaultBlockState());
        } else {
            level.removeBlock(pos, false);
        }
        require(control.getInputSignal() == (high ? 15 : 0) && logic.isWorkingEnabled() != high,
                "Redstone change did not reach the plant");
    }

    private void run(int ticks) {
        var power = plant.getEnergyContainer();
        for (int i = 0; i < ticks; i++) {
            power.changeEnergy(power.getEnergyCapacity());
            logic.serverTick();
        }
    }

    private void feed(int count) {
        var inventory = dust.getInventory().storage;
        inventory.insertItem(0, ChemicalHelper.get(TagPrefix.dust, GTMaterials.SodiumHydroxide, 2 * count), false);
        inventory.insertItem(1, ChemicalHelper.get(TagPrefix.dust, GTMaterials.Silicon, count), false);
        water.tank.setFluidInTank(0, GTMaterials.Water.getFluid(288 * count));
    }

    private void remaining(int count) {
        var inventory = dust.getInventory().storage;
        require(inventory.getStackInSlot(0).getCount() == 2 * count && inventory.getStackInSlot(1).getCount() == count
                        && water.tank.getFluidInTank(0).getAmount() == 288 * count && gas.tank.isEmpty(),
                "Expected exactly " + count + " unpaid silica sol charges");
    }

    private void start() {
        // The first socket is at the back of the blueprint.
        control.setFrontFacing(plant.getFrontFacing().getOpposite());
        control.setRedstoneMode(true);
        gas.setPaintingColor(logic.color(0).getMapColor().col);
        water.setPaintingColor(logic.color(1).getMapColor().col);
        service.setPaintingColor(DyeColor.CYAN.getMapColor().col);
        plant.getEnergyContainer().changeEnergy(plant.getEnergyContainer().getEnergyCapacity());
        logic.setEnabled(1, false);
        logic.setRequested(0, 2);
        logic.setKelvin(0, 293);
        logic.setKpa(0, 600);
        dust.getCircuitSlot().setCurrentCircuit(2);
        gas.tank.setFluidInTank(0, GTMaterials.NitrogenDioxide.getFluid(4000));
        service.tank.setFluidInTank(0, IndustrialGases.HighPressureNitrogen.getFluid(1000));
        signal(true);
        logic.findAndHandleRecipe();
        run(2);
        require(logic.isSuspend() && logic.batch(0) == null && logic.reservedNitrogen() == 0
                        && gas.tank.getFluidInTank(0).getAmount() == 4000,
                "A stopped plant reserved service gas or charged an inlet");
        signal(false);
        logic.selectRecipe(0, false);
        logic.findAndHandleRecipe();
        run(1);
        require(logic.elapsed(0) == 1 && gas.tank.isEmpty() && logic.reservedNitrogen() == 1000,
                "First redstone release did not pay two charges in chamber A");
        logic.interruptRecipe();
        logic.onRecipeFinish();
        run(2);
        require(logic.isSuspend() && logic.elapsed(0) == 1 && logic.usedPower() == 0 && logic.reservedNitrogen() == 0,
                "An immediate stop lost progress or retained a reservation");
        logic.setWorkingEnabled(true);
        run(1);
        logic.setEnabled(0, false);
        // Change the next order while its predecessor is paused.
        logic.setRequested(0, 1);
        logic.setKpa(0, 100);
        dust.getCircuitSlot().setCurrentCircuit(0);
        feed(1);
        logic.setEnabled(1, true);
        logic.selectRecipe(1, false);
        logic.findAndHandleRecipe();
        require(logic.batch(1) != null, "B could not use the lanes released by A");
        logic.setSharedOutputs(1, false);
        signal(true);
        run(logic.batch(1).duration + 1);
        stopped();
        service.tank.setFluidInTank(0, IndustrialGases.HighPressureNitrogen.getFluid(999));
        require(logic.nitrogen() == 999 && logic.reservedNitrogen() == 0 && logic.requiredNitrogen(0) == 1000,
                "Suspended Plant reported an old supply or changed its paid pressure requirement");
        service.tank.setFluidInTank(0, IndustrialGases.HighPressureNitrogen.getFluid(1000));
    }

    private void stopped() {
        require(logic.state(0) == State.PAUSED && logic.state(1) == State.PAUSED
                        && logic.nitrogen() == 1000 && logic.reservedNitrogen() == 0,
                "Saved Plant must show paused orders and the live, unreserved pressure supply");
        require(control.getInputSignal() == 15 && logic.isSuspend() && logic.finished(1) && !logic.sharedOutputs(1)
                        && logic.lock(1).endsWith("/silicasol"), "B lost its finished order or export restriction");
        var order = logic.batch(0);
        require(order != null && order.parallels == 2 && order.data.getIntOr("vessel_kpa", 0) == 600
                        && logic.lock(0).endsWith("/dinitrogen_tetroxide_from_dioxide") && logic.elapsed(0) == 2
                        && !logic.enabled(0) && logic.requested(0) == 1 && logic.kpa(0) == 100
                        && logic.requiredNitrogen(0) == 1000, "A lost its paused charge, pressure or next request");
        var mirrors = List.of("lastRecipe", "lastUnrolledRecipe", "lastOriginRecipe");
        var saved = logic.getSyncDataHolder().serializeNBT(level.registryAccess());
        require(saved.contains("paid") && mirrors.stream().noneMatch(saved::contains),
                "Chamber probes duplicated paid recipes in the world save");
        require(ClassSyncData.getClassData(RecipeLogic.class).getServerSaveFields().keySet().containsAll(mirrors)
                        && ClassSyncData.getClassData(ChamberRecipeLogic.class).getClientSyncFields()
                        .containsKey("lastUnrolledRecipe"), "Plant persistence changed ordinary GT saves or probe sync");
        require(logic.getLastRecipe() == order && logic.getLastUnrolledRecipe() == order
                        && logic.getLastOriginRecipe() != null && logic.getLastOriginRecipe().id.equals(order.id)
                        && logic.getProgress() == logic.elapsed(0) && logic.getMaxProgress() == order.duration,
                "The stopped controller must display A's paid job before the first resumed tick");
        var power = plant.getEnergyContainer();
        long before = power.getEnergyStored();
        for (int i = 0; i < 3; i++) logic.serverTick();
        require(power.getEnergyStored() == before && logic.usedPower() == 0 && logic.reservedNitrogen() == 0
                        && logic.elapsed(0) == 2 && service.tank.getFluidInTank(0).getAmount() == 1000
                        && FactoryLines.stored(plant, GTMaterials.DinitrogenTetroxide.getFluid(1)) == 0,
                "A stopped plant consumed resources or delivered prematurely");
        remaining(0);
        FactoryLines.checkProducts(plant, 0);
    }

    private void resume() {
        logic.setSharedOutputs(1, true);
        run(1);
        FactoryLines.checkProducts(plant, 0);
        signal(false);
        logic.markLastRecipeDirty();
        run(1);
        require(logic.batch(1) == null && logic.usedPower() == 0 && logic.elapsed(0) == 2,
                "Delivering held products repeated work or advanced paused A");
        FactoryLines.checkProducts(plant, 1);

        // Redstone during an active batch lets it finish, but must leave the next charge untouched.
        feed(2);
        logic.findAndHandleRecipe();
        require(logic.batch(1) != null, "B did not accept a fresh batch");
        signal(true);
        run(logic.batch(1).duration + 2);
        require(logic.isSuspend() && logic.batch(1) == null, "A redstone stop admitted a queued batch");
        remaining(1);
        FactoryLines.checkProducts(plant, 2);
        signal(false);
        logic.findAndHandleRecipe();
        require(logic.batch(1) != null, "B did not resume on falling signal");
        run(logic.batch(1).duration + 1);
        remaining(0);
        FactoryLines.checkProducts(plant, 3);

        service.tank.setFluidInTank(0, IndustrialGases.HighPressureNitrogen.getFluid(999));
        logic.setEnabled(0, true);
        run(2);
        require(logic.state(0) == State.NITROGEN && logic.elapsed(0) == 2 && logic.usedPower() == 0,
                "Edited settings bypassed the old pressure requirement");
        service.tank.setFluidInTank(0, IndustrialGases.HighPressureNitrogen.getFluid(1000));
        run(logic.batch(0).duration - 2);
        require(logic.batch(0) == null && logic.batch(1) == null && logic.reservedNitrogen() == 0
                        && service.tank.getFluidInTank(0).getAmount() == 1000
                        && FactoryLines.stored(plant, GTMaterials.DinitrogenTetroxide.getFluid(1)) == 2000,
                "A did not finish both paid charges exactly once on the remaining ticks");
        remaining(0);
        FactoryLines.checkProducts(plant, 3);
    }
}
