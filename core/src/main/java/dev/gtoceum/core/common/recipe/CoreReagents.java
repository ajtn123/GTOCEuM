// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.recipe;

import cc.aoii.chemistry.recipe.*;
import com.gregtechceu.gtceu.api.registry.registrate.entry.GTRecipeTypeEntry;
import com.gregtechceu.gtceu.api.registry.registrate.entry.MaterialRegistryEntry;
import com.gregtechceu.gtceu.api.registry.registrate.entry.TagPrefixEntry;
import dev.gtoceum.core.api.data.tag.GTOTagPrefix;
import dev.gtoceum.core.common.data.GTOItems;
import dev.gtoceum.core.common.data.GTOMaterials;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import net.minecraft.world.item.Item;

/** Resolve on recipe reload, after registration. No registry-name lookup or early access to the pack's holders. */
public enum CoreReagents implements
        Electroplating.Inputs,
        MembraneProcessing.Inputs,
        RareEarthProcessing.Inputs {
    INSTANCE;

    @Override public GTRecipeTypeEntry engravingArray() {
        return GTORecipeTypes.DIMENSIONAL_FOCUS_ENGRAVING_ARRAY_RECIPES;
    }

    @Override public TagPrefixEntry nanites() { return GTOTagPrefix.NANITES; }

    @Override public MaterialRegistryEntry amberGoldNanoFusilli() { return GTOMaterials.AmberGoldNanoFusilli; }
    @Override public MaterialRegistryEntry amprosium() { return GTOMaterials.Amprosium; }
    @Override public MaterialRegistryEntry cryolite() { return GTOMaterials.Cryolite; }
    @Override public MaterialRegistryEntry eschericiaColi() { return GTOMaterials.EschericiaColi; }
    @Override public MaterialRegistryEntry etchedCarbonNanotube() { return GTOMaterials.EtchedCarbonNanotube; }
    @Override public MaterialRegistryEntry nanoGoldDepositedCarbonNanotube() {
        return GTOMaterials.NanoGoldDepositedCarbonNanotube;
    }
    @Override public MaterialRegistryEntry tritiumNanonetLayer() { return GTOMaterials.TritiumNanonetLayer; }

    @Override public Item nafion() { return GTOItems.NAFION.asItem(); }
}
