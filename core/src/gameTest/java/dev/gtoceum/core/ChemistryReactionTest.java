// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import cc.aoii.chemistry.machine.Retort;
import cc.aoii.chemistry.machine.RetortMachine;
import cc.aoii.chemistry.reaction.InorganicReactions;
import cc.aoii.chemistry.reaction.ReactionCatalog.Equipment;
import cc.aoii.chemistry.reaction.ReactionCatalog.Plan;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.registry.registrate.entry.GTRecipeTypeEntry;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.Locale;

/** Check the final reload output, including the pack replacement pass, then run both directions in one vessel. */
final class ChemistryReactionTest {
    private ChemistryReactionTest() {}

    static void check(GameTestHelper h) {
        for (var plan : InorganicReactions.CATALOG.plans()) {
            checkRoute(h, plan, plan.route().equipment());
            if (plan.route().equipment() == Equipment.REACTOR) checkRoute(h, plan, Equipment.LARGE_REACTOR);
        }
        var low = new BlockPos(2, 2, 2);
        var medium = new BlockPos(5, 2, 2);
        h.setBlock(low, Retort.MACHINES[GTValues.LV].get().getBlock());
        h.setBlock(medium, Retort.MACHINES[GTValues.MV].get().getBlock());
        h.runAfterDelay(2, () -> {
            var lv = (RetortMachine) MetaMachine.getMachine(h.getLevel(), h.absolutePos(low));
            var mv = (RetortMachine) MetaMachine.getMachine(h.getLevel(), h.absolutePos(medium));
            roundTrip(h, lv);
            bicarbonate(h, lv, mv);
            h.succeed();
        });
    }

    private static void checkRoute(GameTestHelper h, Plan plan, Equipment vessel) {
        GTRecipeTypeEntry type = switch (vessel) {
            case REACTOR -> GTRecipeTypes.CHEMICAL_RECIPES;
            case LARGE_REACTOR -> GTRecipeTypes.LARGE_CHEMICAL_RECIPES;
            case MIXER -> GTRecipeTypes.MIXER_RECIPES;
            case CENTRIFUGE -> GTRecipeTypes.CENTRIFUGE_RECIPES;
            case ELECTROLYZER -> GTRecipeTypes.ELECTROLYZER_RECIPES;
            case DISTILLATION -> GTRecipeTypes.DISTILLATION_RECIPES;
            case BLAST_FURNACE -> GTRecipeTypes.BLAST_RECIPES;
            case REACTION_FURNACE -> GTORecipeTypes.REACTION_FURNACE_RECIPES;
            case GAS_COMPRESSOR -> GTORecipeTypes.GAS_COMPRESSOR_RECIPES;
            case RETORT -> Retort.RECIPES;
        };
        var key = type.get().id.withSuffix("/" + plan.route().path());
        var entry = h.getLevel().recipeAccess().recipeMap().byKey(ResourceKey.create(Registries.RECIPE, key));
        h.assertTrue(entry != null && entry.value() instanceof GTRecipe recipe && recipe.getType() == type.get()
                        && plan.reaction().equals(recipe.data.getStringOr("chemistry_reaction", ""))
                        && plan.route().direction().name().toLowerCase(Locale.ROOT)
                        .equals(recipe.data.getStringOr("chemistry_direction", "")),
                "Missing or replaced Chemistry program " + key);
    }

    private static void roundTrip(GameTestHelper h, RetortMachine machine) {
        var logic = machine.getRecipeLogic();
        machine.setKelvin(500);
        machine.importItems.setStackInSlot(0, ChemicalHelper.get(TagPrefix.dust, GTMaterials.Calcite, 10));
        charge(machine);
        logic.findAndHandleRecipe();
        h.assertTrue(logic.isIdle() && logic.lastFailedMatches == null && logic.getBestFailureReason() != null
                        && machine.importItems.getStackInSlot(0).getCount() == 10,
                "Cold calcite must wait for a control change without consuming dust or polling");

        logic.setRecipeLocked(true);
        machine.setKelvin(1300);
        logic.findAndHandleRecipe();
        h.assertTrue(logic.isWorking() && logic.getLockedRecipe() != null, "Start and lock calcination");
        h.assertTrue(!logic.getLockedRecipe().data.contains("retort_kelvin"), "Keep the shared template clean");
        machine.setKelvin(500);
        machine.setKpa(250);
        pauseAndRestore(h, machine);
        finish(h, machine);
        var oxide = machine.exportItems.getStackInSlot(0).copy();
        var gas = machine.exportFluids.getFluidInTank(0).copy();
        h.assertTrue(oxide.is(ChemicalHelper.get(TagPrefix.dust, GTMaterials.Quicklime).getItem())
                        && oxide.getCount() == 2 && gas.getFluid() == GTMaterials.CarbonDioxide.getFluid(1000).getFluid()
                        && gas.getAmount() == 1000 && machine.importItems.getStackInSlot(0).getCount() == 5,
                "Finish just the paid batch at its original settings");
        machine.exportItems.setStackInSlot(0, ItemStack.EMPTY);
        machine.exportFluids.setFluidInTank(0, FluidStack.EMPTY);
        machine.importItems.setStackInSlot(0, oxide);
        machine.importFluids.setFluidInTank(0, gas);
        logic.findAndHandleRecipe();
        h.assertTrue(logic.isIdle(), "A forward lock must never select carbonation");
        logic.setRecipeLocked(false);
        charge(machine);
        logic.findAndHandleRecipe();
        h.assertTrue(logic.isWorking(), "Carbonate using the captured oxide and CO2");
        finish(h, machine);
        var product = machine.exportItems.getStackInSlot(0);
        h.assertTrue(product.is(ChemicalHelper.get(TagPrefix.dust, GTMaterials.Calcite).getItem())
                        && product.getCount() == 5 && machine.importItems.getStackInSlot(0).isEmpty()
                        && machine.importFluids.getFluidInTank(0).isEmpty()
                        && machine.exportFluids.getFluidInTank(0).isEmpty(),
                "Recover exactly the original five dust and consume all gas");
        machine.exportItems.setStackInSlot(0, ItemStack.EMPTY);
    }

    private static void pauseAndRestore(GameTestHelper h, RetortMachine machine) {
        var logic = machine.getRecipeLogic();
        for (int i = 0; i < 4; i++) logic.serverTick();
        int paidTicks = logic.getProgress();
        machine.energyContainer.setEnergyStored(0);
        logic.serverTick();
        h.assertTrue(paidTicks > 1 && logic.isWaiting() && logic.getProgress() == paidTicks,
                "A power loss must preserve all completed ticks");
        var lookup = h.getLevel().registryAccess();
        var saved = logic.getSyncDataHolder().serializeNBT(lookup);
        logic.resetRecipeLogic();
        logic.getSyncDataHolder().deserializeNBT(lookup, saved);
        h.assertTrue(logic.isWaiting() && logic.getProgress() == paidTicks && logic.getLastRecipe() != null
                        && logic.getLastRecipe().data.getIntOr("retort_kelvin", 0) == 1300
                        && logic.getLastRecipe().data.getIntOr("retort_kpa", 0) == 100
                        && machine.kelvin() == 500 && machine.kpa() == 250,
                "Restore the admitted conditions separately from the next batch");
    }

    private static void bicarbonate(GameTestHelper h, RetortMachine lv, RetortMachine mv) {
        for (var machine : new RetortMachine[] { lv, mv }) {
            machine.setKelvin(400);
            machine.setKpa(200);
            machine.importItems.setStackInSlot(0, ChemicalHelper.get(TagPrefix.dust, GTMaterials.SodiumBicarbonate, 12));
            charge(machine);
            machine.getRecipeLogic().findAndHandleRecipe();
        }
        h.assertTrue(lv.getRecipeLogic().isIdle() && lv.importItems.getStackInSlot(0).getCount() == 12,
                "The slowest setting must preserve the MV gate");
        h.assertTrue(mv.getRecipeLogic().isWorking(), "Start bicarbonate decomposition on MV");
        finish(h, mv);
        var soda = mv.exportItems.getStackInSlot(0);
        var first = mv.exportFluids.getFluidInTank(0);
        var second = mv.exportFluids.getFluidInTank(1);
        var water = GTMaterials.Water.getFluid(1000).getFluid();
        var gas = GTMaterials.CarbonDioxide.getFluid(1000).getFluid();
        h.assertTrue(soda.is(ChemicalHelper.get(TagPrefix.dust, GTMaterials.SodaAsh).getItem()) && soda.getCount() == 6
                        && first.getAmount() == 1000 && second.getAmount() == 1000
                        && ((first.getFluid() == water && second.getFluid() == gas)
                        || (first.getFluid() == gas && second.getFluid() == water)),
                "Collect the soda ash, CO2 and water in separate outputs");
    }

    private static void charge(RetortMachine machine) {
        machine.energyContainer.changeEnergy(machine.energyContainer.getEnergyCapacity());
    }

    private static void finish(GameTestHelper h, RetortMachine machine) {
        var logic = machine.getRecipeLogic();
        for (int tick = 0; tick < 500 && !logic.isIdle(); tick++) {
            charge(machine);
            logic.serverTick();
        }
        h.assertTrue(logic.isIdle(), "Retort must complete once and stop. " + logic.getBestFailureReason());
    }
}
