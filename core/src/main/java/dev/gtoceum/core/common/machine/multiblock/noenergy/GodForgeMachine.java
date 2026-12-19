// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/machine/multiblock/noenergy/GodForgeMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Retain the upstream water cycle and graviton tiers. The ring animation moved to client.effect.GodForgeRing.
package dev.gtoceum.core.common.machine.multiblock.noenergy;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableMultiblockMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.PartAbility;
import com.gregtechceu.gtceu.api.multiblock.Predicates;
import com.gregtechceu.gtceu.api.multiblock.pattern.IBlockPattern;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.modifier.ModifierFunction;
import com.gregtechceu.gtceu.api.sync_system.annotations.SyncToClient;
import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;
import dev.gtoceum.core.api.machine.multiblock.*;
import dev.gtoceum.core.api.machine.trait.CustomRecipeLogic;
import dev.gtoceum.core.api.pattern.*;
import dev.gtoceum.core.common.data.GTOBlocks;
import dev.gtoceum.core.common.data.GTORecipeDataKeys;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;

import static dev.gtoceum.core.common.block.BlockMap.GRAVITONFLOWMAP;

public final class GodForgeMachine extends WorkableMultiblockMachine
        implements ITierCasingMachine, CustomRecipeLogic.Holder, IOwnRecipeModifier {
    private final TierCasings casings = new TierCasings(GTORecipeDataKeys.GRAVITON_FLOW_TIER);
    /** The graviton modulators' tier, for the colour of the beam. */
    @SyncToClient private int tier;

    public GodForgeMachine(BlockEntityCreationInfo info) { super(info, new CustomRecipeLogic()); }
    @Override public TierCasings getTierCasings() { return casings; }
    @Override public void formStructure(String name) {
        super.formStructure(name);
        casings.read(getPatternState(name));
        tier = casings.getTier(GTORecipeDataKeys.GRAVITON_FLOW_TIER);
        getSyncDataHolder().markClientSyncFieldDirty("tier");
    }

    public int gravitonTier() { return tier; }

    @Override public GTRecipe createCustomRecipe() {
        return GTRecipeBuilder.ofRaw().inputFluids(new FluidStack(Fluids.WATER, 100)).duration(20).build();
    }

    @Override public ModifierFunction getOwnModifier(GTRecipe recipe) { return ModifierFunction.IDENTITY; }

    public static IBlockPattern getStructure(MultiblockMachineDefinition definition) {
        return Structure.root(MultiBlockFileReader.piece("god_forge").build())
                .symbols(Symbols.create()
                        .where('~', Predicates.controller(definition))
                        .wherePart('A', Predicates.blocks(GTOBlocks.TRANSCENDENTALLY_AMPLIFIED_MAGNETIC_CONFINEMENT_CASING.get())
                                .or(Predicates.abilities(PartAbility.IMPORT_FLUIDS).setMaxGlobalLimited(1)))
                        .where('B', Predicates.blocks(GTOBlocks.SINGULARITY_REINFORCED_STELLAR_SHIELDING_CASING.get()))
                        .where('C', Predicates.blocks(GTOBlocks.CELESTIAL_MATTER_GUIDANCE_CASING.get()))
                        .where('D', Predicates.blocks(GTOBlocks.BOUNDLESS_GRAVITATIONALLY_SEVERED_STRUCTURE_CASING.get()))
                        .where('E', Predicates.blocks(GTOBlocks.TRANSCENDENTALLY_AMPLIFIED_MAGNETIC_CONFINEMENT_CASING.get()))
                        .where('F', Predicates.blocks(GTOBlocks.STELLAR_ENERGY_SIPHON_CASING.get()))
                        .where('G', GTOPredicates.tierBlock(GRAVITONFLOWMAP, GTORecipeDataKeys.GRAVITON_FLOW_TIER))
                        .where('H', Predicates.blocks(GTOBlocks.SPATIALLY_TRANSCENDENT_GRAVITATIONAL_LENS_BLOCK.get())))
                .build();
    }
}
