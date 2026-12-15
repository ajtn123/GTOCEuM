// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import appeng.api.config.Actionable;
import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.KeyCounter;
import appeng.blockentity.crafting.IMolecularAssemblerSupportedPattern;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.api.registry.registrate.entry.MachineEntry;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.api.transfer.item.CustomItemStackHandler;
import com.gregtechceu.gtceu.integration.ae2.machine.MEPatternBufferPartMachine;
import dev.gtoceum.core.api.registry.MachineRegisterUtils;
import dev.gtoceum.core.common.machine.multiblock.electric.SuperMolecularAssemblerMachine;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.level.Level;
import java.util.ArrayList;
import java.util.List;

/** Craft one AE request atomically. Keep products at the accepting node until its network takes them. */
public final class CraftPatternHatch extends MEPatternBufferPartMachine {
    public static final MachineEntry<MachineDefinition> HATCH =
            MachineRegisterUtils.machine("me_craft_pattern_part_machine", null, CraftPatternHatch::new)
                    .tier(GTValues.ZPM).allRotation().notAllowSharedTooltips()
                    .overlayTieredHullRenderer("item_bus.import").register();

    public static void init() {}

    @SaveField private final CustomItemStackHandler pending = new CustomItemStackHandler(10);
    private boolean flushing;

    public CraftPatternHatch(BlockEntityCreationInfo info) { super(info); }

    @Override public List<IPatternDetails> getAvailablePatterns() {
        return super.getAvailablePatterns().stream().filter(IMolecularAssemblerSupportedPattern.class::isInstance).toList();
    }

    static List<ItemStack> plan(Level level, IPatternDetails details, KeyCounter[] inputs) {
        if (!(details instanceof IMolecularAssemblerSupportedPattern pattern)
                || inputs.length != details.getInputs().length) return List.of();
        var copy = new KeyCounter[inputs.length];
        for (int i = 0; i < inputs.length; i++) {
            copy[i] = new KeyCounter();
            copy[i].addAll(inputs[i]);
        }
        var slots = NonNullList.withSize(9, ItemStack.EMPTY);
        pattern.fillCraftingGrid(copy, slots::set);
        for (var left : copy) {
            left.removeZeros();
            if (!left.isEmpty()) return List.of();
        }
        var input = CraftingInput.ofPositioned(3, 3, slots).input();
        var output = pattern.assemble(input, level);
        if (output.isEmpty() || !details.getPrimaryOutput().what().equals(AEItemKey.of(output))
                || details.getPrimaryOutput().amount() != output.getCount()) return List.of();
        var products = new ArrayList<ItemStack>();
        products.add(output.copy());
        for (var stack : pattern.getRemainingItems(input)) if (!stack.isEmpty()) products.add(stack.copy());
        return products;
    }

    @Override public boolean isBusy() {
        if (flushing) return true;
        for (int i = 0; i < pending.getSlots(); i++) if (!pending.getStackInSlot(i).isEmpty()) return true;
        return false;
    }

    @Override public boolean pushPattern(IPatternDetails details, KeyCounter[] inputs) {
        if (isBusy() || !getMainNode().isActive() || !isFormed() || !getAvailablePatterns().contains(details)
                || !(getControllers().first() instanceof SuperMolecularAssemblerMachine machine)) return false;
        var products = plan(getLevel(), details, inputs);
        if (products.isEmpty() || products.size() > pending.getSlots() || !machine.pay(products.getFirst().getCount()))
            return false;
        for (int i = 0; i < products.size(); i++) pending.setStackInSlot(i, products.get(i));
        for (var input : inputs) input.clear();
        setChanged();
        flush();
        return true;
    }

    @Override protected void update() {
        super.update();
        if (isBusy()) flush();
    }

    private void flush() {
        var grid = getMainNode().getGrid();
        if (flushing || grid == null || !getMainNode().isActive()) return;
        flushing = true;
        try {
            var storage = grid.getStorageService().getInventory();
            for (int i = 0; i < pending.getSlots(); i++) {
                var stack = pending.getStackInSlot(i);
                if (stack.isEmpty()) continue;
                long moved = storage.insert(AEItemKey.of(stack), stack.getCount(), Actionable.MODULATE, actionSource);
                if (moved > 0) {
                    pending.setStackInSlot(i, stack.copyWithCount(stack.getCount() - (int) moved));
                    setChanged();
                }
            }
        } finally {
            flushing = false;
        }
    }

    @Override public void onMachineDestroyed() {
        pending.dropInventoryInWorld(getLevel(), getBlockPos());
        super.onMachineDestroyed();
    }
}
