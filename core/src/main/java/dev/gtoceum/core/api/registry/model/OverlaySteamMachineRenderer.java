// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.registry.model;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.machine.property.GTMachineModelProperties;
import com.gregtechceu.gtceu.api.registry.registrate.builder.MachineBuilder;
import com.gregtechceu.gtceu.common.data.models.GTMachineModels;

import net.minecraft.resources.Identifier;

/** A steam hull with an overlay model, or with GregTech's steam hatch overlay. */
public record OverlaySteamMachineRenderer(Identifier overlay) implements MachineModel {

    private static final Identifier STEAM_HATCH = GTCEu.id("block/machine/part/steam_hatch");

    @Override
    public void apply(MachineBuilder<?, ?, ?> builder) {
        builder.modelProperty(GTMachineModelProperties.IS_FORMED, false);
        builder.model(MachineModel.orFallback(overlay, STEAM_HATCH,
                GTMachineModels::createOverlaySteamHullMachineModel));
    }
}
