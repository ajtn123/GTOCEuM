// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/integration/ftbu/AreaShape.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: register through the NeoForge shape event and restrict traversal to loaded chunks.
package dev.gtoceum.core;

import dev.ftb.mods.ftbultimine.api.neoforge.FTBUltimineEvent;
import dev.ftb.mods.ftbultimine.api.shape.Shape;
import dev.ftb.mods.ftbultimine.api.shape.ShapeContext;
import dev.ftb.mods.ftbultimine.utils.EntityDistanceComparator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.common.NeoForge;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

final class AreaShape implements Shape {
    private static final int RANGE = 3;

    static void register() {
        NeoForge.EVENT_BUS.addListener((FTBUltimineEvent.RegisterShape event) ->
                event.getEventData().consumer().accept(new AreaShape()));
    }

    @Override
    public Identifier getName() {
        return Identifier.fromNamespaceAndPath(GtoceumCore.ID, "area");
    }

    @Override
    public boolean isIndeterminateShape() {
        return true;
    }

    @Override
    public List<BlockPos> getBlocks(ShapeContext context) {
        var level = context.player().level();
        return collect(context.origPos(), context.maxBlocks(),
                pos -> level.isInWorldBounds(pos) && level.hasChunkAt(pos) && context.check(pos));
    }

    static List<BlockPos> collect(BlockPos origin, int limit, Predicate<BlockPos> matches) {
        // The accepted positions are also the breadth-first queue. Never expand a rejected block.
        var result = new ArrayList<BlockPos>();
        if (limit <= 0 || !matches.test(origin)) return result;
        var visited = new LongOpenHashSet();
        visited.add(origin.asLong());
        result.add(origin.immutable());
        search:
        for (int i = 0; i < result.size() && result.size() < limit; i++) {
            var center = result.get(i);
            for (int x = -RANGE; x <= RANGE; x++) {
                for (int y = -RANGE; y <= RANGE; y++) {
                    for (int z = -RANGE; z <= RANGE; z++) {
                        var pos = center.offset(x, y, z);
                        if (visited.add(pos.asLong()) && matches.test(pos)) {
                            result.add(pos);
                            if (result.size() == limit) break search;
                        }
                    }
                }
            }
        }
        result.sort(new EntityDistanceComparator(origin));
        return result;
    }
}
