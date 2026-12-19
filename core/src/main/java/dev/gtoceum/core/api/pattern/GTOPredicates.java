// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/api/pattern/GTOPredicates.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core and written against GregTech Modern 8's predicates.
// - The tier blocks accept any block of their map. GregTech Modern 8's predicates hold no match data, so a machine
//   that needs the tier finds it when its structure forms (TierCasingMultiblockMachine); mixed tiers are not
//   reported as an issue while the structure is checked.
// - The mana amplifier hatches are left out of autoGCYMAbilities until the mana machines are ported.
// - ABS casings and lamps are listed here: the core's BlockMap does not hold them.
// - The rotor holder predicates check the holder's tier and that the block in front of it is air, as GregTech's large
//   turbines do. GregTech Modern 8's predicates set no facing, so the preview does not turn the holders, and the
//   wider rotor clearance GTOCore checks is left to the rotor holder.
// - Left out until what they need is ported: the wireless energy, fission, data block and DTPF coil predicates.
// - Position recording remembers the key of its predicate: GregTech Modern 8's predicates hold no match data, so
//   recordedPositions finds the cells in the formed structure's pattern state.
// - blockDirection resolves the vertical directions only: GregTech Modern 8's predicates cannot see the controller's
//   facing, and a horizontal direction turns with it.
// - The ME storage and crafting storage core predicates match the blocks the core's AE2 integration registers.
package dev.gtoceum.core.api.pattern;

import com.gregtechceu.gtceu.api.block.MetaMachineBlock;
import com.gregtechceu.gtceu.api.capability.recipe.EURecipeCapability;
import com.gregtechceu.gtceu.api.data.chemical.material.Material;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.PartAbility;
import com.gregtechceu.gtceu.api.multiblock.error.PartAbilityError;
import com.gregtechceu.gtceu.api.multiblock.pattern.PatternState;
import com.gregtechceu.gtceu.api.multiblock.util.RelativeDirection;
import com.gregtechceu.gtceu.api.multiblock.MultiPredicate;
import com.gregtechceu.gtceu.api.multiblock.Predicates;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.api.registry.registrate.entry.GTRecipeTypeEntry;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.machine.multiblock.part.RotorHolderPartMachine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.api.machine.part.GTOPartAbility;
import dev.gtoceum.core.common.block.BlockMap;
import dev.gtoceum.core.common.data.GTOBlocks;

import com.google.common.collect.MapMaker;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

import static com.gregtechceu.gtceu.api.multiblock.Predicates.abilities;

public final class GTOPredicates {

    private GTOPredicates() {}

    /** {@code predicate}, or up to two of GregTech's ME fluid input hatches, which are of no size its abilities name. */
    public static MultiPredicate orMEFluidInput(MultiPredicate predicate) {
        if (!net.neoforged.fml.ModList.get().isLoaded("ae2")) return predicate;
        return predicate.or(Predicates.machines(
                com.gregtechceu.gtceu.common.data.machines.GTAEMachines.FLUID_IMPORT_HATCH_ME.get(),
                com.gregtechceu.gtceu.common.data.machines.GTAEMachines.STOCKING_IMPORT_HATCH_ME.get())
                .setMaxGlobalLimited(2));
    }

    public static MultiPredicate glass() {
        return tierBlock(BlockMap.GLASSMAP);
    }

    public static MultiPredicate machineCasing() {
        return tierBlock(BlockMap.MACHINECASINGMAP);
    }

    public static MultiPredicate integralFramework() {
        return tierBlock(BlockMap.INTEGRALFRAMEWORKMAP);
    }

    public static MultiPredicate hermeticCasing() {
        return tierBlock(BlockMap.HERMETIC_CASING);
    }

    public static MultiPredicate absBlocks() {
        return Predicates.blocks("ABS casings", GTOBlocks.ABS_BLACK_CASING.get(), GTOBlocks.ABS_BLUE_CASING.get(),
                GTOBlocks.ABS_BROWN_CASING.get(), GTOBlocks.ABS_GREEN_CASING.get(), GTOBlocks.ABS_GREY_CASING.get(),
                GTOBlocks.ABS_LIME_CASING.get(), GTOBlocks.ABS_ORANGE_CASING.get(), GTOBlocks.ABS_RED_CASING.get(),
                GTOBlocks.ABS_WHITE_CASING.get(), GTOBlocks.ABS_YELLOW_CASING.get(), GTOBlocks.ABS_CYAN_CASING.get(),
                GTOBlocks.ABS_MAGENTA_CASING.get(), GTOBlocks.ABS_PINK_CASING.get(), GTOBlocks.ABS_PURPLE_CASING.get(),
                GTOBlocks.ABS_LIGHT_BULL_CASING.get(), GTOBlocks.ABS_LIGHT_GREY_CASING.get());
    }

    public static MultiPredicate light() {
        return Predicates.blocks("Lamps", GTBlocks.LAMPS.values().stream().map(entry -> (Block) entry.get())
                .toArray(Block[]::new));
    }

    /** An ability's registered blocks and additional blocks as one counted predicate. */
    public static MultiPredicate abilityBlocks(PartAbility ability, Block... additionalBlocks) {
        List<Block> blocks = new ArrayList<>(ability.getAllBlocks());
        blocks.addAll(List.of(additionalBlocks));
        return Predicates.blocks(ability.getName(), blocks.toArray(Block[]::new));
    }

    public static MultiPredicate autoIOAbilities(GTRecipeType... recipeType) {
        return Predicates.autoAbilities(recipeType, false, false, true, true, true, true);
    }

    public static MultiPredicate autoLaserAbilities(GTRecipeType... recipeType) {
        MultiPredicate predicate = Predicates.autoAbilities(recipeType, false, false, true, true, true, true);
        for (GTRecipeType type : recipeType) {
            if (type.getMaxInputs(EURecipeCapability.CAP) > 0) {
                predicate = predicate
                        .or(abilities(PartAbility.INPUT_ENERGY).setMaxGlobalLimited(2).setPreviewCount(0))
                        .or(abilities(PartAbility.INPUT_LASER).setMaxGlobalLimited(2).setPreviewCount(1));
                break;
            } else if (type.getMaxOutputs(EURecipeCapability.CAP) > 0) {
                predicate = predicate
                        .or(abilities(PartAbility.OUTPUT_ENERGY).setMaxGlobalLimited(2).setPreviewCount(0))
                        .or(abilities(PartAbility.OUTPUT_LASER).setMaxGlobalLimited(2).setPreviewCount(1));
                break;
            }
        }
        return predicate;
    }

    public static MultiPredicate autoGCYMAbilities(GTRecipeType... recipeType) {
        var predicate = Predicates.autoAbilities(recipeType, false, false, true, true, true, true)
                .or(abilities(PartAbility.INPUT_ENERGY).setMinGlobalLimited(1).setMaxGlobalLimited(8)
                        .setPreviewCount(1))
                .or(abilities(GTOPartAbility.ACCELERATE_HATCH).setMaxGlobalLimited(1));
        return withResearch(predicate, recipeType);
    }

    public static MultiPredicate autoAccelerateAbilities(GTRecipeType... recipeType) {
        var predicate = Predicates.autoAbilities(recipeType)
                .or(abilities(GTOPartAbility.ACCELERATE_HATCH).setMaxGlobalLimited(1));
        return withResearch(predicate, recipeType);
    }

    public static MultiPredicate autoThreadLaserAbilities(GTRecipeType... recipeType) {
        return autoLaserAbilities(recipeType)
                .or(abilities(GTOPartAbility.THREAD_HATCH).setMaxGlobalLimited(1))
                .or(abilities(GTOPartAbility.OVERCLOCK_HATCH).setMaxGlobalLimited(1))
                .or(abilities(GTOPartAbility.ACCELERATE_HATCH).setMaxGlobalLimited(1));
    }

    public static MultiPredicate autoSpaceMachineAbilities(GTRecipeType... recipeType) {
        return autoGCYMAbilities(recipeType)
                .or(abilities(PartAbility.INPUT_LASER).setMaxGlobalLimited(2))
                .or(abilities(GTOPartAbility.THREAD_HATCH).setMaxGlobalLimited(1))
                .or(abilities(GTOPartAbility.OVERCLOCK_HATCH).setMaxGlobalLimited(1))
                .or(abilities(GTOPartAbility.ACCELERATE_HATCH).setMaxGlobalLimited(1));
    }

    // GTOCore passes its recipe type fields, which are registry entries in GregTech Modern 8
    public static MultiPredicate autoIOAbilities(GTRecipeTypeEntry... recipeType) {
        return autoIOAbilities(types(recipeType));
    }

    public static MultiPredicate autoLaserAbilities(GTRecipeTypeEntry... recipeType) {
        return autoLaserAbilities(types(recipeType));
    }

    public static MultiPredicate autoGCYMAbilities(GTRecipeTypeEntry... recipeType) {
        return autoGCYMAbilities(types(recipeType));
    }

    public static MultiPredicate autoAccelerateAbilities(GTRecipeTypeEntry... recipeType) {
        return autoAccelerateAbilities(types(recipeType));
    }

    public static MultiPredicate autoThreadLaserAbilities(GTRecipeTypeEntry... recipeType) {
        return autoThreadLaserAbilities(types(recipeType));
    }

    public static MultiPredicate autoSpaceMachineAbilities(GTRecipeTypeEntry... recipeType) {
        return autoSpaceMachineAbilities(types(recipeType));
    }

    private static GTRecipeType[] types(GTRecipeTypeEntry... entries) {
        GTRecipeType[] types = new GTRecipeType[entries.length];
        for (int i = 0; i < entries.length; i++) types[i] = entries[i].get();
        return types;
    }

    private static MultiPredicate withResearch(MultiPredicate predicate, GTRecipeType... recipeType) {
        for (GTRecipeType type : recipeType) {
            if (type.isHasResearchSlot()) {
                predicate = predicate.or(abilities(PartAbility.OPTICAL_DATA_RECEPTION).setMaxGlobalLimited(1));
            }
        }
        return predicate;
    }

    /** The blocks of a tier map, lowest tier first. */
    public static MultiPredicate tierBlock(Int2ObjectMap<Supplier<?>> map) {
        Block[] blocks = map.int2ObjectEntrySet().stream()
                .sorted(Comparator.comparingInt(Int2ObjectMap.Entry::getIntKey))
                .map(entry -> (Block) entry.getValue().get())
                .toArray(Block[]::new);
        return Predicates.blocks("Tier blocks", blocks)
                .addTooltips(Component.translatable("gtocore.machine.pattern.error.tier"));
    }

    /** GTOCore's tierBlock(map, key): the key names the tier in the recipe data and is not needed to match. */
    public static MultiPredicate tierBlock(Int2ObjectMap<Supplier<?>> map, String tierKey) {
        return tierBlock(map);
    }

    /** A frame of the material, or a pipe framed with it. */
    public static MultiPredicate frame(Material frameMaterial) {
        return Predicates.frames(frameMaterial);
    }

    /** A frame of the material an entry registers, read when the structure is built. */
    public static MultiPredicate frame(Supplier<? extends Material> frameMaterial) {
        return frame(frameMaterial.get());
    }

    /** A rotor holder of at least the tier, with air in front of it. */
    public static MultiPredicate RotorBlock(int tier, RelativeDirection direction) {
        return rotorHolder(tier);
    }

    /** A rotor holder of at least the tier, with air in front of it, facing away from the turbine's centre. */
    public static MultiPredicate RotorBlockFacingOutwards(int tier) {
        return rotorHolder(tier);
    }

    private static MultiPredicate rotorHolder(int tier) {
        Block[] blocks = PartAbility.ROTOR_HOLDER.getAllBlocks().stream()
                .filter(block -> block instanceof MetaMachineBlock machine && machine.getDefinition().getTier() >= tier)
                .toArray(Block[]::new);
        return Predicates.builder("RotorHolder")
                .predicate(ctx -> MetaMachine.getMachine(ctx.level(), ctx.pos()) instanceof RotorHolderPartMachine holder &&
                        holder.getTier() >= tier &&
                        ctx.level().getBlockState(ctx.pos().relative(holder.getFrontFacing())).isAir())
                .errorFunction(ctx -> new PartAbilityError(ctx.pos(), PartAbility.ROTOR_HOLDER))
                .blocks(blocks)
                .contents(builder -> builder.append(PartAbility.ROTOR_HOLDER.getName()))
                .toMultiPredicate()
                .addTooltips(Component.translatable("gtceu.multiblock.pattern.clear_amount_3"));
    }

    /** The keys of the predicates {@link #recordPosition} made, by identity. */
    private static final Map<MultiPredicate, String> RECORDED = new MapMaker().weakKeys().makeMap();

    /**
     * Matches what {@code original} matches. After a structure check, {@link #recordedPositions} gives the positions
     * it was tested against.
     */
    public static MultiPredicate recordPosition(String key, MultiPredicate original) {
        // A pattern keeps no predicate for the cells that accept anything, so those get one of their own.
        var recorded = original.isAny() ?
                Predicates.builder("Recorded " + key).predicate(ctx -> true).toMultiPredicate() : original.deepCopy();
        RECORDED.put(recorded, key);
        return recorded;
    }

    /** The positions of a checked structure that {@link #recordPosition} marked with the key. */
    public static Set<BlockPos> recordedPositions(PatternState state, String key) {
        Set<BlockPos> positions = new HashSet<>();
        for (var cell : state.getCellPredicates().long2ObjectEntrySet()) {
            if (key.equals(RECORDED.get(cell.getValue()))) positions.add(BlockPos.of(cell.getLongKey()));
        }
        return positions;
    }

    /**
     * A block whose facing property points in a structure-relative direction. Only the vertical directions resolve:
     * they stay the same for every horizontal controller, while a horizontal direction turns with the controller's
     * facing, which GregTech Modern 8's predicates cannot see.
     */
    public static MultiPredicate blockDirection(Block block, RelativeDirection direction) {
        Direction facing = direction.getDefaultFacing();
        if (facing.getAxis() != Direction.Axis.Y) {
            throw new IllegalArgumentException("blockDirection resolves UP and DOWN only until a predicate can read " +
                    "the controller's facing");
        }
        return Predicates.builder("BlockDirection")
                .predicate(ctx -> ctx.state().is(block) && ctx.state().hasProperty(BlockStateProperties.FACING) &&
                        ctx.state().getValue(BlockStateProperties.FACING) == facing)
                .blocks(block)
                .toMultiPredicate();
    }

    /** The ME storage cores, for GTOCore's ME Storage tower. */
    public static MultiPredicate MEStorageCore() {
        return registeredBlocks("ME Storage Cores", "t%d_me_storage_core");
    }

    /** The crafting storage cores, for GTOCore's ME crafting computer. */
    public static MultiPredicate craftingStorageCore() {
        return registeredBlocks("Crafting Storage Cores", "t%d_crafting_storage_core");
    }

    /**
     * The five tiered blocks the AE2 integration registers under these names. They are looked up in the block
     * registry, so the predicate is empty without the AE2 fork.
     */
    private static MultiPredicate registeredBlocks(String name, String format) {
        List<Block> blocks = new ArrayList<>();
        for (int tier = 1; tier <= 5; tier++) {
            BuiltInRegistries.BLOCK.getOptional(GtoceumCore.id(format.formatted(tier)))
                    .ifPresent(blocks::add);
        }
        return Predicates.blocks(name, blocks);
    }

    /** The names of GTOCore's recorded positions. */
    public static final class DataKeys {

        public static final String BLAST_FURNACE_HEAT = "blastFurnaceHeat";
        public static final String CYAN = "cyan";
        public static final String MAGENTA = "magenta";
        public static final String YELLOW = "yellow";
        public static final String BLACK = "black";
        public static final String WHITE = "white";
        public static final String A = "a";
        public static final String B = "b";
        public static final String C = "c";
        public static final String HIGH_TEMP_INTERFACE = "highTempInterface";
        public static final String LOW_TEMP_INTERFACE = "lowTempInterface";

        private DataKeys() {}
    }
}
