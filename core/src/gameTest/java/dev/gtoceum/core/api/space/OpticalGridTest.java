// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.space;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.WorkableTieredMachine;
import com.gregtechceu.gtceu.api.capability.IEnergyContainer;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableComputationContainer;
import com.gregtechceu.gtceu.common.blockentity.OpticalPipeBlockEntity;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.machines.GTResearchMachines;
import com.gregtechceu.gtceu.common.machine.multiblock.electric.research.HPCAMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.electric.research.NetworkSwitchMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.EnergyHatchPartMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.FluidHatchPartMachine;
import dev.gtoceum.core.MachinePortTest;
import dev.gtoceum.core.common.data.GTOFluids;
import dev.gtoceum.core.common.data.GTOMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** Exercise the live tick scheduler, including hatch auto-IO and optical allocation reset. */
public final class OpticalGridTest {
    private static final int LOAD_TICKS = 400;
    private static final int CAPACITY = 2 * 49152;
    private static final long STARTER = 32L * GTValues.V[GTValues.MAX];
    private static final int START = 200;
    private static final IFluidHandler.FluidAction EXECUTE = IFluidHandler.FluidAction.EXECUTE;

    public static void check(GameTestHelper helper) {
        var pos = new BlockPos(16, 7, 16);
        var station = (DysonReceiver) MachinePortTest.form(helper, DysonMachines.RECEIVER.get(), pos);
        var front = station.getFrontFacing();
        var input = station.getParts().stream().filter(p -> p.getDefinition() ==
                GTResearchMachines.COMPUTATION_HATCH_RECEIVER.get()).findFirst().orElseThrow();
        input.setFrontFacing(front);
        int height = input.getBlockPos().getY() - station.getBlockPos().getY();
        var relay = pos.relative(front, 4);
        var hub = relay.relative(front, 4);
        var downstream = buildSwitch(helper, relay, front, height, false);
        var network = buildSwitch(helper, hub, front, height, true);
        pipe(helper, input.getBlockPos().relative(front), front.getOpposite(), front);
        pipe(helper, helper.absolutePos(relay).above(height).relative(front), front.getOpposite(), front);
        var left = branch(helper, hub, front, front.getClockWise(), height);
        var right = branch(helper, hub, front, front.getCounterClockWise(), height);
        var port = input.getTrait(NotifiableComputationContainer.class);
        int demand = SpaceBody.MARS.receiverCWU(100000);
        helper.assertTrue(demand > CAPACITY / 2 && demand <= CAPACITY, "Mars must require both arrays");
        helper.runAfterDelay(70, () -> left.array.setWorkingEnabled(false));
        helper.runAfterDelay(75, () -> {
            helper.assertTrue(port.requestCWUt(demand, true) == CAPACITY / 2,
                    "A disabled branch must take its capacity offline");
            left.array.setWorkingEnabled(true);
        });
        // A separate GameTest environment keeps this long-lived galaxy claim out of other test batches.
        var spheres = DysonSphere.get(helper.getLevel());
        var saved = spheres.state(helper.getLevel());
        var relayPower = switchPower(downstream);
        var hubPower = switchPower(network);
        var loop = new Runnable() {
            int index = 130;

            @Override
            public void run() {
                boolean finished = index == START + LOAD_TICKS;
                try {
                    if (finished) {
                        left.verify(helper);
                        right.verify(helper);
                        helper.assertTrue(relayPower.getEnergyStored() > relayPower.getEnergyCapacity() / 2 &&
                                hubPower.getEnergyStored() > hubPower.getEnergyCapacity() / 2, "Switch recharge failed");
                        helper.succeed();
                        return;
                    }
                    if (index == 130) {
                        spheres.update(helper.getLevel(), new DysonSphere.State(2, 0));
                        SatelliteCenterTest.fill(station, new FluidStack(GTOFluids.GELID_CRYOTHEUM.get().getSource(), 40));
                    }
                    work();
                    index++;
                } catch (RuntimeException | Error failure) {
                    finished = true;
                    throw failure;
                } finally {
                    if (finished) {
                        station.getRecipeLogic().interruptRecipe();
                        spheres.update(helper.getLevel(), saved);
                    }
                }
            }

            private void work() {
                if (index == START) {
                    left.startLoad();
                    right.startLoad();
                }
                var power = station.getEnergyContainer();
                Feed.transfer(helper, power, relayPower, GTValues.V[GTValues.UV]);
                Feed.transfer(helper, power, hubPower, GTValues.V[GTValues.UV]);
                left.produce(helper, power);
                right.produce(helper, power);
                if (index < START) return;
                int available = port.requestCWUt(Integer.MAX_VALUE, true);
                // Depending on block tick order the receiver may already have taken its one CWU.
                helper.assertTrue(available >= CAPACITY - 1 && available <= CAPACITY && downstream.isActive(),
                        "Tick " + index + " available " + available +
                        ", switch " + network.isActive() + " capacity " + network.getMaxCWUt() +
                        ", arrays " + left.array.getMaxCWUt() + "/" + right.array.getMaxCWUt());
                helper.assertTrue(port.requestCWUt(demand, false) == demand, "Mars workload");
                helper.assertTrue(port.requestCWUt(CAPACITY - demand - 1, false) == CAPACITY - demand - 1 &&
                        port.requestCWUt(2, true) <= 1, "Reserve one CWU for the generating receiver");
            }
        };
        // GameTest keys scheduled work by Runnable identity. Give each tick its own callback.
        for (int tick = 130; tick <= START + LOAD_TICKS; tick++) helper.runAfterDelay(tick, loop::run);
    }

    private static IEnergyContainer switchPower(NetworkSwitchMachine network) {
        return network.getParts().stream().filter(EnergyHatchPartMachine.class::isInstance)
                .map(p -> ((EnergyHatchPartMachine) p).energyContainer).findFirst().orElseThrow();
    }

    private static NetworkSwitchMachine buildSwitch(GameTestHelper helper, BlockPos hub, Direction front, int height,
                                                    boolean split) {
        var level = helper.getLevel();
        var center = helper.absolutePos(hub);
        var side = front.getClockWise();
        for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) for (int z = 0; z <= 2; z++) {
            var pos = center.relative(side, x).above(y).relative(front, -z);
            var block = GTBlocks.COMPUTER_CASING.get().defaultBlockState();
            if (x == 0 && y == 0 && z == 0) block = GTResearchMachines.NETWORK_SWITCH.get().getBlock().defaultBlockState();
            if (x == 0 && y == 0 && z == 1) block = GTBlocks.ADVANCED_COMPUTER_CASING.get().defaultBlockState();
            if (x == 0 && y == height && z == 2)
                block = GTResearchMachines.COMPUTATION_HATCH_TRANSMITTER.get().getBlock().defaultBlockState();
            if ((split ? x != 0 : x == 0) && y == height && z == 0)
                block = GTResearchMachines.COMPUTATION_HATCH_RECEIVER.get().getBlock().defaultBlockState();
            if (x == 1 && y == 0 && z == 0) block = GTMachines.ENERGY_INPUT_HATCH[GTValues.UV].get().getBlock().defaultBlockState();
            if (x == -1 && y == 0 && z == 0) block = GTMachines.AUTO_MAINTENANCE_HATCH.get().getBlock().defaultBlockState();
            level.setBlockAndUpdate(pos, block);
            var part = MetaMachine.getMachine(level, pos);
            if (part != null) part.setFrontFacing(z == 2 ? front.getOpposite() : front);
        }
        var network = (NetworkSwitchMachine) MetaMachine.getMachine(level, center);
        network.checkAndFormStructure();
        helper.assertTrue(network.isFormed() && network.getEnergyUsage() == (split ? 3 : 2) * NetworkSwitchMachine.EUT_PER_HATCH,
                "Switch must form with the expected optical hatches");
        var power = switchPower(network);
        power.changeEnergy(power.getEnergyCapacity() / 8);
        return network;
    }

    private static Feed branch(GameTestHelper helper, BlockPos hub, Direction front, Direction side, int height) {
        var pos = hub.relative(front, 4).relative(side, 4);
        var array = MachinePortTest.formArray(helper, pos, OrbitalComputing.STELLAR);
        helper.assertTrue(array.isFormed(), "Bridged Stellar array must form");
        var output = array.getParts().stream().filter(p -> p.getDefinition() ==
                GTResearchMachines.COMPUTATION_HATCH_TRANSMITTER.get()).findFirst().orElseThrow();
        output.setFrontFacing(front.getOpposite());
        var corner = helper.absolutePos(hub).above(height).relative(front);
        for (int i = 1; i <= 4; i++) pipe(helper, corner.relative(side, i),
                i == 1 ? front.getOpposite() : side.getOpposite(), i == 4 ? front : side);
        for (int i = 1; i <= 2; i++) pipe(helper, corner.relative(side, 4).relative(front, i), front.getOpposite(), front);
        helper.assertTrue(corner.relative(side, 4).relative(front, 3).equals(output.getBlockPos()), "Transmitter alignment");

        var level = helper.getLevel();
        var energy = array.getParts().stream().filter(EnergyHatchPartMachine.class::isInstance).findFirst().orElseThrow();
        energy.setFrontFacing(front.getOpposite());
        var dynamoPos = energy.getBlockPos().relative(front.getOpposite());
        level.setBlockAndUpdate(dynamoPos, GTMachines.ENERGY_OUTPUT_HATCH_16A[GTValues.MAX].get().getBlock().defaultBlockState());
        var dynamo = (EnergyHatchPartMachine) MetaMachine.getMachine(level, dynamoPos);
        dynamo.setFrontFacing(front);
        var coolant = (FluidHatchPartMachine) array.getParts().stream().filter(FluidHatchPartMachine.class::isInstance)
                .findFirst().orElseThrow();
        coolant.setFrontFacing(front);
        var tankPos = coolant.getBlockPos().relative(front);
        level.setBlockAndUpdate(tankPos, GTMachines.FLUID_EXPORT_HATCH[GTValues.UV].get().getBlock().defaultBlockState());
        var tank = (FluidHatchPartMachine) MetaMachine.getMachine(level, tankPos);
        tank.setFrontFacing(front.getOpposite());
        var mixers = new WorkableTieredMachine[2];
        for (int i = 0; i < mixers.length; i++) {
            var mixer = hub.relative(side, 8).relative(front, i);
            helper.setBlock(mixer, GTMachines.MIXER[GTValues.UIV].get().getBlock());
            mixers[i] = (WorkableTieredMachine) MetaMachine.getMachine(level, helper.absolutePos(mixer));
        }
        helper.runAfterDelay(4, () -> dynamo.energyContainer.changeEnergy(STARTER));
        return new Feed(array, dynamo, coolant, tank, mixers);
    }

    private static final class Feed {
        final HPCAMachine array;
        final EnergyHatchPartMachine dynamo;
        final FluidHatchPartMachine coolant, tank;
        final WorkableTieredMachine[] mixers;
        long supplied, mixerPower;
        int produced;
        long initialEnergy;
        int initialCoolant;

        Feed(HPCAMachine array, EnergyHatchPartMachine dynamo, FluidHatchPartMachine coolant,
             FluidHatchPartMachine tank, WorkableTieredMachine[] mixers) {
            this.array = array;
            this.dynamo = dynamo;
            this.coolant = coolant;
            this.tank = tank;
            this.mixers = mixers;
        }

        // Model distribution only. Every EU and mB reaching the external hatches must leave a real machine.
        private static long transfer(GameTestHelper helper, IEnergyContainer source, IEnergyContainer target, long limit) {
            long moved = target.changeEnergy(Math.min(limit, source.getEnergyStored()));
            helper.assertTrue(source.changeEnergy(-moved) == -moved, "Receiver transfer mismatch");
            return moved;
        }

        void produce(GameTestHelper helper, IEnergyContainer source) {
            for (var mixer : mixers) {
                mixerPower += transfer(helper, source, mixer.energyContainer, GTValues.V[GTValues.UIV]);
                mixer.importFluids.fill(GTMaterials.PolychlorinatedBiphenyl.getFluid(750), EXECUTE);
                mixer.importFluids.fill(GTOMaterials.CoolantLiquid.getFluid(250), EXECUTE);
                var batch = mixer.exportFluids.drain(GTMaterials.PCBCoolant.getFluid(1000), EXECUTE);
                if (!batch.isEmpty()) {
                    helper.assertTrue(tank.tank.fillInternal(batch, EXECUTE) == batch.getAmount(), "Coolant transfer mismatch");
                    produced += batch.getAmount();
                }
            }
            supplied += transfer(helper, source, dynamo.energyContainer, GTValues.V[GTValues.MAX]);
        }

        private long energyStock() {
            return dynamo.energyContainer.getEnergyStored() + array.getEnergyContainer().getEnergyStored();
        }

        private int coolantStock() {
            return tank.tank.getFluidInTank(0).getAmount() + coolant.tank.getFluidInTank(0).getAmount();
        }

        void startLoad() {
            initialEnergy = energyStock();
            initialCoolant = coolantStock();
        }

        void verify(GameTestHelper helper) {
            long used = STARTER + supplied - energyStock();
            int fluid = produced - coolantStock();
            helper.assertTrue(energyStock() >= initialEnergy && coolantStock() >= initialCoolant,
                    "Loaded grid depleted reserves by " + (initialEnergy - energyStock()) + " EU and " +
                            (initialCoolant - coolantStock()) + " mB");
            dev.gtoceum.core.GtoceumCore.LOGGER.info("Stellar grid branch supplied {} EU, used {} EU, mixed {} mB, used {} mB",
                    supplied, used, produced, fluid);
            helper.assertTrue(supplied >= used && mixerPower > 0 && produced >= 1536 * LOAD_TICKS,
                    "Production deficit " + supplied + "/" + used + " EU, " + produced + " mB");
            helper.assertTrue(used > 8 * array.getEnergyContainer().getEnergyCapacity(), "Array did not cycle power " + used);
            helper.assertTrue(fluid > 2 * coolant.tank.getTankCapacity(0) && array.getTemperature() < 300,
                    "Array did not sustain cooling " + fluid + " at " + array.getTemperature());
        }
    }

    private static void pipe(GameTestHelper helper, BlockPos pos, Direction in, Direction out) {
        var level = helper.getLevel();
        helper.assertTrue(level.isEmptyBlock(pos), "Blocked optical path at " + pos);
        level.setBlockAndUpdate(pos, GTBlocks.OPTICAL_PIPES[0].get().defaultBlockState());
        var pipe = (OpticalPipeBlockEntity) level.getBlockEntity(pos);
        helper.runAfterDelay(5, () -> {
            pipe.setConnection(in, true, false);
            pipe.setConnection(out, true, false);
        });
    }
}
