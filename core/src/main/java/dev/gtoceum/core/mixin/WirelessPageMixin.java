// SPDX-License-Identifier: MIT
package dev.gtoceum.core.mixin;

import appeng.api.networking.WirelessTerminalAccessEvent;
import appeng.api.networking.security.IActionHost;
import appeng.api.storage.ILinkStatus;
import appeng.api.storage.MEStorage;
import appeng.api.storage.SupplierStorage;
import appeng.helpers.WirelessTerminalMenuHost;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.gtoceum.core.GtoceumCore;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** AE2WTLib resolves quantum connections independently of the access point checked by AE2. */
@Pseudo
@Mixin(targets = "de.mari_023.ae2wtlib.api.terminal.WTMenuHost", remap = false)
abstract class WirelessPageMixin {
    @Shadow private IActionHost quantumBridge;
    @Unique private MEStorage gtoceum$checkedStorage;

    @ModifyReturnValue(method = "isQuantumLinked", at = @At("RETURN"))
    private ILinkStatus gtoceum$quantumAccess(ILinkStatus result) {
        if (!result.connected() || !GtoceumCore.hasAE2Fork()) return result;
        var host = (WirelessTerminalMenuHost<?>) (Object) this;
        if (!(host.getPlayer() instanceof ServerPlayer player)) return result;
        var node = quantumBridge == null ? null : quantumBridge.getActionableNode();
        if (node == null) return ILinkStatus.ofDisconnected();
        var event = NeoForge.EVENT_BUS.post(new WirelessTerminalAccessEvent(player, node.getGrid()));
        return event.getDenialReason() == null ? result : ILinkStatus.ofDisconnected(event.getDenialReason());
    }

    @ModifyReturnValue(method = "getInventory", at = @At("RETURN"))
    private MEStorage gtoceum$checkCachedConnection(MEStorage original) {
        var host = (WirelessTerminalMenuHost<?>) (Object) this;
        if (host.isClientSide() || !GtoceumCore.hasAE2Fork()) return original;
        // A menu can retain the same inventory reference after the owner revokes access.
        if (gtoceum$checkedStorage == null) {
            gtoceum$checkedStorage = new SupplierStorage(() -> {
                var node = host.getActionableNode();
                if (node == null || !host.isValid() || !host.getLinkStatus().connected()
                        || !(host.getPlayer() instanceof ServerPlayer player)) return null;
                var grid = node.getGrid();
                var event = NeoForge.EVENT_BUS.post(new WirelessTerminalAccessEvent(player, grid));
                return event.getDenialReason() == null ? grid.getStorageService().getInventory() : null;
            });
        }
        return gtoceum$checkedStorage;
    }
}
