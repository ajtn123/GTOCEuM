// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import appeng.api.AECapabilities;
import appeng.api.parts.RegisterPartCapabilitiesEvent;
import appeng.helpers.patternprovider.PatternProviderLogicHost;
import appeng.items.parts.PartItem;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

/** Return products through the provider's buffer so AE2 controls insertion and crafting lock release. */
final class ExtendedProviders {
    static void blocks(RegisterCapabilitiesEvent event) {
        var block = BuiltInRegistries.BLOCK.getOptional(Identifier.parse("extendedae:ex_pattern_provider"));
        block.ifPresent(provider -> event.registerBlock(AECapabilities.ME_STORAGE,
                (level, pos, state, entity, side) -> entity instanceof PatternProviderLogicHost host
                        ? host.getLogic().getReturnInv() : null, provider));
    }

    static void parts(RegisterPartCapabilitiesEvent event) {
        var item = BuiltInRegistries.ITEM.getOptional(Identifier.parse("extendedae:ex_pattern_provider_part"));
        if (item.orElse(null) instanceof PartItem<?> provider) {
            event.register(AECapabilities.ME_STORAGE, (part, side) -> part instanceof PatternProviderLogicHost host
                    ? host.getLogic().getReturnInv() : null, provider.getPartClass());
        }
    }
}
