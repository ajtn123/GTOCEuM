// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.machine.trait;

import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.capability.recipe.IRecipeCapabilityHolder;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;

import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/**
 * A recipe logic for GTOCore's machines that make their own recipe each run instead of looking one up, as GTOLib's
 * custom recipe logic holders did: the machine builds the recipe from its inputs and surroundings, and the logic runs
 * it if the machine can take its inputs and outputs, and asks again after every run.
 */
public class CustomRecipeLogic extends RecipeLogic {

    /** A machine that makes its own recipe. */
    public interface Holder extends IRecipeCapabilityHolder, IRecipeLogicMachine {

        /** The recipe to run now, or null, with the reason recorded through {@link #idle}, if there is none. */
        @Nullable
        GTRecipe createCustomRecipe();

        /** Records why the machine has no recipe now. */
        default void idle(Component reason) {
            if (getRecipeLogic() instanceof CustomRecipeLogic logic) logic.idleReason = reason;
        }

        /** The amount of the fluid in the input hatches, in mB. */
        default long inputFluidAmount(Fluid fluid) {
            long amount = 0;
            for (var handler : getCapabilitiesFlat(IO.IN, FluidRecipeCapability.CAP)) {
                for (Object content : handler.getContents()) {
                    if (content instanceof FluidStack stack && stack.getFluid() == fluid) amount += stack.getAmount();
                }
            }
            return amount;
        }

        /** Calls the consumer with every stack in the input buses. */
        default void forEachInputItem(Consumer<ItemStack> consumer) {
            for (var handler : getCapabilitiesFlat(IO.IN, ItemRecipeCapability.CAP)) {
                for (Object content : handler.getContents()) {
                    if (content instanceof ItemStack stack && !stack.isEmpty()) consumer.accept(stack);
                }
            }
        }
    }

    @Nullable
    private Component idleReason;

    @Override
    public void findAndHandleRecipe() {
        lastRecipe = null;
        lastUnrolledRecipe = null;
        lastOriginRecipe = null;
        clearFailureReason();
        if (getMachine() instanceof Holder holder) {
            idleReason = null;
            GTRecipe recipe = holder.createCustomRecipe();
            if (recipe != null) {
                GTRecipe modified = holder.fullModifyRecipe(recipe);
                if (modified != null) {
                    var match = RecipeHelper.matchContents(holder, modified);
                    if (match.isSuccess()) {
                        setupRecipe(modified);
                    } else {
                        recordFailureReason(modified, match.reason(), Double.POSITIVE_INFINITY);
                    }
                }
            } else if (idleReason != null) {
                recordFailureReason(null, idleReason, Double.POSITIVE_INFINITY);
            }
        }
        recipeDirty = false;
    }

    @Override
    public void onRecipeFinish() {
        // The next run's recipe depends on the inputs and surroundings then, so it is made again.
        markLastRecipeDirty();
        super.onRecipeFinish();
    }
}
