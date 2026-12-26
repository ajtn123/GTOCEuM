// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.mining;

import java.util.HashMap;
import java.util.Map;

/** A bounded 8 x 8 x 8 density map, with the face nearest the surface first. */
final class Assay {
    static final int SIDE = 8;
    static final int CELLS = SIDE * SIDE * SIDE;
    final Map<String, Integer> minerals = new HashMap<>();
    final int[] density = new int[CELLS];
    int cursor;
    int ore;
    int rock;
    int unknown;

    void record(MinePlan plan, int address, String mineral) {
        int x = (plan.xAt(address) - plan.x() + plan.radius()) * SIDE / plan.width();
        int z = (plan.zAt(address) - plan.z() + plan.radius()) * SIDE / plan.width();
        int y = plan.layer(address) * SIDE / plan.depth();
        density[(y * SIDE + z) * SIDE + x]++;
        minerals.merge(mineral, 1, Integer::sum);
        ore++;
    }

    int[] slice(int layer) {
        int[] result = new int[SIDE * SIDE];
        for (int i = 0; i < density.length; i++) {
            if (layer < 0 || layer == i / result.length) result[i % result.length] += density[i];
        }
        return result;
    }
}
