// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.registry.model;

import com.gregtechceu.gtceu.api.machine.property.GTMachineModelProperties;
import com.gregtechceu.gtceu.api.registry.registrate.builder.MachineBuilder;

import net.minecraft.resources.Identifier;

/**
 * A maintenance hatch: a tiered hull with the hatch's overlay model. GregTech Modern 8's hull shows the machine's tier,
 * so this sets the machine's tier to the hull tier GTOCore's renderer drew.
 */
public record MaintenanceHatchPartRenderer(int tier, Identifier overlay) implements MachineModel {

    @Override
    public void apply(MachineBuilder<?, ?, ?> builder) {
        builder.tier(tier);
        builder.modelProperty(GTMachineModelProperties.IS_FORMED, false);
        builder.model(MachineModel.overlayTieredHull(overlay));
    }
}
