// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.mining;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.item.tool.GTToolType;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.feature.ITieredMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableElectricMultiblockMachine;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableFluidTank;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic;
import com.gregtechceu.gtceu.api.transfer.item.NotifiableAccountedInvWrapper;
import com.gregtechceu.gtceu.common.data.GTMaterialItems;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.machine.multiblock.electric.BedrockOreMinerMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.electric.LargeMinerMachine;
import com.gregtechceu.gtceu.common.machine.trait.miner.MinerLogic;
import com.gregtechceu.gtceu.common.machine.trait.miner.SteamMinerLogic;
import com.gregtechceu.gtceu.integration.ae2.machine.MEOutputBusPartMachine;
import com.gregtechceu.gtceu.utils.GTTransferUtils;
import dev.gtoceum.core.api.recipe.DimensionRecords;
import dev.gtoceum.core.common.machine.multiblock.electric.miner.DigitalMining;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.ItemHandlerHelper;

import java.util.List;

/** One tick's view of a formed rig. All I/O stays at the controller, including for another dimension. */
final class MiningRig {
    final RecipeLogic logic;
    final ServerLevel level;
    final MetaMachine machine;
    final MinerLogic miner;
    final MineController remote;
    final int tier;
    final int radius;
    final int sites;
    private IItemHandlerModifiable output;
    private ItemStack pick;
    private MEOutputBusPartMachine me;
    private Boolean backlog;

    MiningRig(RecipeLogic logic, ServerLevel level) {
        this.logic = logic;
        this.level = level;
        machine = logic.getMachine();
        miner = logic instanceof MinerLogic m ? m : null;
        remote = machine instanceof MineController controller ? controller : null;
        tier = miner instanceof SteamMinerLogic ? GTValues.ULV :
                machine instanceof LargeMinerMachine large ? large.getEnergyTier() :
                machine instanceof BedrockOreMinerMachine deep ? deep.getEnergyTier() :
                remote != null ? remote.getTier() : ((ITieredMachine) machine).getTier();
        radius = Math.clamp(remote != null ? remote.scale.radius : miner != null ? miner.getCurrentRadius() :
                16 << Math.clamp(tier - GTValues.MV, 0, 3), 1, MinePlan.MAX_RADIUS);
        sites = remote != null ? remote.scale.sites : 1;
    }

    boolean pits() {
        return tier >= GTValues.MV && !(machine instanceof BedrockOreMinerMachine);
    }

    BlockPos origin(MinePlan.Method method, int radius) {
        if (method == MinePlan.Method.PIT) {
            return machine.getBlockPos().relative(machine.getFrontFacing(), radius + 2).below();
        }
        if (miner != null) return miner.getMiningPos().relative(miner.getDir());
        return machine.getBlockPos().below();
    }

    boolean raise() {
        return miner != null && miner.getDir() == Direction.UP;
    }

    boolean permitted(ServerLevel target, MinePlan plan) {
        if (plan.radius() > radius || (plan.method() == MinePlan.Method.PIT && !pits())) return false;
        if (remote == null) {
            if (level != target) return false;
            var origin = origin(plan.method(), plan.radius());
            if (plan.method() != MinePlan.Method.PIT) {
                return raise() == (plan.method() == MinePlan.Method.RAISE) &&
                        origin.equals(new BlockPos(plan.x(), plan.y(), plan.z()));
            }
            var controller = machine.getBlockPos();
            int distance = Math.max(Math.abs(controller.getX() - plan.x()), Math.abs(controller.getZ() - plan.z()));
            return distance > plan.radius() && distance <= radius + 8 &&
                    plan.y() < controller.getY() + 8 && plan.y() >= controller.getY() - 16;
        }
        if (tier < remote.scale.minTier || plan.method() == MinePlan.Method.RAISE) return false;
        if (target == level) return true;
        for (var input : remote.getCapabilitiesFlat(IO.IN, ItemRecipeCapability.CAP)) {
            for (var value : input.getContents()) {
                if (value instanceof ItemStack stack && DimensionRecords.resolve(level, stack) == target) return true;
            }
        }
        return false;
    }

    boolean accepts(BlockState state) {
        return miner != null ? miner.getRLMachine().isMiningTarget(state) : state.is(Tags.Blocks.ORES);
    }

    boolean backlog() {
        if (backlog == null) backlog = checkBacklog();
        return backlog;
    }

    private boolean checkBacklog() {
        if (machine instanceof WorkableElectricMultiblockMachine multi) {
            for (var part : multi.getParts()) {
                if (part instanceof MEOutputBusPartMachine bus) {
                    if (bus.storageIterator().hasNext()) return true;
                    if (me == null) me = bus;
                }
            }
        }
        return false;
    }

    boolean drain(boolean simulate) {
        if (miner != null) return simulate ? miner.canPowerMining() : miner.getRLMachine().drainInput(false);
        var multi = (WorkableElectricMultiblockMachine) machine;
        var power = multi.getEnergyContainer();
        long cost = GTValues.VA[tier];
        if (power.getEnergyStored() < cost) return false;
        if (remote != null && remote.scale != MineController.Scale.PLANETARY) {
            var fluid = GTMaterials.DrillingFluid.getFluid(remote.scale == MineController.Scale.OUTPOST ? 10 : 25);
            boolean fueled = false;
            for (var input : multi.getCapabilitiesFlat(IO.IN, FluidRecipeCapability.CAP)) {
                if (input instanceof NotifiableFluidTank tank &&
                        tank.drainInternal(fluid, FluidAction.SIMULATE).getAmount() == fluid.getAmount()) {
                    if (!simulate) tank.drainInternal(fluid, FluidAction.EXECUTE);
                    fueled = true;
                    break;
                }
            }
            if (!fueled) return false;
        }
        if (!simulate) power.changeEnergy(-cost);
        return true;
    }

    /** Fortieths of a block per paid tick. Excavating the entire bench trades throughput for spoil. */
    int credit(boolean pit) {
        int rate = 1 << Math.clamp(tier, 0, GTValues.ZPM);
        if (miner instanceof SteamMinerLogic steam && steam.getMachine().isHighPressure()) rate *= 2;
        if (machine instanceof DigitalMining) rate *= 2;
        if (miner != null) rate = rate * miner.getSpeed() / Math.max(1, miner.getActiveSpeed());
        if (remote != null) rate *= switch (remote.scale) {
            case OUTPOST -> 2;
            case REGIONAL -> 4;
            case PLANETARY -> 8;
        };
        return Math.clamp(pit ? rate * 4 : rate, 1, 40 * (tier >= GTValues.UHV ? 64 : 32));
    }

    List<ItemStack> drops(ServerLevel target, BlockPos pos, BlockState state) {
        if (miner != null) return miner.collectDrops(target, pos, state);
        if (pick == null) {
            pick = GTMaterialItems.TOOL_ITEMS.get(GTMaterials.Neutronium.value(), GTToolType.PICKAXE).get().get();
            pick.enchant(level.registryAccess().holderOrThrow(Enchantments.FORTUNE), Math.clamp(tier - 1, 1, 8));
        }
        return Block.getDrops(state, target, pos, null, null, pick);
    }

    boolean fits(List<ItemStack> stacks) {
        // Every slot in an ME bus aliases the same buffer. Walking all 32,767 virtual slots per
        // output would punish faster machines, and bypassing the buffer would bypass its backpressure.
        if (me != null) {
            for (var stack : stacks) {
                if (!me.getInventory().insertItemInternal(0, stack, true).isEmpty()) return false;
            }
            return true;
        }
        if (output == null) {
            output = miner != null ? miner.getCachedItemHandler() :
                    new NotifiableAccountedInvWrapper(logic.getRLMachine().getCapabilitiesFlat(IO.OUT,
                            ItemRecipeCapability.CAP).stream().filter(IItemHandlerModifiable.class::isInstance)
                            .map(IItemHandlerModifiable.class::cast).toArray(IItemHandlerModifiable[]::new));
        }
        return GTTransferUtils.addItemsToItemHandler(output, true, stacks);
    }

    void deliver(List<ItemStack> stacks) {
        for (var stack : stacks) {
            var leftover = me != null ? me.getInventory().insertItemInternal(0, stack, false) :
                    ItemHandlerHelper.insertItemStacked(output, stack, false);
            // A neighbour can change storage during a block update after successful simulation.
            if (!leftover.isEmpty()) Block.popResource(level, machine.getBlockPos().above(), leftover);
        }
    }
}
