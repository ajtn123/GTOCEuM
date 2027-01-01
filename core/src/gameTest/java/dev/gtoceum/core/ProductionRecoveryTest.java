// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.WorkableTieredMachine;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.fluids.store.FluidStorageKeys;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.machine.multiblock.part.FluidHatchPartMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.ItemBusPartMachine;
import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import dev.gtoceum.core.common.data.GTOItems;
import dev.gtoceum.core.common.data.GTOMaterials;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import dev.gtoceum.core.common.data.machines.GeneratorMultiblock;
import dev.gtoceum.core.common.data.machines.MultiBlockA;
import dev.gtoceum.core.common.data.machines.MultiBlockD;
import dev.gtoceum.core.common.machine.multiblock.electric.RecyclerMachine;
import dev.gtoceum.core.common.machine.multiblock.generator.ThermalReactorMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

final class ProductionRecoveryTest {
    static void check(GameTestHelper h) {
        var recycler = (RecyclerMachine) MachinePortTest.form(h, MultiBlockA.RECYCLER.get(), new BlockPos(8, 6, 8));
        var reactor = (ThermalReactorMachine) MachinePortTest.form(h, GeneratorMultiblock.ADVANCED_HYPER_REACTOR.get(),
                new BlockPos(40, 17, 32));
        h.assertTrue(recycler.isFormed() && reactor.isFormed(), "Recovery machines " + recycler.getDefaultPatternState().getErrors()
                + " / " + reactor.getDefaultPatternState().getErrors());
        h.runAfterDelay(10, () -> verify(h, recycler, reactor));
    }

    private static void verify(GameTestHelper h, RecyclerMachine recycler, ThermalReactorMachine reactor) {
        var dust = GTRecipeBuilder.ofRaw().outputItems(TagPrefix.dust, GTMaterials.Copper, 3).duration(20).build();
        var dry = MultiBlockA.VACUUM_DRYING_FURNACE.get().getRecipeRecovery();
        var mill = MultiBlockD.ISA_MILL.get().getRecipeRecovery();
        h.assertTrue(dry.apply(recycler, dust).is(ChemicalHelper.get(TagPrefix.dustTiny, GTMaterials.Salt).getItem()),
                "Unrelated dryer mode recovers salt");
        var reduced = MultiBlockA.LARGE_PYROLYSE_OVEN.get().getRecipeRecovery().apply(recycler, dust);
        h.assertTrue(reduced.is(ChemicalHelper.get(TagPrefix.dustTiny, GTMaterials.Copper).getItem())
                && reduced.getCount() == 1 && mill.apply(recycler, dust).getCount() == 1,
                "Dust and mill recovery use the actual primary product");
        var items = recycler.getParts().stream().filter(ItemBusPartMachine.class::isInstance)
                .map(ItemBusPartMachine.class::cast).filter(b -> b.getInventory().getHandlerIO() == IO.IN)
                .findFirst().orElseThrow().getInventory().storage;
        recycler.getEnergyContainer().changeEnergy(500000);
        items.setStackInSlot(0, new ItemStack(Items.IRON_INGOT));
        h.assertTrue(recycler.createCustomRecipe() != null, "Retain ordinary scrap recipes");
        items.setStackInSlot(0, GTOItems.SCRAP_BOX.asStack(64));
        items.setStackInSlot(1, GTOItems.SCRAP_BOX.asStack(61));
        var roll = recycler.createCustomRecipe();
        var first = RecipeHelper.getOutputItems(roll);
        var retry = RecipeHelper.getOutputItems(recycler.createCustomRecipe());
        h.assertTrue(roll.duration == 2500 && first.stream().mapToInt(ItemStack::getCount).sum() == 125
                && first.size() == retry.size()
                && java.util.stream.IntStream.range(0, first.size()).allMatch(i -> ItemStack.matches(first.get(i), retry.get(i))), "Exactly one stable output per scrap box, including the remainder");
        boolean salvage = false;
        for (int seed = 1; seed < 4096 && !salvage; seed += 2) {
            salvage = RecipeHelper.getOutputItems(RecyclerMachine.unpack(64, seed)).stream()
                    .anyMatch(stack -> stack.is(GTOItems.ZERO_POINT_MODULE_FRAGMENTS.asItem()));
        }
        h.assertTrue(salvage, "Scrap boxes must yield packable ZPM fragments");
        var approved = recycler.fullModifyRecipe(roll);
        h.assertTrue(approved != null && RecipeHelper.getOutputItems(approved).stream().mapToInt(ItemStack::getCount).sum() == 125,
                "All rolled outputs survive the normal recipe modifiers");
        checkReactor(h, reactor);
        checkUpgrades(h, reactor);
        if (net.neoforged.fml.ModList.get().isLoaded("apotheosis")) checkForge(h);
        h.succeed();
    }

    private static void checkReactor(GameTestHelper h, ThermalReactorMachine reactor) {
        var input = reactor.getParts().stream().filter(FluidHatchPartMachine.class::isInstance)
                .map(FluidHatchPartMachine.class::cast).filter(b -> b.tank.getHandlerIO() == IO.IN).findFirst().orElseThrow().tank;
        long rate = 16 * GTValues.V[GTValues.UV];
        var fuel = GTORecipeTypes.ADVANCED_HYPER_REACTOR_RECIPES.get().recipeBuilder(GtoceumCore.id("reactor_probe"))
                .inputFluids(GTOMaterials.ConcentrationMixingHyperFuel1.getFluid(16)).EUt(-rate).duration(200).build();
        input.setFluidInTank(0, GTOMaterials.ConcentrationMixingHyperFuel1.getFluid(64));
        h.assertTrue(reactor.getDisplayGeneratorPower() >= rate * 2000, "The test's laser hatch holds the reactor down: "
                + reactor.getDisplayGeneratorPower());

        // Cold and without a coolant it loses half the energy, and the cold core 40% of the rest.
        var plain = reactor.fullModifyRecipe(fuel);
        h.assertTrue(near(power(plain), rate * 2 * 0.6) && RecipeHelper.getInputFluids(plain).size() == 1 && plain.duration == 200,
                "A cold reactor without coolant gives " + power(plain));
        reactor.setHeat(0.55);
        h.assertTrue(near(power(reactor.fullModifyRecipe(fuel)), rate * 2), "A warm one works at full efficiency");
        reactor.setHeat(0.85);
        h.assertTrue(near(power(reactor.fullModifyRecipe(fuel)), rate * 2 * 1.35), "The best heat gives 35% more");
        reactor.setHeat(1);
        h.assertTrue(near(power(reactor.fullModifyRecipe(fuel)), rate * 2), "An overheated one loses only the bonus");
        reactor.setHeat(0.55);

        // The strongest coolant with a second's worth in stock counts, and the plasma is paid for at the start.
        input.setFluidInTank(1, GTOMaterials.CosmicElement.getFluid(4));
        h.assertTrue(near(power(reactor.fullModifyRecipe(fuel)), rate / 0.001), "Cosmic Element cuts the loss to 0.1%");
        input.setFluidInTank(1, GTOMaterials.Starlight.getFluid(4));
        h.assertTrue(near(power(reactor.fullModifyRecipe(fuel)), rate / 0.004), "Starlight cuts the loss to 0.4%");
        input.setFluidInTank(1, GTOMaterials.TaraniumEnrichedLiquidHelium3.getFluid(3));
        h.assertTrue(near(power(reactor.fullModifyRecipe(fuel)), rate * 2), "Too little coolant does nothing");
        input.setFluidInTank(1, GTOMaterials.TaraniumEnrichedLiquidHelium3.getFluid(10));
        double cooled = rate / 0.015;
        h.assertTrue(near(power(reactor.fullModifyRecipe(fuel)), cooled), "Coolant cuts the loss to 1.5%");
        input.setFluidInTank(2, GTOMaterials.DenseNeutron.getFluid(FluidStorageKeys.PLASMA, 8));
        h.assertTrue(near(power(reactor.fullModifyRecipe(fuel)), cooled), "Too little plasma does nothing");
        input.setFluidInTank(2, GTOMaterials.DenseNeutron.getFluid(FluidStorageKeys.PLASMA, 9));
        var confined = reactor.fullModifyRecipe(fuel);
        h.assertTrue(near(power(confined), cooled * 4) && RecipeHelper.getInputFluids(confined).stream()
                .mapToInt(stack -> stack.getAmount()).sum() == 16 + 9 && RecipeHelper.getInputFluids(fuel).size() == 1,
                "Plasma stops three quarters of the loss for 1 mB per 32 times: " + power(confined));
        reactor.setCap(10);
        h.assertTrue(near(power(reactor.fullModifyRecipe(fuel)), rate * 10), "The cap holds the multiplier down");
        reactor.setCap(1_000_000);
        h.assertTrue(power(reactor.fullModifyRecipe(fuel)) <= cooled * 1.25 + 1, "Driving it harder takes more plasma");
        input.setFluidInTank(2, GTOMaterials.DenseNeutron.getFluid(FluidStorageKeys.PLASMA, 11));
        h.assertTrue(near(power(reactor.fullModifyRecipe(fuel)), cooled * 4 * 1.25), "A cap can drive it 25% too far, not further");
        reactor.setCap(0);
        input.setFluidInTank(2, GTOMaterials.DenseNeutron.getFluid(FluidStorageKeys.PLASMA, 9));

        var small = GTORecipeTypes.ADVANCED_HYPER_REACTOR_RECIPES.get().recipeBuilder(GtoceumCore.id("reactor_limit"))
                .inputFluids(GTOMaterials.ConcentrationMixingHyperFuel1.getFluid(16))
                .EUt(-reactor.getDisplayGeneratorPower() / 2).duration(200).build();
        h.assertTrue(power(reactor.fullModifyRecipe(small)) == reactor.getDisplayGeneratorPower(), "The hatch limits the power");

        // A running reactor takes coolant once a second and warms up.
        var logic = reactor.getRecipeLogic();
        logic.setupRecipe(reactor.fullModifyRecipe(fuel));
        h.assertTrue(logic.isWorking() && input.getFluidInTank(2).isEmpty() && input.getFluidInTank(0).getAmount() == 48,
                "The fuel and the plasma are spent at the start");
        reactor.getEnergyContainer();
        for (int tick = 0; tick < 20; tick++) logic.serverTick();
        h.assertTrue(logic.getProgress() == 20 && input.getFluidInTank(1).getAmount() == 6 && reactor.coolant() == 0,
                "A second takes 4 mB, at " + logic.getProgress() + ", " + input.getFluidInTank(1).getAmount());
        h.assertTrue(reactor.heat() > 0.55 && near(power(logic.getLastRecipe()), cooled * 4), "The core warms up to " + reactor.heat());
        logic.serverTick();
        h.assertTrue(input.getFluidInTank(1).getAmount() == 2, "The next second takes as much again");
        for (int tick = 0; tick < 20; tick++) logic.serverTick();
        h.assertTrue(reactor.coolant() == -1 && input.getFluidInTank(1).getAmount() == 2 && power(logic.getLastRecipe()) <
                rate * 8 * 1.61, "Without coolant the power falls at once: " + power(logic.getLastRecipe()));
        logic.interruptRecipe();
    }

    private static long power(GTRecipe recipe) { return recipe == null ? 0 : recipe.getOutputEUt().getTotalEU(); }

    private static boolean near(double actual, double expected) { return Math.abs(actual - expected) <= expected * 1e-6 + 1; }

    private static void checkUpgrades(GameTestHelper h, ElectricMultiblockMachine reactor) {
        var pos = new BlockPos(2, 2, 2);
        h.setBlock(pos, GTMachines.AUTOCLAVE[GTValues.LV].get().getBlock());
        var absolute = h.absolutePos(pos);
        var machine = (WorkableTieredMachine) MetaMachine.getMachine(h.getLevel(), absolute);
        var covers = machine.getCoverContainer();
        var stack = GTOItems.LV_POWER_AMPLIFIERS.asStack();
        var cover = GTRegistries.COVERS.getValue(GtoceumCore.id("lv_power_amplifiers"));
        h.assertTrue(covers.placeCoverOnSide(Direction.UP, stack, cover, null), "LV amplifier fits an autoclave");
        h.assertFalse(covers.placeCoverOnSide(Direction.DOWN, stack, cover, null), "One amplifier per machine");
        h.assertFalse(reactor.getCoverContainer().placeCoverOnSide(Direction.UP, stack, cover, null),
                "Power amplification must not accelerate generators");
        var original = GTRecipeBuilder.ofRaw().duration(60).EUt(30).build();
        var fast = machine.fullModifyRecipe(original);
        h.assertTrue(fast != null && fast.duration == 40 && fast.getInputEUt().getTotalEU() == 45,
                "Cover preserves 1,800 EU in 40 ticks");
        var logic = machine.getRecipeLogic();
        var player = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "Upgrade-Tester"));
        var module = GTOItems.SPEED_UPGRADE_MODULE.asStack(2);
        player.setItemInHand(InteractionHand.MAIN_HAND, module);
        var hit = new BlockHitResult(Vec3.atCenterOf(absolute), Direction.SOUTH, absolute, false);
        var context = new UseOnContext(player, InteractionHand.MAIN_HAND, hit);
        h.assertTrue(module.getItem().onItemUseFirst(module, context) == InteractionResult.FAIL && module.getCount() == 2,
                "Do not consume a module before level ten");
        player.giveExperiencePoints(30970);
        h.assertTrue(module.getItem().onItemUseFirst(module, context) == InteractionResult.SUCCESS && module.getCount() == 1
                && player.experienceLevel == 0 && logic.getUpgradeDuration() >= 0.5 && logic.getUpgradeEnergy() == 1,
                "Only the speed multiplier changes and the level-100 XP budget is spent");
        logic.setUpgrades(0.5, 0.5);
        var readings = dev.gtoceum.core.integration.jade.MachineReadings.read(machine, player);
        h.assertTrue(readings.getDoubleOr("duration", 0) == 50 && readings.getDoubleOr("energy", 0) == 50
                && readings.getDoubleOr("amplifier", 0) == 1.5, "Show both installed upgrades and the amplifier");
        player.giveExperiencePoints(30970);
        h.assertTrue(module.getItem().onItemUseFirst(module, context) == InteractionResult.FAIL
                && player.experienceLevel >= 99 && module.getCount() == 1, "Capped upgrades spend nothing");
        var both = machine.fullModifyRecipe(original);
        h.assertTrue(both.duration == 20 && both.getInputEUt().getTotalEU() == 23, "Upgrades round EU/t up");
        covers.removeCover(false, Direction.UP, null);
        var permanent = machine.fullModifyRecipe(original);
        h.assertTrue(permanent.duration == 30 && permanent.getInputEUt().getTotalEU() == 15
                && original.duration == 60 && original.getInputEUt().getTotalEU() == 30, "Only permanent bonuses remain");
    }

    private static GTRecipe loaded(GameTestHelper h, String id) {
        return (GTRecipe) h.getLevel().getServer().getRecipeManager()
                .byKey(ResourceKey.create(Registries.RECIPE, GtoceumCore.id(id))).orElseThrow(() -> new AssertionError(id)).value();
    }

    private static void checkForge(GameTestHelper h) {
        loaded(h, "assembler/rarity_forge");
        for (String tier : new String[] {"lv", "mv", "hv", "ev", "iv", "luv"}) {
            loaded(h, "assembler/" + tier + "_power_amplifiers");
        }
        for (String id : new String[] {"gem_dust", "common_material", "uncommon_material", "rare_material",
                "epic_material", "mythic_material", "speed_upgrade_module", "energy_upgrade_module"}) {
            loaded(h, "rarity_forge/" + id);
        }
        var merge = loaded(h, "rarity_forge/merge_gem_core_guardian_0");
        var other = loaded(h, "rarity_forge/merge_gem_core_ballast_0");
        var input = ItemRecipeCapability.CAP.of(merge.getInputContents(ItemRecipeCapability.CAP).getFirst().content());
        h.assertTrue(input.count() == 2 && input.ingredient().test(RecipeHelper.getInputItems(merge).getFirst())
                && !input.ingredient().test(RecipeHelper.getInputItems(other).getFirst())
                && !input.ingredient().test(RecipeHelper.getOutputItems(merge).getFirst()), "Only identical gems of the correct purity merge");
        loaded(h, "rarity_forge/merge_gem_the_end_endersurge_4");
        ForgeChecks.verify(h);
    }

    private static final class ForgeChecks {
        static void verify(GameTestHelper h) {
            int total = 0;
            for (var holder : h.getLevel().getServer().getRecipeManager().getRecipes()) {
                if (!holder.id().identifier().toString().startsWith("gtoceum_core:rarity_forge/merge_gem_")) continue;
                var recipe = (GTRecipe) holder.value();
                var input = RecipeHelper.getInputItems(recipe).getFirst();
                var output = RecipeHelper.getOutputItems(recipe).getFirst();
                var gem = dev.shadowsoffire.apotheosis.socket.gem.GemItem.getGem(input).get();
                var grade = dev.shadowsoffire.apotheosis.socket.gem.GemItem.getPurity(input);
                h.assertTrue(grade.ordinal() >= gem.getMinPurity().ordinal()
                                && ItemStack.isSameItemSameComponents(input, gem.toStack(grade))
                                && ItemStack.isSameItemSameComponents(output, gem.toStack(grade.next())),
                        "Validate the real Apotheosis stacks and minimum purity on " + holder.id());
                total++;
            }
            h.assertTrue(total == 80, "Expected 80 gem merges, got " + total);
        }
    }
}
