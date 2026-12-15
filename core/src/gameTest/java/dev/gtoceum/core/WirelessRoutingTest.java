// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.common.machine.owner.MachineOwner;
import dev.gtoceum.core.common.wireless.energy.WirelessGrid;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import java.util.UUID;

public final class WirelessRoutingTest {
    /** Run on the same server ticks as the optical grid, with independent tower and relay outages. */
    public static final class LiveTeams implements AutoCloseable {
        private final UUID first = UUID.randomUUID(), second = UUID.randomUUID();
        private final WirelessGrid local, remote;
        private final WirelessGrid.Provider a, b;
        private final Link left, right;

        public LiveTeams(GameTestHelper helper) {
            var level = helper.getLevel();
            local = WirelessGrid.get(level);
            remote = WirelessGrid.get(level.getServer().getLevel(Level.END));
            a = MachinePortTest.buildTower(level, helper.absolutePos(new net.minecraft.core.BlockPos(8, 4, 8)), first);
            b = MachinePortTest.buildTower(level, helper.absolutePos(new net.minecraft.core.BlockPos(20, 4, 8)), second);
            left = new Link(a.owner(), GTValues.MV, level.dimension());
            right = new Link(b.owner(), GTValues.MV, level.dimension());
            remote.link(left);
            remote.link(right);
        }

        public void tick(GameTestHelper helper, int elapsed) {
            long now = helper.getLevel().getGameTime();
            helper.assertTrue(remote.transfer(first, GTValues.LV, 512, true, now) == 512 &&
                    remote.transfer(second, GTValues.LV, 768, true, now) == 768, "Concurrent wireless inputs");
            if (elapsed % 20 == 0) {
                remote.unlink(left);
                local.disconnect(b);
                helper.assertTrue(remote.transfer(first, GTValues.LV, 1, false, now) == 0 &&
                        remote.transfer(second, GTValues.LV, 1, false, now) == 0, "Isolate disconnected routes");
                remote.link(left);
                local.connect(b);
            }
            helper.assertTrue(remote.transfer(first, GTValues.LV, 768, false, now) == 512 &&
                    remote.transfer(second, GTValues.LV, 768, false, now) == 768 &&
                    a.stored().signum() == 0 && b.stored().signum() == 0, "Separate wireless balances after reconnect");
        }

        @Override public void close() {
            remote.unlink(left);
            remote.unlink(right);
            local.disconnect(a);
            local.disconnect(b);
        }
    }

    private record Link(MachineOwner owner, int tier, ResourceKey<Level> target,
                        WirelessGrid.Budget budget) implements WirelessGrid.Relay {
        Link(MachineOwner owner, int tier, ResourceKey<Level> target) {
            this(owner, tier, target, new WirelessGrid.Budget());
        }
    }

    static void check(GameTestHelper helper, WirelessGrid.Provider tower, UUID owner, long tick) {
        var server = helper.getLevel().getServer();
        var nether = WirelessGrid.get(server.getLevel(Level.NETHER));
        var end = WirelessGrid.get(server.getLevel(Level.END));
        var local = WirelessGrid.get(helper.getLevel());
        var low = new Link(tower.owner(), GTValues.LV, Level.OVERWORLD);
        var high = new Link(tower.owner(), GTValues.MV, Level.NETHER);
        var parallel = new Link(tower.owner(), GTValues.MV, Level.OVERWORLD);
        nether.link(low);
        end.link(high);
        try {
            var overview = end.overview(owner);
            helper.assertTrue(overview.towers().size() == 1 && overview.links().size() == 2 &&
                    end.overview(UUID.randomUUID()).links().isEmpty(), "Only show the team's live grid");
            helper.assertTrue(end.transfer(owner, GTValues.HV, 1024, true, tick) == 1024 &&
                    tower.stored().intValueExact() == 1024, "A two-hop deposit ignores line voltage");
            helper.assertTrue(end.transfer(owner, GTValues.MV, 1, false, tick) == 0 &&
                    end.transfer(UUID.randomUUID(), GTValues.LV, 1, false, tick) == 0,
                    "Every hop must cover the draw voltage and belong to the team");
            helper.assertTrue(end.transfer(owner, GTValues.LV, 24, false, tick) == 24, "Remote LV draw");
            nether.link(parallel);
            helper.assertTrue(end.transfer(owner, GTValues.MV, 500, false, tick) == 500,
                    "Parallel repeaters raise the voltage of the link");
            end.unlink(high);
            helper.assertTrue(end.transfer(owner, GTValues.LV, 1, false, tick) == 0,
                    "An unloaded repeater immediately cuts off the end");
            end.link(high);
            helper.assertTrue(end.transfer(owner, GTValues.LV, 1, false, tick) == 1,
                    "A reconnected repeater restores the route");
            helper.assertTrue(local.transfer(owner, GTValues.LV, 500, false, tick) == 499 &&
                    end.transfer(owner, GTValues.LV, 10, false, tick) == 0 &&
                    tower.stored().signum() == 0, "Local and remote devices debit one budget");
            var other = UUID.randomUUID();
            var account = new com.gregtechceu.gtceu.common.machine.owner.PlayerOwner(other);
            var second = new WirelessGrid.Provider() {
                private java.math.BigInteger charge = java.math.BigInteger.ZERO;
                private final WirelessGrid.Budget limit = new WirelessGrid.Budget();
                public net.minecraft.core.BlockPos position() { return tower.position().above(64); }
                public MachineOwner owner() { return account; }
                public int tier() { return GTValues.MV; }
                public long throughput() { return 1024; }
                public java.math.BigInteger capacity() { return java.math.BigInteger.valueOf(2048); }
                public java.math.BigInteger stored() { return charge; }
                public void store(java.math.BigInteger amount) { charge = amount; }
                public WirelessGrid.Budget budget() { return limit; }
            };
            var relay = new Link(account, GTValues.MV, Level.OVERWORLD);
            local.connect(second);
            end.link(relay);
            try {
                for (long now = tick + 1; now <= tick + 40; now++) {
                    helper.assertTrue(end.transfer(other, GTValues.LV, 2048, true, now) == 1024 &&
                            end.transfer(owner, GTValues.LV, 400, true, now) == 400, "Independent team deposits");
                    end.unlink(relay);
                    helper.assertTrue(end.transfer(other, GTValues.LV, 1, false, now) == 0 &&
                            end.transfer(owner, GTValues.LV, 500, false, now) == 400, "Isolate disconnected teams");
                    end.link(relay);
                    helper.assertTrue(end.transfer(other, GTValues.LV, 1, true, now) == 0 &&
                            end.transfer(other, GTValues.LV, 1024, false, now) == 1024 &&
                            second.stored().signum() == 0 && tower.stored().signum() == 0, "Reconnect retains budget");
                }
            } finally {
                end.unlink(relay);
                local.disconnect(second);
            }
        } finally {
            nether.unlink(low);
            nether.unlink(parallel);
            end.unlink(high);
        }
    }
}
