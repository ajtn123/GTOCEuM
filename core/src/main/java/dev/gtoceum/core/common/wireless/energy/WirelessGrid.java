// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.wireless.energy;

import com.gregtechceu.gtceu.common.machine.owner.MachineOwner;
import com.mojang.serialization.Codec;
import dev.gtoceum.core.GtoceumCore;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.jetbrains.annotations.Nullable;

import java.math.BigInteger;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * A server level owns its live providers. Only their EU persists, on the controller block entities.
 * Storage is shared across tiers, but only towers covering the requested voltage can pay for throughput.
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

    public static void register(IEventBus bus) {
        TYPES.register(bus);
    }

    public static WirelessGrid get(ServerLevel level) {
        return level.getData(GRID);
    }

    public void connect(Provider tower) {
        providers.put(tower.position(), tower);
    }

    public void disconnect(Provider tower) {
        providers.remove(tower.position(), tower);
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

    private static boolean belongsTo(Provider tower, UUID player) {
        var owner = tower.owner();
        // FTBOwner.isPlayerInTeam is permissive while its manager is unavailable. Fail closed during startup.
        return owner != null && !MachineOwner.EMPTY.equals(owner.getPlayerUUID()) &&
                (player.equals(owner.getPlayerUUID()) || owner.getMembers().contains(player));
    }

    /** Called on the server thread. A short deposit or withdrawal charges only the EU that actually moved. */
    public long transfer(@Nullable UUID player, int tier, long request, boolean deposit, long tick) {
        if (player == null || MachineOwner.EMPTY.equals(player) || request <= 0) return 0;
        long allowed = 0;
        for (Provider tower : providers.values()) {
            if (tower.tier() < tier || !belongsTo(tower, player)) continue;
            long available = tower.budget().available(tick, deposit, tower.throughput());
            allowed += Math.min(available, request - allowed);
            if (allowed == request) break;
        }
        if (allowed == 0) return 0;

        long moved = 0;
        for (Provider tower : providers.values()) {
            if (!belongsTo(tower, player)) continue;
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
            if (tower.tier() < tier || !belongsTo(tower, player)) continue;
            var budget = tower.budget();
            long used = Math.min(remaining, budget.available(tick, deposit, tower.throughput()));
            budget.use(deposit, used);
            remaining -= used;
        }
        return moved;
    }
}
