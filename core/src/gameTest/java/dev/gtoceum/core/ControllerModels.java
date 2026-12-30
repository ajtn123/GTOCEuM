// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.fluids.GTFluid;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.client.fluid.PotionFluidTint;
import com.gregtechceu.gtceu.client.model.GTBlockStateModel;
import com.gregtechceu.gtceu.client.model.machine.MachineModel;
import com.gregtechceu.gtceu.common.fluid.potion.PotionFluid;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.MissingItemModel;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Registry and baked resource checks shared by GT8 alone, standalone Chemistry and the full client. */
final class ControllerModels {
    private ControllerModels() {}

    record Appearance(Identifier still, Identifier flowing, int tint) {}

    /** Check the actual tab contents, including the search tab populated from the other tabs. */
    static void checkEquipmentTab(boolean standalone) {
        var tab = BuiltInRegistries.CREATIVE_MODE_TAB.getValue(Identifier.fromNamespaceAndPath("gregtech_chemistry", "equipment"));
        if (tab == null) throw new AssertionError("Missing Chemistry equipment tab");
        var machines = GTRegistries.MACHINES.keySet().stream()
                .filter(id -> id.getNamespace().equals("gregtech_chemistry")).map(Identifier::getPath).toList();
        if (!machines.contains("catalyst_hatch")) throw new AssertionError("Missing Chemistry hatch registration");
        for (var page : List.of(tab, CreativeModeTabs.searchTab())) {
            var entries = new HashMap<String, Integer>();
            for (ItemStack stack : page.getDisplayItems()) {
                var id = BuiltInRegistries.ITEM.getKey(stack.getItem());
                if (id.getNamespace().equals("gregtech_chemistry")) entries.merge(id.getPath(), 1, Integer::sum);
            }
            for (var name : List.of("calcium_oxide_ceramic_anti_metal_corrosion_mechanical_block",
                    "chemical_grade_glass", "catalyst_base")) {
                if (entries.getOrDefault(name, 0) != 1)
                    throw new AssertionError("Expected one " + name + " in " + page.getDisplayName());
            }
            for (var machine : machines) {
                if (entries.getOrDefault(machine, 0) != 1)
                    throw new AssertionError("Expected one " + machine + " in " + page.getDisplayName());
            }
            for (var name : List.of("process_plant", "heated_reactor", "electrochemical_cell")) {
                if (entries.getOrDefault(name, 0) != (standalone ? 1 : 0))
                    throw new AssertionError("Unexpected " + name + " in " + page.getDisplayName());
            }
        }
        GTCEu.LOGGER.info("Chemistry equipment and creative search passed, standalone={}, machines={}",
                standalone, machines.size());
    }

    /** Resolve each source and each flowing variant from the current atlas. Never keep an old sprite alive. */
    static Map<Identifier, Appearance> fluids(Minecraft mc) {
        var result = new HashMap<Identifier, Appearance>();
        var models = mc.getModelManager().getFluidStateModelSet();
        var missing = MissingTextureAtlasSprite.getLocation();
        for (var fluid : BuiltInRegistries.FLUID) {
            if (!(fluid instanceof GTFluid)) continue;
            var id = BuiltInRegistries.FLUID.getKey(fluid);
            var state = fluid.defaultFluidState();
            var model = models.get(state);
            if (model == null || model.fluidTintSource() == null ||
                    (fluid instanceof PotionFluid && model.fluidTintSource() != PotionFluidTint.INSTANCE))
                throw new IllegalStateException("Missing fluid model or tint for " + id);
            var still = model.stillMaterial().sprite().contents().name();
            var flowing = model.flowingMaterial().sprite().contents().name();
            if (missing.equals(still) || missing.equals(flowing))
                throw new IllegalStateException("Missing fluid texture for " + id);
            result.put(id, new Appearance(still, flowing, model.fluidTintSource().color(state)));
        }
        if (!result.containsKey(GTCEu.id("potion")) || !result.containsKey(GTCEu.id("flowing_potion")))
            throw new IllegalStateException("Missing potion variants");
        return result;
    }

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
