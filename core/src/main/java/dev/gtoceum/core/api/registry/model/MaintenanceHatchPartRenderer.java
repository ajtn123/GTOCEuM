// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.registry.model;

import com.gregtechceu.gtceu.api.machine.property.GTMachineModelProperties;
import com.gregtechceu.gtceu.api.registry.registrate.builder.MachineBuilder;

import net.minecraft.resources.Identifier;

/** A maintenance hatch: a tiered hull with the hatch's overlay model. */
public record MaintenanceHatchPartRenderer(int tier, Identifier overlay) implements MachineModel {

    @Override
    public void apply(MachineBuilder<?, ?, ?> builder) {
        builder.modelProperty(GTMachineModelProperties.IS_FORMED, false);
        builder.model(MachineModel.overlayTieredHull(overlay));
    }
}
