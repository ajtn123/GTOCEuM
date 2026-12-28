// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.data;

import dev.gtoceum.core.common.recipe.condition.GravityCondition;
import dev.gtoceum.core.common.recipe.condition.BeamCondition;
import dev.gtoceum.core.common.recipe.condition.DryingCondition;
import dev.gtoceum.core.common.recipe.condition.HeatCondition;
import dev.gtoceum.core.common.recipe.condition.GalaxyCondition;
import dev.gtoceum.core.common.recipe.condition.ResearchCondition;
import dev.gtoceum.core.common.recipe.condition.RestrictedMachineCondition;
import dev.gtoceum.core.common.recipe.condition.VacuumCondition;

import com.gregtechceu.gtceu.api.recipe.RecipeCondition;
import com.gregtechceu.gtceu.api.recipe.condition.RecipeConditionType;
import com.gregtechceu.gtceu.api.registry.GTRegistries;

import com.mojang.serialization.MapCodec;
import dev.gtoceum.core.api.space.SpaceWorkspaceCondition;
import com.tterrag.registrate.util.entry.RegistryEntry;

import static dev.gtoceum.core.CoreRegistration.REGISTRATE;

/** GTOCore's recipe conditions, registered with GregTech Modern 8. */
public final class GTORecipeConditions {
    public static final RegistryEntry<RecipeConditionType<?>, RecipeConditionType<RestrictedMachineCondition>> MACHINE =
            register("restricted_machine", RestrictedMachineCondition::new, RestrictedMachineCondition.CODEC);
    public static final RegistryEntry<RecipeConditionType<?>, RecipeConditionType<BeamCondition>> BEAM = register(
            "beam", BeamCondition::new, BeamCondition.CODEC);
    public static final RegistryEntry<RecipeConditionType<?>, RecipeConditionType<HeatCondition>> HEAT = register(
            "heat", HeatCondition::new, HeatCondition.CODEC);

    public static final RegistryEntry<RecipeConditionType<?>, RecipeConditionType<ResearchCondition>> RESEARCH = register(
            "research", ResearchCondition::new, ResearchCondition.CODEC);

    public static final RegistryEntry<RecipeConditionType<?>, RecipeConditionType<VacuumCondition>> VACUUM = register(
            "vacuum", VacuumCondition::new, VacuumCondition.CODEC);
    public static final RegistryEntry<RecipeConditionType<?>, RecipeConditionType<DryingCondition>> DRYING = register(
            "drying", DryingCondition::new, DryingCondition.CODEC);
    public static final RegistryEntry<RecipeConditionType<?>, RecipeConditionType<GravityCondition>> GRAVITY = register(
            "gravity", GravityCondition::new, GravityCondition.CODEC);
    public static final RegistryEntry<RecipeConditionType<?>, RecipeConditionType<GalaxyCondition>> GALAXY = register(
            "galaxy", GalaxyCondition::new, GalaxyCondition.CODEC);

    private GTORecipeConditions() {}

    public static final RegistryEntry<RecipeConditionType<?>, RecipeConditionType<SpaceWorkspaceCondition>> WORKSPACE =
            register("space_workspace", SpaceWorkspaceCondition::new, SpaceWorkspaceCondition.CODEC);

    public static void init() {}

    private static <T extends RecipeCondition<T>> RegistryEntry<RecipeConditionType<?>, RecipeConditionType<T>> register(
            String name, RecipeConditionType.ConditionFactory<T> factory, MapCodec<T> codec) {
        return REGISTRATE.simple(name, GTRegistries.Keys.RECIPE_CONDITION,
                () -> new RecipeConditionType<>(factory, codec));
    }
}
