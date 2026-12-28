// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.space;

import cc.aoii.mineralogy.Atmospheres;
import cc.aoii.mineralogy.Atmospheres.Collection;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.machines.GTMultiMachines;
import dev.gtoceum.core.api.recipe.CoreRecipes;
import dev.gtoceum.core.api.recipe.DimensionRecords;
import dev.gtoceum.core.common.data.GTOMaterials;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import dev.gtoceum.core.common.machine.multiblock.electric.voidseries.VoidTransporterMachine;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;
import net.neoforged.neoforge.fluids.FluidStack;

import static com.gregtechceu.gtceu.api.fluids.store.FluidStorageKeys.GAS;
import static com.gregtechceu.gtceu.api.fluids.store.FluidStorageKeys.LIQUID;

/** Bind Mineralogy's collection sites to the installed worlds and the pack's machine types. */
public final class AtmosphericRecipes {
    private AtmosphericRecipes() {}

    public static void register() {
        for (var entry : Atmospheres.SURFACE) {
            var world = switch (entry.site()) {
                case FLAT -> VoidTransporterMachine.FLAT;
                case VOID -> VoidTransporterMachine.VOID;
                default -> destination(entry, false);
            };
            if (world != null) GTORecipeTypes.GAS_COLLECTOR_RECIPES.recipeBuilder(CoreRecipes.id(entry.name()))
                    .dimension(world).circuitMeta(entry.circuit()).outputFluids(sample(entry))
                    .EUt(entry.power()).duration(entry.ticks()).save(CoreRecipes.output());
        }
        for (var entry : Atmospheres.REMOTE) {
            var world = switch (entry.site()) {
                case EARTH -> Level.OVERWORLD;
                case NETHER -> Level.NETHER;
                case END -> Level.END;
                default -> throw new IllegalArgumentException("Missing dimension record for " + entry.site());
            };
            var builder = GTORecipeTypes.LARGE_GAS_COLLECTOR_RECIPES.recipeBuilder(CoreRecipes.id(entry.name()))
                    .notConsumable(DataComponentIngredient.of(true, DimensionRecords.stack(world)));
            if (entry.liquid()) builder.notConsumable(GTMultiMachines.VACUUM_FREEZER.asItem());
            else builder.circuitMeta(entry.circuit());
            builder.outputFluids(sample(entry)).EUt(entry.power()).duration(entry.ticks()).save(CoreRecipes.output());
        }
        for (var entry : Atmospheres.ORBIT) {
            var orbit = destination(entry, true);
            if (orbit == null) continue;
            var builder = GTORecipeTypes.SPACE_GAS_COLLECTOR_RECIPES.recipeBuilder(CoreRecipes.id(entry.name()))
                    .dimension(orbit).circuitMeta(entry.circuit());
            if (entry.liquid()) builder.notConsumable(GTMultiMachines.VACUUM_FREEZER.asItem());
            builder.outputFluids(sample(entry)).EUt(entry.power()).duration(entry.ticks()).save(CoreRecipes.output());
        }
    }

    private static ResourceKey<Level> destination(Collection entry, boolean orbit) {
        var body = SpaceBody.valueOf(entry.site().name());
        if (!body.installed()) return null;
        return orbit ? body.orbit() : body.surface();
    }

    private static FluidStack sample(Collection entry) {
        var fluid = switch (entry.sample()) {
            case AIR -> (entry.liquid() ? GTMaterials.LiquidAir : GTMaterials.Air).getFluid();
            case NETHER_AIR -> (entry.liquid() ? GTMaterials.LiquidNetherAir : GTMaterials.NetherAir).getFluid();
            case ENDER_AIR -> (entry.liquid() ? GTMaterials.LiquidEnderAir : GTMaterials.EnderAir).getFluid();
            case BARNARDA -> GTOMaterials.BarnardaAir.getFluid();
            case JUPITER -> GTOMaterials.JupiterAir.getFluid(entry.liquid() ? LIQUID : GAS);
            case GLACIO -> GTOMaterials.GlacioAir.getFluid(entry.liquid() ? LIQUID : GAS);
        };
        return new FluidStack(fluid, entry.amount());
    }
}
