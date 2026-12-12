// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.registry.model;

import com.gregtechceu.gtceu.api.registry.registrate.builder.MachineBuilder;

import net.minecraft.resources.Identifier;

/** GregTech's generator model with the workable overlays in {@code overlays}. */
public record SimpleGeneratorMachineRenderer(int tier, Identifier overlays) implements MachineModel {

    @Override
    public void apply(MachineBuilder<?, ?, ?> builder) {
        builder.simpleGeneratorModel(overlays);
    }
}
