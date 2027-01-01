// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 66e57625.
// Source: src/main/java/com/gtocore/common/machine/multiblock/electric/processing/ProcessingArrayMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use a saved controller slot and native recipe selection, glass limits and parallel processing.
package dev.gtoceum.core.api.machine.multiblock;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.item.MetaMachineItem;
import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.api.sync_system.annotations.SyncToClient;
import com.gregtechceu.gtceu.api.transfer.resource.TransferJournal;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import com.gregtechceu.gtceu.utils.ExtendedUseOnContext;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public abstract class MachineArray extends TierCasingMultiblockMachine {
    private final int limit;
    @SaveField @SyncToClient protected ItemStack installed = ItemStack.EMPTY;

    // All access hatches on the controller share one saved stack and one transaction journal.
    private final TransferJournal<ItemStack> machineChanges =
            new TransferJournal<>(this::machines, previous -> installed = previous, this::machinesChanged);

    protected MachineArray(BlockEntityCreationInfo info, int limit, String... keys) {
        super(info, keys);
        this.limit = limit;
    }

    protected abstract boolean eligible(GTRecipeType type);

    protected final @Nullable MachineDefinition definition(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !(stack.getItem() instanceof MetaMachineItem item)) return null;
        var def = item.getDefinition();
        var types = def.getRecipeTypes();
        if (def instanceof MultiblockMachineDefinition || types == null || types.length != 1 ||
                !eligible(types[0])) return null;
        return def;
    }

    public boolean accepts(ItemStack stack) {
        var def = definition(stack);
        return isFormed() && def != null && stack.getCount() <= limit;
    }

    @Override public GTRecipeType getRecipeType() {
        var def = definition(installed);
        return def == null ? GTRecipeTypes.DUMMY_RECIPES.get() : def.getRecipeTypes()[0];
    }

    @Override public long getParallelLimit() {
        return installed == null ? 1 : Math.clamp(installed.getCount(), 1, limit);
    }

    @Override public InteractionResult onUse(ExtendedUseOnContext context) {
        var result = exchange(context);
        return result == InteractionResult.PASS ? super.onUse(context) : result;
    }

    public InteractionResult exchange(ExtendedUseOnContext context) {
        var player = context.getPlayer();
        var held = context.getItemInHand();
        if (player == null || (held.isEmpty() ? !player.isShiftKeyDown() || installed.isEmpty() :
                definition(held) == null)) return InteractionResult.PASS;
        if (isRemote()) return InteractionResult.SUCCESS;
        if (!canChangeMachines() || !held.isEmpty() && !accepts(held)) return InteractionResult.FAIL;
        var old = installed;
        setMachines(held);
        player.setItemInHand(context.getHand(), old);
        return InteractionResult.SUCCESS;
    }

    public boolean canChangeMachines() {
        return isFormed() && !isRemote() && !getRecipeLogic().isActive();
    }

    public ItemStack machines() { return installed.copy(); }
    public int machineLimit() { return limit; }

    public void setMachines(ItemStack stack) {
        if (!canChangeMachines() || !stack.isEmpty() && !accepts(stack)) return;
        installed = stack.copy();
        machinesChanged();
    }

    public boolean setMachines(ItemStack stack, TransactionContext tx) {
        if (!canChangeMachines() || !stack.isEmpty() && !accepts(stack)) return false;
        machineChanges.updateSnapshots(tx);
        installed = stack.copy();
        return true;
    }

    private void machinesChanged() {
        getRecipeLogic().markLastRecipeDirty();
        getRecipeLogic().updateTickSubscription();
        getSyncDataHolder().markClientSyncFieldDirty("installed");
        setChanged();
    }

    @Override public void modifyDrops(List<ItemStack> drops) {
        super.modifyDrops(drops);
        if (!installed.isEmpty()) drops.add(installed.copy());
    }
}
