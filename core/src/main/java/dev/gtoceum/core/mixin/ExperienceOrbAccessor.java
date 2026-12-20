// SPDX-License-Identifier: MIT
package dev.gtoceum.core.mixin;

import net.minecraft.world.entity.ExperienceOrb;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ExperienceOrb.class)
public interface ExperienceOrbAccessor {
    @Accessor("count") int gtoceum$count();
    @Accessor("count") void gtoceum$count(int count);
}
