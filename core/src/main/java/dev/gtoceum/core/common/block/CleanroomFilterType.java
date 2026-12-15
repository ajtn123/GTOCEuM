// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/block/CleanroomFilterType.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core. GregTech Modern 8's filters give a cleanroom type, not a tier: the law
//   filter gives the law cleanroom.
package dev.gtoceum.core.common.block;

import dev.gtoceum.core.common.data.GTOCleanroomTypes;

import com.gregtechceu.gtceu.api.block.IFilterType;
import com.gregtechceu.gtceu.api.machine.multiblock.CleanroomType;

import org.jetbrains.annotations.NotNull;

/** GTOCore's cleanroom filter casings. */
public final class CleanroomFilterType implements IFilterType {

    public static final CleanroomFilterType FILTER_CASING_LAW = new CleanroomFilterType("law_filter_casing",
            GTOCleanroomTypes.LAW_CLEANROOM);

    private final String name;
    private final CleanroomType cleanroomType;

    private CleanroomFilterType(String name, CleanroomType cleanroomType) {
        this.name = name;
        this.cleanroomType = cleanroomType;
    }

    @NotNull
    @Override
    public String getSerializedName() {
        return name;
    }

    @NotNull
    @Override
    public CleanroomType getCleanroomType() {
        return cleanroomType;
    }

    @Override
    public String toString() {
        return name;
    }
}
