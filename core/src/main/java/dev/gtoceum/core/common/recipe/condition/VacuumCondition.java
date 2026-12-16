// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/recipe/condition/VacuumCondition.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core and written for GregTech Modern 8's recipe conditions, with a codec.
// - Query Stellaris for local oxygen in orbit, including active oxygen distributors.
package dev.gtoceum.core.common.recipe.condition;

import dev.gtoceum.core.api.machine.feature.IVacuumMachine;
import dev.gtoceum.core.api.machine.part.IVacuumPartMachine;
import dev.gtoceum.core.common.data.GTORecipeConditions;
import dev.gtoceum.core.api.space.SpaceEnvironment;

import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeCondition;
import com.gregtechceu.gtceu.api.recipe.condition.RecipeConditionType;

import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import org.jetbrains.annotations.NotNull;

/**
 * A recipe that needs a vacuum of at least a tier: from a vacuum part of the multiblock, or from a vacuum machine
 * beside the machine.
 */
public final class VacuumCondition extends RecipeCondition<VacuumCondition> {

    public static final String TIER_TEXT = "gtoceum_core.recipe.vacuum.tier";

    public static final MapCodec<VacuumCondition> CODEC = RecordCodecBuilder.mapCodec(instance -> RecipeCondition
            .isReverse(instance).and(Codec.INT.fieldOf("tier").forGetter(VacuumCondition::getTier))
            .apply(instance, VacuumCondition::new));

    private int tier;

    public VacuumCondition() {}

    public VacuumCondition(int tier) {
        this.tier = tier;
    }

    public VacuumCondition(boolean isReverse, int tier) {
        super(isReverse);
        this.tier = tier;
    }

    public int getTier() {
        return tier;
    }

    @Override
    public RecipeConditionType<VacuumCondition> getType() {
        return GTORecipeConditions.VACUUM.value();
    }

    @Override
    public Component getTooltips() {
        return Component.translatable(TIER_TEXT, tier);
    }

    @Override
    protected boolean testCondition(@NotNull GTRecipe recipe, @NotNull RecipeLogic recipeLogic) {
        MetaMachine machine = recipeLogic.getMachine();
        return suppliedTier(machine) >= tier || machine.getLevel() != null &&
                SpaceEnvironment.vacuum(machine.getLevel(), machine.getBlockPos());
    }

    /** Shared by recipe checks and the diagnostic overlay. Ambient vacuum satisfies any tier. */
    public static int suppliedTier(MetaMachine machine) {
        int best = 0;
        if (machine instanceof MultiblockControllerMachine controller) {
            for (var part : controller.getParts()) {
                if (part instanceof IVacuumPartMachine vacuum) best = Math.max(best, vacuum.getVacuumTier());
            }
        }
        var level = machine.getLevel();
        if (level == null) return best;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            var pos = machine.getBlockPos().relative(side);
            if (level.hasChunkAt(pos) && MetaMachine.getMachine(level, pos) instanceof IVacuumMachine vacuum) {
                best = Math.max(best, vacuum.getVacuumTier());
            }
        }
        return best;
    }

    @Override
    public VacuumCondition createTemplate() {
        return new VacuumCondition();
    }
}
