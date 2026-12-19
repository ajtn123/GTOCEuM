// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/machine/multiblock/electric/StellarForgeMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use Modern's completed-job counter and containment checks. The core's own large explosion replaces GTOLib's.
package dev.gtoceum.core.common.machine.multiblock.electric;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.ManaRecipeCapability;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.content.Content;
import dev.gtoceum.core.api.machine.multiblock.RecoverableRecipeLogic;
import dev.gtoceum.core.api.machine.multiblock.TierCasingMultiblockMachine;
import dev.gtoceum.core.api.pattern.ParamKey;
import dev.gtoceum.core.api.space.SpaceBody;
import dev.gtoceum.core.common.data.GTORecipeDataKeys;
import dev.gtoceum.core.common.world.LargeExplosion;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

public final class StellarForgeMachine extends TierCasingMultiblockMachine {
    public static final ParamKey MAGIC_MODULE = ParamKey.of("gtoceum_core.multiblock.stellar_forge.magic_module",
            "gtoceum_core.multiblock.stellar_forge.magic_module.desc");

    /** How far the explosion reaches when the forge fails. Tests make it smaller. */
    static int blastRadius = 100;
    /** Ticks after loading in which the forge only starts its recipe over, as its power network may still be joining. */
    static final int LOAD_GRACE = 100;

    private long safeUntil;

    public StellarForgeMachine(BlockEntityCreationInfo info) {
        super(info, new ForgeLogic(), GTORecipeDataKeys.STELLAR_CONTAINMENT_TIER);
    }

    @Override
    public void formStructure(String name) {
        super.formStructure(name);
        tier = switch (getCasingTier(GTORecipeDataKeys.STELLAR_CONTAINMENT_TIER)) {
            case 3 -> GTValues.MAX;
            case 2 -> GTValues.OpV;
            default -> GTValues.UXV;
        };
    }

    @Override
    public @Nullable GTRecipe doModifyRecipe(GTRecipe recipe) {
        var job = super.doModifyRecipe(recipe);
        if (job == null) return null;
        // A shorter recipe would make less mana. Recipes in a row make more of it instead.
        if (ManaRecipeCapability.hasTickMana(job)) return withManaBonus(job, getRecipeLogic().getConsecutiveRecipes());
        int shift = getRecipeLogic().getConsecutiveRecipes() > 0 ? 1 : 0;
        if (getLevel() != null && getLevel().dimension().equals(SpaceBody.SOLAR_SURFACE.surface())) shift++;
        if (shift == 0) return job;
        var scaled = job.copy();
        scaled.duration = Math.max(1, job.duration >> shift);
        return scaled;
    }

    static GTRecipe withManaBonus(GTRecipe job, int completed) {
        if (completed <= 0) return job;
        double bonus = Math.log(completed + Math.E);
        var scaled = job.copy();
        scaled.tickOutputs.computeIfPresent(ManaRecipeCapability.CAP, (capability, contents) -> contents.stream()
                .map(content -> new Content((long) (ManaRecipeCapability.CAP.of(content.content()) * bonus),
                        content.chance(), content.maxChance()))
                .toList());
        return scaled;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (getLevel() != null) safeUntil = getLevel().getGameTime() + LOAD_GRACE;
    }

    /** Containment fails: the recipe is lost and the forge explodes, through bedrock. */
    private void fail() {
        getRecipeLogic().resetRecipeLogic();
        if (!(getLevel() instanceof ServerLevel level)) return;
        var pos = getBlockPos();
        level.removeBlock(pos, false);
        LargeExplosion.sphere(level, pos, blastRadius, true);
    }

    /** Where other machines start a recipe over when they run out of power, the forge fails. */
    private static final class ForgeLogic extends RecoverableRecipeLogic {

        @Override
        protected void regressRecipe() {
            if (progress <= 0 || !(getMachine() instanceof StellarForgeMachine forge)) return;
            if (forge.getLevel() != null && forge.getLevel().getGameTime() < forge.safeUntil) progress = 1;
            else forge.fail();
        }
    }
}
