// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/electric/IsaMillMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core and built on the core's electric multiblock for GregTech Modern 8. The
//   grind ball is checked when the recipe is modified and worn when the recipe starts.
package dev.gtoceum.core.common.machine.multiblock.electric;

import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import dev.gtoceum.core.common.data.GTORecipeDataKeys;
import dev.gtoceum.core.common.machine.multiblock.part.BallHatchPartMachine;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;

import org.jetbrains.annotations.Nullable;

/**
 * The Isa Mill: a recipe runs only with the grind ball it names in the grind ball hatch, and each run wears the ball
 * by one point plus the parallel, less for Unbreaking.
 */
public final class IsaMillMachine extends ElectricMultiblockMachine {

    public static final String GRIND_BALL = "gtoceum_core.idle_reason.grindball";

    public IsaMillMachine(BlockEntityCreationInfo info) {
        super(info);
    }

    @Nullable
    public BallHatchPartMachine getBallHatch() {
        for (var part : getParts()) {
            if (part instanceof BallHatchPartMachine hatch) return hatch;
        }
        return null;
    }

    @Override
    public @Nullable GTRecipe doModifyRecipe(GTRecipe recipe) {
        recipe = super.doModifyRecipe(recipe);
        if (recipe == null) return null;
        if (!hasGrindBall(recipe)) {
            RecipeLogic.putFailureReason(this, recipe, Component.translatable(GRIND_BALL));
            return null;
        }
        return recipe;
    }

    /** Whether the hatch holds the grind ball the recipe names. */
    public boolean hasGrindBall(GTRecipe recipe) {
        var hatch = getBallHatch();
        if (hatch == null) return false;
        int tier = BallHatchPartMachine.grindBallTier(hatch.getBall().getItem());
        return tier > 0 && tier == recipe.data.getIntOr(GTORecipeDataKeys.GRINDBALL, 0);
    }

    @Override
    public boolean beforeWorking(@Nullable GTRecipe recipe) {
        if (!super.beforeWorking(recipe)) return false;
        if (recipe != null) wearGrindBall(recipe.parallels);
        return true;
    }

    /** Wears the grind ball for a run of {@code parallels} parallels. */
    public void wearGrindBall(int parallels) {
        var hatch = getBallHatch();
        if (hatch == null || getLevel() == null) return;
        ItemStack ball = hatch.getBall();
        if (ball.isEmpty()) return;
        var unbreaking = getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(Enchantments.UNBREAKING);
        int level = EnchantmentHelper.getItemEnchantmentLevel(unbreaking, ball) + 1;
        int damage = ball.getDamageValue() + Math.max(parallels, 1) / level + 1;
        if (damage < ball.getMaxDamage()) {
            ball = ball.copy();
            ball.setDamageValue(damage);
            hatch.setBall(ball);
        } else {
            hatch.setBall(ItemStack.EMPTY);
        }
    }
}
