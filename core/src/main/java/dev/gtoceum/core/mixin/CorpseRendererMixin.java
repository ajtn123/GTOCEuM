// Adapted from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/mixin/corpse/CorpseRendererMixin.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Track both caches weakly and clear their level-bound preview entities on client level unload.
package dev.gtoceum.core.mixin;

import de.maxhenkel.corpse.corelib.CachedMap;
import de.maxhenkel.corpse.entities.CorpseRenderer;
import dev.gtoceum.core.integration.corpse.CorpsePreviews;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CorpseRenderer.class)
abstract class CorpseRendererMixin {
    @Shadow @Final private CachedMap<?, ?> players;
    @Shadow @Final private CachedMap<?, ?> skeletons;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void gtoceum$registerLevelCaches(CallbackInfo ci) {
        CorpsePreviews.track(players, skeletons);
    }
}
