// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/effect/GTOMysteriousBoostEffect.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core.
package dev.gtoceum.core.common.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

public class GTOMysteriousBoostEffect extends MobEffect {

    public GTOMysteriousBoostEffect(MobEffectCategory category, int color) {
        super(category, color);
    }
}
