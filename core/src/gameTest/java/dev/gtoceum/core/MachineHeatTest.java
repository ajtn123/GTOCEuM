// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableElectricMultiblockMachine;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import dev.gtoceum.core.api.machine.multiblock.ProductionModifiers;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import dev.gtoceum.core.common.data.machines.MultiBlockH;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/** Multiblocks refuse recipes that are hotter than they are, and their tooltips tell which ones voltage makes hotter. */
@EventBusSubscriber(modid = GtoceumCore.ID)
public final class MachineHeatTest {
    private static final String BONUS = "gtceu.machine.electric_blast_furnace.tooltip.2";
    /**
     * These do not tell a temperature here. The first three run any recipe of their types, as in GTOCore. The others
     * first need blaze, a lid or the Nanites Integrated Processing Center, whose temperature its modules use.
     */
    private static final Set<String> SILENT = Set.of("gtoceum_core:chemical_vapor_deposition",
            "gtoceum_core:crystal_builder", "gtoceum_core:integrated_vapor_deposition_system",
            "gtoceum_core:blaze_blast_furnace", "gtoceum_core:dissolving_tank", "gtoceum_core:bioengineering_module",
            "gtoceum_core:magica_module", "gtoceum_core:ore_extraction_module", "gtoceum_core:polymer_twisting_module");
    /** A machine without a structure has the first coils. */
    private static final int COILS = 1800;
    private static final int TIER = GTValues.UV, VOLTAGE_BONUS = 100 * (TIER - GTValues.MV);

    @SubscribeEvent public static void register(RegisterEvent event) {
        event.register(Registries.TEST_FUNCTION, tests ->
                tests.register(GtoceumCore.id("gto_machine_heat"), MachineHeatTest::check));
    }

    private static GTRecipe job(GTRecipeType type, int heat) {
        return type.recipeBuilder(GtoceumCore.id("heat_" + heat)).blastFurnaceTemp(heat).duration(1000).EUt(8).build();
    }

    private static boolean refuses(MetaMachine machine, GTRecipe job) {
        return machine.getDefinition().getRecipeModifier().getModifier(machine, job).getFailReason().getContents()
                instanceof TranslatableContents text && text.getKey().equals("gtceu.recipe_modifier.coil_temperature_too_low");
    }

    private static MetaMachine unbuilt(ServerLevel level, MultiblockMachineDefinition definition) {
        var machine = definition.getBlockEntityType().create(BlockPos.ZERO, definition.defaultBlockState());
        machine.setLevel(level);
        try {
            var tier = WorkableElectricMultiblockMachine.class.getDeclaredField("tier");
            tier.setAccessible(true);
            if (machine instanceof WorkableElectricMultiblockMachine) tier.setInt(machine, TIER);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        return machine;
    }

    /** The multiblocks of every recipe type with a temperature. */
    private static Map<MultiblockMachineDefinition, GTRecipeType> hosts(ServerLevel level) {
        var hot = new HashSet<GTRecipeType>();
        for (var holder : level.getServer().getRecipeManager().getRecipes())
            if (holder.value() instanceof GTRecipe recipe && recipe.data.getIntOr("ebf_temp", 0) > 0) hot.add(recipe.recipeType);
        var hosts = new HashMap<MultiblockMachineDefinition, GTRecipeType>();
        for (var definition : GTRegistries.MACHINES) {
            if (!(definition instanceof MultiblockMachineDefinition multiblock) || definition.getRecipeTypes() == null) continue;
            for (var type : definition.getRecipeTypes()) if (hot.contains(type)) hosts.putIfAbsent(multiblock, type);
        }
        return hosts;
    }

    private static boolean promisesBonus(MultiblockMachineDefinition definition) {
        var lines = new ArrayList<Component>();
        definition.getTooltipBuilder().accept(definition.asStack(), lines);
        return lines.stream().anyMatch(MachineHeatTest::promisesBonus);
    }

    private static boolean promisesBonus(Component line) {
        return line.getContents() instanceof TranslatableContents text && (text.getKey().equals(BONUS) ||
                Arrays.stream(text.getArgs()).anyMatch(value -> value instanceof Component part && promisesBonus(part))) ||
                line.getSiblings().stream().anyMatch(MachineHeatTest::promisesBonus);
    }

    private static void check(GameTestHelper helper) {
        var limits = new TreeMap<String, Integer>();
        var silent = new TreeSet<String>();
        var problems = new ArrayList<String>();
        hosts(helper.getLevel()).forEach((definition, type) -> {
            String id = definition.getId().toString();
            var machine = unbuilt(helper.getLevel(), definition);
            if (!refuses(machine, job(type, COILS + VOLTAGE_BONUS + 1))) {
                silent.add(id);
                return;
            }
            int limit = promisesBonus(definition) ? COILS + VOLTAGE_BONUS : COILS;
            limits.put(id, limit);
            if (refuses(machine, job(type, limit)) || !refuses(machine, job(type, limit + 1)))
                problems.add(id + " does not stop at " + limit + " K");
        });
        GtoceumCore.LOGGER.info("The highest temperatures with {} K coils and UV energy are {}", COILS, limits);
        helper.assertTrue(problems.isEmpty(), "Tooltip and temperature disagree: " + problems);
        helper.assertTrue(silent.equals(SILENT), "Machines that tell no temperature: " + silent);

        // Hotter coils make the Giant Sintering Array faster.
        var job = job(GTORecipeTypes.SINTERING_FURNACE_RECIPES.get(), COILS);
        var faster = ProductionModifiers.SINTERING.getModifier(
                unbuilt(helper.getLevel(), MultiBlockH.GIANT_SINTERING_ARRAY.get()), job).apply(job);
        helper.assertTrue(faster != null && faster.duration == 907 && job.duration == 1000,
                "At 1800 K a recipe takes ln 900 / ln 1800 of its time");
        helper.assertTrue(ProductionModifiers.sinteringDuration(900) == 1 &&
                Math.abs(ProductionModifiers.sinteringDuration(810000) - 0.5) < 1e-9, "The duration follows the logarithm");
        helper.succeed();
    }
}
