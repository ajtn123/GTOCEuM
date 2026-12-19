// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.recipe.ingredient.SizedIngredientExtensions;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.machine.multiblock.part.FluidHatchPartMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.ItemBusPartMachine;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import dev.gtoceum.core.common.data.machines.MultiBlockC;
import dev.gtoceum.core.common.machine.multiblock.electric.nano.NanitesIntegratedMachine;
import dev.gtoceum.core.common.machine.multiblock.electric.nano.NanitesModuleMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;

import java.util.UUID;

final class NaniteModuleTest {
    static void check(GameTestHelper helper) {
        var jobs = helper.getLevel().recipeAccess().recipeMap().byType(
                GTORecipeTypes.NANITES_INTEGRATED_PROCESSING_CENTER_RECIPES.get());
        var tabs = new java.util.HashSet<Integer>();
        for (var holder : jobs) {
            var job = holder.value();
            int id = job.data.getIntOr(dev.gtoceum.core.common.data.GTORecipeDataKeys.MODULE, 0);
            helper.assertTrue(id >= 1 && id <= 4 &&
                    job.recipeCategory == dev.gtoceum.core.common.recipe.NaniteCategories.forModule(id),
                    "Mismatched JEI module for " + job.id);
            tabs.add(id);
        }
        // The Magica Module's only job takes Botania and Ars Nouveau items.
        int modules = dev.gtoceum.core.api.recipe.CoreRecipes.hasMods("botania", "ars_nouveau") ? 4 : 3;
        helper.assertValueEqual(tabs.size(), modules, "Nanite modules with visible jobs");
        var origin = new BlockPos(21, 4, 6);
        var parent = (NanitesIntegratedMachine) MachinePortTest.form(helper,
                MultiBlockC.NANITES_INTEGRATED_PROCESSING_CENTER.get(), origin);
        helper.assertTrue(parent.isFormed(), "Form an empty nanite center");
        parent.invalidateStructure();
        var module = (NanitesModuleMachine) MachinePortTest.form(helper, MultiBlockC.POLYMER_TWISTING_MODULE.get(),
                origin.south(45).east(8));
        parent.checkAndFormStructure();
        var owner = UUID.randomUUID();
        parent.setOwnerUUID(owner);
        module.setOwnerUUID(owner);
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(parent.isFormed() && module.isFormed(), "The polymer module fits its mounting port");
            var recipe = helper.getLevel().recipeAccess().recipeMap().byType(
                    GTORecipeTypes.NANITES_INTEGRATED_PROCESSING_CENTER_RECIPES.get()).stream().map(h -> h.value())
                    .filter(r -> r.id.getPath().endsWith("/silicone_rubber")).findFirst().orElseThrow();
            var inventory = module.getParts().stream().filter(ItemBusPartMachine.class::isInstance)
                    .map(p -> ((ItemBusPartMachine) p).getInventory()).filter(h -> h.getHandlerIO() == IO.IN)
                    .findFirst().orElseThrow().storage;
            var tanks = module.getParts().stream().filter(FluidHatchPartMachine.class::isInstance)
                    .map(p -> ((FluidHatchPartMachine) p).tank).toList();
            var input = tanks.stream().filter(t -> t.getHandlerIO() == IO.IN).findFirst().orElseThrow();
            var output = tanks.stream().filter(t -> t.getHandlerIO() == IO.OUT).findFirst().orElseThrow();
            int i = 0;
            for (var c : recipe.getInputContents(ItemRecipeCapability.CAP)) inventory.setStackInSlot(i++,
                    SizedIngredientExtensions.getItems(ItemRecipeCapability.CAP.of(c.content()))[0]);
            i = 0;
            for (var c : recipe.getInputContents(FluidRecipeCapability.CAP)) input.setFluidInTank(i++,
                    SizedIngredientExtensions.getFluids(FluidRecipeCapability.CAP.of(c.content()))[0]);
            var power = module.getEnergyContainer();
            power.changeEnergy(power.getEnergyCapacity());
            var logic = module.getRecipeLogic();
            parent.setOwnerUUID(UUID.randomUUID());
            logic.findAndHandleRecipe();
            helper.assertFalse(logic.isWorking(), "A foreign parent cannot unlock the recipe");
            parent.setOwnerUUID(owner);
            logic.findAndHandleRecipe();
            helper.assertTrue(logic.isWorking(), "Mounted polymer job " + logic.getBestFailureReason() +
                    " at " + parent.getTemperature() + " K");
            for (int tick = 0; tick < 5; tick++) logic.serverTick();
            int progress = logic.getProgress();
            module.invalidateStructure();
            module.checkAndFormStructure();
            helper.assertTrue(module.isFormed() && logic.isWorking() && progress > 0 && logic.getProgress() == progress,
                    "Reforming preserves a paid single-job batch");
            for (int t = 0; t <= recipe.duration; t++) {
                power.changeEnergy(power.getEnergyCapacity());
                logic.serverTick();
            }
            int rubber = 0;
            for (int j = 0; j < output.getTanks(); j++) {
                var fluid = output.getFluidInTank(j);
                if (fluid.getFluid() == GTMaterials.SiliconeRubber.getFluid()) rubber += fluid.getAmount();
            }
            helper.assertTrue(rubber == 1296, "One nanite batch produced " + rubber + " mB silicone rubber");
            module.invalidateStructure();
            helper.assertTrue(parent.doModifyRecipe(recipe) == null, "An invalid module must revoke access");
            helper.succeed();
        });
    }
}
