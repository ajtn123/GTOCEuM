// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.wireless.energy;

import appeng.api.networking.GridServices;
import appeng.api.networking.IGridNode;
import appeng.api.networking.IGridService;
import appeng.api.networking.IGridServiceProvider;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.integration.ae2.machine.feature.IGridConnectedMachine;
import com.gregtechceu.gtceu.utils.FormattingUtil;
import dev.gtoceum.core.ae.CoreAE;
import dev.gtoceum.core.utils.Places;
import net.minecraft.server.level.ServerPlayer;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableEnergyContainer;
import com.gregtechceu.gtceu.common.machine.owner.MachineOwner;
import com.mojang.serialization.Codec;
import dev.gtoceum.core.GtoceumCore;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.jetbrains.annotations.Nullable;

/** Per-ME-grid routing. Charge and tick budgets stay with the physical controllers across grid splits. */
public final class WirelessGrid implements IGridService, IGridServiceProvider {
    private static final DeferredRegister<AttachmentType<?>> TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, GtoceumCore.ID);
    private static final Supplier<AttachmentType<WirelessDispatch>> QUEUE = TYPES.register("wireless_grid",
            () -> AttachmentType.builder(WirelessDispatch::new).build());
    public static final Supplier<AttachmentType<BigInteger>> CHARGE = TYPES.register("tower_charge",
            () -> AttachmentType.builder(() -> BigInteger.ZERO)
                    .serialize(Codec.STRING.xmap(BigInteger::new, BigInteger::toString).fieldOf("eu")).build());

    // Offers exist only while the server dispatches this tick. EU remains in the source until accepted.
    private final List<Offer> offers = new ArrayList<>();
    private final Map<IGridNode, Provider> towers = new LinkedHashMap<>();

    private final Meter input = new Meter();
    private final Meter output = new Meter();
    private final Meter requested = new Meter();

    // A viewer pays for timing only on the grid being inspected. Multiple viewers share a sample.
    private long sampleTick = Long.MIN_VALUE;
    private long sampleNanos;
    private long nanosPerTick = -1;

    public static long sampleDeviceTime(IGridNode node) {
        var service = active(node);
        if (service == null || !(node.getGrid().getTickManager() instanceof appeng.me.service.TickManagerService timer))
            return -1;
        long tick = node.getLevel().getGameTime();
        long nanos = timer.watchTickTime();
        if (service.sampleTick == Long.MIN_VALUE || tick < service.sampleTick || tick - service.sampleTick > 60) {
            service.nanosPerTick = -1;
        } else {
            long elapsed = tick - service.sampleTick;
            if (elapsed < 5) return service.nanosPerTick;
            service.nanosPerTick = (nanos - service.sampleNanos) / elapsed;
        }
        service.sampleTick = tick;
        service.sampleNanos = nanos;
        return service.nanosPerTick;
    }

    /** Last twenty game ticks, including idle ticks. Samples belong to the grid instance, never to a controller. */
    private static final class Meter {
        private final long[] times = new long[20];
        private final BigInteger[] samples = new BigInteger[20];

        void record(long tick, long amount) {
            if (amount == 0) return;
            int slot = Math.floorMod(tick, samples.length);
            if (times[slot] != tick || samples[slot] == null) samples[slot] = BigInteger.ZERO;
            times[slot] = tick;
            samples[slot] = samples[slot].add(BigInteger.valueOf(amount));
        }

        String total(long tick) {
            var total = BigInteger.ZERO;
            for (int i = 0; i < samples.length; i++)
                if (samples[i] != null && times[i] <= tick && tick - times[i] < samples.length)
                    total = total.add(samples[i]);
            return total.toString();
        }
    }

    public WirelessGrid() {}

    public static void register(IEventBus bus) {
        TYPES.register(bus);
        GridServices.register(WirelessGrid.class, WirelessGrid.class);
    }

    static WirelessDispatch dispatch(ServerLevel level) {
        return level.getServer().overworld().getData(QUEUE);
    }

    @Override public void addNode(IGridNode node, @Nullable CompoundTag savedData) {
        if (node.getOwner() instanceof Provider tower) towers.put(node, tower);
    }

    @Override public void removeNode(IGridNode node) {
        towers.remove(node);
    }

    private static WirelessGrid active(@Nullable IGridNode node) {
        return node != null && node.isActive() ? node.getGrid().getService(WirelessGrid.class) : null;
    }

    /** Aggregates only. Looking at a machine never sends the positions or contents of individual arrays. */
    public record Totals(int arrays, BigInteger stored, BigInteger capacity, String input, String output, String requested) {}

    public static @Nullable Totals totals(@Nullable IGridNode node) {
        var service = active(node);
        if (service == null) return null;
        int count = 0;
        var stored = BigInteger.ZERO;
        var capacity = BigInteger.ZERO;
        for (var entry : service.towers.entrySet()) {
            var tower = entry.getValue();
            if (!entry.getKey().isActive() || !tower.available()) continue;
            count++;
            stored = stored.add(tower.stored());
            capacity = capacity.add(tower.capacity());
        }
        long tick = node.getLevel().getGameTime();
        return new Totals(count, stored, capacity, service.input.total(tick),
                service.output.total(tick), service.requested.total(tick));
    }

    /** All player-facing grid readouts follow the same ownership, formation and access checks. */
    public static @Nullable IGridNode inspect(@Nullable MetaMachine machine, ServerPlayer viewer) {
        if (!(machine instanceof IGridConnectedMachine port) || !belongsTo(machine.getOwner(), viewer.getUUID())
                || machine instanceof MultiblockControllerMachine controller && !controller.isFormed()) return null;
        var node = port.getMainNode().getNode();
        return node != null && node.isActive() && CoreAE.permitsRemoteAccess(node.getGrid(), viewer) ? node : null;
    }

    public static GridOverview overview(@Nullable IGridNode node) {
        var service = active(node);
        var entries = new ArrayList<GridOverview.Tower>();
        if (service != null) service.towers.forEach((source, tower) -> {
            if (source.isActive() && tower.available())
                entries.add(new GridOverview.Tower(net.minecraft.core.GlobalPos.of(source.getLevel().dimension(),
                        tower.position()), tower.tier(), tower.throughput(),
                        tower.stored().toString(), tower.capacity().toString()));
        });
        long tick = node == null ? 0 : node.getLevel().getGameTime();
        return new GridOverview(node == null ? "" : node.getLevel().dimension().identifier().toString(), entries,
                service == null ? "0" : service.input.total(tick), service == null ? "0" : service.output.total(tick));
    }

    public static List<Component> describe(@Nullable IGridNode node) {
        var lines = new ArrayList<Component>();
        if (active(node) == null) return lines;
        var view = overview(node);
        lines.add(view.flow());
        for (var tower : view.towers())
            lines.add(Component.translatable("gtoceum_core.grid.tower", Places.text(tower.location()), tower.contents(),
                    FormattingUtil.formatNumbers(tower.throughput()),
                    tower.tier() < 0 ? Component.translatable("gtoceum_core.grid.offline") : GTValues.VN[tower.tier()]));
        return lines;
    }

    public interface Provider {
        BlockPos position();
        default boolean available() { return true; }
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

    static final class Offer {
        private final WirelessGrid service;
        private final IGridNode source;
        private final int tier;
        private final NotifiableEnergyContainer buffer;
        private long remaining;

        private Offer(WirelessGrid service, IGridNode source, int tier, long limit,
                      NotifiableEnergyContainer buffer) {
            this.service = service;
            this.source = source;
            this.tier = tier;
            this.buffer = buffer;
            remaining = Math.min(limit, buffer.getEnergyStored());
        }

        long draw(long request) {
            if (remaining == 0 || active(source) != service) return 0;
            long sent = -buffer.changeEnergy(-Math.min(request, remaining));
            remaining -= sent;
            long tick = source.getLevel().getGameTime();
            service.input.record(tick, sent);
            service.output.record(tick, sent);
            return sent;
        }

        void finish() {
            service.offers.remove(this);
            if (remaining <= 0 || active(source) != service) return;
            long accepted = service.route(tier, Math.min(remaining, buffer.getEnergyStored()), true,
                    source.getLevel().getGameTime(), false);
            if (accepted > 0) buffer.changeEnergy(-accepted);
        }
    }

    static @Nullable Offer offer(IGridNode node, int tier, long limit,
            NotifiableEnergyContainer buffer) {
        var service = active(node);
        if (service == null || buffer.getEnergyStored() <= 0) return null;
        var offer = new Offer(service, node, tier, limit, buffer);
        service.offers.add(offer);
        return offer;
    }

    public static long transfer(@Nullable IGridNode node, int tier, long request, boolean deposit, long tick) {
        var service = active(node);
        if (service == null || request <= 0) return 0;
        long direct = 0;
        if (!deposit) {
            service.requested.record(tick, request);
            for (var offer : service.offers) {
                if (offer.tier >= tier) direct += offer.draw(request - direct);
                if (direct == request) return direct;
            }
        }
        return direct + service.route(tier, request - direct, deposit, tick, false);
    }

    // Only the dedicated AE supply may use channelled storage to restart an unpowered grid.
    static long bootstrap(IGridNode node, long request, long tick) {
        return node.getGrid().getService(WirelessGrid.class).route(0, request, false, tick, true);
    }

    /** What the towers of a network can give or take. */
    public static BigInteger room(@Nullable IGridNode node, boolean deposit) {
        var totals = totals(node);
        return totals == null ? BigInteger.ZERO
                : deposit ? totals.capacity().subtract(totals.stored()).max(BigInteger.ZERO) : totals.stored().min(totals.capacity());
    }

    /** Moves the whole amount in or out of the towers at once, whatever their throughput, or moves nothing. */
    public static boolean settle(@Nullable IGridNode node, long amount, boolean deposit) {
        var service = active(node);
        if (service == null || amount < 0) return false;
        var left = BigInteger.valueOf(amount);
        var moves = new LinkedHashMap<Provider, BigInteger>();
        for (var entry : service.towers.entrySet()) {
            var tower = entry.getValue();
            if (!entry.getKey().isActive() || !tower.available()) continue;
            var stored = tower.stored();
            var part = left.min((deposit ? tower.capacity().subtract(stored) : stored.min(tower.capacity())).max(BigInteger.ZERO));
            if (part.signum() > 0) moves.put(tower, deposit ? stored.add(part) : stored.subtract(part));
            left = left.subtract(part);
        }
        if (left.signum() > 0) return false;
        moves.forEach(Provider::store);
        (deposit ? service.input : service.output).record(node.getLevel().getGameTime(), amount);
        return true;
    }

    private long route(int tier, long request, boolean deposit, long tick, boolean bootstrap) {
        var providers = new ArrayList<Provider>();
        towers.forEach((source, tower) -> {
            if ((bootstrap ? source.meetsChannelRequirements() : source.isActive()) && tower.available()) providers.add(tower);
        });
        long moved = 0;
        for (int t = deposit ? GTValues.MAX : Math.max(0, tier); t >= 0 && t <= GTValues.MAX; t += deposit ? -1 : 1) {
            moved += transferTier(providers, t, request - moved, deposit, tick);
            if (moved == request) break;
        }
        (deposit ? input : output).record(tick, moved);
        return moved;
    }

    private static long transferTier(List<Provider> providers, int tier, long request, boolean deposit, long tick) {
        long allowed = 0;
        for (Provider tower : providers) {
            if (tower.tier() != tier) continue;
            long available = tower.budget().available(tick, deposit, tower.throughput());
            allowed += Math.min(available, request - allowed);
            if (allowed == request) break;
        }
        if (allowed == 0) return 0;

        long moved = 0;
        for (Provider tower : providers) {
            if (tower.tier() != tier) continue;
            var stored = tower.stored();
            var available = deposit ? tower.capacity().subtract(stored) : stored.min(tower.capacity());
            if (available.signum() <= 0) continue;
            var amount = available.min(BigInteger.valueOf(allowed - moved));
            tower.store(deposit ? stored.add(amount) : stored.subtract(amount));
            moved += amount.longValueExact();
            if (moved == allowed) break;
        }

        long remaining = moved;
        for (Provider tower : providers) {
            if (remaining == 0) break;
            if (tower.tier() != tier) continue;
            var budget = tower.budget();
            long used = Math.min(remaining, budget.available(tick, deposit, tower.throughput()));
            budget.use(deposit, used);
            remaining -= used;
        }
        return moved;
    }
}
