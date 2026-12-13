// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.Future;

import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.stacks.AEKey;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** AE2 Import Export Card 2.3.1 otherwise shares one pending calculation across every stack of an item. */
public final class CardJobs {
    // Only accessed on the server thread. A job can be submitted only inside its own terminal tick.
    private static final Map<ItemStack, CardJobs> TERMINALS = new WeakHashMap<>();
    private static final ScopedValue<CardJobs> CURRENT = ScopedValue.newInstance();
    private static final int IDLE_TIMEOUT = 600;
    private final UUID owner;
    private final IGrid grid;
    private final Map<AEKey, Pending> pending = new HashMap<>();
    private int tick;

    private static final class Pending {
        final int amount;
        final Future<ICraftingPlan> job;
        int lastChecked;

        Pending(int amount, int tick, Future<ICraftingPlan> job) {
            this.amount = amount;
            this.job = job;
            this.lastChecked = tick;
        }
    }

    private CardJobs(UUID owner, IGrid grid) {
        this.owner = owner;
        this.grid = grid;
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> logout(event.getEntity().getUUID()));
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> {
            TERMINALS.values().forEach(CardJobs::cancel);
            TERMINALS.clear();
        });
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> {
            int now = event.getServer().getTickCount();
            if (now % 100 != 0) return;
            TERMINALS.values().removeIf(jobs -> {
                jobs.pending.values().removeIf(entry -> {
                    if (now - entry.lastChecked <= IDLE_TIMEOUT) return false;
                    entry.job.cancel(false);
                    return true;
                });
                return jobs.pending.isEmpty();
            });
        });
    }

    static void logout(UUID player) {
        TERMINALS.values().removeIf(jobs -> {
            if (!jobs.owner.equals(player)) return false;
            jobs.cancel();
            return true;
        });
    }

    private void cancel() {
        pending.values().forEach(entry -> entry.job.cancel(false));
        pending.clear();
    }

    public static void tick(ItemStack stack, UUID owner, IGrid grid, int tick, Runnable action) {
        var jobs = TERMINALS.get(stack);
        if (jobs == null || jobs.grid != grid || !jobs.owner.equals(owner)) {
            if (jobs != null) jobs.cancel();
            jobs = new CardJobs(owner, grid);
            TERMINALS.put(stack, jobs);
        }
        jobs.tick = tick;
        ScopedValue.where(CURRENT, jobs).run(action);
    }

    public static Future<ICraftingPlan> get(IGrid grid, AEKey key, int amount) {
        if (!CURRENT.isBound()) return null;
        var jobs = CURRENT.get();
        if (jobs.grid != grid) return null;
        var entry = jobs.pending.get(key);
        if (entry == null) return null;
        if (entry.amount == amount) {
            entry.lastChecked = jobs.tick;
            return entry.job;
        }
        jobs.pending.remove(key);
        entry.job.cancel(false);
        return null;
    }

    public static void set(IGrid grid, AEKey key, int amount, Future<ICraftingPlan> job) {
        if (!CURRENT.isBound() || CURRENT.get().grid != grid) {
            if (job != null) job.cancel(false);
            return;
        }
        var jobs = CURRENT.get();
        if (job == null) jobs.pending.remove(key);
        else jobs.pending.put(key, new Pending(amount, jobs.tick, job));
    }
}
