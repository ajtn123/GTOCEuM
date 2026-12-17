// Adapted from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/mixin/corpse/MessageOpenHistoryMixin.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use the current registry-aware network format and preserve the original server records.
package dev.gtoceum.core.mixin;

import de.maxhenkel.corpse.corelib.death.Death;
import de.maxhenkel.corpse.net.MessageOpenHistory;
import dev.gtoceum.core.integration.corpse.DeathHistory;
import net.minecraft.network.RegistryFriendlyByteBuf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(MessageOpenHistory.class)
abstract class DeathHistoryMixin {
    @Shadow private List<Death> deaths;

    @Inject(method = "toBytes", at = @At("HEAD"), cancellable = true)
    private void gtoceum$limitHistory(RegistryFriendlyByteBuf buffer, CallbackInfo ci) {
        DeathHistory.write(buffer, deaths);
        ci.cancel();
    }
}
