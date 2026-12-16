// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70.
// Source: src/main/java/com/gtocore/common/machine/multiblock/storage/MultiblockMEStorageMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use expandable Modern patterns, exact shared units and persisted AE2 keys.
package dev.gtoceum.core.common.machine.multiblock.storage;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.*;
import appeng.api.storage.MEStorage;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.api.multiblock.Predicates;
import com.gregtechceu.gtceu.api.multiblock.pattern.ExpandableMultiblockPatternBuilder;
import com.gregtechceu.gtceu.api.multiblock.pattern.IBlockPattern;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import dev.gtoceum.core.api.machine.multiblock.TierCasings;
import dev.gtoceum.core.api.pattern.GTOPredicates;
import dev.gtoceum.core.common.block.BlockMap;
import dev.gtoceum.core.common.data.GTOMachines;
import dev.gtoceum.core.common.data.GTORecipeDataKeys;
import dev.gtoceum.core.common.machine.multiblock.part.MEStorageHatch;
import it.unimi.dsi.fastutil.ints.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.gregtechceu.gtceu.api.multiblock.util.RelativeDirection.*;

public class MultiblockMEStorageMachine extends MultiblockControllerMachine implements MEStorage {
    private static final String CONTENTS = "gtoceum_vault";
    // One capacity unit holds 24 items or 1000 mB. Their least common multiple is 3000.
    private static final int SCALE = 3000;
    private final AEKeyType filter;
    @SaveField private CompoundTag inventory = new CompoundTag();
    private final Map<AEKey, Entry> entries = new HashMap<>();
    private record Entry(String slot, long amount) {}
    private long capacity, used;
    private int nextSlot;
    private int itemTypes, fluidTypes;
    protected int casingFactor;

    public MultiblockMEStorageMachine(BlockEntityCreationInfo info, @Nullable AEKeyType filter) {
        super(info);
        this.filter = filter;
    }

    public static IBlockPattern structure(MultiblockMachineDefinition definition) {
        var side = IntIntPair.of(1, 13);
        return ExpandableMultiblockPatternBuilder.start()
                .where('C', Predicates.controller(definition))
                .where('W', Predicates.blocks(GTBlocks.STEEL_HULL.get())
                        .or(Predicates.blocks(GTOMachines.VAULT_HATCH.get().getBlock())))
                .where('S', GTOPredicates.hermeticCasing())
                .boundsProvider(MultiblockMEStorageMachine::bounds)
                .constraintProvider(() -> List.of(side, side, side, side, IntIntPair.of(0, 0), IntIntPair.of(2, 14)))
                .predicateProvider((pos, sizes) -> {
                    if (pos.equals(BlockPos.ZERO)) return 'C';
                    return pos.getX() == 0 || pos.getX() == sizes.get(BACK.ordinal()) ||
                            pos.getY() == -sizes.get(DOWN.ordinal()) || pos.getY() == sizes.get(UP.ordinal()) ||
                            pos.getZ() == -sizes.get(LEFT.ordinal()) || pos.getZ() == sizes.get(RIGHT.ordinal()) ? 'W' : 'S';
                }).build();
    }

    private static IntList bounds(Level level, BlockPos.MutableBlockPos pos, Direction front, Direction upwards) {
        var result = new IntArrayList();
        for (var axis : List.of(UP, DOWN, LEFT, RIGHT, FRONT, BACK)) {
            if (axis == FRONT) { result.add(0); continue; }
            var direction = axis.getRelativeFacing(front, upwards);
            int count = 0;
            for (int n = 1; n <= 14; n++) {
                var next = pos.relative(direction, n);
                if (!level.hasChunkAt(next)) return IntList.of();
                var block = level.getBlockState(next).getBlock();
                if (block == GTBlocks.STEEL_HULL.get() || block == GTOMachines.VAULT_HATCH.get().getBlock()) {
                    count = n;
                    if (axis == BACK) break;
                } else if (axis != BACK || BlockMap.HERMETIC_CASING.values().stream().noneMatch(v -> v.get() == block)) break;
            }
            if (count < (axis == BACK ? 2 : 1)) return IntList.of();
            result.add(count);
        }
        if (result.getInt(0) + result.getInt(1) > 14 || result.getInt(2) + result.getInt(3) > 14) return IntList.of();
        return result;
    }

    @Override
    public void formStructure(String name) {
        super.formStructure(name);
        if (!isFormed() || isRemote()) return;
        var tiers = new TierCasings(GTORecipeDataKeys.HERMETIC_CASING_TIER);
        tiers.read(getDefaultPatternState());
        long cells = getDefaultPatternState().getCache().values().stream().filter(info ->
                BlockMap.HERMETIC_CASING.values().stream().anyMatch(v -> v.get() == info.getBlockState().getBlock())).count();
        casingFactor = tiers.getTier(GTORecipeDataKeys.HERMETIC_CASING_TIER) + 1;
        capacity = cells * 800L * casingFactor * SCALE;
        entries.clear();
        itemTypes = fluidTypes = 0;
        used = 0;
        nextSlot = 0;
        var ops = getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
        for (String slot : inventory.keySet()) {
            var stack = GenericStack.CODEC.parse(ops, inventory.get(slot)).getOrThrow();
            entries.put(stack.what(), new Entry(slot, stack.amount()));
            record(stack.what(), stack.amount(), 1);
        }
        for (var part : getParts()) if (part instanceof MEStorageHatch port) port.refresh();
    }

    @Override
    public void invalidateStructure(String name) {
        capacity = 0;
        super.invalidateStructure(name);
    }

    protected final long stored(AEKey key) {
        var entry = entries.get(key);
        return entry == null ? 0 : entry.amount;
    }

    protected final int usedTypes(boolean fluids) { return fluids ? fluidTypes : itemTypes; }

    private void record(AEKey key, long delta, int types) {
        if (key instanceof AEItemKey) itemTypes += types;
        else fluidTypes += types;
        if (sharedCapacity()) used += delta * cost(key);
    }

    protected boolean sharedCapacity() { return true; }
    protected long space(AEKey key) { return Math.max(0, (capacity - used) / cost(key)); }

    private static int cost(AEKey key) { return key instanceof AEItemKey ? SCALE / 24 : SCALE / 1000; }

    @Override
    public long insert(AEKey key, long amount, Actionable mode, IActionSource source) {
        if (!isFormed() || isRemote() || amount <= 0 ||
                !(key instanceof AEItemKey || key instanceof AEFluidKey) || filter != null && key.getType() != filter)
            return 0;
        long accepted = Math.min(amount, space(key));
        if (accepted > 0 && mode == Actionable.MODULATE) change(key, accepted);
        return accepted;
    }

    @Override
    public long extract(AEKey key, long amount, Actionable mode, IActionSource source) {
        if (!isFormed() || isRemote() || amount <= 0) return 0;
        var entry = entries.get(key);
        if (entry == null) return 0;
        long taken = Math.min(entry.amount, amount);
        if (mode == Actionable.MODULATE) change(key, -taken);
        return taken;
    }

    private void change(AEKey key, long delta) {
        var old = entries.get(key);
        long amount = (old == null ? 0 : old.amount) + delta;
        if (amount == 0) {
            inventory.remove(old.slot);
            entries.remove(key);
        } else {
            while (inventory.contains(Integer.toString(nextSlot))) nextSlot++;
            var slot = old == null ? Integer.toString(nextSlot++) : old.slot;
            var ops = getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
            inventory.put(slot, GenericStack.CODEC.encodeStart(ops, new GenericStack(key, amount)).getOrThrow());
            entries.put(key, new Entry(slot, amount));
        }
        record(key, delta, old == null ? 1 : amount == 0 ? -1 : 0);
        setChanged();
    }

    @Override public Component getDescription() { return getDefinition().asStack().getHoverName(); }

    @Override
    public void getAvailableStacks(KeyCounter out) {
        if (isFormed()) entries.forEach((key, entry) -> out.add(key, entry.amount));
    }

    @Override
    public void collectImplicitComponents(DataComponentMap.Builder output) {
        super.collectImplicitComponents(output);
        if (inventory.isEmpty()) return;
        var data = new CompoundTag();
        data.put(CONTENTS, inventory.copy());
        output.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter input) {
        super.applyImplicitComponents(input);
        var data = input.get(DataComponents.CUSTOM_DATA);
        if (data != null) inventory = data.copyTag().getCompoundOrEmpty(CONTENTS);
    }
}
