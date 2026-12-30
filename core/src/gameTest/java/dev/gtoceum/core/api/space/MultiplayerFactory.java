// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.space;

import appeng.api.networking.IManagedGridNode;
import appeng.core.definitions.AEBlocks;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.capability.IEnergyContainer;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.common.blockentity.OpticalPipeBlockEntity;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.machines.GTResearchMachines;
import com.gregtechceu.gtceu.common.machine.multiblock.electric.research.HPCAMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.electric.research.NetworkSwitchMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.FluidHatchPartMachine;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.MachinePortTest;
import dev.gtoceum.core.ae.ConnectorTest;
import dev.gtoceum.core.api.pattern.PlantRecoveryTest;
import dev.gtoceum.core.common.chemistry.ChemicalPlantMachine;
import dev.gtoceum.core.common.wireless.energy.WirelessEnergyInterfaceMachine;
import dev.gtoceum.core.common.wireless.energy.WirelessReceivers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** Keep ME power and optical computation active while a remote Plant unloads during the two-client reconnect. */
public final class MultiplayerFactory {
    private static final int CAPACITY = 49152;
    // Above the far connector, wholly inside the same chunk.
    private static final BlockPos PLANT = new BlockPos(1608, 248, 1608);
    private final ServerLevel level;
    private final HPCAMachine array;
    private final NetworkSwitchMachine relay;
    private final FluidHatchPartMachine coolant;
    private final IEnergyContainer supply, output, switchPower;
    private final Direction front;
    private final OpticalPipeBlockEntity pipe;
    private IManagedGridNode remote;
    private ChemicalPlantMachine original;
    private int ticks, transfers, placedAt, unloadedAt, reloadedAt, loadedTicks;
    private long paid;
    private double connectorPower;
    private boolean verified;

    public MultiplayerFactory(ServerLevel level) {
        this.level = level;
        // The first player's tower keeps this chunk active even while its owner is offline.
        var pos = new BlockPos(21 * 16 + 8, 216, 328);
        array = MachinePortTest.formArray(level, pos, OrbitalComputing.STELLAR);
        if (!array.isFormed()) throw new IllegalStateException("Multiplayer array formation");
        var transmitter = array.getParts().stream().filter(p -> p.getDefinition()
                == GTResearchMachines.COMPUTATION_HATCH_TRANSMITTER.get()).findFirst().orElseThrow();
        front = array.getFrontFacing().getOpposite();
        transmitter.setFrontFacing(front.getOpposite());
        int height = transmitter.getBlockPos().getY() - pos.getY();
        relay = OpticalGridTest.buildSwitch(level, pos.relative(front.getOpposite(), 2), front, height, false);
        switchPower = OpticalGridTest.switchPower(relay);
        var pipePos = transmitter.getBlockPos().relative(front.getOpposite());
        if (!level.isEmptyBlock(pipePos)) throw new IllegalStateException("Optical line obstructed");
        level.setBlockAndUpdate(pipePos, GTBlocks.OPTICAL_PIPES[0].get().defaultBlockState());
        pipe = (OpticalPipeBlockEntity) level.getBlockEntity(pipePos);
        coolant = (FluidHatchPartMachine) array.getParts().stream().filter(FluidHatchPartMachine.class::isInstance)
                .findFirst().orElseThrow();
        var inputPos = pos.above(10);
        level.setBlockAndUpdate(inputPos.below(), AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
        level.setBlockAndUpdate(inputPos, WirelessReceivers.INTERFACE.get().getBlock().defaultBlockState());
        level.setBlockAndUpdate(inputPos.east(), WirelessReceivers.OUTPUT[GTValues.MAX].get().getBlock().defaultBlockState());
        supply = ((WirelessEnergyInterfaceMachine) MetaMachine.getMachine(level, inputPos)).energyContainer;
        output = ((WirelessEnergyInterfaceMachine) MetaMachine.getMachine(level, inputPos.east())).energyContainer;
        level.setChunkForced(100, 100, true);
        level.getChunk(100, 100);
        ConnectorTest.prepare(level);
    }

    private void charge(IEnergyContainer target) {
        long moved = target.changeEnergy(output.getEnergyStored());
        if (output.changeEnergy(-moved) != -moved) throw new IllegalStateException("ME power imbalance");
        paid += moved;
    }

    public void tick() {
        if (++ticks == 5) {
            pipe.setConnection(front, true, false);
            pipe.setConnection(front.getOpposite(), true, false);
        }
        // Synchronous getChunk() can finish before either chunk runs block entities.
        if (remote == null) {
            if (ticks > 400) throw new IllegalStateException("Connector chunks never started ticking");
            if (ConnectorTest.ticking(level)) {
                ConnectorTest.place(level);
                remote = ConnectorTest.remote(level);
                original = PlantRecoveryTest.prepare(level, PLANT);
                placedAt = ticks;
            }
        }
        // Isolate network transfer from generation. The long optical test supplies the production machines.
        supply.changeEnergy(supply.getEnergyCapacity() - supply.getEnergyStored());
        charge(switchPower);
        charge(array.getEnergyContainer());
        coolant.tank.fillInternal(GTMaterials.PCBCoolant.getFluid(4096), IFluidHandler.FluidAction.EXECUTE);
        if (ticks < 100) return;
        int available = relay.requestCWUt(CAPACITY, false);
        if (available != CAPACITY || array.getTemperature() >= 300) {
            throw new IllegalStateException("Optical load " + available + " CWU/t at tick " + ticks
                    + ", array " + array.getRecipeLogic().getStatus() + ", relay " + relay.getRecipeLogic().getStatus()
                    + ", paid " + paid + ", heat " + array.getTemperature());
        }
        loadedTicks++;
        if (remote == null || ticks - placedAt < 50) return;
        if (unloadedAt == 0 || reloadedAt != 0 && ticks - reloadedAt >= 50) {
            ConnectorTest.transfer(level, transfers);
            // While clients build JEI and reload data the link can outlive two full dense cells.
            // Supply the same batteries only while connected. Leave the remote drive and Plant untouched.
            if (++transfers % 100 == 0) connectorPower += ConnectorTest.recharge(level);
        } else if (reloadedAt == 0 && !remote.isReady() && original.isRemoved()
                && level.getChunkSource().getChunkNow(100, 100) == null) {
            ConnectorTest.disconnected(level);
            level.setChunkForced(100, 100, true);
            level.getChunk(100, 100);
            reloadedAt = ticks;
        }
    }

    public void disconnect() {
        if (transfers < 20) throw new IllegalStateException("Remote connector did not start");
        // Both clients have seen the datapack reload. A must still hold its paid pressure
        // order and B must retain its completed products behind the output restriction.
        PlantRecoveryTest.verify(level, PLANT, false);
        unloadedAt = ticks;
        level.setChunkForced(100, 100, false);
    }

    public boolean verified() {
        if (verified) return true;
        if (ticks - unloadedAt > 900 && reloadedAt == 0) throw new IllegalStateException("Connector chunk stayed loaded");
        if (reloadedAt == 0 || ticks - reloadedAt < 80 || loadedTicks < 2400 || transfers < 1600) return false;
        if (paid <= 0) throw new IllegalStateException("Optical consumer received no ME energy");
        if (!(connectorPower > 0)) throw new IllegalStateException("Connector cells received no recharge");
        if (!original.isRemoved() || MetaMachine.getMachine(level, PLANT) == original)
            throw new IllegalStateException("Remote Plant did not unload with the connector");
        PlantRecoveryTest.verify(level, PLANT, true);
        GtoceumCore.LOGGER.info("Multiplayer Chemical Plant delivery passed after reload and reconnect");
        GtoceumCore.LOGGER.info("Multiplayer connector recharge {} AE", connectorPower);
        GtoceumCore.LOGGER.info("Multiplayer optical load passed: {} ticks at {} CWU/t, {} EU, {} connector transfers",
                loadedTicks, CAPACITY, paid, transfers);
        verified = true;
        return true;
    }
}
