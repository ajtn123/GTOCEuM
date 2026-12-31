// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.mining;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.capability.IMiner;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.electric.BedrockOreMinerMachine;
import com.gregtechceu.gtceu.common.machine.owner.MachineOwner;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.utils.Places;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/** Compass interaction. The client never chooses a world, a target position or a controller address. */
public final class MiningOrders {
    public static final UUID NONE = new UUID(0L, 0L);
    private static final Map<ServerPlayer, GlobalPos> MARKS = new WeakHashMap<>();
    private static final Map<ServerPlayer, Session> SESSIONS = new WeakHashMap<>();
    private static final class Session {
        final UUID token = UUID.randomUUID();
        final GlobalPos controller;
        private int tick = -1;
        private int requests;

        Session(GlobalPos controller) {
            this.controller = controller;
        }

        boolean accept(int now) {
            if (now != tick) {
                requests = 0;
                tick = now;
            }
            return ++requests <= 4;
        }
    }

    public enum Action { REFRESH, SELECT, PLAN, SURVEY, START, PAUSE, BACKFILL, SETTINGS, FIRST, OUTLINE, REMOVE }

    public record Request(UUID token, UUID site, Action action, int value, int depth, int quota,
                          Direction supply, boolean restore, boolean mark, boolean pit) implements CustomPacketPayload {
        private static final Type<Request> TYPE = new Type<>(GtoceumCore.id("mine_order"));
        private static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC = StreamCodec.ofMember(
                Request::write, Request::new);

        private Request(RegistryFriendlyByteBuf buf) {
            this(buf.readUUID(), buf.readUUID(), buf.readEnum(Action.class), buf.readVarInt(), buf.readVarInt(),
                    buf.readVarInt(), buf.readEnum(Direction.class), buf.readBoolean(), buf.readBoolean(), buf.readBoolean());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeUUID(token);
            buf.writeUUID(site);
            buf.writeEnum(action);
            buf.writeVarInt(value);
            buf.writeVarInt(depth);
            buf.writeVarInt(quota);
            buf.writeEnum(supply);
            buf.writeBoolean(restore);
            buf.writeBoolean(mark);
            buf.writeBoolean(pit);
        }

        @Override public Type<Request> type() { return TYPE; }
    }

    public record View(CompoundTag data) implements CustomPacketPayload {
        private static final Type<View> TYPE = new Type<>(GtoceumCore.id("mine_view"));
        @Override public Type<View> type() { return TYPE; }
    }

    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(Request.TYPE, Request.CODEC, (request, context) ->
                handle((ServerPlayer) context.player(), request));
        event.registrar("1").playToClient(PitMotion.TYPE, PitMotion.CODEC,
                (motion, context) -> context.enqueueWork(() -> dev.gtoceum.core.client.PitRenderer.accept(motion)));
        event.registrar("1").playToClient(View.TYPE, ByteBufCodecs.COMPOUND_TAG.map(View::new, View::data),
                (view, context) -> context.enqueueWork(() -> dev.gtoceum.core.client.MiningScreen.open(view.data)));
    }

    private static boolean supports(MetaMachine machine) {
        return machine instanceof IMiner || machine instanceof BedrockOreMinerMachine || machine instanceof MineController;
    }

    static void click(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !event.getItemStack().is(Items.COMPASS)) return;
        var pos = event.getPos();
        var machine = MetaMachine.getMachine(event.getLevel(), pos);
        boolean satellite = GeologicalSurveys.satellite(machine);
        if (!satellite && !supports(machine) && (!event.getEntity().isShiftKeyDown() || machine != null)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.mayBuild() || player.isSpectator()) return;
        if (satellite) {
            GeologicalSurveys.prospects(player, machine, MARKS.get(player));
            return;
        }
        var target = GlobalPos.of(player.level().dimension(), pos.immutable());
        if (machine == null) {
            if (!new MineAccess(player.level(), player.getUUID()).permitted(pos)) {
                message(player, "wait.protected");
            } else if (target.equals(MARKS.get(player))) {
                MARKS.remove(player);
                message(player, "unmarked");
            } else {
                MARKS.put(player, target);
                message(player, "marked", Places.text(target));
            }
            return;
        }
        var session = new Session(target);
        SESSIONS.put(player, session);
        handle(player, new Request(session.token, NONE, Action.SELECT, 0, 0, 0, Direction.UP, false, false, false));
    }

    private static void handle(ServerPlayer player, Request request) {
        Session session = SESSIONS.get(player);
        ServerLevel local = player.level();
        if (session == null || !session.token.equals(request.token) || session.controller.dimension() != local.dimension() ||
                player.isSpectator() || !player.mayBuild() || !player.getMainHandItem().is(Items.COMPASS)) return;
        if (!session.accept(local.getServer().getTickCount())) return;
        var pos = session.controller.pos();
        if (!local.hasChunkAt(pos) || !player.blockPosition().closerThan(pos, 7.0)) return;
        var machine = MetaMachine.getMachine(local, pos);
        if (!supports(machine) || !(machine instanceof IRecipeLogicMachine source)) return;
        if (!source.isRecipeLogicAvailable()) {
            message(player, "form");
            return;
        }
        var id = player.getUUID();
        var owner = machine.getOwnerUUID();
        var book = MineBook.get(local);
        if (owner == null || owner.equals(MachineOwner.EMPTY)) {
            var existing = book.bound(machine);
            owner = existing == null ? id : existing.owner;
        }
        if (!MineAccess.sameTeam(id, owner) || !new MineAccess(local, id).permitted(pos)) {
            message(player, "wait.owner");
            return;
        }
        var queue = book.open(machine, owner);
        var rig = new MiningRig(source.getRecipeLogic(), local);
        var sites = queue.sites;
        var selected = sites.stream().filter(site -> site.id.equals(request.site)).findFirst().orElse(null);
        String error = "";
        if (request.action == Action.SELECT) {
            selected = sites.isEmpty() ? null : sites.get(Math.floorMod(request.value, sites.size()));
        } else if (request.action == Action.PLAN) {
            var draft = sites.size() < rig.sites ? plan(player, rig, request) : null;
            if (draft == null) {
                selected = null; // Keep the edited draft open even if other sites already exist.
                error = "range";
            } else {
                selected = draft;
                sites.add(draft);
                book.save(machine, queue);
            }
        } else if (selected != null && request.action != Action.REFRESH) {
            var work = selected.work;
            switch (request.action) {
                case SURVEY -> {
                    if (work.phase == Excavation.Phase.READY) {
                        selected.operator = id;
                        selected.assay = new Assay();
                        work.phase = Excavation.Phase.SURVEY;
                        work.paused = false;
                    }
                }
                case START -> {
                    if (work.phase == Excavation.Phase.READY || work.paused) selected.operator = id;
                    if (work.phase == Excavation.Phase.READY) work.start();
                    else if (work.paused) {
                        if (work.phase == Excavation.Phase.DIG && work.quota > 0 && work.ore >= work.quota) {
                            error = "quota";
                        } else work.paused = false;
                    }
                }
                case PAUSE -> {
                    if (work.busy()) work.paused = true;
                }
                case BACKFILL -> {
                    if (work.backfill()) selected.operator = id;
                }
                case SETTINGS -> settings(selected, request);
                case FIRST -> {
                    sites.remove(selected);
                    sites.addFirst(selected);
                    queue.next = 0;
                }
                case OUTLINE -> {
                    PitMotion.outline(player, selected);
                    return;
                }
                case REMOVE -> {
                    if (!work.busy()) {
                        sites.remove(selected);
                        if (sites.isEmpty()) book.save(machine, queue);
                        selected = sites.isEmpty() ? null : sites.getFirst();
                    }
                }
                default -> {}
            }
            if (selected != null) {
                if (selected.work.busy()) rig.logic.updateTickSubscription();
                selected.retry = 0;
                selected.reason = "";
            }
            book.setDirty();
        }
        send(player, session, rig, queue, selected, request.action == Action.REFRESH, error);
    }

    private static void settings(MineBook.Site site, Request request) {
        site.supply = request.supply;
        site.work.restore = site.work.pit() && request.restore;
        site.work.quota = Math.clamp(request.quota, 0, site.work.plan.volume());
        if (site.work.phase == Excavation.Phase.DIG && site.work.quota > 0 &&
                site.work.ore >= site.work.quota) site.work.paused = true;
    }

    private static MineBook.Site plan(ServerPlayer player, MiningRig rig, Request request) {
        if (request.value < 1 || request.value > rig.radius || request.depth < 1 || request.depth > MinePlan.MAX_DEPTH ||
                request.pit && (!rig.pits() || request.depth > MinePlan.pitDepth(request.value))) return null;
        var method = request.pit ? MinePlan.Method.PIT : rig.raise() ? MinePlan.Method.RAISE : MinePlan.Method.SHAFT;
        var position = request.mark ? MARKS.get(player) :
                GlobalPos.of(rig.level.dimension(), rig.origin(method, request.value));
        if (position == null || rig.remote != null && !request.mark) return null;
        var level = rig.level.getServer().getLevel(position.dimension());
        if (level == null) return null;
        var centre = position.pos();
        var plan = new MinePlan(centre.getX(), centre.getY(), centre.getZ(), request.value, request.depth, method);
        if (!rig.permitted(level, plan) || !level.isInWorldBounds(centre) ||
                !level.isInWorldBounds(centre.atY(plan.yAt(plan.end() - 1)))) return null;
        var access = new MineAccess(level, player.getUUID());
        for (int x : new int[]{ -plan.radius(), plan.radius() }) {
            for (int z : new int[]{ -plan.radius(), plan.radius() }) {
                if (!access.permitted(centre.offset(x, 0, z))) return null;
            }
        }
        var site = new MineBook.Site(UUID.randomUUID(), player.getUUID(), position.dimension(),
                new Excavation(plan, new long[0]));
        if (rig.tier >= GTValues.HV) site.original = GeologicalSurveys.original(plan, level);
        settings(site, request);
        return site;
    }

    private static void send(ServerPlayer player, Session session, MiningRig rig, MineBook.Dispatch queue,
                             MineBook.Site site, boolean refresh, String error) {
        var tag = new CompoundTag();
        tag.putString("token", session.token.toString());
        tag.putString("site", site == null ? NONE.toString() : site.id.toString());
        tag.putInt("tier", rig.tier);
        tag.putInt("maxRadius", rig.radius);
        tag.putInt("slots", rig.sites);
        tag.putInt("count", queue.sites.size());
        tag.putInt("index", queue.sites.indexOf(site));
        tag.putBoolean("refresh", refresh);
        tag.putBoolean("remote", rig.remote != null);
        tag.putBoolean("pit", rig.pits());
        tag.putBoolean("raise", rig.raise());
        tag.putBoolean("disabled", !rig.logic.isWorkingEnabled());
        var mark = MARKS.get(player);
        if (mark != null) {
            var target = rig.level.getServer().getLevel(mark.dimension());
            if (target != null) tag.putInt("markDepth", mark.pos().getY() - target.getMinY() + 1);
            tag.putString("markWorld", mark.dimension().identifier().toString());
            tag.putLong("mark", mark.pos().asLong());
        }
        tag.putInt("pitDepth", rig.machine.getBlockPos().getY() - rig.level.getMinY());
        tag.putInt("shaftRate", rig.credit(false));
        tag.putInt("pitRate", rig.credit(true));
        var defaultPos = rig.origin(rig.raise() ? MinePlan.Method.RAISE : MinePlan.Method.SHAFT, 1);
        tag.putInt("available", rig.raise() ? rig.level.getMaxY() - defaultPos.getY() + 1 :
                defaultPos.getY() - rig.level.getMinY() + 1);
        if (site != null) {
            var work = site.work;
            var plan = work.plan;
            var report = site.assay;
            tag.putString("world", site.dimension.identifier().toString());
            tag.putLong("origin", BlockPos.asLong(plan.x(), plan.y(), plan.z()));
            tag.putInt("radius", plan.radius());
            tag.putInt("depth", plan.depth());
            tag.putString("method", plan.method().name());
            tag.putString("phase", work.phase.name());
            tag.putBoolean("paused", work.paused);
            tag.putBoolean("busy", work.busy());
            tag.putString("reason", site.reason);
            tag.putInt("remaining", work.cuts.remaining());
            tag.putInt("original", site.original);
            tag.putInt("mined", work.mined);
            tag.putInt("ore", work.ore);
            tag.putInt("filled", work.filled);
            tag.putInt("occupied", work.occupied);
            tag.putInt("quota", work.quota);
            tag.putBoolean("restore", work.restore);
            tag.putString("supply", site.supply.name());
            tag.putInt("address", site.lastAddress);
            tag.putInt("progress", work.phase == Excavation.Phase.SURVEY ? report.cursor : work.cursor);
            tag.putBoolean("surveyed", report.cursor == plan.end());
            // Steam cores reveal names, HV resolves reserves, IV resolves separate depth slices.
            if (rig.tier >= GTValues.HV) {
                tag.putInt("estimate", report.ore);
                tag.putInt("waste", report.rock);
                tag.putInt("unknown", report.unknown);
                tag.putIntArray("density", rig.tier >= GTValues.IV ? report.density.clone() : report.slice(-1));
            }
            var names = new ArrayList<>(report.minerals.entrySet());
            names.sort(Map.Entry.comparingByValue(Comparator.reverseOrder()));
            tag.putInt("types", Math.min(12, names.size()));
            for (int i = 0; i < Math.min(12, names.size()); i++) {
                tag.putString("name" + i, names.get(i).getKey());
                if (rig.tier >= GTValues.HV) tag.putInt("amount" + i, names.get(i).getValue());
            }
        }
        tag.putString("error", error);
        PacketDistributor.sendToPlayer(player, new View(tag));
    }

    private static void message(ServerPlayer player, String key, Object... args) {
        player.sendOverlayMessage(Component.translatable("gtoceum_core.mining." + key, args));
    }
}
