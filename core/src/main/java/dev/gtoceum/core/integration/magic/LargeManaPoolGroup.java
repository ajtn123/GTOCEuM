// SPDX-License-Identifier: MIT
package dev.gtoceum.core.integration.magic;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.DyeColor;
import org.jetbrains.annotations.Nullable;
import velrondevs.botania.api.internal.VanillaPacketDispatcher;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * The loaded units of one merged pool and their shared mana. A group never changes its members: adding, removing or
 * unloading a unit dissolves it, which gives every unit an even share, and the remaining units form the next group.
 */
public final class LargeManaPoolGroup {
    private static final Comparator<LargeManaPoolGroup> LARGEST = Comparator
            .<LargeManaPoolGroup>comparingInt(group -> group.units.size()).thenComparingLong(group -> group.mana);

    private final ServerLevel level;
    private final List<LargeManaPoolEntity> units;
    private final long capacity;
    private long mana;
    private boolean outputting;
    private @Nullable DyeColor color;
    private boolean dissolved, marked, shown, walled;
    private int comparator = -1;
    private long lastTick = -1;

    private LargeManaPoolGroup(ServerLevel level, List<LargeManaPoolEntity> units) {
        this.level = level;
        this.units = units;
        this.capacity = units.size() * units.getFirst().block().unitCapacity;
    }

    static void form(LargeManaPoolEntity start) {
        var level = (ServerLevel) start.getLevel();
        var block = start.getBlockState().getBlock();
        var seen = new LongOpenHashSet();
        var units = new ArrayList<LargeManaPoolEntity>();
        var queue = new ArrayDeque<LargeManaPoolEntity>();
        seen.add(start.getBlockPos().asLong());
        queue.add(start);
        while (!queue.isEmpty()) {
            var unit = queue.remove();
            units.add(unit);
            for (var side : Direction.Plane.HORIZONTAL) {
                var pos = unit.getBlockPos().relative(side, 3);
                if (seen.contains(pos.asLong())) continue;
                var next = LargeManaPoolEntity.coreAt(level, pos, block);
                if (next != null) {
                    seen.add(pos.asLong());
                    queue.add(next);
                }
            }
        }
        units.sort(Comparator.comparingLong(unit -> unit.getBlockPos().asLong()));

        // The largest pool that takes part decides the color and direction. Units that load together agree already.
        var group = new LargeManaPoolGroup(level, List.copyOf(units));
        var largest = units.stream().map(unit -> unit.group).filter(Objects::nonNull).distinct().max(LARGEST).orElse(null);
        if (largest != null) {
            group.outputting = largest.outputting;
            group.color = largest.color;
        } else {
            var fullest = units.stream().max(Comparator.comparingLong(unit -> unit.mana)).orElseThrow();
            group.outputting = fullest.outputting;
            group.color = fullest.color;
        }
        for (var unit : units) if (unit.group != null) unit.group.dissolve();
        for (var unit : units) {
            group.mana += unit.mana;
            unit.group = group;
        }
    }

    void dissolve() {
        if (dissolved) return;
        dissolved = true;
        for (int i = 0; i < units.size(); i++) {
            var unit = units.get(i);
            unit.mana = share(i);
            unit.outputting = outputting;
            unit.color = color;
            unit.group = null;
        }
        markUnsaved();
    }

    private long share(int index) {
        return mana / units.size() + (index < mana % units.size() ? 1 : 0);
    }

    long share(LargeManaPoolEntity unit) {
        return share(units.indexOf(unit));
    }

    public int units() {
        return units.size();
    }

    public long mana() {
        return mana;
    }

    public long capacity() {
        return capacity;
    }

    public boolean outputting() {
        return outputting;
    }

    public @Nullable DyeColor color() {
        return color;
    }

    void add(long amount) {
        long next = Math.clamp(mana + amount, 0L, capacity);
        if (next == mana) return;
        mana = next;
        changed();
    }

    void setOutputting(boolean value) {
        outputting = value;
        changed();
        show();
    }

    void setColor(@Nullable DyeColor value) {
        color = value;
        changed();
        show();
    }

    private void changed() {
        shown = false;
        if (marked) return;
        marked = true;
        markUnsaved();
    }

    private void markUnsaved() {
        for (var unit : units) level.blockEntityChanged(unit.getBlockPos());
    }

    private void show() {
        shown = true;
        for (var unit : units) VanillaPacketDispatcher.dispatchTEToNearbyPlayers(unit);
    }

    /** Called by every unit. Runs once a tick. */
    void tick() {
        long now = level.getGameTime();
        if (now == lastTick) return;
        lastTick = now;
        marked = false;
        if (!walled) {
            walled = true;
            for (var unit : units) unit.block().refreshWalls(level, unit.getBlockPos());
        }
        if (shown || now % 10 != 0) return;
        show();
        int signal = units.getFirst().comparatorLevel();
        if (signal == comparator) return;
        comparator = signal;
        for (var unit : units) {
            for (var cell : LargeManaPool.cells(unit.getBlockPos())) {
                if (level.isLoaded(cell)) level.updateNeighbourForOutputSignal(cell, unit.getBlockState().getBlock());
            }
        }
    }
}
