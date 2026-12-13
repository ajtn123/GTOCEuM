// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore) at 4a309243:
// src/main/java/com/gtocore/common/machine/multiblock/electric/assembly/ComponentAssemblerMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core and built on the core's tier-casing multiblock for GregTech Modern 8.
// - Structure modules are not ported yet, so the casing tier cap stays at IV (the assembly module raises it to UV).
package dev.gtoceum.core.common.machine.multiblock.electric.assembly;

import dev.gtoceum.core.api.machine.multiblock.TierCasingMultiblockMachine;
import dev.gtoceum.core.api.machine.multiblock.TierCasings;
import dev.gtoceum.core.api.pattern.StructureModules;
import dev.gtoceum.core.common.data.GTORecipeDataKeys;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;

import net.minecraft.network.chat.Component;

import org.jetbrains.annotations.Nullable;

/**
 * The Component Assembler. Its component assembly casings set the highest casing tier its recipes may ask for, capped
 * at IV, or at UV with the assembly module.
 */
public class ComponentAssemblerMachine extends TierCasingMultiblockMachine {

    public static final String ASSEMBLY_MODULE = "gtoceum_core.multiblock.component_assembler.assembly";

    private int casingTier;

    public ComponentAssemblerMachine(BlockEntityCreationInfo info) {
        super(info, GTORecipeDataKeys.COMPONENT_ASSEMBLY_CASING_TIER);
    }

    public int getEffectiveCasingTier() {
        return casingTier;
    }

    @Override
    public void formStructure(String substructureName) {
        super.formStructure(substructureName);
        int cap = StructureModules.has(this, ASSEMBLY_MODULE) ? GTValues.UV : GTValues.IV;
        casingTier = Math.min(cap, getCasingTier(GTORecipeDataKeys.COMPONENT_ASSEMBLY_CASING_TIER));
    }

    @Override
    public void invalidateStructure(String name) {
        super.invalidateStructure(name);
        casingTier = 0;
    }

    @Override
    public @Nullable GTRecipe doModifyRecipe(GTRecipe recipe) {
        int required = recipe.data.getIntOr(GTORecipeDataKeys.COMPONENT_ASSEMBLY_CASING_TIER, 0);
        if (required > casingTier) {
            RecipeLogic.putFailureReason(this, recipe, Component.translatable(TierCasings.NOT_SATISFIED, required,
                    casingTier));
            return null;
        }
        return super.doModifyRecipe(recipe);
    }
}
