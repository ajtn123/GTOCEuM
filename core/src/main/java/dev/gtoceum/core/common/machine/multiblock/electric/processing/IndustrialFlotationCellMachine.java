// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/electric/processing/IndustrialFlotationCellMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core and built on the core's cross-recipe multiblock for GregTech Modern 8,
//   with its overclock factor of 0.25 as GregTech's perfect overclock after the hatch parallel.
// - The flotation extension enables eight concurrent recipes. A screwdriver toggles duplicate jobs.
package dev.gtoceum.core.common.machine.multiblock.electric.processing;

import dev.gtoceum.core.api.machine.multiblock.CrossRecipeMultiblockMachine;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import dev.gtoceum.core.api.machine.multiblock.IOwnRecipeModifier;
import dev.gtoceum.core.api.machine.multiblock.IParallelMachine;
import dev.gtoceum.core.api.machine.multiblock.ThreadedRecipeLogic;
import dev.gtoceum.core.api.pattern.ParamKey;
import dev.gtoceum.core.api.pattern.StructureModules;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.utils.ExtendedUseOnContext;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.modifier.ModifierFunction;
import com.gregtechceu.gtceu.common.data.GTRecipeModifiers;

/** The Industrial Flotation Cell: its Parallel Hatch's parallels, with perfect overclocking. */
public final class IndustrialFlotationCellMachine extends CrossRecipeMultiblockMachine
        implements IOwnRecipeModifier, ThreadedRecipeLogic.ThreadPolicy {
    public static final ParamKey EXTENSION = ParamKey.of("gtoceum_core.multiblock.industrial_flotation_cell.extension",
            "gtoceum_core.multiblock.industrial_flotation_cell.extension.desc");
    @SaveField private boolean repeated = true;

    @Override public int threadLimit() { return StructureModules.has(this, EXTENSION.nameKey()) ? 8 : 1; }
    @Override public boolean allowRepeatedRecipes() { return repeated && threadLimit() > 1; }

    @Override
    protected InteractionResult onScrewdriverClick(ExtendedUseOnContext context) {
        if (threadLimit() == 1) return super.onScrewdriverClick(context);
        if (!isRemote() && context.getPlayer() != null) {
            repeated = !repeated;
            setChanged();
            getRecipeLogic().updateTickSubscription();
            context.getPlayer().sendOverlayMessage(Component.translatable("gtoceum_core.flotation.repeat",
                    Component.translatable(repeated ? "options.on" : "options.off")));
        }
        return InteractionResult.SUCCESS;
    }

    public IndustrialFlotationCellMachine(BlockEntityCreationInfo info) {
        super(info, ElectricMultiblockMachine::getHatchParallel);
    }

    @Override
    public ModifierFunction getOwnModifier(GTRecipe recipe) {
        return r -> {
            GTRecipe modified = IParallelMachine.PARALLEL_OR_HATCH.getModifier(this, r).apply(r);
            if (modified == null) return null;
            return GTRecipeModifiers.OC_PERFECT_SUBTICK.getModifier(this, modified).apply(modified);
        };
    }
}
