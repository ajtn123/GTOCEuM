// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.api.machine.MetaMachine;
import dev.gtoceum.core.common.data.GTOMachines;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;
import dev.gtoceum.core.api.machine.multiblock.EncapsulatorExecutionModuleMachine;
import dev.gtoceum.core.api.machine.multiblock.MachineAccessPort;
import dev.gtoceum.core.api.machine.multiblock.PackagedLine;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import dev.gtoceum.core.common.data.machines.MultiBlockH;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.stacks.AEItemKey;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.recipe.ingredient.SizedIngredientExtensions;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import java.util.List;

@EventBusSubscriber(modid = GtoceumCore.ID)
public final class EncapsulationTest {
    @SubscribeEvent public static void register(RegisterEvent event) {
        event.register(Registries.TEST_FUNCTION, tests ->
                tests.register(GtoceumCore.id("gto_encapsulation"), EncapsulationTest::check));
    }

    private static void check(GameTestHelper helper) {
        var module = (EncapsulatorExecutionModuleMachine) MachinePortTest.form(helper,
                MultiBlockH.ENCAPSULATOR_EXECUTION_MODULE.get(), new BlockPos(12, 8, 12));
        helper.assertTrue(module.isFormed() && module.nextStep() == null, "Unlinked module stays idle");
        var pos = new BlockPos(2, 2, 2);
        helper.setBlock(pos, GTOMachines.MACHINE_ACCESS_TERMINAL.get().getBlock());
        var port = (MachineAccessPort) MetaMachine.getMachine(helper.getLevel(), helper.absolutePos(pos));
        helper.assertTrue(!port.configure(GTItems.TOOL_DATA_STICK.asStack()), "Reject a blank address");
        var type = GTORecipeTypes.ENCAPSULATED_JOB;
        var first = type.recipeBuilder("make").inputItems(Items.IRON_INGOT, 2)
                .outputItems(Items.IRON_NUGGET, 18).outputFluids(GTMaterials.Water.getFluid(100))
                .duration(30).EUt(30).build();
        var second = type.recipeBuilder("use").inputItems(Items.IRON_NUGGET, 18)
                .inputFluids(GTMaterials.Water, 100).outputItems(Items.IRON_DOOR).duration(10).EUt(120).build();
        helper.assertTrue(PackagedLine.build(List.of(first, second), 32) == null, "Peak voltage required");
        var line = PackagedLine.build(List.of(first, second), 128);
        helper.assertTrue(line != null, "Build two-step line");
        var job = line.job(false);
        var items = ItemRecipeCapability.CAP;
        helper.assertTrue(job.duration == 40 && job.getInputEUt().getTotalEU() == 53 &&
                job.inputs.size() == 1 && job.outputs.size() == 1 && job.getInputContents(items).size() == 1 &&
                job.getOutputContents(items).size() == 1, "Net intermediates and round energy up");
        var encoding = line.job(true);
        var result = SizedIngredientExtensions.getItems((SizedIngredient) encoding.getOutputContents(items)
                .getFirst().content())[0];
        var decoded = PatternDetailsHelper.decodePattern(result, helper.getLevel());
        helper.assertTrue(decoded != null && decoded.getInputs().length == 1 &&
                decoded.getPrimaryOutput().what().equals(AEItemKey.of(Items.IRON_DOOR)), "AE pattern preserves net output");
        var reverse = PackagedLine.build(List.of(second, first), 128).job(false);
        helper.assertTrue(reverse.getInputContents(items).size() == 2 && reverse.getOutputContents(items).size() == 2,
                "A future output cannot pay an earlier cost");
        var tools = type.recipeBuilder("tools").inputItems(Items.IRON_INGOT)
                .notConsumable(Items.STICK).notConsumable(Items.STICK)
                .outputItems(Items.IRON_NUGGET).duration(1).EUt(30).build();
        var sequence = PackagedLine.build(List.of(tools, tools), 32);
        helper.assertTrue(sequence != null && sequence.job(false).getInputContents(items).stream()
                .anyMatch(content -> content.chance() == 0 && ((SizedIngredient) content.content()).count() == 2),
                "Reserve both catalysts and reuse them across steps");
        helper.succeed();
    }
}
