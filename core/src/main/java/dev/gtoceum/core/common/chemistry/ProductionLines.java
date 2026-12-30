// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.chemistry;

import cc.aoii.chemistry.machine.structure.PlantParts.Hatch;
import cc.aoii.chemistry.machine.structure.ProductionSection;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.machine.multiblock.CoilWorkableElectricMultiblockMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableElectricMultiblockMachine;
import com.gregtechceu.gtceu.api.multiblock.pattern.BlockPattern;
import com.gregtechceu.gtceu.api.multiblock.pattern.PatternState;
import com.gregtechceu.gtceu.api.multiblock.util.BlockInfo;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.api.recipe.modifier.ModifierFunction;
import com.gregtechceu.gtceu.api.recipe.modifier.RecipeModifierList;
import com.gregtechceu.gtceu.api.registry.registrate.builder.MultiblockMachineBuilder;
import com.gregtechceu.gtceu.common.data.GTRecipeModifiers;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import com.gregtechceu.gtceu.common.machine.GTMachineInstanceFactories;
import dev.gtoceum.core.api.machine.multiblock.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.Arrays;
import java.util.List;

import static com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine.DEFAULT_STRUCTURE;
import static dev.gtoceum.core.api.machine.multiblock.ProductionLineLogic.Layout.*;

/** Retain the GT8 hosts' original behavior until the entire paid layout matches. */
public final class ProductionLines {
    private ProductionLines() {}

    public static void cracker(MultiblockMachineBuilder<CoilWorkableElectricMultiblockMachine> builder) {
        var nativePattern = builder.getProperties().patterns().get(DEFAULT_STRUCTURE);
        var standard = builder.getProperties().recipeModifier();
        var display = builder.getProperties().additionalDisplay();
        var bank = new RecipeModifierList(IParallelMachine.PARALLEL_OR_HATCH,
                CoilMultiblockMachine.CRACKER_OVERCLOCK, GTRecipeModifiers.BATCH_MODE);
        var hub = threadedModifiers();
        builder.machine(Cracker::new)
                .recipeType(GTRecipeTypes.PYROLYSE_RECIPES)
                .pattern(host -> new LinePattern((BlockPattern) nativePattern.apply(host),
                        section(host, Hatch.CRACKING_BANK, ProductionSection.CRACKING_BANK),
                        section(host, Hatch.PYROLYSIS_SECTION, ProductionSection.PYROLYSIS_SECTION)))
                .recipeModifier((machine, recipe) -> {
                    var line = (Cracker) machine;
                    if (!line.hub() && recipe.getType() != GTRecipeTypes.CRACKING_RECIPES.get())
                        return ModifierFunction.NULL;
                    var modifier = switch (line.layout()) {
                        case HUB -> hub;
                        case BANK -> bank;
                        default -> standard;
                    };
                    return modifier.getModifier(machine, recipe);
                })
                .recipeRecovery((machine, recipe) -> ((Cracker) machine).hub() ?
                        MufflerRecovery.tinyDust(machine, recipe) : ItemStack.EMPTY)
                .additionalDisplay((machine, sync) -> ((Cracker) machine).hub() ?
                        List.of() : display.getAdditionalWidgets(machine, sync))
                .tooltips(Component.translatable("gtoceum_core.lines.cracker"));
    }

    public static void bath(MultiblockMachineBuilder<WorkableElectricMultiblockMachine> builder) {
        var nativePattern = builder.getProperties().patterns().get(DEFAULT_STRUCTURE);
        var standard = builder.getProperties().recipeModifier();
        var washing = threadedModifiers();
        builder.machine(info -> {
                    var machine = new Bath(info);
                    return GTMachineInstanceFactories.attachBathRenderer(machine, () -> !machine.upgraded());
                })
                .pattern(host -> new LinePattern((BlockPattern) nativePattern.apply(host),
                        section(host, Hatch.WASHING_SECTION, ProductionSection.WASHING_SECTION)))
                .recipeModifier((machine, recipe) -> (((Bath) machine).upgraded() ? washing : standard)
                        .getModifier(machine, recipe))
                .tooltips(Component.translatable("gtoceum_core.lines.washer"));
    }

    private static RecipeModifierList threadedModifiers() {
        return new RecipeModifierList(IParallelMachine.PARALLEL, GTRecipeModifiers.OC_NON_PERFECT_SUBTICK,
                GTRecipeModifiers.BATCH_MODE);
    }

    private static final class Cracker extends CoilCrossRecipeMultiblockMachine {
        Cracker(BlockEntityCreationInfo info) {
            super(info, new ProductionLineLogic(), machine -> ((Cracker) machine).hub() ?
                    machine.getCoilParallel() : machine.getHatchParallel());
        }

        ProductionLineLogic.Layout layout() {
            return getRecipeLogic() instanceof ProductionLineLogic line ? line.layout() : STANDARD;
        }

        boolean hub() { return layout() == HUB; }

        @Override
        public GTRecipeType[] getRecipeTypes() {
            return hub() ? super.getRecipeTypes() : new GTRecipeType[] { GTRecipeTypes.CRACKING_RECIPES.get() };
        }

        @Override
        public GTRecipeType getRecipeType() {
            return hub() ? super.getRecipeType() : GTRecipeTypes.CRACKING_RECIPES.get();
        }

        @Override
        public void cycleActiveRecipeType() {
            if (hub()) super.cycleActiveRecipeType();
        }
    }

    private static final class Bath extends CrossRecipeMultiblockMachine {
        Bath(BlockEntityCreationInfo info) {
            super(info, new ProductionLineLogic(), ElectricMultiblockMachine::getHatchParallel);
        }

        boolean upgraded() {
            return ((ProductionLineLogic) getRecipeLogic()).layout() == WASHING;
        }
    }

    private record Section(MachineDefinition fitting, BlockPattern.Layout layout, boolean horizontal) {}

    private static Section section(MultiblockMachineDefinition host, Hatch key, ProductionSection shape) {
        var fitting = CorePlants.INSTANCE.hatch(key);
        return new Section(fitting, new BlockPattern.Layout(fitting.getDescriptionId(), CorePlants.section(shape, host)),
                key != Hatch.CRACKING_BANK);
    }

    /** The cell behind each controller is required in every layout, including the original. A change
     * there invalidates GT's normal cache. A basic machine never scans the distant cells of a larger one. */
    private static final class LinePattern extends BlockPattern {
        private final List<Section> sections;
        private final List<Layout> layouts;

        LinePattern(BlockPattern base, Section... choices) {
            super(base.getSlices(), base.getSliceStrategy(), base.getDimensions(), base.getDirections(),
                    base.getOffset(), null, base.getPredicates(), (char) 0);
            sections = List.of(choices);
            layouts = Arrays.stream(choices).map(Section::layout).toList();
        }

        @Override public List<Layout> getAlternateLayouts() { return layouts; }

        @Override
        public boolean checkPatternAt(Level level, PatternState state, BlockPos center, Direction front,
                                      Direction upwards, boolean flipped) {
            var socket = center.relative(front.getOpposite());
            var behind = level.getBlockState(socket);
            BlockPattern selected = null;
            for (var section : sections) {
                if (behind.is(section.fitting.getBlock()) && (!section.horizontal || front.getAxis().isHorizontal())) {
                    selected = section.layout.pattern();
                    break;
                }
            }
            boolean valid = selected == null ? super.checkPatternAt(level, state, center, front, upwards, flipped)
                    : selected.checkPatternAt(level, state, center, front, upwards, flipped);
            // Failed checks stop at the first mismatch, often before reaching the socket.
            // Keep watching it so installing a fitting can switch layouts without a second block change.
            if (!valid) state.getCache().putIfAbsent(socket.asLong(), new BlockInfo(behind));
            return valid;
        }
    }
}
