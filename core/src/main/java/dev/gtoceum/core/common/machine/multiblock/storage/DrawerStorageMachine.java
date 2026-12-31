// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/machine/multiblock/storage/DrawerStorageMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Reuse ME vault persistence, native chest and tank capacities, and separate per-type pools. Never void overflow.
package dev.gtoceum.core.common.machine.multiblock.storage;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEKey;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.common.data.machines.GTMachineUtils;
import com.gregtechceu.gtceu.common.item.QuantumChestMachineItem;
import com.gregtechceu.gtceu.common.item.QuantumTankMachineItem;
import com.gregtechceu.gtceu.common.machine.multiblock.part.ItemBusPartMachine;
import com.gregtechceu.gtceu.utils.ExtendedUseOnContext;
import com.gregtechceu.gtceu.utils.ISubscription;
import dev.gtoceum.core.common.machine.multiblock.part.MEStorageHatch;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;

import java.util.ArrayList;
import java.util.List;

import static com.gregtechceu.gtceu.utils.FormattingUtil.formatNumbers;

public final class DrawerStorageMachine extends MultiblockMEStorageMachine {
    private final List<ISubscription> listeners = new ArrayList<>();
    private final Bank items = new Bank();
    private final Bank fluids = new Bank();
    @SaveField private int itemLimit;
    @SaveField private int fluidLimit;

    private static final class Bank {
        private int types;
        private long capacity;

        void reset() {
            types = 0;
            capacity = 0;
        }

        void add(int count, long size) {
            types = (int) Math.min(Integer.MAX_VALUE, (long) types + count);
            if ((Long.MAX_VALUE - capacity) / count < size) capacity = Long.MAX_VALUE;
            else capacity += count * size;
        }

        int types(int limit) { return limit > 0 ? Math.min(limit, types) : types; }

        long perType(int limit, int factor) {
            if (types == 0) return 0;
            long base = capacity / types(limit);
            return base > Long.MAX_VALUE / factor ? Long.MAX_VALUE : base * factor;
        }
    }

    public DrawerStorageMachine(BlockEntityCreationInfo info) { super(info, null); }

    @Override protected boolean sharedCapacity() { return false; }

    @Override public void formStructure(String name) {
        clearListeners();
        super.formStructure(name);
        if (!isFormed() || isRemote()) return;
        for (var part : getParts()) {
            if (part instanceof ItemBusPartMachine bus && bus.getInventory().getHandlerIO() == IO.IN)
                listeners.add(bus.getInventory().addChangedListener(this::refresh));
        }
        refresh();
    }

    private void clearListeners() {
        listeners.forEach(ISubscription::unsubscribe);
        listeners.clear();
        items.reset();
        fluids.reset();
    }

    @Override public void invalidateStructure(String name) {
        clearListeners();
        super.invalidateStructure(name);
    }

    private void refresh() {
        items.reset();
        fluids.reset();
        if (!isFormed()) return;
        for (var part : getParts()) {
            if (!(part instanceof ItemBusPartMachine bus) || bus.getInventory().getHandlerIO() != IO.IN) continue;
            var slots = bus.getInventory().storage;
            for (int i = 0; i < slots.getSlots(); i++) {
                var stack = slots.getStackInSlot(i);
                if (stack.isEmpty() || !stack.isComponentsPatchEmpty()) continue;
                if (stack.getItem() instanceof QuantumChestMachineItem chest)
                    items.add(stack.getCount(), GTMachineUtils.quantumChestCapacity(chest.getDefinition().getTier()));
                if (stack.getItem() instanceof QuantumTankMachineItem tank)
                    fluids.add(stack.getCount(), GTMachineUtils.quantumTankCapacity(tank.getDefinition().getTier()));
            }
        }
        for (var part : getParts()) if (part instanceof MEStorageHatch port) port.refresh();
    }

    @Override protected long space(AEKey key) {
        boolean fluid = key instanceof AEFluidKey;
        var bank = fluid ? fluids : items;
        int limit = fluid ? fluidLimit : itemLimit;
        int types = bank.types(limit);
        long current = stored(key);
        if (types == 0 || usedTypes(fluid) > types || current == 0 && usedTypes(fluid) == types) return 0;
        return Math.max(0, bank.perType(limit, casingFactor) - current);
    }

    public void limit(boolean fluid, int count) {
        int requested = count <= 0 ? 0 : Math.max(usedTypes(fluid), count);
        if (fluid) fluidLimit = requested;
        else itemLimit = requested;
        setChanged();
        refresh();
    }

    @Override public InteractionResult onUse(ExtendedUseOnContext context) {
        var player = context.getPlayer();
        var stack = context.getItemInHand();
        boolean fluid = stack.getItem() instanceof QuantumTankMachineItem;
        if (!stack.isEmpty() && !fluid && !(stack.getItem() instanceof QuantumChestMachineItem)) return super.onUse(context);
        if (!isRemote() && isFormed()) {
            if (!stack.isEmpty()) limit(fluid, stack.getCount());
            else if (player.isShiftKeyDown()) {
                limit(false, 0);
                limit(true, 0);
            }
            player.sendOverlayMessage(Component.translatable("gtoceum_core.drawer.status",
                    usedTypes(false), formatNumbers(items.types(itemLimit)),
                            formatNumbers(items.perType(itemLimit, casingFactor)),
                    usedTypes(true), formatNumbers(fluids.types(fluidLimit)),
                            formatNumbers(fluids.perType(fluidLimit, casingFactor))));
        }
        return InteractionResult.SUCCESS;
    }
}
