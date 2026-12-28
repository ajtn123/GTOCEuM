// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/water/AbsoluteBaryonicPerfectionPurificationUnitMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core and built on the core's purification unit, reading GregTech Modern 8's
//   item buses slot by slot. The catalysts are saved by their index in the catalyst list. The catalyst status line is
//   left out; the controller's redstone signal names the pair.
package dev.gtoceum.core.common.machine.multiblock.water;

import cc.aoii.chemistry.machine.water.Purification;
import dev.gtoceum.core.common.data.GTOItems;
import dev.gtoceum.core.common.data.GTOMaterials;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.fluids.store.FluidStorageKeys;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.common.machine.multiblock.part.ItemBusPartMachine;

import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Grade 8, Absolute Baryonic Perfection: each cycle it picks two different quark releasing catalysts, and its
 * controller's redstone signal names the pair. Every second it takes the catalysts from its input buses with 144 mB of
 * quark-gluon plasma each, holding them to give back later. Putting in one of the pair and then the other succeeds:
 * the second catalyst and one of the first become two unaligned catalysts and 1,000 mB of stable baryonic matter.
 */
public final class AbsoluteBaryonicPerfectionPurificationUnitMachine extends WaterPurificationUnitMachine {

    private static final int NONE = -1;

    @SaveField
    private int catalyst1 = NONE;
    @SaveField
    private int catalyst2 = NONE;
    @SaveField
    private int lastCatalyst = NONE;
    @SaveField
    private long inputCount;
    @SaveField
    private long pendingMatter;
    @SaveField
    private long pendingWater;
    @SaveField
    private boolean successful;
    @SaveField
    private List<ItemStack> outputs = new ArrayList<>();

    public AbsoluteBaryonicPerfectionPurificationUnitMachine(BlockEntityCreationInfo info) {
        super(info, Purification.Stage.BARYONIC.powerFactor());
    }

    /** The six quark releasing catalysts. */
    public static List<Item> catalysts() {
        return List.of(GTOItems.UP_QUARK_RELEASING_CATALYST.get(), GTOItems.DOWN_QUARK_RELEASING_CATALYST.get(),
                GTOItems.STRANGE_QUARK_RELEASING_CATALYST.get(), GTOItems.CHARM_QUARK_RELEASING_CATALYST.get(),
                GTOItems.BOTTOM_QUARK_RELEASING_CATALYST.get(), GTOItems.TOP_QUARK_RELEASING_CATALYST.get());
    }

    @Override
    protected void addReadouts(List<Component> lines) {
        if (catalyst1 == NONE || catalyst2 == NONE) return;
        lines.add(Component.translatable("gtoceum_core.machine.water_purification_unit.catalysts",
                new ItemStack(catalysts().get(catalyst1)).getHoverName(),
                new ItemStack(catalysts().get(catalyst2)).getHoverName()));
    }

    @Override
    public double getSuccessChance() {
        return successful ? 100 : 0;
    }

    /** The pair this cycle wants, as indices in {@link #catalysts()}, or -1. */
    public int[] getPair() {
        return new int[] { catalyst1, catalyst2 };
    }

    public void setPair(int a, int b) {
        catalyst1 = a;
        catalyst2 = b;
        lastCatalyst = NONE;
        successful = false;
        notifyBlockUpdate();
    }

    /** The signal that names the pair: one of 15 values from 1, or 0 when there is none to find. */
    public int signal() {
        if (successful || catalyst1 == NONE || catalyst2 == NONE || getRecipeLogic().getLastRecipe() == null) return 0;
        return Purification.pairSignal(catalyst1, catalyst2);
    }

    @Override
    public int getOutputSignal(@Nullable Direction side) {
        int signal = signal();
        return signal > 0 ? signal : super.getOutputSignal(side);
    }

    @Override
    public boolean canConnectRedstone(Direction side) {
        return true;
    }

    @Override
    void onLogicReset() {
        if (isRemote() || catalyst1 == NONE && catalyst2 == NONE && lastCatalyst == NONE) return;
        catalyst1 = NONE;
        catalyst2 = NONE;
        lastCatalyst = NONE;
        notifyBlockUpdate();
    }

    @Override
    public void onMachineDestroyed() {
        super.onMachineDestroyed();
        var level = getLevel();
        if (level == null) return;
        for (ItemStack stack : outputs) Block.popResource(level, getBlockPos(), stack);
        outputs.clear();
    }

    @Override
    public boolean beforeWorking(@Nullable com.gregtechceu.gtceu.api.recipe.GTRecipe recipe) {
        if (!super.beforeWorking(recipe)) return false;
        flush();
        int a = GTValues.RNG.nextInt(6);
        int b = GTValues.RNG.nextInt(5);
        if (b >= a) b++;
        setPair(a, b);
        return true;
    }

    @Override
    void onCycleTick() {
        if (successful || getOffsetTimer() % 20 != 0 || getRecipeLogic().getLastRecipe() == null) return;
        scan();
    }

    /** A second of the cycle: takes the catalysts from the input buses. */
    public boolean scan() {
        var catalysts = catalysts();
        var plasma = GTOMaterials.QuarkGluon.getFluid(FluidStorageKeys.PLASMA);
        boolean changed = false;
        for (var part : getParts()) {
            if (!(part instanceof ItemBusPartMachine bus) || !bus.getInventory().getHandlerIO().support(IO.IN)) {
                continue;
            }
            var inv = bus.getInventory().storage;
            for (int i = 0; i < inv.getSlots(); i++) {
                ItemStack stack = inv.getStackInSlot(i);
                int index = catalysts.indexOf(stack.getItem());
                if (stack.isEmpty() || index < 0) continue;
                int count = stack.getCount();
                boolean pair = isPair(index);
                if (!inputFluid(plasma, (pair ? 1 : count) * Purification.PLASMA_PER_CATALYST)) return changed;
                if (pair) {
                    inv.setStackInSlot(i, stack.copyWithCount(count - 1));
                    takeLast();
                    outputs.add(new ItemStack(GTOItems.UNALIGNED_QUARK_RELEASING_CATALYST.get(), 2));
                    pendingMatter += Purification.MATTER_PER_PAIR;
                    lastCatalyst = NONE;
                    successful = true;
                    flushMatter();
                    notifyBlockUpdate();
                    return true;
                }
                inv.setStackInSlot(i, ItemStack.EMPTY);
                outputs.add(stack.copy());
                lastCatalyst = index;
                changed = true;
            }
        }
        return changed;
    }

    private boolean isPair(int index) {
        return Purification.paired(catalyst1, catalyst2, lastCatalyst, index);
    }

    private void takeLast() {
        Item last = catalysts().get(lastCatalyst);
        for (int i = outputs.size() - 1; i >= 0; i--) {
            ItemStack stack = outputs.get(i);
            if (!stack.is(last)) continue;
            stack.shrink(1);
            if (stack.isEmpty()) outputs.remove(i);
            return;
        }
    }

    private void flushMatter() {
        if (pendingMatter > 0 && outputFluid(GTOMaterials.StableBaryonicMatter.getFluid(), pendingMatter)) {
            pendingMatter = 0;
        }
    }

    private void flush() {
        if (pendingWater > 0 && outputFluid(WaterPurificationPlantMachine.grade(8), pendingWater)) pendingWater = 0;
        flushMatter();
        outputs.removeIf(stack -> stack.isEmpty() || outputItem(stack.getItem(), stack.getCount()));
    }

    @Override
    public void afterWorking() {
        super.afterWorking();
        if (successful) pendingWater += Purification.output(inputCount);
        successful = false;
        catalyst1 = NONE;
        catalyst2 = NONE;
        lastCatalyst = NONE;
        flush();
        notifyBlockUpdate();
    }

    @Override
    long prepareRecipe() {
        eut = 0;
        inputCount = Math.min(parallel(), fluidAmount(WaterPurificationPlantMachine.grade(7)));
        if (inputCount > 0) {
            recipe = cycle().inputFluids(stack(WaterPurificationPlantMachine.grade(7), inputCount)).build();
            if (matchRecipe(recipe)) calculateVoltage(inputCount);
        }
        return eut;
    }
}
