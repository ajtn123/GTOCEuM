// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/machine/multiblock/steam/LargeSteamSolarBoilerMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use a five-wide variable-depth collector and native output checks. A dry collector stalls.
package dev.gtoceum.core.common.machine.multiblock.steam;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableMultiblockMachine;
import com.gregtechceu.gtceu.api.multiblock.pattern.IBlockPattern;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.modifier.ModifierFunction;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.config.ConfigHolder;
import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;
import dev.gtoceum.core.api.machine.multiblock.IOwnRecipeModifier;
import dev.gtoceum.core.api.machine.trait.CustomRecipeLogic;
import dev.gtoceum.core.api.pattern.*;
import dev.gtoceum.core.common.data.GTOBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import static com.gregtechceu.gtceu.api.machine.multiblock.PartAbility.*;
import static com.gregtechceu.gtceu.api.multiblock.Predicates.*;
import static com.gregtechceu.gtceu.api.multiblock.util.RelativeDirection.*;

public final class LargeSteamSolarBoilerMachine extends WorkableMultiblockMachine
        implements CustomRecipeLogic.Holder, IOwnRecipeModifier {
    public LargeSteamSolarBoilerMachine(BlockEntityCreationInfo info) {
        super(info, new CustomRecipeLogic());
        // The sun coming out does not wake the boiler.
        getRecipeLogic().setKeepSubscribing(true);
    }

    public static IBlockPattern structure(MultiblockMachineDefinition definition) {
        var root = Piece.start(RIGHT, UP, BACK).aisle("aa~aa").portAfter(PortKey.OUT).build();
        var row = Piece.start(RIGHT, UP, BACK).aisle("abbba").portBefore(PortKey.IN).portAfter(PortKey.OUT).build();
        var back = Piece.start(RIGHT, UP, BACK).aisle("aaaaa").portBefore(PortKey.IN).build();
        return Structure.root(root).atPort(PortKey.OUT, Slot.tower(row, back, 3, 29))
                .symbols(Symbols.create().where('~', controller(definition))
                        .wherePart('a', blocks(GTBlocks.STEEL_HULL.get())
                                .or(abilities(IMPORT_FLUIDS).setMinGlobalLimited(1, 1))
                                .or(abilities(EXPORT_FLUIDS).setMinGlobalLimited(1, 1)))
                        .where('b', blocks(GTOBlocks.SOLAR_HEAT_COLLECTOR_PIPE_CASING.get()))).build();
    }

    public int sunlit() {
        if (!isFormed() || !getLevel().isBrightOutside()) return 0;
        int panels = 0;
        for (var entry : getDefaultPatternState().getCache().long2ObjectEntrySet()) {
            if (!entry.getValue().getBlockState().is(GTOBlocks.SOLAR_HEAT_COLLECTOR_PIPE_CASING.get())) continue;
            var above = BlockPos.of(entry.getLongKey()).above();
            if (getLevel().canSeeSky(above) && !getLevel().isRainingAt(above)) panels++;
        }
        return panels;
    }

    public static GTRecipe cycle(int panels) {
        if (panels <= 0) return null;
        int steam = 15 * panels * 20;
        int water = (int) Math.ceil((double) steam / ConfigHolder.INSTANCE.machines.largeBoilers.steamPerWater);
        return GTRecipeBuilder.ofRaw().duration(20).inputFluids(new FluidStack(Fluids.WATER, water))
                .outputFluids(GTMaterials.Steam.getFluid(steam)).build();
    }

    @Override public GTRecipe createCustomRecipe() { return cycle(sunlit()); }
    @Override public ModifierFunction getOwnModifier(GTRecipe recipe) { return ModifierFunction.IDENTITY; }
}
