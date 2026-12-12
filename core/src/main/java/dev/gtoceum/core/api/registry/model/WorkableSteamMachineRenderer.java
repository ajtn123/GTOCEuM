// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.registry.model;

import com.gregtechceu.gtceu.api.registry.registrate.builder.MachineBuilder;

import net.minecraft.resources.Identifier;

/** A steam hull with the workable overlays in {@code overlays}. */
public record WorkableSteamMachineRenderer(boolean highPressure, Identifier overlays) implements MachineModel {

    @Override
    public void apply(MachineBuilder<?, ?, ?> builder) {
        builder.workableSteamHullModel(highPressure, overlays);
    }
}
