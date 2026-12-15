// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.pattern;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableElectricMultiblockMachine;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.common.data.*;
import com.gregtechceu.gtceu.common.machine.multiblock.part.FluidHatchPartMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.ItemBusPartMachine;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.MachinePortTest;
import dev.gtoceum.core.api.machine.multiblock.*;
import dev.gtoceum.core.common.data.*;
import dev.gtoceum.core.common.data.machines.*;
import dev.gtoceum.core.common.wireless.energy.WirelessEnergyHatch;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import java.util.ArrayList;
import java.util.UUID;

/** Exercise the full size blueprints in a disposable world, outside the GameTest room bounds. */
public final class FactoryLines {
    private final ServerLevel level;
    private final UUID owner = UUID.randomUUID();
    public FactoryLines(ServerLevel level) { this.level = level; }

    private WorkableElectricMultiblockMachine form(MultiblockMachineDefinition def, BlockPos pos,
            String file, char origin, char socket, Block... ports) {
        level.setBlockAndUpdate(pos, def.getBlock().defaultBlockState());
        var host = (WorkableElectricMultiblockMachine) MachinePortTest.formPlaced(level, def, pos, false);
        host.setOwnerUUID(owner);
        if (host.isFormed()) host.invalidateStructure();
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
        for (int i = 0; i < sockets.size(); i++) {
            var target = pos.offset(sockets.get(i).subtract(anchor));
            level.setBlockAndUpdate(target, ports[Math.min(i, ports.length - 1)].defaultBlockState());
        }
        host.checkAndFormStructure();
        if (!host.isFormed()) throw new IllegalStateException(file + " " + host.getDefaultPatternState().getErrors());
        GtoceumCore.LOGGER.info("Formed full {}", file);
        return host;
    }

    private GTRecipe recipe(String name) {
        return (GTRecipe) level.getServer().getRecipeManager().byKey(ResourceKey.create(
                Registries.RECIPE, GtoceumCore.id(name))).orElseThrow(() -> new IllegalStateException(name)).value();
    }

    private static <T> T part(WorkableElectricMultiblockMachine host, Class<T> type) {
        return host.getParts().stream().filter(type::isInstance).map(type::cast).findFirst().orElseThrow();
    }

    private static ItemBusPartMachine input(WorkableElectricMultiblockMachine host) {
        return host.getParts().stream().filter(ItemBusPartMachine.class::isInstance).map(ItemBusPartMachine.class::cast)
                .filter(bus -> bus.getInventory().getHandlerIO() == IO.IN).findFirst().orElseThrow();
    }

    private static void supply(WorkableElectricMultiblockMachine host) {
        var inv = input(host).getInventory().storage;
        inv.insertItem(0, ChemicalHelper.get(TagPrefix.dust, GTMaterials.SodiumHydroxide, 2), false);
        inv.insertItem(1, ChemicalHelper.get(TagPrefix.dust, GTMaterials.Silicon), false);
        for (var part : host.getParts()) {
            if (part instanceof FluidHatchPartMachine hatch && hatch.tank.getHandlerIO() == IO.IN)
                hatch.tank.fill(GTMaterials.Water.getFluid(288), IFluidHandler.FluidAction.EXECUTE);
        }
        host.getEnergyContainer().changeEnergy(host.getEnergyContainer().getEnergyCapacity());
    }

    public void check() {
        var bus = GTMachines.ITEM_IMPORT_BUS[GTValues.IV].get().getBlock();
        var output = GTMachines.ITEM_EXPORT_BUS[GTValues.IV].get().getBlock();
        var water = GTMachines.FLUID_IMPORT_HATCH[GTValues.IV].get().getBlock();
        var fluids = GTMachines.FLUID_EXPORT_HATCH_4X[GTValues.IV].get().getBlock();
        var power = GTMachines.ENERGY_INPUT_HATCH[GTValues.IV].get().getBlock();
        var service = GTMachines.AUTO_MAINTENANCE_HATCH.get().getBlock();
        var source = form(MultiBlockA.CHEMICAL_PLANT.get(), new BlockPos(680, 232, 680), "chemical_plant", 'a', 'b',
                bus, output, water, fluids, power, service, GTOMachines.MACHINE_ACCESS_LINK.get().getBlock(),
                GTBlocks.CASING_PTFE_INERT.get());
        var center = (ProcessingEncapsulatorMachine) form(MultiBlockH.PROCESSING_ENCAPSULATOR.get(),
                new BlockPos(800, 210, 800), "processing_encapsulator", 'Y', 'T',
                GTOMachines.MACHINE_ACCESS_TERMINAL.get().getBlock(), service, power, GCYMBlocks.CASING_ATOMIC.get());
        var module = (EncapsulatorExecutionModuleMachine) form(MultiBlockH.ENCAPSULATOR_EXECUTION_MODULE.get(),
                new BlockPos(695, 232, 680), "encapsulator_execution_module", 'C', 'B',
                bus, output, water, fluids, power, GTOBlocks.NAQUADAH_REINFORCED_PLANT_CASING.get());
        supply(source);
        supply(module);
        var stick = GTItems.TOOL_DATA_STICK.asStack();
        if (!source.getRecipeLogic().checkMatchedRecipeAvailable(recipe("large_chemical_reactor/silicasol")) ||
                !part(source, MachineAccessPort.class).configure(stick) ||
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
        int produced = 0;
        for (var part : module.getParts()) if (part instanceof FluidHatchPartMachine hatch &&
                hatch.tank.getHandlerIO() == IO.OUT)
            produced += hatch.tank.drain(GTOMaterials.SilicaSol.getFluid(1000), IFluidHandler.FluidAction.SIMULATE).getAmount();
        if (produced != 144) throw new IllegalStateException("Packaged silica sol " + produced + " " +
                logic.getStatus() + " progress " + logic.getProgress() + " of " + logic.getDuration());
        GtoceumCore.LOGGER.info("Powered encapsulation passed");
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
