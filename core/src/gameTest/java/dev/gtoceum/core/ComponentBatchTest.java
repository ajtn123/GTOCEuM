// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import dev.gtoceum.core.common.data.GTORecipeDataKeys;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;

import java.util.List;

final class ComponentBatchTest {
    private ComponentBatchTest() {}

    static GTRecipe batch(GameTestHelper helper, String name) {
        var id = GtoceumCore.id("component_assembly/" + name);
        return (GTRecipe) helper.getLevel().getServer().getRecipeManager()
                .byKey(ResourceKey.create(Registries.RECIPE, id)).orElseThrow(
                        () -> new IllegalStateException("Missing component batch " + id)).value();
    }

    static void check(GameTestHelper helper) {
        for (String part : List.of("electric_motor", "electric_piston", "electric_pump", "conveyor_module",
                "robot_arm", "emitter", "sensor", "field_generator", "integrated_control_core")) {
            if (!part.equals("integrated_control_core")) {
                for (int tier = GTValues.LV; tier <= GTValues.IV; tier++) {
                    String name = GTValues.VNL[tier];
                    var job = batch(helper, part + "_" + name);
                    var output = RecipeHelper.getOutputItems(job).getFirst();
                    helper.assertTrue(job.data.getIntOr(GTORecipeDataKeys.COMPONENT_ASSEMBLY_CASING_TIER, 0) == tier &&
                            job.duration == 400 && job.getInputEUt().voltage() == GTValues.VA[tier] &&
                            output.getCount() == 16 && BuiltInRegistries.ITEM
                            .getKey(output.getItem()).getPath().equals(name + "_" + part),
                            "Wrong batch for " + name + " " + part + ", got " + output);
                }
            }
            var max = batch(helper, "max_" + part);
            var output = RecipeHelper.getOutputItems(max).getFirst();
            helper.assertTrue(max.data.getIntOr(GTORecipeDataKeys.COMPONENT_ASSEMBLY_CASING_TIER, 0) == GTValues.MAX &&
                    max.duration == 12000 && max.getInputEUt().voltage() == 2013265920L &&
                    output.getCount() == 64 && output.is(BuiltInRegistries.ITEM
                            .getValue(GtoceumCore.id("max_" + part))), "Wrong MAX batch for " + part);
        }
    }
}
