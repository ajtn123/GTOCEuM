// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 66e57625.
// Source: src/main/java/com/gtocore/common/machine/multiblock/generator/{AbstractPhotovoltaic,PhotovoltaicPowerStation,PhotovoltaicSailController}Machine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Compact rooftop arrays use Modern sky brightness, energy hatches and Stellaris solar power.
package dev.gtoceum.core.api.space;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.multiblock.util.RelativeDirection;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.registry.registrate.entry.MachineEntry;
import com.gregtechceu.gtceu.common.data.*;
import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;
import dev.gtoceum.core.common.data.translation.GTOMachineStories;
import dev.gtoceum.core.common.data.translation.GTOMachineTooltips;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import dev.gtoceum.core.api.machine.trait.CustomRecipeLogic;
import dev.gtoceum.core.api.pattern.Piece;
import dev.gtoceum.core.api.pattern.Structure;
import dev.gtoceum.core.api.pattern.Symbols;
import dev.gtoceum.core.api.recipe.CoreRecipes;
import dev.gtoceum.core.common.data.GTOBlocks;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.neoforged.fml.ModList;

import java.util.List;

import static com.gregtechceu.gtceu.api.machine.multiblock.PartAbility.*;
import static com.gregtechceu.gtceu.api.multiblock.Predicates.*;
import static dev.gtoceum.core.api.registry.MachineRegisterUtils.multiblock;

public final class Photovoltaics {
    private Photovoltaics() {}
    private static final boolean BOTANIA = ModList.get().isLoaded("botania");
    private static final Identifier MOTIF = Identifier.parse("botania:daybloom_motif");

    enum Array {
        ENERGETIC(1, GTValues.HV, "solid_steel"),
        PULSATING(4, GTValues.IV, "stable_titanium"),
        VIBRANT(16, GTValues.ZPM, "robust_tungstensteel");

        final int rate, tier;
        final String texture;
        final MachineEntry<MultiblockMachineDefinition> station, sail;

        Array(int rate, int tier, String texture) {
            this.rate = rate;
            this.tier = tier;
            this.texture = texture;
            station = register(false);
            sail = register(true);
        }

        private MachineEntry<MultiblockMachineDefinition> register(boolean orbital) {
            var casing = List.of(GTBlocks.CASING_STEEL_SOLID, GTBlocks.CASING_TITANIUM_STABLE,
                    GTBlocks.CASING_TUNGSTENSTEEL_ROBUST).get(ordinal());
            var panel = List.of(GTOBlocks.ENERGETIC_PHOTOVOLTAIC_BLOCK, GTOBlocks.PULSATING_PHOTOVOLTAIC_BLOCK,
                    GTOBlocks.VIBRANT_PHOTOVOLTAIC_BLOCK).get(ordinal());
            String id = name().toLowerCase(java.util.Locale.ROOT) +
                    (orbital ? "_photovoltaic_sail_controller" : "_photovoltaic_power_station");
            String model = "PG-" + (11 + ordinal());
            return multiblock(id, null, info -> new Station(info, rate, orbital)).nonYAxisRotation()
                    .tips(orbital ? GTOMachineStories.PhotovoltaicSailTooltips(model) : GTOMachineStories.PhotovoltaicPlantTooltips(model))
                    .tips(orbital ? GTOMachineTooltips.PhotovoltaicSailTooltips : GTOMachineTooltips.PhotovoltaicPlantTooltips)
                    .generator().noRecipeModifier().recipeTypes(GTRecipeTypes.DUMMY_RECIPES).block(casing)
                    .structure((MultiblockMachineDefinition def) -> {
                        var shell = blocks(casing.get()).or(abilities(OUTPUT_ENERGY).setExactLimit(1));
                        if (BOTANIA) shell = shell.or(abilities(IMPORT_ITEMS).setMaxGlobalLimited(1, 1));
                        if (orbital) shell = shell.or(abilities(IMPORT_FLUIDS).setExactLimit(1));
                        return Structure.root(Piece.start(RelativeDirection.RIGHT, RelativeDirection.UP, RelativeDirection.BACK)
                                .aisle("CCC", "C~C", "PPP").aisle("CCC", "CCC", "PPP").aisle("CCC", "CCC", "PPP").build())
                                .symbols(Symbols.create().where('P', blocks(panel.get())).where('C', shell)
                                        .where('~', controller(def))).build();
                    })
                    .workableCasingRenderer(GTCEu.id("block/casings/solid/machine_casing_" + texture),
                            GTCEu.id("block/multiblock/generator/large_steam_turbine")).register();
        }
    }

    public static void init() { Array.values(); }

    public static void recipes() {
        for (var array : Array.values()) {
            var panel = List.of(GTOBlocks.ENERGETIC_PHOTOVOLTAIC_BLOCK, GTOBlocks.PULSATING_PHOTOVOLTAIC_BLOCK,
                    GTOBlocks.VIBRANT_PHOTOVOLTAIC_BLOCK).get(array.ordinal());
            String id = array.name().toLowerCase(java.util.Locale.ROOT);
            GTORecipeTypes.ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id(id + "_photovoltaic_power_station"))
                    .inputItems(GTMachines.HULL[array.tier].asItem()).inputItems(panel.asItem(), 4)
                    .inputFluids(GTMaterials.SolderingAlloy, 576).outputItems(array.station.asItem())
                    .duration(400).EUt(GTValues.VA[array.tier]).save(CoreRecipes.output());
            GTORecipeTypes.ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id(id + "_photovoltaic_sail_controller"))
                    .inputItems(array.station.asItem()).inputItems(GTOBlocks.SPACE_STATION_CONTROL_CASING.asItem(), 2)
                    .inputFluids(GTMaterials.SolderingAlloy, 1152).outputItems(array.sail.asItem())
                    .duration(600).EUt(GTValues.VA[array.tier]).save(CoreRecipes.output());
        }
    }

    static final class Station extends ElectricMultiblockMachine implements CustomRecipeLogic.Holder {
        private final int rate;
        private final boolean sail;

        Station(BlockEntityCreationInfo info, int rate, boolean sail) {
            super(info, new CustomRecipeLogic(), machine -> 1);
            getRecipeLogic().setKeepSubscribing(true);
            this.rate = rate;
            this.sail = sail;
        }

        @Override
        public GTRecipe createCustomRecipe() {
            if (!(getLevel() instanceof ServerLevel level) || sail != SpaceBody.isOrbit(level.dimension())) return null;
            int base = rate * SpaceBody.solarPower(level.dimension()).orElse(0);
            var center = getBlockPos().relative(getFrontFacing().getOpposite()).above(2);
            if (base == 0 || !ProbeReceiver.clearSky(level, center, 1)) return null;
            // Lumen lacks skylight. Its own light is constant, but the roof must still be clear.
            int darkness = level.dimension() == SpaceBody.LUMEN.surface() ? 0 : level.getSkyDarken();
            int power = sail ? base * 16 : base * Math.max(0, 15 - darkness * 15 / 11);
            if (power == 0) return null;
            var builder = GTRecipeBuilder.ofRaw().duration(20);
            if (BOTANIA && hasMotifs()) {
                if (!ManaOutput.transfer(this, power, true)) {
                    idle(net.minecraft.network.chat.Component.translatable("gtoceum_core.space.mana_pool"));
                    return null;
                }
                builder.addData("solar_mana", power);
            } else {
                builder.EUt(-power);
            }
            if (sail) builder.inputFluids(GTMaterials.DistilledWater.getFluid(Math.max(1, base / 4)));
            return builder.build();
        }

        private boolean hasMotifs() {
            var motif = BuiltInRegistries.ITEM.getValue(MOTIF);
            return getParts().stream().anyMatch(part -> {
                if (!(part instanceof com.gregtechceu.gtceu.common.machine.multiblock.part.ItemBusPartMachine bus))
                    return false;
                var storage = bus.getInventory().storage;
                for (int i = 0; i < storage.getSlots(); i++) {
                    var stack = storage.getStackInSlot(i);
                    if (stack.is(motif) && stack.getCount() >= 64) return true;
                }
                return false;
            });
        }

        @Override
        public boolean onWorking() {
            if (!super.onWorking()) return false;
            int mana = getRecipeLogic().getLastRecipe().data.getIntOr("solar_mana", 0);
            return mana == 0 || BOTANIA && hasMotifs() && ManaOutput.transfer(this, mana, false);
        }
    }

    // Keep Botania types out of the classes loaded in standalone core.
    private static final class ManaOutput {
        static boolean transfer(Station station, int amount, boolean simulate) {
            var pos = station.getBlockPos().below(2);
            if (!(station.getLevel().getBlockEntity(pos) instanceof velrondevs.botania.api.mana.ManaPool pool)
                    || pool.isFull() || pool.getMaxMana() - pool.getCurrentMana() < amount) return false;
            if (!simulate) pool.receiveMana(amount);
            return true;
        }
    }
}
