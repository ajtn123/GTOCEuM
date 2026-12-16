// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.machine.multiblock.electric;

import appeng.api.networking.IManagedGridNode;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.machine.electric.WirelessChargerMachine;
import com.gregtechceu.gtceu.integration.ae2.machine.feature.IGridConnectedMachine;
import com.gregtechceu.gtceu.utils.ExtendedUseOnContext;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import dev.gtoceum.core.api.research.TeamResearch;
import dev.gtoceum.core.common.wireless.energy.MEPowerNode;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import java.util.List;

/** The local charging field powers equipment. The optional ME connection reaches charging covers only. */
public final class AreaChargerMachine extends ElectricMultiblockMachine implements IGridConnectedMachine {
    @SaveField private final MEPowerNode node = attachTrait(new MEPowerNode(this));
    @SaveField private boolean extension;
    private boolean online;

    public AreaChargerMachine(BlockEntityCreationInfo info) { super(info); }
    @Override public IManagedGridNode getMainNode() { return node.getMainNode(); }
    @Override public boolean isOnline() { return online; }
    @Override public void setOnline(boolean value) { online = value; }

    @Override public void onLoad() {
        super.onLoad();
        if (getLevel() instanceof ServerLevel level) subscribeServerTick(() -> {
            if (getOffsetTimer() % 20 != 0 || !isFormed() || !isWorkingEnabled()) return;
            var team = TeamResearch.team(getOwnerUUID());
            if (team == null) return;
            var inputs = energyContainer;
            if (inputs == null || inputs.getEnergyStored() <= 0) return;
            int tier = getTier();
            if (tier < GTValues.LV) return;
            int range = WirelessChargerMachine.getRange(tier, false);
            for (var player : level.players()) {
                if (player.distanceToSqr(getBlockPos().getCenter()) > (double) range * range
                        || !team.equals(TeamResearch.team(player.getUUID()))) continue;
                WirelessChargerMachine.chargeInventory(player, GTValues.V[tier], tier, inputs);
            }
        });
    }

    public boolean canCharge(MetaMachine host) {
        var team = TeamResearch.team(getOwnerUUID());
        return extension && isFormed() && isWorkingEnabled() && getTier() >= GTValues.HV
                && team != null && team.equals(TeamResearch.team(host.getOwnerUUID()))
                && getMainNode().isActive();
    }

    public ItemStack charge(ItemStack stack) {
        if (stack.isEmpty() || stack.getCount() != 1 || energyContainer == null
                || energyContainer.getEnergyStored() <= 0) return stack;
        var copy = stack.copy();
        WirelessChargerMachine.chargeItem(copy, GTValues.V[getTier()], getTier(), energyContainer);
        return ItemStack.isSameItemSameComponents(stack, copy) ? stack : copy;
    }

    @Override public InteractionResult onUseWithItem(ExtendedUseOnContext ctx) {
        var stack = ctx.getItemInHand();
        if (!extension && stack.is(GTItems.FIELD_GENERATOR_HV.asItem())) {
            if (!isRemote()) {
                extension = true;
                stack.shrink(1);
                setChanged();
                ctx.getPlayer().sendOverlayMessage(Component.translatable("gtoceum_core.charger.enabled"));
            }
            return InteractionResult.SUCCESS;
        }
        return super.onUseWithItem(ctx);
    }

    @Override public InteractionResult onUse(ExtendedUseOnContext ctx) {
        if (extension && ctx.getItemInHand().isEmpty() && ctx.getPlayer().isShiftKeyDown()) {
            if (!isRemote()) {
                extension = false;
                ctx.getPlayer().setItemInHand(ctx.getHand(), GTItems.FIELD_GENERATOR_HV.asStack());
                setChanged();
            }
            return InteractionResult.SUCCESS;
        }
        return super.onUse(ctx);
    }

    @Override public void modifyDrops(List<ItemStack> drops) {
        super.modifyDrops(drops);
        if (extension) drops.add(GTItems.FIELD_GENERATOR_HV.asStack());
    }
}
