// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.client.model.GTBlockStateModel;
import com.gregtechceu.gtceu.client.model.machine.MachineModel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.MissingItemModel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

import java.util.List;

/** Registry and baked resource checks shared by GT8 alone, standalone Chemistry and the full client. */
final class ControllerModels {
    private ControllerModels() {}

    static void check(Minecraft mc, boolean standaloneChemistry, boolean ae2) {
        check(mc, GTCEu.id("large_chemical_reactor"), true);
        for (var name : List.of("process_plant", "heated_reactor", "electrochemical_cell"))
            check(mc, Identifier.fromNamespaceAndPath("gregtech_chemistry", name), standaloneChemistry);
        for (var name : List.of("input_bus", "input_hatch", "output_bus", "output_hatch", "pattern_buffer",
                "pattern_buffer_proxy", "stocking_input_bus", "stocking_input_hatch"))
            check(mc, GTCEu.id("me_" + name), ae2);
    }

    private static void check(Minecraft mc, Identifier id, boolean expected) {
        var definition = GTRegistries.MACHINES.getValue(id);
        if ((definition != null) != expected || BuiltInRegistries.BLOCK.containsKey(id) != expected ||
                BuiltInRegistries.ITEM.containsKey(id) != expected)
            throw new IllegalStateException("Unexpected registration for " + id);
        for (var directory : List.of("blockstates/", "items/", "models/block/machine/", "models/item/")) {
            var asset = id.withPrefix(directory).withSuffix(".json");
            if (mc.getResourceManager().getResource(asset).isPresent() != expected)
                throw new IllegalStateException("Controller registration disagrees with " + asset);
        }
        if (!expected) return;
        var models = mc.getModelManager();
        var baked = models.getBlockStateModelSet().get(BuiltInRegistries.BLOCK.getValue(id).defaultBlockState());
        if (!(GTBlockStateModel.unwrap(baked) instanceof MachineModel machine) || machine.getDefinition() != definition)
            throw new IllegalStateException("Wrong baked machine model for " + id);
        if (models.getItemModel(id) instanceof MissingItemModel)
            throw new IllegalStateException("Missing item model for " + id);
    }
}
