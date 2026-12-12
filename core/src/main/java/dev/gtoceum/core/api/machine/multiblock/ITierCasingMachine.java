// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.machine.multiblock;

import it.unimi.dsi.fastutil.objects.Object2IntMap;

/**
 * GTOLib's multiblock whose tiered blocks, such as its glass, set tiers that its recipes and bonuses read. A stand-in
 * written from GTOCore's usage; {@link TierCasings} reads the tiers.
 */
public interface ITierCasingMachine {

    TierCasings getTierCasings();

    /** Each tier key's tier in the formed structure. */
    default Object2IntMap<String> getCasingTiers() {
        return getTierCasings().getTiers();
    }

    /** The tier of the key's blocks in the formed structure, or 0 without any. */
    default int getCasingTier(String key) {
        return getTierCasings().getTier(key);
    }
}
