// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/api/research/ResearchTag.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: use a name-coded enum for the fixed domains and their byte costs.
package dev.gtoceum.core.api.research;

import com.gregtechceu.gtceu.utils.FormattingUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

public enum ResearchTag implements StringRepresentable {
    MATERIAL(16), DATA_STORAGE(64), COMPUTATION(128), THERMODYNAMICS(128), ENERGY(128), ASSEMBLY(128),
    ALFHEIMY(256), CATALYSIS(256), INTERSTELLAR_ENGINEERING(512), MECHANICS(1024), PARTICLE(4096),
    BIOLOGY(4096), OPTICS(2L << 15), QUANTUM(2L << 20), EXOTIC(2L << 25), SUPRACAUSAL(2L << 30);

    public final long bytes;

    ResearchTag(long bytes) {
        this.bytes = bytes;
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Such as "Energy: 1,024" */
    public MutableComponent describe(long points) {
        return describe(FormattingUtil.formatNumbers(points));
    }

    /** Such as "Energy: 512 / 1,024" */
    public MutableComponent describe(long points, long required) {
        return describe(FormattingUtil.formatNumbers(points) + " / " + FormattingUtil.formatNumbers(required));
    }

    private MutableComponent describe(String points) {
        return FormattingUtil.labeled("gtoceum_core.research.tag." + getSerializedName(), Component.literal(points));
    }
}
