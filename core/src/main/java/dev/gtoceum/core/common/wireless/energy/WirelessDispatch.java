// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.wireless.energy;

import dev.gtoceum.core.GtoceumCore;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.List;

/** Collect requests across dimensions before competing for the same tower and relay budgets. */
@EventBusSubscriber(modid = GtoceumCore.ID)
public final class WirelessDispatch {
    public interface Port {
        int priority();
        void priority(int value);
        void transfer();
    }

    private final List<List<Port>> queues = new ArrayList<>();
    private final int[] cursors = new int[10];

    WirelessDispatch() {
        for (int i = 0; i < cursors.length; i++) queues.add(new ArrayList<>());
    }

    static void submit(ServerLevel level, Port port, boolean deposit) {
        var dispatch = WirelessGrid.get(level.getServer().overworld()).dispatch;
        dispatch.queues.get((deposit ? 0 : 5) + 4 - Math.clamp(port.priority(), 0, 4)).add(port);
    }

    @SubscribeEvent
    public static void post(ServerTickEvent.Post event) {
        WirelessGrid.get(event.getServer().overworld()).dispatch.run();
    }

    private void run() {
        for (int i = 0; i < queues.size(); i++) {
            var queue = queues.get(i);
            if (queue.isEmpty()) continue;
            int start = cursors[i] % queue.size();
            for (int j = 0; j < queue.size(); j++) queue.get((start + j) % queue.size()).transfer();
            cursors[i] = (start + 1) % queue.size();
            queue.clear();
        }
    }
}
