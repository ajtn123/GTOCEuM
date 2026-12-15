// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/api/research/ResearchPoints.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: immutable point bundles with a named codec, checked arithmetic and normal repeat weighting.
package dev.gtoceum.core.api.research;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import net.minecraft.util.StringRepresentable;

import java.util.EnumMap;
import java.util.Map;

public record ResearchPoints(Map<ResearchTag, Long> values) {
    public static final ResearchPoints EMPTY = new ResearchPoints(Map.of());
    public static final Codec<ResearchPoints> CODEC = Codec.unboundedMap(
            StringRepresentable.fromEnum(ResearchTag::values), Codec.LONG.validate(count -> count > 0 ?
                    DataResult.success(count) : DataResult.error(() -> "Research points must be positive")))
            .xmap(ResearchPoints::new, ResearchPoints::values);

    public ResearchPoints {
        values = Map.copyOf(values);
    }

    public static ResearchPoints of(ResearchTag tag, long count) {
        return new ResearchPoints(Map.of(tag, count));
    }

    public static ResearchPoints of(ResearchTag a, long x, ResearchTag b, long y) {
        return new ResearchPoints(Map.of(a, x, b, y));
    }

    public static ResearchPoints of(ResearchTag a, long x, ResearchTag b, long y, ResearchTag c, long z) {
        return new ResearchPoints(Map.of(a, x, b, y, c, z));
    }

    public static ResearchPoints of(ResearchTag a, long x, ResearchTag b, long y, ResearchTag c, long z,
                                    ResearchTag d, long w) {
        return new ResearchPoints(Map.of(a, x, b, y, c, z, d, w));
    }

    public long get(ResearchTag tag) {
        return values.getOrDefault(tag, 0L);
    }

    public long bytes() {
        long total = 0;
        for (var entry : values.entrySet()) {
            total = Math.addExact(total, Math.multiplyExact(entry.getKey().bytes, entry.getValue()));
        }
        return total;
    }

    public ResearchPoints plus(ResearchPoints other) {
        var sum = new EnumMap<ResearchTag, Long>(ResearchTag.class);
        sum.putAll(values);
        other.values.forEach((tag, amount) -> sum.merge(tag, amount, Math::addExact));
        return new ResearchPoints(sum);
    }

    public ResearchPoints repeated() {
        var result = new EnumMap<ResearchTag, Long>(ResearchTag.class);
        values.forEach((tag, amount) -> {
            if (amount >= 16) result.put(tag, amount / 16);
        });
        return new ResearchPoints(result);
    }
}
