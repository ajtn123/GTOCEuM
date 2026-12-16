// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import appeng.api.networking.GridHelper;
import appeng.api.networking.IGridConnection;
import appeng.api.networking.IManagedGridNode;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.integration.ae2.machine.feature.IGridConnectedMachine;
import com.gregtechceu.gtceu.utils.ExtendedUseOnContext;
import dev.gtoceum.core.api.research.TeamResearch;
import dev.gtoceum.core.common.wireless.energy.MEPowerNode;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/** An explicitly paired AE cable. Only the remote endpoint owns the connection handle. */
public final class MeWirelessConnectMachine extends MetaMachine implements IGridConnectedMachine {
    @SaveField private final MEPowerNode me = attachTrait(new MEPowerNode(this));
    @SaveField private CompoundTag address = new CompoundTag();
    private final Set<MeWirelessConnectMachine> guests = new HashSet<>();
    private MeWirelessConnectMachine host;
    private IGridConnection cable;
    private boolean online;

    public MeWirelessConnectMachine(BlockEntityCreationInfo info) { super(info); }
    @Override public IManagedGridNode getMainNode() { return me.getMainNode(); }
    @Override public boolean isOnline() { return online; }
    @Override public void setOnline(boolean value) { online = value; }

    @Override public void onLoad() {
        super.onLoad();
        if (!isRemote()) subscribeServerTick(this::refresh);
    }

    @Override public void onUnload() {
        detachAll();
        super.onUnload();
    }

    private void detachAll() {
        detach();
        for (var guest : Set.copyOf(guests)) guest.detach();
    }

    private void detach() {
        if (host != null) host.guests.remove(this);
        host = null;
        if (cable != null) cable.destroy();
        cable = null;
    }

    private boolean permits(UUID player) {
        var team = TeamResearch.team(getOwnerUUID());
        return team != null && team.equals(TeamResearch.team(player));
    }

    private MeWirelessConnectMachine resolve(CompoundTag data) {
        var pos = data.read("anchor", GlobalPos.CODEC).orElse(null);
        if (pos == null || !data.contains("network") || !(getLevel() instanceof ServerLevel level)) return null;
        var world = level.getServer().getLevel(pos.dimension());
        if (world == null || !world.hasChunkAt(pos.pos())) return null;
        if (!(MetaMachine.getMachine(world, pos.pos()) instanceof MeWirelessConnectMachine target)
                || target == this || target.isRemoved() || !target.address.equals(data) || !permits(target.getOwnerUUID()))
            return null;
        return target;
    }

    private void refresh() {
        if (address.isEmpty()) return;
        if (host != null) {
            if (host.isRemoved() || !permits(host.getOwnerUUID()) || !address.equals(host.address)) detach();
            return;
        }
        if (getOffsetTimer() % 10 == 0) connect(resolve(address));
    }

    private void connect(MeWirelessConnectMachine target) {
        if (target == null) return;
        var here = getMainNode().getNode();
        var there = target.getMainNode().getNode();
        if (here == null || there == null || here.getConnections().stream().anyMatch(c -> c.getOtherSide(here) == there)) return;
        cable = GridHelper.createConnection(here, there);
        host = target;
        host.guests.add(this);
    }

    boolean configure(UUID player, ItemStack tool, boolean record) {
        if (!permits(player)) return false;
        if (tool.isEmpty()) {
            detachAll();
            address = new CompoundTag();
        } else if (record) {
            if (address.isEmpty()) {
                address.store("anchor", GlobalPos.CODEC, GlobalPos.of(getLevel().dimension(), getBlockPos()));
                address.store("network", UUIDUtil.CODEC, UUID.randomUUID());
            }
            CustomData.update(DataComponents.CUSTOM_DATA, tool, tag -> tag.put("me_link", address.copy()));
        } else {
            var data = tool.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getCompoundOrEmpty("me_link");
            var target = resolve(data);
            if (target == null) return false;
            detachAll();
            address = data.copy();
            connect(target);
        }
        setChanged();
        return true;
    }

    @Override public InteractionResult onUse(ExtendedUseOnContext context) {
        var player = context.getPlayer();
        var tool = context.getItemInHand();
        if (player == null || !(tool.is(CoreAE.CONFIGURATOR.get()) || tool.isEmpty() && player.isShiftKeyDown()))
            return super.onUse(context);
        if (!isRemote()) {
            boolean record = player.isShiftKeyDown();
            boolean success = configure(player.getUUID(), tool, record);
            player.sendOverlayMessage(Component.translatable("gtoceum_core.me_link." +
                    (!success ? "denied" : tool.isEmpty() ? "cleared" : record ? "recorded" : "joined")));
        }
        return InteractionResult.SUCCESS;
    }
}
