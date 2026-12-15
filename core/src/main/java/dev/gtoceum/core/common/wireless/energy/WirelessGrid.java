// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.wireless.energy;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.common.machine.owner.MachineOwner;
import com.mojang.serialization.Codec;
import dev.gtoceum.core.GtoceumCore;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.jetbrains.annotations.Nullable;

import java.math.BigInteger;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * A server level owns its live providers. Only their EU persists, on the controller block entities.
 * Each supply tier pools its towers. Draws use the lowest sufficient tier first and deposits use the highest.
 */
public final class WirelessGrid {
    private static final DeferredRegister<AttachmentType<?>> TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, GtoceumCore.ID);
    private static final Supplier<AttachmentType<WirelessGrid>> GRID = TYPES.register("wireless_grid",
            () -> AttachmentType.builder(WirelessGrid::new).build());
    public static final Supplier<AttachmentType<BigInteger>> CHARGE = TYPES.register("tower_charge",
            () -> AttachmentType.builder(() -> BigInteger.ZERO)
                    .serialize(Codec.STRING.xmap(BigInteger::new, BigInteger::toString).fieldOf("eu")).build());

    private final Map<BlockPos, Provider> providers = new LinkedHashMap<>();
    final WirelessDispatch dispatch = new WirelessDispatch();
    private final Map<Relay, ServerLevel> links = new LinkedHashMap<>();
    private ServerLevel level;

    public static void register(IEventBus bus) {
        TYPES.register(bus);
    }

    public static WirelessGrid get(ServerLevel level) {
        var grid = level.getData(GRID);
        grid.level = level;
        return grid;
    }

    public interface Relay {
        @Nullable MachineOwner owner();
        int tier();
        Budget budget();
        @Nullable ResourceKey<Level> target();
    }

    // Only the overworld attachment owns the live relay index. Unloaded links never force chunks.
    public void link(Relay relay) { get(level.getServer().overworld()).links.put(relay, level); }
    public void unlink(Relay relay) { get(level.getServer().overworld()).links.remove(relay); }

    public void connect(Provider tower) {
        providers.put(tower.position(), tower);
    }

    public void disconnect(Provider tower) {
        providers.remove(tower.position(), tower);
    }

    public GridOverview overview(UUID player) {
        var towers = new ArrayList<GridOverview.Tower>();
        var edges = new ArrayList<GridOverview.Link>();
        for (var world : level.getServer().getAllLevels()) {
            for (var tower : get(world).providers.values()) {
                if (!belongsTo(tower.owner(), player)) continue;
                towers.add(new GridOverview.Tower(world.dimension().identifier().toString(),
                        tower.position().toShortString(), tower.tier(), tower.throughput(),
                        tower.stored().toString(), tower.capacity().toString()));
            }
        }
        get(level.getServer().overworld()).links.forEach((relay, origin) -> {
            if (!belongsTo(relay.owner(), player)) return;
            var target = relay.target();
            edges.add(new GridOverview.Link(origin.dimension().identifier().toString(),
                    target == null ? "" : target.identifier().toString(), relay.tier()));
        });
        return new GridOverview(level.dimension().identifier().toString(), towers, edges);
    }

    public List<Component> describe(UUID player) {
        var result = new ArrayList<Component>();
        for (var world : level.getServer().getAllLevels()) {
            for (var tower : get(world).providers.values()) {
                if (!belongsTo(tower.owner(), player)) continue;
                result.add(Component.literal(world.dimension().identifier() + " [" + tower.position().toShortString() +
                        "] " + tower.stored() + "/" + tower.capacity() + " EU, " + tower.throughput() + " EU/t, " +
                        (tower.tier() < 0 ? "offline" : GTValues.VN[tower.tier()])));
            }
        }
        get(level.getServer().overworld()).links.forEach((relay, origin) -> {
            if (!belongsTo(relay.owner(), player)) return;
            var target = relay.target();
            result.add(Component.literal(origin.dimension().identifier() + " ↔ " +
                    (target == null ? "unlinked" : target.identifier()) + " " + GTValues.VN[relay.tier()]));
        });
        return result;
    }

    public interface Provider {
        BlockPos position();
        @Nullable MachineOwner owner();
        int tier();
        long throughput();
        BigInteger capacity();
        BigInteger stored();
        void store(BigInteger amount);
        Budget budget();
    }

    /** Per-provider counters survive a same-tick disconnect and reformation. */
    public static final class Budget {
        private long tick = Long.MIN_VALUE;
        private long in, out;

        private long available(long now, boolean deposit, long limit) {
            if (tick != now) {
                tick = now;
                in = out = 0;
            }
            return Math.max(0, limit - (deposit ? in : out));
        }

        private void use(boolean deposit, long amount) {
            if (deposit) in += amount;
            else out += amount;
        }
    }

    public static boolean belongsTo(@Nullable MachineOwner owner, UUID player) {
        // FTBOwner.isPlayerInTeam is permissive while its manager is unavailable. Fail closed during startup.
        return owner != null && !MachineOwner.EMPTY.equals(owner.getPlayerUUID()) &&
                (player.equals(owner.getPlayerUUID()) || owner.getMembers().contains(player));
    }

    /** Called on the server thread. A short deposit or withdrawal charges only the EU that actually moved. */
    public long transfer(@Nullable UUID player, int tier, long request, boolean deposit, long tick) {
        if (player == null || MachineOwner.EMPTY.equals(player) || request <= 0) return 0;
        long moved = local(player, tier, request, deposit, tick);
        if (moved == request || level == null) return moved;
        var relays = get(level.getServer().overworld()).links;
        if (relays.isEmpty()) return moved;
        var queue = new ArrayDeque<Route>();
        var visited = new HashSet<ServerLevel>();
        visited.add(level);
        queue.add(new Route(level, List.of()));
        while (!queue.isEmpty() && moved < request) {
            var route = queue.remove();
            var neighbors = new LinkedHashMap<ServerLevel, List<Leg>>();
            relays.forEach((relay, origin) -> {
                var key = relay.target();
                if (key == null || !belongsTo(relay.owner(), player)) return;
                var target = level.getServer().getLevel(key);
                boolean forward = origin == route.world;
                var next = forward ? target : target == route.world ? origin : null;
                if (next != null && !visited.contains(next))
                    neighbors.computeIfAbsent(next, ignored -> new ArrayList<>()).add(new Leg(relay, forward == deposit));
            });
            for (var entry : neighbors.entrySet()) {
                var parallel = entry.getValue();
                if (!deposit && parallel.stream().noneMatch(leg -> leg.relay.tier() >= tier)) continue;
                var path = new ArrayList<>(route.path);
                path.add(parallel);
                long limit = request - moved;
                for (var hop : path) {
                    long available = 0;
                    for (var leg : hop) available += Math.min(limit - available, leg.available(tick));
                    limit = available;
                }
                if (limit == 0) continue;
                visited.add(entry.getKey());
                long sent = get(entry.getKey()).local(player, tier, limit, deposit, tick);
                for (var hop : path) {
                    long left = sent;
                    for (var leg : hop) {
                        long used = Math.min(left, leg.available(tick));
                        leg.relay.budget().use(leg.outbound, used);
                        left -= used;
                    }
                }
                moved += sent;
                if (moved == request) break;
                queue.add(new Route(entry.getKey(), path));
            }
        }
        return moved;
    }

    private record Route(ServerLevel world, List<List<Leg>> path) {}
    private record Leg(Relay relay, boolean outbound) {
        long available(long tick) {
            return relay.budget().available(tick, outbound, GTValues.V[relay.tier()] * 99_999_999L);
        }
    }

    private long local(UUID player, int tier, long request, boolean deposit, long tick) {
        long moved = 0;
        for (int t = deposit ? GTValues.MAX : Math.max(0, tier); t >= 0 && t <= GTValues.MAX; t += deposit ? -1 : 1) {
            moved += transferTier(player, t, request - moved, deposit, tick);
            if (moved == request) break;
        }
        return moved;
    }

    private long transferTier(UUID player, int tier, long request, boolean deposit, long tick) {
        long allowed = 0;
        for (Provider tower : providers.values()) {
            if (tower.tier() != tier || !belongsTo(tower.owner(), player)) continue;
            long available = tower.budget().available(tick, deposit, tower.throughput());
            allowed += Math.min(available, request - allowed);
            if (allowed == request) break;
        }
        if (allowed == 0) return 0;

        long moved = 0;
        for (Provider tower : providers.values()) {
            if (tower.tier() != tier || !belongsTo(tower.owner(), player)) continue;
            var stored = tower.stored();
            var available = deposit ? tower.capacity().subtract(stored) : stored.min(tower.capacity());
            if (available.signum() <= 0) continue;
            var amount = available.min(BigInteger.valueOf(allowed - moved));
            tower.store(deposit ? stored.add(amount) : stored.subtract(amount));
            moved += amount.longValueExact();
            if (moved == allowed) break;
        }

        long remaining = moved;
        for (Provider tower : providers.values()) {
            if (remaining == 0) break;
            if (tower.tier() != tier || !belongsTo(tower.owner(), player)) continue;
            var budget = tower.budget();
            long used = Math.min(remaining, budget.available(tick, deposit, tower.throughput()));
            budget.use(deposit, used);
            remaining -= used;
        }
        return moved;
    }
}
