// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.registry;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.addon.ChemistryProvider;
import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.api.machine.MachineInstanceFactory;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.machine.SimpleGeneratorMachine;
import com.gregtechceu.gtceu.api.machine.SimpleTieredMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.PartAbility;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.api.registry.registrate.builder.MachineBuilder;
import com.gregtechceu.gtceu.api.registry.registrate.entry.MachineEntry;
import com.gregtechceu.gtceu.common.data.GTRecipeModifiers;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import com.gregtechceu.gtceu.common.data.machines.GTMachineUtils;
import com.gregtechceu.gtceu.common.machine.multiblock.part.EnergyHatchPartMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.LaserHatchPartMachine;
import com.gregtechceu.gtceu.common.mui.GTSingleblockMachinePanels;
import com.gregtechceu.gtceu.utils.FormattingUtil;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.registries.DeferredHolder;

import dev.gtoceum.core.CoreRegistration;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.common.wireless.energy.WirelessEnergyHatch;
import dev.gtoceum.core.api.registry.model.OverlayTieredMachineRenderer;
import dev.gtoceum.core.api.registry.model.SimpleGeneratorMachineRenderer;

import it.unimi.dsi.fastutil.Pair;
import it.unimi.dsi.fastutil.ints.Int2IntFunction;

import java.util.function.BiFunction;
import java.util.function.Function;

import static com.gregtechceu.gtceu.api.GTValues.*;

/**
 * The registration helpers GTOCore's machine definitions call, named as GTOCore's MachineRegisterUtils. They register
 * with the core's registrate and follow GTOCore's helpers, with GregTech Modern 8's machine classes, models and
 * tooltips. GTOCore also passed Chinese names for its language generator; the core's language files come from
 * GTOCore's, so they are not used.
 * <p>
 * Not here yet: the mana machines and the machines on
 * GTOLib's {@code SimpleNoEnergyMachine}.
 */
public final class MachineRegisterUtils {

    private MachineRegisterUtils() {}

    /** A single-block machine named {@code name}. */
    public static <M extends MetaMachine> GTOMachineBuilder machine(String name, String cn,
                                                                    MachineInstanceFactory<M> factory) {
        MachineBuilder<MachineDefinition, M, ?> builder = CoreRegistration.REGISTRATE.machine(name, factory);
        return new GTOMachineBuilder(builder);
    }

    /** A multiblock named {@code name}. */
    public static <M extends MultiblockControllerMachine> MultiblockBuilder multiblock(String name, String cn,
                                                                                       MachineInstanceFactory<M> factory) {
        return new MultiblockBuilder(CoreRegistration.REGISTRATE.multiblock(name, factory));
    }

    /** A machine for each of {@code tiers}, named {@code <tier>_<name>}. */
    @SuppressWarnings("unchecked")
    public static <M extends MetaMachine> MachineEntry<MachineDefinition>[] registerTieredMachines(String name,
                                                                                                   Function<Integer, String> cn,
                                                                                                   MachineInstanceFactory.Tiered<M> factory,
                                                                                                   BiFunction<Integer, GTOMachineBuilder, MachineEntry<MachineDefinition>> builder,
                                                                                                   int... tiers) {
        MachineEntry<MachineDefinition>[] definitions = new MachineEntry[TIER_COUNT];
        for (int tier : tiers) {
            GTOMachineBuilder register = machine(VNL[tier] + "_" + name, null,
                    info -> factory.buildMachine(info, tier)).tier(tier);
            definitions[tier] = builder.apply(tier, register);
        }
        return definitions;
    }

    /** A multiblock for each of {@code tiers}, named {@code <tier>_<name>}. */
    @SuppressWarnings("unchecked")
    public static <M extends MultiblockControllerMachine> MachineEntry<MultiblockMachineDefinition>[] registerTieredMultis(String name,
                                                                                                                       Function<Integer, String> cn,
                                                                                                                       MachineInstanceFactory.Tiered<M> factory,
                                                                                                                       BiFunction<Integer, MultiblockBuilder, MachineEntry<MultiblockMachineDefinition>> builder,
                                                                                                                       int... tiers) {
        MachineEntry<MultiblockMachineDefinition>[] definitions = new MachineEntry[TIER_COUNT];
        for (int tier : tiers) {
            MultiblockBuilder register = multiblock(VNL[tier] + "_" + name, null,
                    info -> factory.buildMachine(info, tier)).tier(tier);
            definitions[tier] = builder.apply(tier, register);
        }
        return definitions;
    }

    /**
     * A low and a high pressure steam machine, {@code lp_<name>} and {@code hp_<name>}, with GregTech Modern 8's simple
     * machine screen, as GregTech's own steam machines have.
     */
    public static <M extends MetaMachine> Pair<MachineEntry<MachineDefinition>, MachineEntry<MachineDefinition>> registerSteamMachines(String name,
                                                                                                                                       String cn,
                                                                                                                                       MachineInstanceFactory.Steam<M> factory,
                                                                                                                                       BiFunction<Boolean, GTOMachineBuilder, MachineEntry<MachineDefinition>> builder) {
        var low = builder.apply(false, machine("lp_" + name, null, info -> factory.buildMachine(info, false))
                .langValue("Low Pressure " + FormattingUtil.toEnglishName(name))
                .ui(GTSingleblockMachinePanels.GENERAL_MACHINE).tier(0));
        var high = builder.apply(true, machine("hp_" + name, null, info -> factory.buildMachine(info, true))
                .langValue("High Pressure " + FormattingUtil.toEnglishName(name))
                .ui(GTSingleblockMachinePanels.GENERAL_MACHINE).tier(1));
        return Pair.of(low, high);
    }

    /** GregTech's simple machines for a recipe type, with GTOCore's overlays, in GregTech's electric tiers. */
    public static MachineEntry<MachineDefinition>[] registerSimpleMachines(String name, String cn,
                                                                           DeferredHolder<RecipeType<?>, GTRecipeType> recipeType,
                                                                           Int2IntFunction tankScalingFunction) {
        return registerSimpleMachines(name, cn, recipeType, tankScalingFunction, GTMachineUtils.ELECTRIC_TIERS);
    }

    public static MachineEntry<MachineDefinition>[] registerSimpleMachines(String name, String cn,
                                                                           DeferredHolder<RecipeType<?>, GTRecipeType> recipeType,
                                                                           Int2IntFunction tankScalingFunction,
                                                                           int... tiers) {
        return registerSimpleMachines(name, cn, recipeType, tankScalingFunction,
                GtoceumCore.id("block/machines/" + name), tiers);
    }

    public static MachineEntry<MachineDefinition>[] registerSimpleMachines(String name, String cn,
                                                                           DeferredHolder<RecipeType<?>, GTRecipeType> recipeType,
                                                                           Int2IntFunction tankScalingFunction,
                                                                           Identifier workableModel, int... tiers) {
        return registerTieredMachines(name, null,
                (info, tier) -> recipeType == GTRecipeTypes.CHEMICAL_RECIPES
                        ? new SimpleTieredMachine(info, tier, ChemistryProvider.reactorLogic(), tankScalingFunction)
                        : new SimpleTieredMachine(info, tier, tankScalingFunction), (tier, builder) -> builder
                        .langValue("%s %s %s".formatted(VLVH[tier], FormattingUtil.toEnglishName(name), VLVT[tier]))
                        .nonYAxisRotation()
                        .recipeType(recipeType)
                        .ui(GTSingleblockMachinePanels.GENERAL_MACHINE)
                        .recipeModifier(GTRecipeModifiers.OC_NON_PERFECT)
                        .workableTieredHullRenderer(workableModel)
                        .lazyTooltips(GTMachineUtils.workableTiered(tier, V[tier], V[tier] << 6, recipeType,
                                tankScalingFunction.applyAsInt(tier), true))
                        .register(),
                tiers);
    }

    /** GregTech's simple generators for a fuel recipe type, with GTOCore's overlays. */
    public static MachineEntry<MachineDefinition>[] registerSimpleGenerator(String name, String cn,
                                                                            DeferredHolder<RecipeType<?>, GTRecipeType> recipeType,
                                                                            Int2IntFunction tankScalingFunction,
                                                                            int... tiers) {
        return registerTieredMachines(name, null,
                (info, tier) -> new SimpleGeneratorMachine(info, tier, tankScalingFunction), (tier, builder) -> builder
                        .langValue("%s %s%s".formatted(VLVH[tier], FormattingUtil.toEnglishName(name), VLVT[tier]))
                        .allRotation()
                        .recipeType(recipeType)
                        .ui(GTSingleblockMachinePanels.GENERAL_MACHINE)
                        .recipeModifier(SimpleGeneratorMachine::recipeModifier, true)
                        .addOutputLimit(ItemRecipeCapability.CAP, 0)
                        .addOutputLimit(FluidRecipeCapability.CAP, 0)
                        .renderer(() -> new SimpleGeneratorMachineRenderer(tier, GtoceumCore.id("block/generators/" + name)))
                        .lazyTooltips(GTMachineUtils.workableTiered(tier, V[tier], V[tier] << 6, recipeType,
                                tankScalingFunction.applyAsInt(tier), false))
                        .register(),
                tiers);
    }

    /** GTOCore's rocket engine generators work in space too; the core has no space rules yet. */
    public static MachineEntry<MachineDefinition>[] registerRocketSimpleGenerator(String name, String cn,
                                                                                  DeferredHolder<RecipeType<?>, GTRecipeType> recipeType,
                                                                                  Int2IntFunction tankScalingFunction,
                                                                                  int... tiers) {
        return registerSimpleGenerator(name, cn, recipeType, tankScalingFunction, tiers);
    }

    public static MachineEntry<MachineDefinition>[] registerWirelessEnergyHatch(IO io, int amps, PartAbility ability) {
        String direction = io == IO.IN ? "input" : "output";
        String name = "wireless_" + direction + "_hatch" + (amps == 2 ? "" : "_" + amps + "a");
        int first = amps > 64 ? IV : amps == 64 ? EV : LV;
        return registerTieredMachines(name, null,
                (info, tier) -> new WirelessEnergyHatch(info, tier, io, amps), (tier, builder) -> builder
                        .allRotation()
                        .abilities(ability)
                        .tooltips(Component.translatable("gtceu.universal.tooltip.voltage_" + (io == IO.IN ? "in" : "out"),
                                        FormattingUtil.formatNumbers(V[tier]), VNF[tier]),
                                Component.translatable("gtceu.universal.tooltip.amperage_" + (io == IO.IN ? "in" : "out"),
                                        FormattingUtil.formatNumbers(amps)))
                        .renderer(() -> new OverlayTieredMachineRenderer(tier,
                                GTCEu.id("block/machine/part/energy_" + direction + "_hatch")))
                        .register(), tiersBetween(first, MAX));
    }

    /** Laser hatches with GTOCore's amperages, as GregTech registers its own. */
    public static MachineEntry<MachineDefinition>[] registerLaserHatch(IO io, int amperage, PartAbility ability) {
        String name = io == IO.IN ? "target" : "source";
        return registerTieredMachines(amperage + "a_laser_" + name + "_hatch", null,
                (info, tier) -> new LaserHatchPartMachine(info, io, tier, amperage), (tier, builder) -> builder
                        .langValue(GTValues.VNF[tier] + "§r " + FormattingUtil.formatNumbers(amperage) +
                                "§eA§r Laser " + FormattingUtil.toEnglishName(name) + " Hatch")
                        .allRotation()
                        .tooltips(Component.translatable("gtceu.machine.laser_hatch." + name + ".tooltip"),
                                Component.translatable("gtceu.machine.laser_hatch.both.tooltip"),
                                Component.translatable("gtceu.universal.tooltip.voltage_" + (io == IO.IN ? "in" : "out"),
                                        FormattingUtil.formatNumbers(V[tier]), VNF[tier]),
                                Component.translatable("gtceu.universal.tooltip.amperage_in",
                                        FormattingUtil.formatNumbers(amperage)),
                                Component.translatable("gtceu.universal.tooltip.energy_storage_capacity",
                                        FormattingUtil.formatNumbers(
                                                EnergyHatchPartMachine.getHatchEnergyCapacity(tier, amperage))),
                                Component.translatable("gtceu.part_sharing.disabled"))
                        .abilities(ability)
                        .renderer(() -> new OverlayTieredMachineRenderer(tier,
                                GTCEu.id("block/machine/part/laser_" + name + "_hatch")))
                        .register(),
                tiersBetween(IV, MAX));
    }
}
