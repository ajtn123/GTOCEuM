// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.data.material;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;

import net.minecraft.world.item.Rarity;
import org.jetbrains.annotations.Nullable;

/**
 * GTOCore material options that GregTech Modern's material builder has no place for, keyed by material registry
 * path in the {@code gtoceum_core} namespace.
 *
 * @param chineseName the Simplified Chinese name GTOCore gives the material
 * @param temperature GTOCore's material temperature, if set
 * @param rarity      the rarity of the material's items, if set
 * @param glow        whether the material's items glow
 */
public record MaterialExtras(String chineseName, OptionalInt temperature, Optional<Rarity> rarity, boolean glow) {
    private static final Map<String, Builder> EXTRAS = new HashMap<>();

    static Builder declare(String name, String chineseName) {
        var extras = new Builder(chineseName);
        if (EXTRAS.putIfAbsent(name, extras) != null) {
            throw new IllegalStateException("Material " + name + " is declared twice");
        }
        return extras;
    }

    /** The options of a declared material. Temperature, rarity and glow are set once the material is built. */
    public static @Nullable MaterialExtras get(String name) {
        var extras = EXTRAS.get(name);
        return extras == null ? null : extras.build();
    }

    /** The names of the declared materials. */
    public static Set<String> names() {
        return Set.copyOf(EXTRAS.keySet());
    }

    static final class Builder {
        private final String chineseName;
        private OptionalInt temperature = OptionalInt.empty();
        private @Nullable Rarity rarity;
        private boolean glow;

        Builder(String chineseName) {
            this.chineseName = chineseName;
        }

        void temperature(int temperature) {
            this.temperature = OptionalInt.of(temperature);
        }

        void rarity(Rarity rarity) {
            this.rarity = rarity;
        }

        void glow(boolean glow) {
            this.glow = glow;
        }

        MaterialExtras build() {
            return new MaterialExtras(chineseName, temperature, Optional.ofNullable(rarity), glow);
        }
    }
}
