// SPDX-License-Identifier: MIT
package dev.gtoceum.core.client.effect;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/** The effects of {@link MachineEffect}, by the names machine models use. */
public enum EffectKind implements StringRepresentable {
    SPIRE(64, 12),
    GOD_FORGE(256, 190),
    EYE_OF_HARMONY(128, 32),
    BLUE_STAR(64, 32),
    STAR(256, 90),
    ELEVATOR(256, 370),
    GREAT_ELEVATOR(256, 610),
    ENGRAVING(64, 34),
    PLASMA_COLUMN(256, 82),
    VORTEX(256, 82),
    SOLAR_STORM(256, 260),
    BLACK_HOLE(128, 42),
    FUSION(96, 48),
    PIGMENTS(64, 32),
    MINING_AREA(256, 256),
    LINK_RANGE(128, 33),
    WIND_MILL(64, 3),
    GRIND_BALLS(64, 3);

    public static final Codec<EffectKind> CODEC = StringRepresentable.fromEnum(EffectKind::values);

    /** How far away the controller can be, and how far the effect reaches from it, in blocks. */
    final int viewDistance, reach;

    EffectKind(int viewDistance, int reach) {
        this.viewDistance = viewDistance;
        this.reach = reach;
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
