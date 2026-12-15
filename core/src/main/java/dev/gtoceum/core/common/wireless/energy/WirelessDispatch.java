// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.wireless.energy;

import dev.gtoceum.core.GtoceumCore;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.List;

/** Order ports once per server tick. Each offer can only be consumed on its own ME grid. */
@EventBusSubscriber(modid = GtoceumCore.ID)
public final class WirelessDispatch {
    public interface Port {
        int priority();
        void priority(int value);
        void transfer();
        default WirelessGrid.Offer offer() { return null; }
    }

    private final List<List<Port>> queues = new ArrayList<>();
    private final int[] cursors = new int[10];

    WirelessDispatch() {
        for (int i = 0; i < cursors.length; i++) queues.add(new ArrayList<>());
    }

    static void submit(ServerLevel level, Port port, boolean deposit) {
        var dispatch = WirelessGrid.dispatch(level);
        dispatch.queues.get((deposit ? 0 : 5) + 4 - Math.clamp(port.priority(), 0, 4)).add(port);
    }

    @SubscribeEvent
    public static void post(ServerTickEvent.Post event) {
        WirelessGrid.dispatch(event.getServer().overworld()).run();
    }

    private void run() {
        var offers = new ArrayList<WirelessGrid.Offer>();
        try {
            for (int i = 0; i < queues.size(); i++) {
                var queue = queues.get(i);
                if (queue.isEmpty()) continue;
                int start = cursors[i] % queue.size();
                for (int j = 0; j < queue.size(); j++) {
                    var port = queue.get((start + j) % queue.size());
                    if (i < 5) {
                        var offer = port.offer();
                        if (offer != null) offers.add(offer);
                    } else port.transfer();
                }
                cursors[i] = (start + 1) % queue.size();
                queue.clear();
            }
        } finally {
            for (var offer : offers) offer.finish();
        }
    }
}
