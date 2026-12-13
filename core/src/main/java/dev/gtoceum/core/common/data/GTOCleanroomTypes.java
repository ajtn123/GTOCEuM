// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.data;

import com.gregtechceu.gtceu.api.machine.multiblock.CleanroomType;

/**
 * GTOCore's third cleanroom level, the law (absolute clean) cleanroom, above GregTech's cleanroom and sterile
 * cleanroom. GregTech Modern 8 counts a cleanroom as every lower level too, as GTOCore did.
 */
public final class GTOCleanroomTypes {

    public static final CleanroomType LAW_CLEANROOM = new CleanroomType("law_cleanroom", 2,
            "gtoceum_core.recipe.cleanroom_law.display_name");

    private GTOCleanroomTypes() {}

    /** Registers the types by name before recipes that name them load. */
    public static void init() {}
}
