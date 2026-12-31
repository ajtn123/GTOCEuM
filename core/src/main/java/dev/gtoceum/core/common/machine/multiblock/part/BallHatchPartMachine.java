// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/part/BallHatchPartMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core and built on GregTech Modern 8's multiblock part, with a one-slot
//   ModularUI screen; its slot is not a recipe input of its multiblock. The ball is drawn by
//   client.effect.MachineEffect.
// - The hatch stops working when its mill breaks, where GTOCore's goes on hurting players.
package dev.gtoceum.core.common.machine.multiblock.part;

import dev.gtoceum.core.common.data.GTOItems;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.feature.IMuiMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableMultiblockMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.part.MultiblockPartMachine;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableItemStackHandler;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeHandlerList;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.api.sync_system.annotations.SyncToClient;
import com.gregtechceu.gtceu.common.data.GTDamageTypes;
import com.gregtechceu.gtceu.utils.ExtendedUseOnContext;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import brachy.modularui.factory.PosGuiData;
import brachy.modularui.screen.UISettings;
import brachy.modularui.value.sync.PanelSyncManager;
import brachy.modularui.widget.ParentWidget;
import brachy.modularui.widgets.slot.ItemSlot;
import brachy.modularui.widgets.slot.ModularSlot;

import java.util.List;

/**
 * A grind ball hatch: it holds the grind ball an Isa Mill grinds with, and hurts a player who reaches into it while
 * the mill runs.
 */
public final class BallHatchPartMachine extends MultiblockPartMachine implements IMuiMachine {

    @SaveField
    public final NotifiableItemStackHandler inventory;
    @SaveField
    @SyncToClient
    private boolean isWorking;

    public BallHatchPartMachine(BlockEntityCreationInfo info) {
        super(info);
        inventory = attachTrait(new NotifiableItemStackHandler(1, IO.IN, IO.BOTH)
                .setFilter(stack -> grindBallTier(stack.getItem()) > 0));
    }

    /** A grind ball's tier: 1 for soapstone, 2 for aluminium, 0 for anything else. */
    public static int grindBallTier(Item item) {
        if (item == GTOItems.GRINDBALL_SOAPSTONE.get()) return 1;
        if (item == GTOItems.GRINDBALL_ALUMINIUM.get()) return 2;
        return 0;
    }

    public static ItemStack grindBall(int tier) {
        return switch (tier) {
            case 1 -> GTOItems.GRINDBALL_SOAPSTONE.asStack();
            case 2 -> GTOItems.GRINDBALL_ALUMINIUM.asStack();
            default -> ItemStack.EMPTY;
        };
    }

    public ItemStack getBall() {
        return inventory.storage.getStackInSlot(0);
    }

    public void setBall(ItemStack stack) {
        inventory.storage.setStackInSlot(0, stack);
    }

    public boolean isWorking() {
        return isWorking;
    }

    private void setWorking(boolean working) {
        if (isWorking == working) return;
        isWorking = working;
        getSyncDataHolder().markClientSyncFieldDirty("isWorking");
    }

    /** The slot holds the grind ball; it is not an input of the multiblock's recipes. */
    @Override
    public List<RecipeHandlerList> getRecipeHandlers() {
        return List.of();
    }

    @Override
    public boolean beforeWorking(WorkableMultiblockMachine controller) {
        setWorking(true);
        return super.beforeWorking(controller);
    }

    /** A mill that broke and was repaired goes on with its recipe without starting it again. */
    @Override
    public boolean onWorking(WorkableMultiblockMachine controller) {
        setWorking(true);
        return super.onWorking(controller);
    }

    @Override
    public void afterWorking(WorkableMultiblockMachine controller) {
        setWorking(false);
        super.afterWorking(controller);
    }

    @Override
    public void removedFromController(MultiblockControllerMachine controller) {
        super.removedFromController(controller);
        setWorking(false);
    }

    @Override
    public InteractionResult onUse(ExtendedUseOnContext context) {
        var player = context.getPlayer();
        if (isWorking && player != null && !player.isCreative() && getLevel() instanceof ServerLevel level) {
            player.hurtServer(level, level.damageSources().source(GTDamageTypes.TURBINE), 40);
            return InteractionResult.FAIL;
        }
        return super.onUse(context);
    }

    @Override
    public void buildMainUI(ParentWidget<?> mainWidget, PosGuiData guiData, PanelSyncManager syncManager,
                            UISettings settings) {
        mainWidget.child(new ItemSlot().slot(new ModularSlot(inventory.storage, 0)).center());
    }
}
