// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.registry.model;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.registry.registrate.builder.MachineBuilder;
import com.gregtechceu.gtceu.common.data.models.GTMachineModels;

import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;

import java.util.Map;
import java.util.function.Function;

/**
 * A machine model, given where GTOCore's GregTech fork took a machine renderer. GregTech Modern 8 makes machine models in
 * data runs, so the stand-ins for the fork's renderers ({@code OverlayTieredMachineRenderer} and the others in this
 * package) set the matching GregTech Modern 8 model on the machine's builder.
 */
public interface MachineModel {

    /** GregTech's plain machine hull, for machines whose overlay model is not available. */
    Identifier HULL = GTCEu.id("block/machine/part/hull");

    /** GregTech 1.20 part models that GregTech Modern 8 renamed. */
    Map<String, String> RENAMED = Map.ofEntries(
            Map.entry("energy_hatch.input", "energy_input_hatch"),
            Map.entry("energy_hatch.output", "energy_output_hatch"),
            Map.entry("energy_hatch.input_4a", "energy_input_hatch_4a"),
            Map.entry("energy_hatch.output_4a", "energy_output_hatch_4a"),
            Map.entry("energy_hatch.input_16a", "energy_input_hatch_16a"),
            Map.entry("energy_hatch.output_16a", "energy_output_hatch_16a"),
            Map.entry("energy_hatch.input_64a", "energy_input_hatch_64a"),
            Map.entry("energy_hatch.output_64a", "energy_output_hatch_64a"),
            Map.entry("dual_hatch.import", "dual_input_hatch"),
            Map.entry("dual_hatch.export", "dual_output_hatch"),
            Map.entry("laser_hatch.target", "laser_target_hatch"),
            Map.entry("laser_hatch.source", "laser_source_hatch"),
            Map.entry("maintenance.full_auto", "auto_maintenance_hatch"),
            Map.entry("maintenance.cleaning", "cleaning_maintenance_hatch"));

    void apply(MachineBuilder<?, ?, ?> builder);

    /** GregTech Modern 8's name for a GregTech 1.20 part model. */
    static Identifier renamed(Identifier model) {
        if (!model.getNamespace().equals(GTCEu.MOD_ID)) return model;
        String prefix = "block/machine/part/";
        if (!model.getPath().startsWith(prefix)) return model;
        String name = RENAMED.get(model.getPath().substring(prefix.length()));
        return name == null ? model : GTCEu.id(prefix + name);
    }

    /**
     * The model {@code factory} makes from {@code model}, or from {@code fallback} when the data run has no such model,
     * as for GTOCore's own models, which are not shipped yet.
     */
    static MachineBuilder.ModelInitializer orFallback(Identifier model, Identifier fallback,
                                                      Function<Identifier, MachineBuilder.ModelInitializer> factory) {
        Identifier wanted = renamed(model);
        return (context, provider, builder) -> {
            boolean exists = provider.getExistingFileHelper().exists(wanted, PackType.CLIENT_RESOURCES, ".json",
                    "models");
            factory.apply(exists ? wanted : fallback).configureModel(context, provider, builder);
        };
    }

    /** A tiered hull with {@code overlay}, or the plain hull. */
    static MachineBuilder.ModelInitializer overlayTieredHull(Identifier overlay) {
        return orFallback(overlay, HULL, GTMachineModels::createOverlayTieredHullMachineModel);
    }
}
