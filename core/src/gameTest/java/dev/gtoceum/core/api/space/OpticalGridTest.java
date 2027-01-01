// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.space;

import cc.aoii.chemistry.material.ChemicalMaterials;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.common.machine.trait.ProgrammableCircuitSlotTrait;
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
import dev.gtoceum.core.FluidTransfers;
import dev.gtoceum.core.MachinePortTest;
import dev.gtoceum.core.common.data.GTOMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.fluids.FluidStack;

import static net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE;

/** Exercise the live tick scheduler, including hatch auto-IO and optical allocation reset. */
public final class OpticalGridTest {
    private static final int LOAD_TICKS = Boolean.parseBoolean(System.getenv("GTO_NETWORK_SOAK")) ? 12000 : 400;
    private static final int CAPACITY = 36 * 49152;
    private static final int LAUNCHES = 40;
    private static final long STARTER = 32L * GTValues.V[GTValues.MAX];
    private static final int START = 200;

    public static void check(GameTestHelper helper) {
        var pos = new BlockPos(26, 50, 26);
        var station = (DysonReceiver) MachinePortTest.form(helper, DysonMachines.RECEIVER.get(), pos);
        var front = station.getFrontFacing();
        var input = station.getParts().stream().filter(p -> p.getDefinition() ==
                GTResearchMachines.COMPUTATION_HATCH_RECEIVER.get()).findFirst().orElseThrow();
        input.setFrontFacing(front);
        int height = input.getBlockPos().getY() - station.getBlockPos().getY();
        var relay = pos.relative(front, 4);
        var laser = station.getParts().stream().filter(p -> p.getDefinition() ==
                dev.gtoceum.core.common.data.GTOMachines.LASER_OUTPUT_HATCH_1048576[GTValues.OpV].get()).findFirst().orElseThrow();
        var face = java.util.Arrays.stream(Direction.values()).filter(d ->
                helper.getLevel().isEmptyBlock(laser.getBlockPos().relative(d)) && d != front).findFirst().orElseThrow();
        laser.setFrontFacing(face);
        var sink = laser.getBlockPos().relative(face);
        helper.getLevel().setBlockAndUpdate(sink, dev.gtoceum.core.common.data.GTOMachines
                .LASER_INPUT_HATCH_1048576[GTValues.OpV].get().getBlock().defaultBlockState());
        var intake = MetaMachine.getMachine(helper.getLevel(), sink);
        intake.setFrontFacing(face.getOpposite());
        var distribution = intake.getTrait(com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableLaserContainer.class);
        var downstream = buildSwitch(helper, relay, front, height, false);
        var networks = new java.util.ArrayList<NetworkSwitchMachine>();
        var feeds = new java.util.ArrayList<Feed>();
        pipe(helper, input.getBlockPos().relative(front), front.getOpposite(), front);
        // Two trunks, each splitting three ways twice. Separate vertical runs use separate pipe columns.
        for (int trunk : new int[]{-25, 25}) {
            var first = connect(helper, relay, front, height, trunk);
            networks.add(buildSwitch(helper, first, front, height, false));
            for (int fork : new int[]{-15, 0, 15}) {
                var second = connect(helper, first, front, height, fork);
                networks.add(buildSwitch(helper, second, front, height, false));
                for (int floor : new int[]{-5, 0, 5}) {
                    var center = connect(helper, second, front, height, floor);
                    networks.add(buildSwitch(helper, center, front, height, true));
                    feeds.add(branch(helper, center, front, front.getClockWise(), height));
                    feeds.add(branch(helper, center, front, front.getCounterClockWise(), height));
                }
            }
        }
        var port = input.getTrait(NotifiableComputationContainer.class);
        int demand = SpaceBody.PLUTO.receiverCWU(100000);
        int reserve = SpaceBody.EARTH.receiverCWU(LAUNCHES);
        helper.assertTrue(demand > CAPACITY * 2 / 3 && demand <= CAPACITY, "Pluto must require both trunks");
        var outage = switchPower(networks.getFirst());
        helper.runAfterDelay(70, () -> outage.changeEnergy(-outage.getEnergyStored()));
        helper.runAfterDelay(75, () -> {
            int available = port.requestCWUt(demand, true);
            helper.assertTrue(available == CAPACITY / 2,
                    "Unpowered switch must disconnect one trunk, available " + available +
                            ", relay " + downstream.getMaxCWUt() + "/" + downstream.requestCWUt(demand, true) +
                            " " + downstream.getRecipeLogic().getStatus() + " port " + port.getComputationProvider() +
                            ", hubs " + networks.stream().map(n -> n.requestCWUt(demand, true)).toList());
            outage.changeEnergy(outage.getEnergyCapacity() / 8);
        });
        // A separate GameTest environment keeps this long-lived galaxy claim out of other test batches.
        var spheres = DysonSphere.get(helper.getLevel());
        var saved = spheres.state(helper.getLevel());
        var relayPower = switchPower(downstream);
        var hubs = networks.stream().map(OpticalGridTest::switchPower).toList();
        var loop = new Runnable() {
            int index = 130;
            dev.gtoceum.core.WirelessRoutingTest.LiveTeams teams;

            @Override
            public void run() {
                boolean finished = index == START + LOAD_TICKS;
                try {
                    if (finished) {
                        feeds.forEach(feed -> feed.verify(helper));
                        helper.assertTrue(relayPower.getEnergyStored() > relayPower.getEnergyCapacity() / 2 &&
                                hubs.stream().allMatch(h -> h.getEnergyStored() > h.getEnergyCapacity() / 2), "Switch recharge failed");
                        dev.gtoceum.core.GtoceumCore.LOGGER.info("Optical grid passed {} load ticks and {} ME splits",
                                LOAD_TICKS, LOAD_TICKS / 20);
                        helper.succeed();
                        return;
                    }
                    if (index == 130) {
                        spheres.update(helper.getLevel(), new DysonSphere.State(LAUNCHES, 0));
                        int fuel = 6 * (LOAD_TICKS / 20 + 20);
                        SatelliteCenterTest.fill(station, new FluidStack(ChemicalMaterials.GELID_CRYOTHEUM.getFluid(), fuel));
                    }
                    work();
                    index++;
                    helper.runAfterDelay(1, this::run);
                } catch (RuntimeException | Error failure) {
                    finished = true;
                    throw failure;
                } finally {
                    if (finished) {
                        if (teams != null) teams.close();
                        station.getRecipeLogic().interruptRecipe();
                        spheres.update(helper.getLevel(), saved);
                    }
                }
            }

            private void work() {
                if (index == START) {
                    feeds.forEach(Feed::startLoad);
                    teams = new dev.gtoceum.core.WirelessRoutingTest.LiveTeams(helper);
                }
                if (teams != null) teams.tick(helper, index - START);
                var power = distribution;
                Feed.transfer(helper, power, relayPower, GTValues.V[GTValues.UV]);
                hubs.forEach(h -> Feed.transfer(helper, power, h, GTValues.V[GTValues.UV]));
                feeds.forEach(feed -> feed.produce(helper, power));
                if (index < START) return;
                int available = port.requestCWUt(Integer.MAX_VALUE, true);
                // Depending on block tick order the receiver may already have taken its share.
                if (available < CAPACITY - reserve || available > CAPACITY || !downstream.isActive())
                    helper.fail("Tick " + index + " available " + available +
                            ", hubs " + networks.stream().map(n -> n.getRecipeLogic().getStatus() + "/" +
                                    n.requestCWUt(CAPACITY, true)).toList() +
                            ", arrays " + feeds.stream().map(f -> f.array.requestCWUt(CAPACITY, true) +
                                    "/" + f.array.getTemperature() + "/" + f.energyStock()).toList());
                int saturn = SpaceBody.TITAN.receiverCWU(100000);
                helper.assertTrue(port.requestCWUt(saturn, false) == saturn &&
                        port.requestCWUt(demand - saturn, false) == demand - saturn, "Saturn then Pluto workload");
                int extra = CAPACITY - demand - reserve;
                helper.assertTrue(port.requestCWUt(extra, false) == extra &&
                        port.requestCWUt(reserve + 1, true) <= reserve, "Reserve the generating receiver's CWU");
            }
        };
        // Never run a queued tick against a closed fixture after a failed assertion.
        helper.runAfterDelay(130, loop);
    }

    private static BlockPos connect(GameTestHelper helper, BlockPos parent, Direction front, int height, int rise) {
        var link = helper.absolutePos(parent).above(height).relative(front);
        if (rise == 0) pipe(helper, link, front.getOpposite(), front);
        else {
            var side = rise > 0 ? front.getClockWise() : front.getCounterClockWise();
            var vertical = rise > 0 ? Direction.UP : Direction.DOWN;
            for (int i = 0; i <= Math.abs(rise); i++)
                pipe(helper, link.relative(side).relative(vertical, i),
                        i == 0 ? front.getOpposite() : vertical.getOpposite(),
                        i == Math.abs(rise) ? side.getOpposite() : vertical);
            pipe(helper, link.above(rise), side, front);
        }
        return parent.relative(front, 4).above(rise);
    }

    static IEnergyContainer switchPower(NetworkSwitchMachine network) {
        return network.getParts().stream().filter(EnergyHatchPartMachine.class::isInstance)
                .map(p -> ((EnergyHatchPartMachine) p).energyContainer).findFirst().orElseThrow();
    }

    private static NetworkSwitchMachine buildSwitch(GameTestHelper helper, BlockPos hub, Direction front, int height,
                                                    boolean split) {
        return buildSwitch(helper.getLevel(), helper.absolutePos(hub), front, height, split);
    }

    static NetworkSwitchMachine buildSwitch(net.minecraft.server.level.ServerLevel level, BlockPos center,
                                            Direction front, int height, boolean split) {
        var side = front.getClockWise();
        for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) for (int z = 0; z <= 2; z++) {
            var pos = center.relative(side, x).above(y).relative(front, -z);
            var block = GTBlocks.COMPUTER_CASING.get().defaultBlockState();
            if (x == 0 && y == 0 && z == 0) block = GTResearchMachines.NETWORK_SWITCH.get().getBlock().defaultBlockState();
            if (x == 0 && y == 0 && z == 1) block = GTBlocks.ADVANCED_COMPUTER_CASING.get().defaultBlockState();
            if (x == 0 && y == height && z == 2)
                block = GTResearchMachines.COMPUTATION_HATCH_TRANSMITTER.get().getBlock().defaultBlockState();
            if ((!split || x != 0) && y == height && z == 0)
                block = GTResearchMachines.COMPUTATION_HATCH_RECEIVER.get().getBlock().defaultBlockState();
            if (x == 1 && y == 0 && z == 0) block = GTMachines.ENERGY_INPUT_HATCH[GTValues.UV].get().getBlock().defaultBlockState();
            if (x == -1 && y == 0 && z == 0) block = GTMachines.AUTO_MAINTENANCE_HATCH.get().getBlock().defaultBlockState();
            level.setBlockAndUpdate(pos, block);
            var part = MetaMachine.getMachine(level, pos);
            if (part != null) part.setFrontFacing(z == 2 ? front.getOpposite() : front);
        }
        var network = (NetworkSwitchMachine) MetaMachine.getMachine(level, center);
        network.checkAndFormStructure();
        if (!network.isFormed() || network.getEnergyUsage() != (split ? 3 : 4) * NetworkSwitchMachine.EUT_PER_HATCH)
            throw new IllegalStateException("Switch must form with the expected optical hatches");
        var power = switchPower(network);
        power.changeEnergy(power.getEnergyCapacity() / 3);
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
        var reactors = new WorkableTieredMachine[2];
        for (int i = 0; i < mixers.length; i++) {
            var mixer = hub.relative(side, 8).relative(front, i);
            helper.setBlock(mixer, GTMachines.MIXER[GTValues.UIV].get().getBlock());
            mixers[i] = (WorkableTieredMachine) MetaMachine.getMachine(level, helper.absolutePos(mixer));
            var reactor = mixer.relative(side);
            helper.setBlock(reactor, GTMachines.CHEMICAL_REACTOR[GTValues.UIV].get().getBlock());
            reactors[i] = (WorkableTieredMachine) MetaMachine.getMachine(level, helper.absolutePos(reactor));
            reactors[i].getTrait(ProgrammableCircuitSlotTrait.class).setCurrentCircuit(2);
        }
        var base = hub.relative(side, 10);
        helper.setBlock(base, GTMachines.MIXER[GTValues.UIV].get().getBlock());
        var blender = (WorkableTieredMachine) MetaMachine.getMachine(level, helper.absolutePos(base));
        helper.runAfterDelay(4, () -> dynamo.energyContainer.changeEnergy(STARTER));
        return new Feed(array, dynamo, coolant, tank, mixers, reactors, blender);
    }

    private static final class Feed {
        final HPCAMachine array;
        final EnergyHatchPartMachine dynamo;
        final FluidHatchPartMachine coolant, tank;
        final WorkableTieredMachine[] mixers, reactors;
        final WorkableTieredMachine blender;
        long supplied, mixerPower;
        int produced;
        long initialEnergy;
        int initialCoolant;

        Feed(HPCAMachine array, EnergyHatchPartMachine dynamo, FluidHatchPartMachine coolant,
             FluidHatchPartMachine tank, WorkableTieredMachine[] mixers, WorkableTieredMachine[] reactors,
             WorkableTieredMachine blender) {
            this.array = array;
            this.dynamo = dynamo;
            this.coolant = coolant;
            this.tank = tank;
            this.mixers = mixers;
            this.reactors = reactors;
            this.blender = blender;
        }

        // Model distribution only. Every EU and mB reaching the external hatches must leave a real machine.
        private static long transfer(GameTestHelper helper, IEnergyContainer source, IEnergyContainer target, long limit) {
            long moved = target.changeEnergy(Math.min(limit, source.getEnergyStored()));
            helper.assertTrue(source.changeEnergy(-moved) == -moved, "Receiver transfer mismatch");
            return moved;
        }

        private static void pump(GameTestHelper helper, WorkableTieredMachine from, WorkableTieredMachine to,
                                 FluidStack request) {
            var stock = FluidTransfers.drain(from.exportFluids, request, true);
            if (stock.isEmpty()) return;
            int accepted = FluidTransfers.fill(to.importFluids, stock);
            if (accepted > 0) helper.assertTrue(FluidTransfers.drain(from.exportFluids, stock.copyWithAmount(accepted), false)
                    .getAmount() == accepted, "Precursor transfer mismatch");
        }

        void produce(GameTestHelper helper, IEnergyContainer source) {
            mixerPower += transfer(helper, source, blender.energyContainer, GTValues.V[GTValues.UIV]);
            blender.importItems.storage.insertItem(0, ChemicalHelper.get(TagPrefix.dust, GTMaterials.Lazurite, 8), false);
            FluidTransfers.fill(blender.importFluids, GTMaterials.DistilledWater.getFluid(4000));
            for (int i = 0; i < mixers.length; i++) {
                var mixer = mixers[i];
                var reactor = reactors[i];
                mixerPower += transfer(helper, source, reactor.energyContainer, GTValues.V[GTValues.UIV]);
                reactor.importItems.storage.insertItem(0, ChemicalHelper.get(TagPrefix.dust, GTMaterials.Biphenyl, 8), false);
                FluidTransfers.fill(reactor.importFluids, GTMaterials.Chlorine.getFluid(8000));
                FluidTransfers.drain(reactor.exportFluids, GTMaterials.HydrochloricAcid.getFluid(8000), false);
                mixerPower += transfer(helper, source, mixer.energyContainer, GTValues.V[GTValues.UIV]);
                pump(helper, reactor, mixer, GTMaterials.PolychlorinatedBiphenyl.getFluid(1000));
                pump(helper, blender, mixer, GTOMaterials.CoolantLiquid.getFluid(250));
                var batch = FluidTransfers.drain(mixer.exportFluids, GTMaterials.PCBCoolant.getFluid(1000), true);
                if (!batch.isEmpty()) {
                    int accepted = tank.tank.fillInternal(batch, EXECUTE);
                    if (accepted > 0) helper.assertTrue(FluidTransfers.drain(mixer.exportFluids, batch.copyWithAmount(accepted), false)
                            .getAmount() == accepted, "Coolant transfer mismatch");
                    produced += accepted;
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
