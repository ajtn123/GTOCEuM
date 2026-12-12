// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.registry.model;

import com.gregtechceu.gtceu.api.registry.registrate.builder.MachineBuilder;
import com.gregtechceu.gtceu.common.data.models.GTMachineModels;

import net.minecraft.resources.Identifier;

/** A machine drawn with one block model, or as GregTech's plain hull when the model is not available. */
public record MachineRenderer(Identifier model) implements MachineModel {

    @Override
    public void apply(MachineBuilder<?, ?, ?> builder) {
        builder.model(MachineModel.orFallback(model, HULL, id -> id.equals(HULL) ?
                GTMachineModels.createOverlayTieredHullMachineModel(id) : GTMachineModels.createBasicMachineModel(id)));
    }
}
