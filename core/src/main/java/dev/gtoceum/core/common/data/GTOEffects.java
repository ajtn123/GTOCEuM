// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/data/GTOEffects.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core. Uses NeoForge's DeferredRegister, under gtoceum_core.
package dev.gtoceum.core.common.data;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.common.effect.GTOMysteriousBoostEffect;

public final class GTOEffects {

    private GTOEffects() {}

    private static final DeferredRegister<MobEffect> MOB_EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, GtoceumCore.ID);

    public static final DeferredHolder<MobEffect, GTOMysteriousBoostEffect> MYSTERIOUS_BOOST = MOB_EFFECTS.register("mysterious_boost",
            () -> new GTOMysteriousBoostEffect(MobEffectCategory.BENEFICIAL, 0xFF00FF));
    public static final DeferredHolder<MobEffect, GTOMysteriousBoostEffect> LARGE_MYSTERIOUS_BOOST = MOB_EFFECTS.register("large_mysterious_boost",
            () -> new GTOMysteriousBoostEffect(MobEffectCategory.BENEFICIAL, 0xFF7F00));

    public static void init(IEventBus modBus) {
        MOB_EFFECTS.register(modBus);
    }
}
