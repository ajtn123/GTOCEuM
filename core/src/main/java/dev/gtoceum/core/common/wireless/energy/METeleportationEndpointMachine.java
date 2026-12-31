// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.wireless.energy;

import appeng.api.networking.IManagedGridNode;
import appeng.core.AEConfig;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.integration.ae2.machine.feature.IGridConnectedMachine;
import com.gregtechceu.gtceu.utils.ExtendedUseOnContext;
import dev.gtoceum.core.ae.CoreAE;
import dev.gtoceum.core.api.research.TeamResearch;
import dev.gtoceum.core.api.space.PlanetDiscovery;
import dev.gtoceum.core.api.space.SpaceBody;
import dev.gtoceum.core.api.space.SpaceHazards;
import dev.gtoceum.core.utils.Places;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.item.Items;
import net.neoforged.fml.ModList;

import java.util.Comparator;
import java.util.List;
import java.util.Set;

/** The powered grid is the directory. No addresses or credentials survive a network split. */
public final class METeleportationEndpointMachine extends MetaMachine implements IGridConnectedMachine, WirelessDispatch.Port {
    @SaveField private final MEPowerNode me = attachTrait(new MEPowerNode(this));
    @SaveField private String label = "";
    @SaveField private long stored;
    @SaveField private int priority = 2;
    private boolean online;
    private EndpointMenu pending;

    public METeleportationEndpointMachine(BlockEntityCreationInfo info) { super(info); }
    @Override public IManagedGridNode getMainNode() { return me.getMainNode(); }
    @Override public boolean isOnline() { return online; }
    @Override public void setOnline(boolean value) { online = value; }
    @Override public int priority() { return priority; }
    @Override public void priority(int value) { priority = value; setChanged(); }
    public long stored() { return stored; }

    @Override public void onLoad() {
        super.onLoad();
        if (getLevel() instanceof ServerLevel level) subscribeServerTick(() -> {
            if (pending != null) WirelessDispatch.submit(level, this, false);
        });
    }

    @Override public void onUnload() {
        pending = null;
        super.onUnload();
    }

    private boolean accessible(ServerPlayer player) {
        var node = getMainNode().getNode();
        var owner = TeamResearch.team(getOwnerUUID());
        return !isRemoved() && node != null && node.isActive() && owner != null
                && owner.equals(TeamResearch.team(player.getUUID()))
                && getLevel() instanceof ServerLevel level && level.hasChunkAt(getBlockPos())
                && level.getBlockEntity(getBlockPos()) == this && level.mayInteract(player, getBlockPos());
    }

    boolean near(ServerPlayer player) {
        return player.isAlive() && !player.isPassenger() && !player.isVehicle() && !player.isSpectator()
                && player.level() == getLevel() && getBlockPos().distSqr(player.blockPosition()) <= 36 && accessible(player)
                && CoreAE.permitsRemoteAccess(getMainNode().getNode().getGrid(), player);
    }

    Component address() {
        var place = Places.text(getLevel().dimension().identifier(), getBlockPos());
        return label.isBlank() ? place : Component.literal(label + " · ").append(place);
    }

    public List<METeleportationEndpointMachine> destinations(ServerPlayer player) {
        if (!near(player)) return List.of();
        return getMainNode().getNode().getGrid().getActiveMachines(METeleportationEndpointMachine.class).stream()
                .filter(other -> other != this && other.accessible(player))
                .sorted(Comparator.comparing((METeleportationEndpointMachine other) -> other.label)
                        .thenComparing(other -> other.getLevel().dimension().identifier())
                        .thenComparing(METeleportationEndpointMachine::getBlockPos)).toList();
    }

    public long fare(METeleportationEndpointMachine target) {
        var from = getLevel().dimension();
        var to = target.getLevel().dimension();
        double blocks = from == to
                ? Math.sqrt(getBlockPos().distSqr(target.getBlockPos()))
                : 4096 * Math.max(1, SpaceBody.routeDistance(from, to));
        return Math.max(1L, (long) Math.ceil(8 * AEConfig.instance().wireless_getDrainRate(blocks)));
    }

    static Component message(String key, Object... args) {
        return Component.translatable("gtoceum_core.endpoint." + key, args);
    }

    @Override public InteractionResult onUseWithItem(ExtendedUseOnContext context) {
        var stack = context.getItemInHand();
        if (!stack.is(Items.NAME_TAG)) return super.onUseWithItem(context);
        if (context.getPlayer() instanceof ServerPlayer player && near(player)) {
            label = stack.getOrDefault(DataComponents.CUSTOM_NAME, Component.empty()).getString(32);
            setChanged();
            player.sendOverlayMessage(address());
        }
        return InteractionResult.SUCCESS;
    }

    @Override public InteractionResult onUse(ExtendedUseOnContext context) {
        if (!context.getItemInHand().isEmpty()) return super.onUse(context);
        if (context.getPlayer() instanceof ServerPlayer player) open(player);
        return InteractionResult.SUCCESS;
    }

    public void open(ServerPlayer player) {
        var options = destinations(player);
        if (options.isEmpty()) player.sendOverlayMessage(message("empty"));
        else player.openMenu(new SimpleMenuProvider((id, inv, user) ->
                new EndpointMenu(id, player, this, options), message("title")));
    }

    void request(EndpointMenu menu) {
        if (pending == null) pending = menu;
        else if (pending != menu) menu.fail("busy");
    }

    void cancel(EndpointMenu menu) {
        if (pending == menu) pending = null;
    }

    private String problem(ServerPlayer player, METeleportationEndpointMachine target) {
        if (!near(player) || target == this || !target.accessible(player)
                || getMainNode().getNode().getGrid() != target.getMainNode().getNode().getGrid()) return "offline";
        var level = (ServerLevel) target.getLevel();
        var feet = target.getBlockPos().above();
        if (!level.isInWorldBounds(feet.above()) || !level.getWorldBorder().isWithinBounds(feet)
                || !level.mayInteract(player, feet) || !level.isEmptyBlock(feet) || !level.isEmptyBlock(feet.above())
                || !level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), net.minecraft.core.Direction.UP))
            return "blocked";
        var body = SpaceBody.of(level.dimension());
        if (body != null && ModList.get().isLoaded("stellaris")) {
            if (!PlanetDiscovery.unlocked(player, body)) return "survey";
            if (!SpaceHazards.safeArrival(player, level, feet)) return "hazard";
        }
        return null;
    }

    // Dispatch alongside other ME consumers so generator offers work even without a storage multiblock.
    @Override public void transfer() {
        var menu = pending;
        if (menu == null) return;
        var player = menu.traveler;
        if (player.containerMenu != menu || isRemoved()) {
            cancel(menu);
            return;
        }
        var target = menu.target;
        String failure = problem(player, target);
        if (failure != null) {
            menu.fail(failure);
            return;
        }
        long cost = fare(target);
        if (stored < cost) {
            long received = WirelessGrid.transfer(getMainNode().getNode(), GTValues.HV,
                    Math.min(16 * GTValues.V[GTValues.HV], cost - stored), false, getLevel().getGameTime());
            if (received > 0) {
                stored += received;
                setChanged();
            }
            if (stored < cost) {
                menu.progress(stored, cost);
                return;
            }
        }
        var feet = target.getBlockPos().above();
        cancel(menu);
        player.closeContainer();
        if (player.teleportTo((ServerLevel) target.getLevel(), feet.getX() + .5, feet.getY(), feet.getZ() + .5,
                Set.of(), player.getYRot(), player.getXRot(), true)) {
            stored -= cost;
            setChanged();
            player.resetFallDistance();
        } else player.sendOverlayMessage(message("blocked"));
    }
}
