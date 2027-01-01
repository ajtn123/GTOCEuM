// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.pattern;

import cc.aoii.chemistry.machine.ChamberSchedule;
import cc.aoii.chemistry.machine.ChemicalEquipment;
import cc.aoii.chemistry.machine.RefiningSections;
import cc.aoii.chemistry.material.IndustrialGases;
import cc.aoii.chemistry.material.Polymers;
import cc.aoii.chemistry.material.Refining;
import cc.aoii.chemistry.reaction.OperatingWindow;
import cc.aoii.chemistry.reaction.ReactionCatalog.Direction;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.IPaintable;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableElectricMultiblockMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableMultiblockMachine;
import com.gregtechceu.gtceu.api.multiblock.MultiblockWorldSavedData;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.common.data.*;
import com.gregtechceu.gtceu.common.machine.multiblock.part.FluidHatchPartMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.ItemBusPartMachine;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.MachinePortTest;
import dev.gtoceum.core.api.data.tag.GTOTagPrefix;
import dev.gtoceum.core.api.machine.multiblock.*;
import dev.gtoceum.core.common.chemistry.ChemicalPlantMachine;
import dev.gtoceum.core.common.chemistry.CrystallizationMachine;
import dev.gtoceum.core.common.chemistry.FuelRefineryMachine;
import dev.gtoceum.core.common.chemistry.ProcessFitting;
import dev.gtoceum.core.common.chemistry.RareEarthCentrifugeMachine;
import dev.gtoceum.core.common.chemistry.VacuumDryerMachine;
import dev.gtoceum.core.common.data.*;
import dev.gtoceum.core.common.data.machines.*;
import dev.gtoceum.core.common.machine.multiblock.electric.processing.IndustrialFlotationCellMachine;
import dev.gtoceum.core.common.machine.multiblock.part.ThreadPartMachine;
import dev.gtoceum.core.common.machine.multiblock.part.maintenance.VacuumHatchPartMachine;
import dev.gtoceum.core.common.machine.steam.SteamVacuumPumpMachine;
import dev.gtoceum.core.common.wireless.energy.WirelessEnergyHatch;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.fluids.FluidStack;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Exercise complete blueprints in individual GameTest rooms or together in a disposable world. */
public final class FactoryLines {
    private final ServerLevel level;
    private final UUID owner = UUID.randomUUID();
    public FactoryLines(ServerLevel level) { this.level = level; }

    WorkableElectricMultiblockMachine form(MultiblockMachineDefinition def, BlockPos pos,
            String file, char origin, char socket, Block... ports) {
        return (WorkableElectricMultiblockMachine) assemble(def, pos, file, origin, socket, ports);
    }

    private WorkableMultiblockMachine assemble(MultiblockMachineDefinition def, BlockPos pos,
            String file, char origin, char socket, Block... ports) {
        return formLayout(def, pos, 0, file, origin, socket, ports);
    }

    WorkableMultiblockMachine formLayout(MultiblockMachineDefinition def, BlockPos pos, int layout,
            String file, char origin, char socket, Block... ports) {
        level.setBlockAndUpdate(pos, def.getBlock().defaultBlockState());
        var host = (WorkableMultiblockMachine) MachinePortTest.formLayout(level, def, pos, layout);
        host.setOwnerUUID(owner);
        if (host.isFormed()) host.invalidateStructure();
        var sockets = sockets(host, file, origin, socket, layout != 0);
        for (int i = 0; i < sockets.size(); i++) {
            level.setBlockAndUpdate(sockets.get(i), ports[Math.min(i, ports.length - 1)].defaultBlockState());
        }
        host.checkAndFormStructure();
        if (!host.isFormed()) throw new IllegalStateException(file + " " + host.getDefaultPatternState().getErrors());
        GtoceumCore.LOGGER.info("Formed full {}", file);
        return host;
    }

    private static List<BlockPos> sockets(WorkableMultiblockMachine host, String file, char origin, char socket) {
        return sockets(host, file, origin, socket, false);
    }

    private static List<BlockPos> sockets(WorkableMultiblockMachine host, String file, char origin, char socket,
                                           boolean behind) {
        Piece piece = MultiBlockFileReader.piece(file).build();
        var front = host.getFrontFacing();
        var up = host.getUpwardsFacing();
        var sockets = new ArrayList<BlockPos>();
        BlockPos anchor = null;
        for (int z = 0; z < piece.aisles.size(); z++) {
            var rows = piece.aisles.get(z);
            for (int y = 0; y < rows.length; y++) {
                for (int x = 0; x < rows[y].length(); x++) {
                    char symbol = rows[y].charAt(x);
                    if (symbol != origin && symbol != socket) continue;
                    var offset = BlockPos.ZERO.relative(piece.aisleDir.getRelativeFacing(front, up), z)
                            .relative(piece.stringDir.getRelativeFacing(front, up), y)
                            .relative(piece.charDir.getRelativeFacing(front, up), x);
                    if (symbol == origin) anchor = offset;
                    else sockets.add(offset);
                }
            }
        }
        if (anchor == null || sockets.isEmpty()) throw new IllegalStateException("Missing sockets in " + file);
        var offset = (behind ? host.getBlockPos().relative(front.getOpposite()) : host.getBlockPos()).subtract(anchor);
        sockets.replaceAll(offset::offset);
        return sockets;
    }

    private GTRecipe recipe(String name) {
        return (GTRecipe) level.getServer().getRecipeManager().byKey(ResourceKey.create(
                Registries.RECIPE, GtoceumCore.id(name))).orElseThrow(() -> new IllegalStateException(name)).value();
    }

    static <T> T part(WorkableElectricMultiblockMachine host, Class<T> type) {
        return host.getParts().stream().filter(type::isInstance).map(type::cast).findFirst().orElseThrow();
    }

    static ItemBusPartMachine input(WorkableElectricMultiblockMachine host) {
        return host.getParts().stream().filter(ItemBusPartMachine.class::isInstance).map(ItemBusPartMachine.class::cast)
                .filter(bus -> bus.getInventory().getHandlerIO() == IO.IN).findFirst().orElseThrow();
    }

    static void supply(WorkableElectricMultiblockMachine host) {
        var inv = input(host).getInventory().storage;
        inv.insertItem(0, ChemicalHelper.get(TagPrefix.dust, GTMaterials.SodiumHydroxide, 2), false);
        inv.insertItem(1, ChemicalHelper.get(TagPrefix.dust, GTMaterials.Silicon), false);
        for (var part : host.getParts()) {
            if (part instanceof FluidHatchPartMachine hatch && hatch.tank.getHandlerIO() == IO.IN)
                hatch.tank.setFluidInTank(0, GTMaterials.Water.getFluid(288));
        }
        host.getEnergyContainer().changeEnergy(host.getEnergyContainer().getEnergyCapacity());
    }

    static int stored(WorkableMultiblockMachine plant, FluidStack fluid) {
        int amount = 0;
        for (var part : plant.getParts()) {
            if (part instanceof FluidHatchPartMachine hatch && hatch.tank.getHandlerIO() == IO.OUT) {
                for (int tank = 0; tank < hatch.tank.getTanks(); tank++) {
                    var stack = hatch.tank.getFluidInTank(tank);
                    if (stack.getFluid() == fluid.getFluid()) amount += stack.getAmount();
                }
            }
        }
        return amount;
    }

    static void checkProducts(WorkableElectricMultiblockMachine plant, int batches) {
        if (stored(plant, GTOMaterials.SilicaSol.getFluid(10000)) != 144 * batches ||
                stored(plant, GTMaterials.Hydrogen.getFluid(10000)) != 288 * batches)
            throw new IllegalStateException("Expected products of exactly " + batches + " silica sol batches");
    }

    private static void run(ChemicalPlantMachine plant, int ticks) {
        for (int i = 0; i < ticks; i++) {
            plant.getEnergyContainer().changeEnergy(16384);
            plant.chambers().serverTick();
        }
    }

    ChemicalPlantMachine startPlant(BlockPos pos) {
        var source = (ChemicalPlantMachine) form(MultiBlockA.CHEMICAL_PLANT.get(), pos, "chemical_plant", 'a', 'b',
                GTMachines.ITEM_IMPORT_BUS[GTValues.IV].get().getBlock(),
                GTMachines.ITEM_EXPORT_BUS[GTValues.IV].get().getBlock(),
                GTMachines.FLUID_IMPORT_HATCH[GTValues.IV].get().getBlock(),
                GTMachines.FLUID_EXPORT_HATCH_4X[GTValues.IV].get().getBlock(),
                GTMachines.ENERGY_INPUT_HATCH[GTValues.IV].get().getBlock(),
                GTMachines.AUTO_MAINTENANCE_HATCH.get().getBlock(),
                GTOMachines.MACHINE_ACCESS_LINK.get().getBlock(), GTBlocks.CASING_PTFE_INERT.get());
        supply(source);
        if (!source.chambers().checkMatchedRecipeAvailable(recipe("large_chemical_reactor/silicasol")))
            throw new IllegalStateException("The Chemical Plant could not start its first silica sol charge");
        return source;
    }

    /** The access link can record the running plant before these checks change its routing. */
    void plantChambers(ChemicalPlantMachine plant) {
        chambers(plant);
        directions(plant);
        pressure(plant);
    }

    private void chambers(ChemicalPlantMachine plant) {
        var logic = plant.chambers();
        var silica = recipe("large_chemical_reactor/silicasol");
        if (logic.installed() != 2 || logic.totalParallels() != 2 || logic.batch(0) == null || logic.batch(1) != null)
            throw new IllegalStateException("A direct start must admit one batch in the two-chamber plant");
        logic.selectRecipe(0, false);
        logic.setEnabled(0, false);
        supply(plant);
        var dust = input(plant);
        dust.setPaintingColor(logic.color(0).getMapColor().col);
        if (logic.checkMatchedRecipeAvailable(silica)) throw new IllegalStateException("B took A's dust");
        dust.setPaintingColor(logic.color(1).getMapColor().col);
        logic.setSharedInputs(1, false);
        if (logic.checkMatchedRecipeAvailable(silica)) throw new IllegalStateException("B took shared water");
        logic.setSharedInputs(1, true);
        logic.setSharedOutputs(1, false);
        if (logic.checkMatchedRecipeAvailable(silica)) throw new IllegalStateException("B ignored outlet isolation");
        logic.setSharedOutputs(1, true);
        if (!logic.checkMatchedRecipeAvailable(silica) || logic.batch(1) == null || logic.elapsed(0) != 0)
            throw new IllegalStateException("B did not combine dedicated dust with unpainted water");
        logic.setSharedOutputs(1, false);
        run(plant, 150);
        if (!logic.finished(1) || logic.state(1) != ChamberSchedule.State.OUTPUT || logic.usedPower() != 0
                || logic.elapsed(0) != 0) throw new IllegalStateException("B must wait for export without drawing power");
        checkProducts(plant, 0);

        var lookup = level.registryAccess();
        var snapshot = logic.getSyncDataHolder().serializeNBT(lookup);
        plant.invalidateStructure();
        logic.setEnabled(0, true);
        logic.setSharedOutputs(1, true);
        logic.getSyncDataHolder().deserializeNBT(lookup, snapshot);
        plant.checkAndFormStructure();
        if (!plant.isFormed() || logic.enabled(0) || logic.sharedOutputs(1) || !logic.finished(1)
                || !logic.lock(0).equals(silica.id.toString()) || logic.batch(0) == null)
            throw new IllegalStateException("Plant save lost a lock, paid batch, progress or routing");
        logic.setSharedOutputs(1, true);
        run(plant, 2);
        checkProducts(plant, 1);
        logic.setEnabled(0, true);
        run(plant, 150);
        checkProducts(plant, 2);

        var ptfe = GTBlocks.CASING_POLYTETRAFLUOROETHYLENE_PIPE.get();
        var upgrade = ChemicalEquipment.Casing.HIGH_PRESSURE_PIPE_CASING.entry.get();
        var sockets = new ArrayList<BlockPos>();
        for (var entry : plant.getDefaultPatternState().getCache().long2ObjectEntrySet()) {
            if (entry.getValue().getBlockState().is(ptfe)) sockets.add(BlockPos.of(entry.getLongKey()));
        }
        if (sockets.size() != 12) throw new IllegalStateException("Unexpected Chemical Plant pipe count");
        plant.invalidateStructure();
        level.setBlockAndUpdate(sockets.get(0), upgrade.defaultBlockState());
        level.setBlockAndUpdate(sockets.get(1), upgrade.defaultBlockState());
        plant.checkAndFormStructure();
        if (logic.installed() != 4) throw new IllegalStateException("Two pipe upgrades must enable C and D");
        input(plant).setPaintingColor(logic.color(3).getMapColor().col);
        supply(plant);
        if (!logic.checkMatchedRecipeAvailable(silica) || logic.batch(3) == null)
            throw new IllegalStateException("Dedicated feed must start D");
        run(plant, 2);
        int progress = logic.elapsed(3);
        plant.invalidateStructure();
        level.setBlockAndUpdate(sockets.get(1), ptfe.defaultBlockState());
        plant.checkAndFormStructure();
        run(plant, 3);
        if (logic.installed() != 3 || progress == 0 || logic.elapsed(3) != progress || logic.batch(2) != null ||
                logic.state(3) != ChamberSchedule.State.MISSING) throw new IllegalStateException("D moved or ran without its pipe");
        checkProducts(plant, 2);
        plant.invalidateStructure();
        level.setBlockAndUpdate(sockets.get(1), upgrade.defaultBlockState());
        plant.checkAndFormStructure();
        run(plant, 150);
        checkProducts(plant, 3);
        if (logic.batch(3) != null || logic.scopedHandlers() != null || silica.data.contains("chemical_chamber"))
            throw new IllegalStateException("A completed chamber leaked state into its controller or template");
    }

    /** Transfer the actual product from an export hatch without creating new fluid. */
    private static FluidStack take(WorkableMultiblockMachine plant, FluidStack expected) {
        for (var part : plant.getParts()) {
            if (!(part instanceof FluidHatchPartMachine hatch) || hatch.tank.getHandlerIO() != IO.OUT) continue;
            for (int tank = 0; tank < hatch.tank.getTanks(); tank++) {
                var stack = hatch.tank.getFluidInTank(tank);
                if (stack.getFluid() != expected.getFluid() || stack.getAmount() != expected.getAmount()) continue;
                var result = stack.copy();
                hatch.tank.setFluidInTank(tank, FluidStack.EMPTY);
                return result;
            }
        }
        throw new IllegalStateException("Missing exact process output " + expected);
    }

    private void directions(ChemicalPlantMachine plant) {
        var logic = plant.chambers();
        for (int slot = 0; slot < 4; slot++) logic.setEnabled(slot, false);
        var bus = input(plant);
        var hatch = plant.getParts().stream().filter(FluidHatchPartMachine.class::isInstance)
                .map(FluidHatchPartMachine.class::cast).filter(p -> p.tank.getHandlerIO() == IO.IN)
                .findFirst().orElseThrow();
        bus.getCircuitSlot().setCurrentCircuit(2);
        var feed = GTMaterials.NitrogenDioxide.getFluid(2000);
        var product = GTMaterials.DinitrogenTetroxide.getFluid(1000);
        hatch.tank.setFluidInTank(0, feed.copy());
        logic.setKelvin(3, 510);
        logic.selectRecipe(3, false);
        var wrong = logic.preview(3);
        if (wrong == null || wrong.program().direction() != Direction.FORWARD ||
                wrong.limit() != OperatingWindow.Limit.HOT || wrong.cost() != null)
            throw new IllegalStateException("A paused chamber must diagnose the next temperature");

        // Restore the lock before enabling the chamber or running any lookup ticks.
        var snapshot = logic.getSyncDataHolder().serializeNBT(level.registryAccess());
        plant.invalidateStructure();
        logic.getSyncDataHolder().deserializeNBT(level.registryAccess(), snapshot);
        plant.checkAndFormStructure();
        if (!wrong.equals(logic.preview(3))) throw new IllegalStateException("Lost the paused direction preview");
        logic.setEnabled(3, true);
        logic.findAndHandleRecipe();
        if (logic.batch(3) != null || hatch.tank.getFluidInTank(0).getAmount() != 2000)
            throw new IllegalStateException("An invalid chamber setting consumed gas");
        logic.setKelvin(3, 0);
        var quote = logic.preview(3);
        if (quote == null || !new OperatingWindow.Cost(640, 30).equals(quote.cost()))
            throw new IllegalStateException("The cold automatic program must quote one nominal batch");
        logic.findAndHandleRecipe();
        var paid = logic.batch(3);
        if (paid == null || !hatch.tank.getFluidInTank(0).isEmpty())
            throw new IllegalStateException("The forward lock did not start");
        logic.setKelvin(3, 510);
        logic.setKpa(3, 100);
        if (logic.preview(3).limit() != OperatingWindow.Limit.HOT || paid.data.getIntOr("vessel_kelvin", 0) != 293
                || paid.data.getIntOr("vessel_kpa", 0) != 600)
            throw new IllegalStateException("Editing the next program changed a paid batch");
        run(plant, paid.duration + 1);
        if (logic.batch(3) != null || stored(plant, product) != 1000)
            throw new IllegalStateException("A pending setting stopped or duplicated paid output");

        hatch.tank.setFluidInTank(0, take(plant, product));
        bus.getCircuitSlot().setCurrentCircuit(22);
        logic.findAndHandleRecipe();
        if (logic.batch(3) != null || logic.detail(3) == null)
            throw new IllegalStateException("Changing the circuit bypassed the lock or hid the missing feed");
        logic.selectRecipe(3, true);
        logic.selectRecipe(3, false);
        var reverse = logic.preview(3);
        if (reverse == null || reverse.program().direction() != Direction.REVERSE ||
                !new OperatingWindow.Cost(120, 30).equals(reverse.cost()))
            throw new IllegalStateException("A reverse selection did not update the program");
        evacuate(plant, hatch);
        if (logic.batch(3) != null || stored(plant, feed) != 2000 || stored(plant, product) != 0)
            throw new IllegalStateException("A direction pair must return exactly the original gas");
        checkProducts(plant, 3);
    }

    private void evacuate(ChemicalPlantMachine plant, FluidHatchPartMachine feed) {
        var logic = plant.chambers();
        logic.setKpa(3, 80);
        logic.setRequested(3, 2);
        var quote = logic.preview(3);
        if (quote == null || !new OperatingWindow.Cost(114, 30).equals(quote.cost()))
            throw new IllegalStateException("An 80 kPa reverse order should save 5% of its nominal duration");
        logic.findAndHandleRecipe();
        if (logic.batch(3) != null || logic.state(3) != ChamberSchedule.State.VACUUM ||
                feed.tank.getFluidInTank(0).getAmount() != 1000)
            throw new IllegalStateException("An unsupported vacuum charge left its input tank");

        var pos = plant.getBlockPos().relative(plant.getFrontFacing());
        if (!level.isEmptyBlock(pos)) throw new IllegalStateException("The pump test needs a free controller face");
        level.setBlockAndUpdate(pos, GTOMachines.STEAM_VACUUM_PUMP.first().get().getBlock().defaultBlockState());
        try {
            var pump = (SteamVacuumPumpMachine) MetaMachine.getMachine(level, pos);
            for (int i = 0; i < 60; i++) pump.updateVacuum(true);
            logic.findAndHandleRecipe();
            var returning = logic.batch(3);
            if (returning == null || returning.parallels != 1 || logic.requiredVacuum(3) != 20 ||
                    logic.reservedVacuum() != 20 || !feed.tank.getFluidInTank(0).isEmpty())
                throw new IllegalStateException("Missing tier-one vacuum order");

            logic.setKpa(3, 0);
            logic.setRequested(3, 1);
            logic.interruptRecipe();
            if (logic.state(3) != ChamberSchedule.State.PAUSED || logic.vacuum() != 20 || logic.reservedVacuum() != 0)
                throw new IllegalStateException("A stopped charge must show live pump capacity without reserving it");
            pump.updateVacuum(false);
            if (logic.vacuum() != 0 || logic.requiredVacuum(3) != 20)
                throw new IllegalStateException("A paused order confused lost pump capacity with its paid requirement");
            logic.setWorkingEnabled(true);
            run(plant, 2);
            if (logic.state(3) != ChamberSchedule.State.VACUUM || logic.elapsed(3) != 0 || logic.usedPower() != 0)
                throw new IllegalStateException("An edited target let a paid batch bypass the missing pump");
            var snapshot = logic.getSyncDataHolder().serializeNBT(level.registryAccess());
            plant.invalidateStructure();
            logic.getSyncDataHolder().deserializeNBT(level.registryAccess(), snapshot);
            plant.checkAndFormStructure();
            run(plant, 1);
            if (logic.state(3) != ChamberSchedule.State.VACUUM || logic.requiredVacuum(3) != 20)
                throw new IllegalStateException("Reload forgot the paid vacuum requirement");
            pump.updateVacuum(true);
            pump.updateVacuum(true);
            run(plant, returning.duration + 1);
            if (logic.reservedVacuum() != 0) throw new IllegalStateException("Finished work retained pump capacity");
        } finally {
            level.removeBlock(pos, false);
        }
    }

    /** Reuse the link socket after the recording test. The cyan port must never become a reactant inlet. */
    private void pressure(ChemicalPlantMachine plant) {
        var logic = plant.chambers();
        logic.setEnabled(3, false);
        logic.selectRecipe(3, true);
        var pos = part(plant, MachineAccessPort.class).getBlockPos();
        plant.invalidateStructure();
        level.setBlockAndUpdate(pos, GTMachines.FLUID_IMPORT_HATCH[GTValues.MV].get().getBlock().defaultBlockState());
        plant.checkAndFormStructure();
        if (!plant.isFormed()) throw new IllegalStateException("Missing secondary Chemical Plant input");
        var service = plant.getParts().stream().filter(FluidHatchPartMachine.class::isInstance)
                .map(FluidHatchPartMachine.class::cast).filter(p -> p.getBlockPos().equals(pos)).findFirst().orElseThrow();
        var feed = plant.getParts().stream().filter(FluidHatchPartMachine.class::isInstance)
                .map(FluidHatchPartMachine.class::cast).filter(p -> p != service && p.tank.getHandlerIO() == IO.IN)
                .findFirst().orElseThrow();
        service.setPaintingColor(DyeColor.CYAN.getMapColor().col);
        input(plant).getCircuitSlot().setCurrentCircuit(2);
        logic.setRequested(3, 4);
        logic.setKelvin(3, 293);
        logic.setKpa(3, 600);
        var nitrogen = IndustrialGases.HighPressureNitrogen;
        service.tank.setFluidInTank(0, GTMaterials.Nitrogen.getFluid(4000));
        logic.findAndHandleRecipe();
        if (logic.nitrogen() != 0) throw new IllegalStateException("Ordinary nitrogen counted as a pressure supply");
        service.tank.setFluidInTank(0, GTMaterials.NitrogenDioxide.getFluid(8000));
        logic.setEnabled(3, true);
        logic.findAndHandleRecipe();
        if (logic.batch(3) != null || service.tank.getFluidInTank(0).getAmount() != 8000)
            throw new IllegalStateException("A chamber consumed a process feed from the service port");

        service.tank.setFluidInTank(0, nitrogen.getFluid(1999));
        feed.tank.setFluidInTank(0, GTMaterials.NitrogenDioxide.getFluid(8000));
        logic.selectRecipe(3, false);
        logic.findAndHandleRecipe();
        var job = logic.batch(3);
        if (job == null || job.parallels != 2 || logic.requiredNitrogen(3) != 1000 || logic.reservedNitrogen() != 1000
                || service.tank.getFluidInTank(0).getAmount() != 1999 || feed.tank.getFluidInTank(0).getAmount() != 4000)
            throw new IllegalStateException("Expected two paid batches and an intact nitrogen reservoir");
        // The next request needs no gas. The stored batch must still wait for its original 600 kPa setting.
        logic.setRequested(3, 1);
        logic.setKpa(3, 100);
        service.tank.setFluidInTank(0, nitrogen.getFluid(999));
        run(plant, 3);
        if (logic.state(3) != ChamberSchedule.State.NITROGEN || logic.usedPower() != 0 || logic.elapsed(3) != 0)
            throw new IllegalStateException("A pressure-starved chamber ran, drew power or changed its target");
        var snapshot = logic.getSyncDataHolder().serializeNBT(level.registryAccess());
        plant.invalidateStructure();
        logic.getSyncDataHolder().deserializeNBT(level.registryAccess(), snapshot);
        plant.checkAndFormStructure();
        run(plant, 1);
        if (logic.state(3) != ChamberSchedule.State.NITROGEN || logic.requiredNitrogen(3) != 1000)
            throw new IllegalStateException("Reload lost a paid pressure requirement");
        service.tank.setFluidInTank(0, nitrogen.getFluid(1000));
        run(plant, job.duration + 1);
        if (logic.batch(3) != null || logic.reservedNitrogen() != 0 || service.tank.getFluidInTank(0).getAmount() != 1000
                || feed.tank.getFluidInTank(0).getAmount() != 4000
                || stored(plant, GTMaterials.DinitrogenTetroxide.getFluid(1)) != 2000)
            throw new IllegalStateException("Pressure recovery repeated, dropped or consumed part of the charge");
    }

    static ItemBusPartMachine bus(WorkableElectricMultiblockMachine plant, int tier, IO io) {
        return plant.getParts().stream().filter(ItemBusPartMachine.class::isInstance).map(ItemBusPartMachine.class::cast)
                .filter(part -> part.getTier() == tier && part.getInventory().getHandlerIO() == io)
                .findFirst().orElseThrow();
    }

    /** Follow the same blue dye through both banks, using only real GT inventories for intermediate products. */
    private void complex(BlockPos pos) {
        var thread = GTOMachines.THREAD_HATCH[GTValues.UHV].get().getBlock();
        var casing = GTBlocks.CASING_PTFE_INERT.get();
        // Socket order follows the template from its back wall to the controller. The distinct bus tiers
        // let us inspect each bank without using the addressing code under test.
        Block[] ports = new Block[43];
        java.util.Arrays.fill(ports, casing);
        ports[0] = GTMachines.ITEM_IMPORT_BUS[GTValues.MV].get().getBlock();
        ports[1] = GTMachines.ITEM_EXPORT_BUS[GTValues.MV].get().getBlock();
        ports[2] = thread;
        ports[3] = GTMachines.ENERGY_INPUT_HATCH[GTValues.LV].get().getBlock();
        ports[4] = GTMachines.AUTO_MAINTENANCE_HATCH.get().getBlock();
        ports[38] = GTMachines.ITEM_IMPORT_BUS[GTValues.IV].get().getBlock();
        ports[39] = GTMachines.ITEM_EXPORT_BUS[GTValues.IV].get().getBlock();
        ports[40] = GTMachines.FLUID_EXPORT_HATCH[GTValues.IV].get().getBlock();
        ports[41] = GTMachines.FLUID_IMPORT_HATCH_4X[GTValues.IV].get().getBlock();
        var plant = (ChemicalPlantMachine) form(MultiBlockA.CHEMICAL_COMPLEX.get(), pos,
                "chemical_complex", 'L', 'B', ports);
        var logic = plant.chambers();
        if (logic.installed() != 16 || logic.totalParallels() < 16 || logic.color(0) != logic.color(8))
            throw new IllegalStateException("A UHV Thread Hatch must open the second bank");
        var inlet = bus(plant, GTValues.IV, IO.IN);
        var front = bus(plant, GTValues.IV, IO.OUT).getInventory();
        var rear = bus(plant, GTValues.MV, IO.OUT).getInventory();
        var gases = plant.getParts().stream().filter(FluidHatchPartMachine.class::isInstance)
                .map(FluidHatchPartMachine.class::cast).filter(h -> h.tank.getHandlerIO() == IO.IN)
                .findFirst().orElseThrow().tank;
        for (var part : plant.getParts()) {
            if (part instanceof ItemBusPartMachine || part instanceof FluidHatchPartMachine)
                part.setPaintingColor(DyeColor.BLUE.getMapColor().col);
        }
        for (int slot = 0; slot < 16; slot++) logic.setEnabled(slot, slot == 0);
        for (int slot : new int[] {0, 8}) {
            logic.setSharedInputs(slot, false);
            logic.setSharedOutputs(slot, false);
            logic.setMode(slot, 1);
        }
        inlet.getCircuitSlot().setCurrentCircuit(1);
        bus(plant, GTValues.MV, IO.IN).getCircuitSlot().setCurrentCircuit(1);
        plant.getEnergyContainer().changeEnergy(plant.getEnergyContainer().getEnergyCapacity());
        var calcite = ChemicalHelper.get(TagPrefix.dust, GTMaterials.Calcite, 5);
        var quicklime = ChemicalHelper.get(TagPrefix.dust, GTMaterials.Quicklime, 2);
        var carbonDioxide = GTMaterials.CarbonDioxide.getFluid(1000);
        inlet.getInventory().storage.insertItem(0, calcite.copy(), false);
        logic.selectRecipe(0, false);
        logic.findAndHandleRecipe();
        var first = logic.batch(0);
        if (first == null || !logic.lock(0).endsWith("/quicklime_from_calcite"))
            throw new IllegalStateException("A could not select calcination in reactor mode");
        logic.setMode(0, 2);
        run(plant, first.duration + 1);
        logic.findAndHandleRecipe();
        var lime = front.storage.getStackInSlot(0);
        if (logic.state(0) != ChamberSchedule.State.UNAVAILABLE || !lime.is(quicklime.getItem()) ||
                lime.getCount() != 2 || stored(plant, carbonDioxide) != 1000 || !rear.storage.getStackInSlot(0).isEmpty())
            throw new IllegalStateException("A new mode affected paid products or silently switched a lock");

        logic.setEnabled(0, false);
        logic.setEnabled(8, true);
        logic.setSource(8, 2);
        logic.findAndHandleRecipe();
        if (logic.state(8) != ChamberSchedule.State.SOURCE) throw new IllegalStateException("B has no buffer");
        logic.setSource(8, 1);
        logic.selectRecipe(8, false);
        if (!logic.lock(8).endsWith("/calcite_from_quicklime") || front.storage.getStackInSlot(0).getCount() != 2 ||
                stored(plant, carbonDioxide) != 1000) throw new IllegalStateException("I's simulation changed A's stock");
        front.setRecipeHandlingActive(false);
        logic.findAndHandleRecipe();
        if (logic.batch(8) != null || stored(plant, carbonDioxide) != 1000)
            throw new IllegalStateException("The link paid without a usable bus");
        front.setRecipeHandlingActive(true);
        logic.findAndHandleRecipe();
        var reverse = logic.batch(8);
        if (reverse == null || !front.storage.getStackInSlot(0).isEmpty() || stored(plant, carbonDioxide) != 0)
            throw new IllegalStateException("I must draw exactly once from both of A's outputs");

        logic.selectRecipe(0, true);
        gases.setFluidInTank(0, GTMaterials.Oxygen.getFluid(1000));
        gases.setFluidInTank(1, GTMaterials.Ethylene.getFluid(144));
        logic.selectRecipe(0, false);
        logic.setEnabled(0, true);
        logic.findAndHandleRecipe();
        var resin = logic.batch(0);
        if (resin == null || !logic.lock(0).endsWith("/polyethylene_from_oxygen") ||
                resin.recipeType == reverse.recipeType || logic.scopedHandlers() != null || logic.scopedType() != null)
            throw new IllegalStateException("Polymer and reactor modes leaked across chambers");
        run(plant, 1);
        int elapsed = logic.elapsed(8);
        if (elapsed != 1 || logic.elapsed(0) != 1) throw new IllegalStateException("Missing simultaneous progress");
        var socket = part(plant, ThreadPartMachine.class).getBlockPos();
        var lookup = level.registryAccess();
        var snapshot = logic.getSyncDataHolder().serializeNBT(lookup);
        plant.invalidateStructure();
        logic.setSource(8, 0);
        logic.setMode(0, 0);
        level.setBlockAndUpdate(socket, casing.defaultBlockState());
        logic.getSyncDataHolder().deserializeNBT(lookup, snapshot);
        plant.checkAndFormStructure();
        run(plant, resin.duration + 1);
        var polyethylene = GTMaterials.Polyethylene.getFluid(1);
        if (logic.installed() != 8 || logic.mode(0) != 2 || logic.source(8) != 1 || logic.elapsed(8) != elapsed ||
                logic.state(8) != ChamberSchedule.State.MISSING || !rear.storage.getStackInSlot(0).isEmpty() ||
                stored(plant, polyethylene) != 216) throw new IllegalStateException("Bank removal disturbed a paid job");
        plant.invalidateStructure();
        level.setBlockAndUpdate(socket, thread.defaultBlockState());
        plant.checkAndFormStructure();
        run(plant, reverse.duration + 1);
        var returned = rear.storage.getStackInSlot(0);
        if (logic.installed() != 16 || logic.batch(8) != null || !returned.is(calcite.getItem()) ||
                returned.getCount() != 5 || !front.storage.getStackInSlot(0).isEmpty() ||
                stored(plant, polyethylene) != 216 || stored(plant, carbonDioxide) != 0)
            throw new IllegalStateException("Restoring the hatch duplicated or lost a linked batch");

        // B through G cannot use this charge in reactor mode. H and P share the same physical
        // stock in polymer mode. A previous empty lookup and the reactor misses must not hide it.
        logic.setEnabled(0, false);
        logic.setEnabled(8, false);
        inlet.setPaintingColor(IPaintable.UNPAINTED_COLOR);
        for (var part : plant.getParts()) {
            if (part instanceof FluidHatchPartMachine hatch) hatch.setPaintingColor(IPaintable.UNPAINTED_COLOR);
        }
        for (int slot = 1; slot <= 7; slot++) {
            logic.setEnabled(slot, true);
            logic.setMode(slot, slot == 7 ? 2 : 1);
        }
        logic.setEnabled(15, true);
        logic.setMode(15, 2);
        logic.findAndHandleRecipe();
        gases.setFluidInTank(0, GTMaterials.Oxygen.getFluid(1000));
        gases.setFluidInTank(1, GTMaterials.Ethylene.getFluid(144));
        logic.findAndHandleRecipe();
        if ((logic.batch(7) == null) == (logic.batch(15) == null))
            throw new IllegalStateException("Exactly one polymer job must start from a shared charge");
        run(plant, resin.duration + 1);
        if (stored(plant, polyethylene) != 432) throw new IllegalStateException("Shared polymer balance");
    }

    private void replacePart(WorkableElectricMultiblockMachine host, BlockPos pos, Block block) {
        var logic = host.getRecipeLogic();
        var paid = logic.isActive() ? logic.getLastRecipe() : null;
        host.invalidateStructure();
        level.setBlockAndUpdate(pos, block.defaultBlockState());
        host.checkAndFormStructure();
        if (!host.isFormed()) throw new IllegalStateException("Repair " + host.getDefaultPatternState().getErrors());
        if (paid != null) {
            var display = logic.getLastUnrolledRecipe();
            if (logic.getLastRecipe() != paid || display == null || display == paid || !paid.id.equals(display.id)
                    || display.duration != paid.duration || display.parallels != paid.parallels
                    || display.getInputEUt().getTotalEU() != paid.getInputEUt().getTotalEU())
                throw new IllegalStateException("Repaired machine lost the paid order or its tick template " + paid.id);
        }
        host.getEnergyContainer().changeEnergy(host.getEnergyContainer().getEnergyCapacity());
    }

    /** Four pyrope charges across two jobs must supply exactly one dryer batch after an aerator repair. */
    private FluidStack flotation(BlockPos pos) {
        var casing = GTOBlocks.HASTELLOY_N_75_CASING.get();
        var line = (IndustrialFlotationCellMachine) form(MultiBlockA.INDUSTRIAL_FLOTATION_CELL.get(), pos,
                "industrial_flotation_cell", '~', 'A', GTMachines.ITEM_IMPORT_BUS[GTValues.IV].get().getBlock(),
                GTMachines.FLUID_IMPORT_HATCH[GTValues.IV].get().getBlock(),
                GTMachines.FLUID_EXPORT_HATCH[GTValues.IV].get().getBlock(),
                GTMachines.ENERGY_INPUT_HATCH[GTValues.UV].get().getBlock(),
                GTMachines.AUTO_MAINTENANCE_HATCH.get().getBlock(), casing);
        if (line.threadLimit() != 1 || line.getParallelLimit() != 1)
            throw new IllegalStateException("Fixed flotation cells should not contribute extra jobs");
        var roof = pos.above(7).relative(line.getFrontFacing().getOpposite(), 3);
        var aerator = MultiBlockH.GIANT_FLOTATION_TANK.get().getBlock();
        replacePart(line, roof.east(), GTOBlocks.FLOTATION_CELL.get());
        replacePart(line, roof, aerator);
        if (line.threadLimit() != 3 || line.getParallelLimit() != 2)
            throw new IllegalStateException("Aerated flotation needs three jobs and two parallels per job");
        var solids = input(line).getInventory().storage;
        for (int i = 0; i < 4; i++)
            solids.setStackInSlot(i, ChemicalHelper.get(GTOTagPrefix.MILLED, GTMaterials.Pyrope, 64));
        for (int i = 4; i < 6; i++)
            solids.setStackInSlot(i, ChemicalHelper.get(TagPrefix.dust, GTOMaterials.SodiumEthylxanthate, 64));
        var liquid = line.getParts().stream().filter(FluidHatchPartMachine.class::isInstance)
                .map(FluidHatchPartMachine.class::cast).filter(h -> h.tank.getHandlerIO() == IO.IN)
                .findFirst().orElseThrow().tank;
        liquid.setFluidInTank(0, GTOMaterials.Turpentine.getFluid(32000));
        var logic = line.getRecipeLogic();
        logic.findAndHandleRecipe();
        logic.serverTick();
        if (line.runningRecipes() != 2 || !liquid.getFluidInTank(0).isEmpty())
            throw new IllegalStateException("Flotation did not charge two pairs of jobs " + logic.getBestFailureReason());
        var progress = logic.getProgress();
        replacePart(line, roof, casing);
        logic.serverTick();
        if (!logic.isWaiting() || logic.getProgress() != progress || line.runningRecipes() != 2)
            throw new IllegalStateException("Flotation jobs lost during an aerator repair");
        replacePart(line, roof, aerator);
        for (int tick = 0; tick < 4802 && logic.isActive(); tick++) {
            line.getEnergyContainer().changeEnergy(line.getEnergyContainer().getEnergyCapacity());
            logic.serverTick();
        }
        var froth = GTOMaterials.PyropeFront.getFluid(4000);
        if (stored(line, froth) != 4000 || line.runningRecipes() != 0)
            throw new IllegalStateException("Expected four buckets of pyrope froth");
        return take(line, froth);
    }

    private VacuumDryerMachine dryer(BlockPos pos, Block service, Block fitting) {
        var dryer = (VacuumDryerMachine) form(MultiBlockA.VACUUM_DRYING_FURNACE.get(), pos,
                "vacuum_drying_furnace", '~', 'A', GTMachines.FLUID_IMPORT_HATCH[GTValues.IV].get().getBlock(),
                GTMachines.FLUID_EXPORT_HATCH_4X[GTValues.IV].get().getBlock(),
                GTMachines.ITEM_EXPORT_BUS[GTValues.IV].get().getBlock(),
                GTMachines.ENERGY_INPUT_HATCH[GTValues.IV].get().getBlock(), service, fitting,
                GTOBlocks.RED_STEEL_CASING.get());
        dryer.invalidateStructure();
        for (var coil : sockets(dryer, "vacuum_drying_furnace", '~', 'B'))
            level.setBlockAndUpdate(coil, GTBlocks.COIL_HSSG.get().defaultBlockState());
        dryer.checkAndFormStructure();
        if (!dryer.isFormed() || dryer.getTemperature() != 5700) // 5400 K coils and 300 K for IV
            throw new IllegalStateException("Dryer coil installation " + dryer.getDefaultPatternState().getErrors());
        return dryer;
    }

    /** Pay for one real froth charge, then remove each of the utilities which admitted it. */
    private void drying(BlockPos pos, FluidStack froth) {
        var tray = MultiBlockB.MEGA_VACUUM_DRYING_FURNACE.get().getBlock();
        var pump = GTOMachines.VACUUM_HATCH.get().getBlock();
        var shell = GTOBlocks.RED_STEEL_CASING.get();
        var dryer = dryer(pos, pump, tray);
        var trayPos = part(dryer, ProcessFitting.class).getBlockPos();
        var pumpPos = part(dryer, VacuumHatchPartMachine.class).getBlockPos();
        if (dryer.equipment().trays() != 1 || dryer.getParallelLimit() != 64)
            throw new IllegalStateException("The first tray bank must unlock the 5400 K coils' parallel limit");
        var batch = recipe("vacuum_drying/pyrope_front_pro");
        var compound = recipe("vacuum_drying/trinium_compound");
        var trinium = compound.conditions.stream()
                .filter(dev.gtoceum.core.common.recipe.condition.DryingCondition.class::isInstance)
                .findFirst().orElseThrow();
        var logic = dryer.getRecipeLogic();
        var feed = dryer.getParts().stream().filter(FluidHatchPartMachine.class::isInstance)
                .map(FluidHatchPartMachine.class::cast).filter(h -> h.tank.getHandlerIO() == IO.IN)
                .findFirst().orElseThrow().tank;
        feed.setFluidInTank(0, froth);
        replacePart(dryer, pumpPos, GTMachines.AUTO_MAINTENANCE_HATCH.get().getBlock());
        if (logic.checkMatchedRecipeAvailable(batch) || feed.getFluidInTank(0).getAmount() != 4000)
            throw new IllegalStateException("No vacuum must leave the entire froth charge in the inlet");
        replacePart(dryer, pumpPos, pump);
        if (!trinium.check(compound, logic) || !logic.checkMatchedRecipeAvailable(batch) || !feed.getFluidInTank(0).isEmpty())
            throw new IllegalStateException("Drying start " + logic.getBestFailureReason());
        logic.serverTick();
        int elapsed = logic.getProgress();
        replacePart(dryer, trayPos, shell);
        logic.serverTick();
        if (elapsed <= 0 || !logic.isWaiting() || logic.getProgress() != elapsed || dryer.getParallelLimit() != 1 ||
                dryer.rejectRecipe(batch) != null || trinium.check(compound, logic))
            throw new IllegalStateException("Tray removal must hold paid work without changing the base froth recipe");
        replacePart(dryer, trayPos, tray);
        replacePart(dryer, pumpPos, GTMachines.AUTO_MAINTENANCE_HATCH.get().getBlock());
        logic.serverTick();
        if (!logic.isWaiting() || logic.getProgress() != elapsed)
            throw new IllegalStateException("Pump loss must preserve the paid charge");
        replacePart(dryer, pumpPos, pump);
        for (int tick = 0; tick <= batch.duration && logic.isActive(); tick++) {
            dryer.getEnergyContainer().changeEnergy(dryer.getEnergyContainer().getEnergyCapacity());
            logic.serverTick();
        }
        var bus = part(dryer, ItemBusPartMachine.class).getInventory().storage;
        int dust = 0;
        for (int slot = 0; slot < bus.getSlots(); slot++) dust += bus.getStackInSlot(slot).getCount();
        if (dust != 368 || stored(dryer, GTOMaterials.RedMud.getFluid(1)) != 200 ||
                stored(dryer, GTMaterials.Water.getFluid(1)) != 2000)
            throw new IllegalStateException("A repaired dryer must return one full set of products, got " + dust + " dust");
    }

    /** A high pressure steam pump reaches tier one at 30 seconds and tier two at 60 seconds. */
    private void vibration(BlockPos pos) {
        var unit = MultiBlockB.MOLECULAR_OSCILLATION_DEHYDRATOR.get().getBlock();
        var dryer = dryer(pos, GTMachines.AUTO_MAINTENANCE_HATCH.get().getBlock(), unit);
        var socket = part(dryer, ProcessFitting.class).getBlockPos();
        dryer.cycleActiveRecipeType();
        dryer.setOverclockCountLimit(0);
        dryer.setBatchEnabled(false);
        if (dryer.getRecipeType() != GTORecipeTypes.DEHYDRATOR_RECIPES.get() ||
                dryer.getParallelLimit() != 128 || !dryer.equipment().vibrationUnit())
            throw new IllegalStateException("The vibration unit must double the 64-charge dehydration limit");
        var feed = dryer.getParts().stream().filter(FluidHatchPartMachine.class::isInstance)
                .map(FluidHatchPartMachine.class::cast).filter(h -> h.tank.getHandlerIO() == IO.IN)
                .findFirst().orElseThrow().tank;
        var batch = recipe("dehydrator/polyimide");
        var logic = dryer.getRecipeLogic();
        int amount = 128 * 144;
        feed.setFluidInTank(0, Polymers.Paa.getFluid(amount));
        var face = pos.relative(dryer.getFrontFacing());
        if (!level.isEmptyBlock(face)) throw new IllegalStateException("The dryer needs a free pump position");
        level.setBlockAndUpdate(face, GTOMachines.STEAM_VACUUM_PUMP.second().get().getBlock().defaultBlockState());
        try {
            var pump = (SteamVacuumPumpMachine) MetaMachine.getMachine(level, face);
            for (int i = 0; i < 30; i++) pump.updateVacuum(true);
            dryer.getEnergyContainer().changeEnergy(dryer.getEnergyContainer().getEnergyCapacity());
            if (pump.getVacuumTier() != 1 || dryer.hasVacuum(batch) || logic.checkMatchedRecipeAvailable(batch) ||
                    feed.getFluidInTank(0).getAmount() != amount)
                throw new IllegalStateException("Tier one vacuum must leave the entire dehydration charge in place");
            for (int i = 0; i < 30; i++) pump.updateVacuum(true);
            // All ticks here are driven directly. Re-form to invalidate the per-world-tick supply sample.
            dryer.invalidateStructure();
            dryer.checkAndFormStructure();
            if (!dryer.isFormed() || pump.getVacuumTier() != 2 || !dryer.hasVacuum(batch) ||
                    !logic.checkMatchedRecipeAvailable(batch) || logic.getLastRecipe().parallels != 128 ||
                    !feed.isEmpty()) throw new IllegalStateException("Tier two dehydration " + logic.getBestFailureReason());
            logic.serverTick();
            int paid = logic.getProgress();
            replacePart(dryer, socket, GTOBlocks.RED_STEEL_CASING.get());
            logic.serverTick();
            if (paid <= 0 || !logic.isWaiting() || logic.getProgress() != paid || dryer.getParallelLimit() != 64 ||
                    dryer.rejectRecipe(batch) != null || dryer.rejectRecipe(logic.getLastRecipe()) == null)
                throw new IllegalStateException("Removing vibration must hold only the previously fitted order");
            replacePart(dryer, socket, unit);
            for (int tick = 0; tick <= batch.duration && logic.isActive(); tick++) {
                dryer.getEnergyContainer().changeEnergy(dryer.getEnergyContainer().getEnergyCapacity());
                logic.serverTick();
            }
            if (logic.isActive() || stored(dryer, Polymers.Polyimide.getFluid(1)) != amount ||
                    stored(dryer, GTMaterials.Water.getFluid(1)) != amount)
                throw new IllegalStateException("Restoring vibration must deliver 128 polyimide and water charges once");
        } finally {
            level.removeBlock(face, false);
        }
    }

    private void rareEarths(BlockPos pos) {
        var shell = GTBlocks.CASING_HSSE_STURDY.get();
        var glass = GTOBlocks.BOROSILICATE_GLASS.get();
        var low = GTBlocks.CASING_TEMPERED_GLASS.get();
        var ports = new Block[] {
                GTMachines.ITEM_IMPORT_BUS[GTValues.IV].get().getBlock(),
                GTMachines.ITEM_EXPORT_BUS[GTValues.IV].get().getBlock(),
                GTMachines.FLUID_IMPORT_HATCH[GTValues.IV].get().getBlock(),
                GTMachines.FLUID_EXPORT_HATCH[GTValues.IV].get().getBlock(),
                GTMachines.ENERGY_INPUT_HATCH[GTValues.UEV].get().getBlock(),
                GTMachines.AUTO_MAINTENANCE_HATCH.get().getBlock(),
                MultiBlockA.ADVANCED_RARE_EARTH_CENTRIFUGAL.get().getBlock(),
                low, glass, glass, glass, glass, glass, glass, glass, shell };
        var host = (RareEarthCentrifugeMachine) form(MultiBlockA.RARE_EARTH_CENTRIFUGAL.get(),
                pos, "rare_earth_centrifugal", 'a', 'b', ports);
        if (host.getParallelLimit() != 16 || host.threadLimit() != 1)
            throw new IllegalStateException("Tempered glass must limit a mixed cascade to 16 parallels");
        var upgrade = new ArrayList<BlockPos>();
        BlockPos window = null;
        for (var entry : host.getDefaultPatternState().getCache().long2ObjectEntrySet()) {
            var state = entry.getValue().getBlockState();
            if (state.is(low)) window = BlockPos.of(entry.getLongKey());
            if (state.is(GTBlocks.CASING_TUNGSTENSTEEL_GEARBOX.get())) upgrade.add(BlockPos.of(entry.getLongKey()));
        }
        if (window == null || upgrade.size() != 24) throw new IllegalStateException("Missing rotor sockets or glass");
        host.invalidateStructure();
        for (int i = 0; i < 8; i++)
            level.setBlockAndUpdate(upgrade.get(i), GTOBlocks.AMPROSIUM_GEARBOX.get().defaultBlockState());
        host.checkAndFormStructure();
        if (!host.isFormed() || host.threadLimit() != 2) throw new IllegalStateException("Extra rotor bank");
        var inlet = input(host).getInventory().storage;
        inlet.setStackInSlot(0, ChemicalHelper.get(TagPrefix.dust, GTOMaterials.RareEarthMetal, 2));
        host.getEnergyContainer().changeEnergy(host.getEnergyContainer().getEnergyCapacity());
        var logic = host.getRecipeLogic();
        var batch = recipe("rare_earth_centrifugal/rare_earth_centrifugal");
        if (!logic.checkMatchedRecipeAvailable(batch) || !inlet.getStackInSlot(0).isEmpty())
            throw new IllegalStateException("Cannot start two rare earth charges " + logic.getBestFailureReason());
        logic.serverTick();
        int progress = logic.getProgress();
        replacePart(host, window, shell);
        logic.serverTick();
        if (progress <= 0 || !logic.isWaiting() || logic.getProgress() != progress || host.rejectRecipe(batch) == null)
            throw new IllegalStateException("Removing a glass window lost or advanced a paid cascade job");
        replacePart(host, window, glass);
        if (host.getParallelLimit() != 64) throw new IllegalStateException("Borosilicate cascade should allow 64");
        for (int tick = 0; tick <= batch.duration && logic.isActive(); tick++) {
            host.getEnergyContainer().changeEnergy(host.getEnergyContainer().getEnergyCapacity());
            logic.serverTick();
        }
        var outlet = bus(host, GTValues.IV, IO.OUT).getInventory().storage;
        var types = new java.util.HashSet<net.minecraft.world.item.Item>();
        for (int i = 0; i < outlet.getSlots(); i++) {
            var stack = outlet.getStackInSlot(i);
            if (!stack.isEmpty() && (stack.getCount() != 2 || !types.add(stack.getItem())))
                throw new IllegalStateException("Unexpected rare earth yield " + stack);
        }
        if (types.size() != 17 || logic.isActive()) throw new IllegalStateException("Expected 17 distinct fractions");
    }

    /** A hot charge retains its seeds across a cooling repair, but a cold chamber must leave them untouched. */
    private void crystals(BlockPos pos) {
        var def = MultiBlockG.CRYSTALLIZATION_CHAMBER.get();
        level.setBlockAndUpdate(pos, def.getBlock().defaultBlockState());
        var host = (CrystallizationMachine) MachinePortTest.formPlaced(level, def, pos, false);
        host.setOwnerUUID(owner);
        if (!host.isFormed()) throw new IllegalStateException("Crystal preview " + host.getDefaultPatternState().getErrors());
        var roof = pos.relative(host.getFrontFacing().getOpposite(), 2).above(4);
        var shell = GTBlocks.CASING_STEEL_SOLID.get();
        var cooler = MultiBlockG.LARGE_CRYSTALLIZATION_CHAMBER.get().getBlock();
        var coils = new ArrayList<BlockPos>();
        var sockets = new ArrayList<BlockPos>();
        for (var entry : host.getDefaultPatternState().getCache().long2ObjectEntrySet()) {
            var p = BlockPos.of(entry.getLongKey());
            var state = entry.getValue().getBlockState();
            if (state.getBlock() instanceof com.gregtechceu.gtceu.common.block.CoilBlock) coils.add(p);
            if (!p.equals(roof) && !p.equals(pos) && (state.is(shell) || MetaMachine.getMachine(level, p) != null))
                sockets.add(p);
        }
        if (coils.size() != 16 || sockets.size() < 5) throw new IllegalStateException("Crystal sockets");
        var ports = new Block[] { GTMachines.ITEM_IMPORT_BUS[GTValues.IV].get().getBlock(),
                GTMachines.ITEM_EXPORT_BUS[GTValues.IV].get().getBlock(),
                GTMachines.FLUID_IMPORT_HATCH_4X[GTValues.IV].get().getBlock(),
                GTMachines.ENERGY_INPUT_HATCH[GTValues.IV].get().getBlock(),
                GTMachines.AUTO_MAINTENANCE_HATCH.get().getBlock(), shell };
        host.invalidateStructure();
        for (int i = 0; i < sockets.size(); i++)
            level.setBlockAndUpdate(sockets.get(i), ports[Math.min(i, ports.length - 1)].defaultBlockState());
        for (var coil : coils) level.setBlockAndUpdate(coil, GTBlocks.COIL_CUPRONICKEL.get().defaultBlockState());
        level.setBlockAndUpdate(roof, shell.defaultBlockState());
        host.checkAndFormStructure();
        if (!host.isFormed() || host.getParallelLimit() != 1) throw new IllegalStateException("Basic crystal capacity");
        var batch = recipe("crystallization/ruby");
        var logic = host.getRecipeLogic();
        var items = input(host).getInventory().storage;
        items.setStackInSlot(0, ChemicalHelper.get(GTOTagPrefix.CRYSTAL_SEED, GTMaterials.Ruby, 2));
        items.setStackInSlot(1, ChemicalHelper.get(TagPrefix.dust, GTMaterials.Chromium, 2));
        var feed = part(host, FluidHatchPartMachine.class).tank;
        feed.setFluidInTank(0, GTMaterials.Aluminium.getFluid(864));
        feed.setFluidInTank(1, GTMaterials.Oxygen.getFluid(8000));
        host.getEnergyContainer().changeEnergy(host.getEnergyContainer().getEnergyCapacity());
        if (host.rejectRecipe(batch) == null || logic.checkMatchedRecipeAvailable(batch) ||
                items.getStackInSlot(0).getCount() != 2 || feed.getFluidInTank(0).getAmount() != 864)
            throw new IllegalStateException("Cold crystal chamber charged ruby inputs");
        host.invalidateStructure();
        for (var coil : coils) level.setBlockAndUpdate(coil, GTBlocks.COIL_KANTHAL.get().defaultBlockState());
        level.setBlockAndUpdate(roof, cooler.defaultBlockState());
        host.checkAndFormStructure();
        host.getEnergyContainer().changeEnergy(host.getEnergyContainer().getEnergyCapacity());
        if (!host.isFormed() || host.getParallelLimit() != 4 || !logic.checkMatchedRecipeAvailable(batch) ||
                !items.getStackInSlot(0).isEmpty() || !items.getStackInSlot(1).isEmpty() ||
                !feed.getFluidInTank(0).isEmpty() || !feed.getFluidInTank(1).isEmpty())
            throw new IllegalStateException("Two-seed ruby charge " + logic.getBestFailureReason());
        logic.serverTick();
        int progress = logic.getProgress();
        replacePart(host, roof, shell);
        logic.serverTick();
        if (progress <= 0 || !logic.isWaiting() || logic.getProgress() != progress)
            throw new IllegalStateException("Cooling repair must pause both crystals");
        replacePart(host, roof, cooler);
        for (int tick = 0; tick <= batch.duration && logic.isActive(); tick++) {
            host.getEnergyContainer().changeEnergy(host.getEnergyContainer().getEnergyCapacity());
            logic.serverTick();
        }
        var gems = bus(host, GTValues.IV, IO.OUT).getInventory().storage.getStackInSlot(0);
        if (!net.minecraft.world.item.ItemStack.matches(gems, ChemicalHelper.get(GTOTagPrefix.ARTIFICIAL_GEM,
                GTMaterials.Ruby, 2)) || logic.isActive()) throw new IllegalStateException("Ruby growth " + gems);
    }

    private void heatRecovery(BlockPos pos) {
        var exchanger = assemble(MultiBlockD.HEAT_EXCHANGER.get(), pos,
                "heat_exchanger", 'S', 'A', GTMachines.FLUID_IMPORT_HATCH_4X[GTValues.IV].get().getBlock(),
                GTMachines.FLUID_EXPORT_HATCH_4X[GTValues.IV].get().getBlock(),
                GTMachines.AUTO_MAINTENANCE_HATCH.get().getBlock(), GTBlocks.CASING_TUNGSTENSTEEL_ROBUST.get());
        var feed = exchanger.getParts().stream().filter(FluidHatchPartMachine.class::isInstance)
                .map(FluidHatchPartMachine.class::cast).filter(h -> h.tank.getHandlerIO() == IO.IN)
                .findFirst().orElseThrow().tank;
        var logic = exchanger.getRecipeLogic();
        for (var path : new String[] {"hot_sodium_potassium", "supercritical_sodium_potassium"}) {
            var cycle = recipe("heat_exchanger/" + path);
            var inputs = RecipeHelper.getInputFluids(cycle);
            var outputs = RecipeHelper.getOutputFluids(cycle);
            Runnable charge = () -> {
                feed.setFluidInTank(0, inputs.getFirst().copy());
                feed.setFluidInTank(1, inputs.getLast().copy());
            };
            charge.run();
            logic.findAndHandleRecipe();
            // Feed the next charge only after the current one is paid. Never run them in parallel.
            for (int i = 1; i <= 6; i++) {
                if (!logic.isWorking() || logic.getDuration() != 200 || !feed.getFluidInTank(0).isEmpty() ||
                        !feed.getFluidInTank(1).isEmpty()) throw new IllegalStateException("Heat recovery charge " + i);
                if (i < 5) charge.run();
                for (int tick = 0; tick < 200; tick++) logic.serverTick();
                take(exchanger, outputs.getFirst());
                take(exchanger, outputs.get(i == 5 ? 2 : 1));
                if (stored(exchanger, outputs.get(i == 5 ? 1 : 2)) != 0) {
                    throw new IllegalStateException("Exchanger delivered both steam grades for " + path);
                }
                if (i >= 5 && (!logic.isIdle() || logic.getTotalContinuousRunningTime() != 0)) {
                    throw new IllegalStateException("Starved exchanger kept its warm-up");
                }
                if (i == 5) {
                    charge.run();
                    logic.findAndHandleRecipe();
                }
            }
        }
    }

    /** Four identical charges need two complete banks. Removing one cell must hold the paid job. */
    private void refinery(BlockPos pos) {
        var inlet = GTMachines.FLUID_IMPORT_HATCH[GTValues.IV].get().getBlock();
        var host = (FuelRefineryMachine) form(MultiBlockB.FUEL_REFINING_COMPLEX.get(), pos,
                "fuel_refining_complex", '`', '^', GTMachines.ITEM_IMPORT_BUS[GTValues.IV].get().getBlock(),
                inlet, inlet, inlet, inlet, inlet, GTMachines.FLUID_EXPORT_HATCH[GTValues.IV].get().getBlock(),
                GTMachines.ENERGY_INPUT_HATCH[GTValues.IV].get().getBlock(),
                GTMachines.AUTO_MAINTENANCE_HATCH.get().getBlock(), GTBlocks.HIGH_POWER_CASING.get());
        var cells = sockets(host, "fuel_refining_complex", '`', 'X');
        if (cells.size() != RefiningSections.SLOTS) throw new IllegalStateException("Refinery cell sockets " + cells.size());
        var cell = GCYMBlocks.ELECTROLYTIC_CELL.get();
        var shell = GTBlocks.CASING_STAINLESS_CLEAN.get();
        int installed = 2 * RefiningSections.BANK;
        host.invalidateStructure();
        // Fit the initial banks in one pass. Re-forming restores live block checks for both repairs below.
        MultiblockWorldSavedData.getOrCreate(level).removeMapping(host.getDefaultPatternState());
        for (var coil : sockets(host, "fuel_refining_complex", '`', '['))
            level.setBlockAndUpdate(coil, GTBlocks.COIL_NICHROME.get().defaultBlockState());
        for (int i = 0; i < cells.size(); i++)
            level.setBlockAndUpdate(cells.get(i), (i < installed ? cell : shell).defaultBlockState());
        host.checkDefaultStructurePattern();
        host.checkAndFormStructure();
        if (!host.isFormed() || host.getParallelLimit() != 4)
            throw new IllegalStateException("Two refinery banks on nichrome coils must allow four parallels");
        host.setBatchEnabled(false);
        host.setOverclockCountLimit(0);
        host.getEnergyContainer().changeEnergy(host.getEnergyContainer().getEnergyCapacity());

        var batch = recipe("fuel_refining/cetane_boosted_diesel_b");
        var feeds = List.of(GTMaterials.Hydrogen.getFluid(40000), GTMaterials.Oxygen.getFluid(20000),
                GTMaterials.BioDiesel.getFluid(64000), GTMaterials.NitrationMixture.getFluid(16000),
                Refining.Cetane.getFluid(1600));
        var hatches = host.getParts().stream().filter(FluidHatchPartMachine.class::isInstance)
                .map(FluidHatchPartMachine.class::cast).filter(h -> h.tank.getHandlerIO() == IO.IN).toList();
        if (hatches.size() != feeds.size()) throw new IllegalStateException("Refinery needs five separate input hatches");
        for (int i = 0; i < feeds.size(); i++) hatches.get(i).tank.setFluidInTank(0, feeds.get(i));
        var carbon = input(host).getInventory().storage;
        carbon.setStackInSlot(0, ChemicalHelper.get(TagPrefix.dust, GTMaterials.Carbon, 48));
        var logic = host.getRecipeLogic();
        if (!logic.checkMatchedRecipeAvailable(batch) || logic.getLastRecipe().parallels != 4 ||
                !carbon.getStackInSlot(0).isEmpty() || hatches.stream().anyMatch(h -> !h.tank.isEmpty()))
            throw new IllegalStateException("Four refinery charges " + logic.getBestFailureReason());
        logic.serverTick();
        int paid = logic.getProgress();
        var product = GTMaterials.CetaneBoostedDiesel.getFluid(56000);
        var last = cells.get(installed - 1);
        replacePart(host, last, shell);
        long before = host.getEnergyContainer().getEnergyStored();
        for (int tick = 0; tick < 3; tick++) logic.serverTick();
        if (paid <= 0 || host.getParallelLimit() != 2 || !logic.isWaiting() || logic.getProgress() != paid ||
                host.getEnergyContainer().getEnergyStored() != before || stored(host, product) != 0)
            throw new IllegalStateException("An incomplete second bank must hold all four charges without drawing power");
        replacePart(host, last, cell);
        for (int tick = 0; tick <= batch.duration && logic.isActive(); tick++) {
            host.getEnergyContainer().changeEnergy(host.getEnergyContainer().getEnergyCapacity());
            logic.serverTick();
        }
        if (host.getParallelLimit() != 4 || logic.isActive() || stored(host, product) != product.getAmount())
            throw new IllegalStateException("Repaired bank must deliver 56 buckets of boosted diesel exactly once");
    }

    public static void checkChamberLinks(GameTestHelper test) {
        new FactoryLines(test.getLevel()).complex(test.absolutePos(new BlockPos(16, 3, 16)));
        test.succeed();
    }

    public static void checkFlotationDrying(GameTestHelper test) {
        var factory = new FactoryLines(test.getLevel());
        var froth = factory.flotation(test.absolutePos(new BlockPos(23, 6, 16)));
        factory.drying(test.absolutePos(new BlockPos(9, 6, 16)), froth);
        test.succeed();
    }

    public static void checkVibrationDrying(GameTestHelper test) {
        new FactoryLines(test.getLevel()).vibration(test.absolutePos(new BlockPos(16, 6, 16)));
        test.succeed();
    }

    public static void checkRareEarths(GameTestHelper test) {
        new FactoryLines(test.getLevel()).rareEarths(test.absolutePos(new BlockPos(16, 6, 16)));
        test.succeed();
    }

    public static void checkCrystalCooling(GameTestHelper test) {
        new FactoryLines(test.getLevel()).crystals(test.absolutePos(new BlockPos(16, 6, 16)));
        test.succeed();
    }

    public static void checkHeatRecovery(GameTestHelper test) {
        new FactoryLines(test.getLevel()).heatRecovery(test.absolutePos(new BlockPos(16, 6, 16)));
        test.succeed();
    }

    public static void checkRefineryBanks(GameTestHelper test) {
        // The 31×27×63 blueprint has its controller at (7, 2, 61), projecting left, up and north.
        new FactoryLines(test.getLevel()).refinery(test.absolutePos(new BlockPos(29, 4, 14)));
        test.succeed();
    }

    public void check() {
        var bus = GTMachines.ITEM_IMPORT_BUS[GTValues.IV].get().getBlock();
        var output = GTMachines.ITEM_EXPORT_BUS[GTValues.IV].get().getBlock();
        var water = GTMachines.FLUID_IMPORT_HATCH[GTValues.IV].get().getBlock();
        var fluids = GTMachines.FLUID_EXPORT_HATCH_4X[GTValues.IV].get().getBlock();
        var power = GTMachines.ENERGY_INPUT_HATCH[GTValues.IV].get().getBlock();
        var service = GTMachines.AUTO_MAINTENANCE_HATCH.get().getBlock();
        var source = startPlant(new BlockPos(680, 232, 680));
        var center = (ProcessingEncapsulatorMachine) form(MultiBlockH.PROCESSING_ENCAPSULATOR.get(),
                new BlockPos(800, 210, 800), "processing_encapsulator", 'Y', 'T',
                GTOMachines.MACHINE_ACCESS_TERMINAL.get().getBlock(), service, power, GCYMBlocks.CASING_ATOMIC.get());
        var module = (EncapsulatorExecutionModuleMachine) form(MultiBlockH.ENCAPSULATOR_EXECUTION_MODULE.get(),
                new BlockPos(695, 232, 680), "encapsulator_execution_module", 'C', 'B',
                bus, output, water, fluids, power, GTOBlocks.NAQUADAH_REINFORCED_PLANT_CASING.get());
        supply(module);
        var stick = GTItems.TOOL_DATA_STICK.asStack();
        if (!part(source, MachineAccessPort.class).configure(stick) ||
                !part(center, MachineAccessPort.class).configure(stick) || module.bind(center))
            throw new IllegalStateException("Recording a running plant or unpowered binding");
        center.getEnergyContainer().changeEnergy(center.getEnergyContainer().getEnergyCapacity());
        center.power();
        if (!module.bind(center) || module.nextStep() == null) throw new IllegalStateException("Powered line binding");
        var logic = module.getRecipeLogic();
        logic.findAndHandleRecipe();
        if (!logic.isWorking()) throw new IllegalStateException("Execution module failed to start");
        for (int i = 0; i < 150; i++) {
            module.getEnergyContainer().changeEnergy(8192);
            logic.serverTick();
        }
        int produced = stored(module, GTOMaterials.SilicaSol.getFluid(1));
        if (produced != 144) throw new IllegalStateException("Packaged silica sol " + produced + " " +
                logic.getStatus() + " progress " + logic.getProgress() + " of " + logic.getDuration());
        plantChambers(source);
        complex(new BlockPos(940, 205, 800));
        drying(new BlockPos(716, 232, 676), flotation(new BlockPos(730, 232, 676)));
        rareEarths(new BlockPos(744, 232, 676));
        crystals(new BlockPos(762, 232, 676));
        heatRecovery(new BlockPos(780, 232, 676));
        GtoceumCore.LOGGER.info("Powered encapsulation, Chemical Plant and linked Chemical Complex chambers passed");
        var star = form(GeneratorMultiblock.ANNIHILATE_GENERATOR.get(), new BlockPos(1024, 196, 1024),
                "annihilate_generator", 'N', 'K', bus, output, GTOMachines.WIRELESS_ENERGY_INTERFACE_HATCH.get().getBlock(),
                GTBlocks.HIGH_POWER_CASING.get());
        var hatch = part(star, WirelessEnergyHatch.class);
        hatch.setOwnerUUID(owner);
        var tower = MachinePortTest.buildTower(level, new BlockPos(690, 232, 710), owner);
        if (!tower.isFormed()) throw new IllegalStateException("Star tower formation");
        var node = dev.gtoceum.core.MEGridFixture.power(level, tower);
        dev.gtoceum.core.MEGridFixture.join(node, hatch);
        tower.store(tower.capacity());
        var fuel = recipe("annihilate_generator/infinity_antimatter_fuel_rod");
        input(star).getInventory().storage.insertItem(0, GTOItems.INFINITY_ANTIMATTER_FUEL_ROD.asStack(), false);
        var run = star.getRecipeLogic();
        if (!run.checkMatchedRecipeAvailable(fuel)) throw new IllegalStateException("Star start " + star.getMaxVoltage());
        for (int i = 0; i < 400; i++) {
            run.serverTick();
            hatch.transfer();
        }
        long stored = hatch.energyContainer.getEnergyStored();
        if (stored <= 0 || !tower.stored().equals(tower.capacity())) throw new IllegalStateException("Star backpressure");
        tower.store(java.math.BigInteger.ZERO);
        hatch.transfer();
        if (tower.stored().longValueExact() != tower.throughput() ||
                stored - hatch.energyContainer.getEnergyStored() != tower.throughput())
            throw new IllegalStateException("Star restart after backpressure");
        GtoceumCore.LOGGER.info("Artificial Star backpressure passed with {} EU", stored);
    }
}
