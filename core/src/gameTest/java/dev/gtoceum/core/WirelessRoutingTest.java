// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.common.machine.owner.MachineOwner;
import dev.gtoceum.core.common.wireless.energy.WirelessGrid;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import java.util.UUID;

final class WirelessRoutingTest {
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
