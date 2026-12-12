// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.registry.model;

import com.gregtechceu.gtceu.api.machine.property.GTMachineModelProperties;
import com.gregtechceu.gtceu.api.registry.registrate.builder.MachineBuilder;

import net.minecraft.resources.Identifier;

/** A tiered hull with an overlay model. The active overlay is not used. */
public record OverlayTieredActiveMachineRenderer(int tier, Identifier overlay, Identifier activeOverlay)
        implements MachineModel {

    @Override
    public void apply(MachineBuilder<?, ?, ?> builder) {
        builder.modelProperty(GTMachineModelProperties.IS_FORMED, false);
        builder.model(MachineModel.overlayTieredHull(overlay));
    }
}
