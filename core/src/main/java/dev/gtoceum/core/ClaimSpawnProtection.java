// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import xaero.pac.common.server.api.OpenPACServerAPI;

final class ClaimSpawnProtection {
    private ClaimSpawnProtection() {}

    static void register() {
        NeoForge.EVENT_BUS.addListener(ClaimSpawnProtection::onSpawn);
    }

    // Patrols and phantoms can skip normal spawn placement checks.
    private static void onSpawn(FinalizeSpawnEvent event) {
        if (event.getSpawnType() != EntitySpawnReason.NATURAL && event.getSpawnType() != EntitySpawnReason.PATROL) return;
        if (event.getEntity().getType().getCategory() != MobCategory.MONSTER) return;
        if (!(event.getLevel() instanceof ServerLevel level)) return;

        var claims = OpenPACServerAPI.get(level.getServer()).getServerClaimsManager();
        if (claims.get(level.dimension().identifier(), event.getEntity().blockPosition()) != null) {
            event.setSpawnCancelled(true);
            event.setCanceled(true);
        }
    }
}
