// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.registry.model;

import com.gregtechceu.gtceu.api.machine.property.GTMachineModelProperties;
import com.gregtechceu.gtceu.api.registry.registrate.builder.MachineBuilder;

import net.minecraft.resources.Identifier;

/** A tiered hull with an overlay model. The machine's own tier colours the hull. */
public record OverlayTieredMachineRenderer(int tier, Identifier overlay) implements MachineModel {

    @Override
    public void apply(MachineBuilder<?, ?, ?> builder) {
        builder.modelProperty(GTMachineModelProperties.IS_FORMED, false);
        builder.model(MachineModel.overlayTieredHull(overlay));
    }
}
