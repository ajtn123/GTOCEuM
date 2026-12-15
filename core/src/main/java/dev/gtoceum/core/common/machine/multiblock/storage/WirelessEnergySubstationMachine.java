// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/storage/WirelessEnergySubstationMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: use Modern's expandable pattern and level-local providers linked by dimension repeaters.
// Save EU on the controller and expose the live tower summary through the grid command.
package dev.gtoceum.core.common.machine.multiblock.storage;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.api.multiblock.Predicates;
import com.gregtechceu.gtceu.api.multiblock.pattern.ExpandableMultiblockPatternBuilder;
import com.gregtechceu.gtceu.api.multiblock.pattern.IBlockPattern;
import com.gregtechceu.gtceu.common.machine.owner.MachineOwner;

import dev.gtoceum.core.api.machine.multiblock.TierCasings;
import dev.gtoceum.core.api.pattern.GTOPredicates;
import dev.gtoceum.core.common.block.WirelessTowerUnit;
import dev.gtoceum.core.common.data.GTOBlocks;
import dev.gtoceum.core.common.data.GTORecipeDataKeys;
import dev.gtoceum.core.common.wireless.energy.WirelessGrid;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntIntPair;
import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

import java.math.BigInteger;
import java.util.List;

import static com.gregtechceu.gtceu.api.multiblock.util.RelativeDirection.*;

public final class WirelessEnergySubstationMachine extends MultiblockControllerMachine implements WirelessGrid.Provider {
    private final WirelessGrid.Budget budget = new WirelessGrid.Budget();
    private BigInteger capacity = BigInteger.ZERO;
    private int supplyTier = -1;
    private long throughput;

    public WirelessEnergySubstationMachine(BlockEntityCreationInfo info) {
        super(info);
    }

    public static IBlockPattern structure(MultiblockMachineDefinition definition) {
        var units = BuiltInRegistries.BLOCK.stream().filter(WirelessTowerUnit.class::isInstance).toArray(Block[]::new);
        return ExpandableMultiblockPatternBuilder.start()
                .where('C', Predicates.controller(definition))
                .where('F', Predicates.blocks(GTOBlocks.WIRELESS_ENERGY_TOWER_FRAME.get()))
                .where('G', GTOPredicates.glass())
                .where('U', Predicates.air().or(Predicates.blocks(units)))
                .boundsProvider(WirelessEnergySubstationMachine::bounds)
                .constraintProvider(() -> List.of(IntIntPair.of(2, 19), IntIntPair.of(0, 0),
                        IntIntPair.of(1, 5), IntIntPair.of(1, 5), IntIntPair.of(0, 0), IntIntPair.of(2, 10)))
                .predicateProvider((pos, sizes) -> {
                    if (pos.equals(BlockPos.ZERO)) return 'C';
                    int faces = pos.getX() == 0 || pos.getX() == sizes.get(BACK.ordinal()) ? 1 : 0;
                    if (pos.getY() == 0 || pos.getY() == sizes.get(UP.ordinal())) faces++;
                    if (pos.getZ() == -sizes.get(LEFT.ordinal()) || pos.getZ() == sizes.get(RIGHT.ordinal())) faces++;
                    return faces >= 2 ? 'F' : faces == 1 ? 'G' : 'U';
                }).build();
    }

    /** The controller sits in the centre of the front bottom edge. Probe the three adjacent glass faces. */
    private static IntList bounds(Level level, BlockPos.MutableBlockPos pos, Direction front, Direction upwards) {
        Direction up = UP.getRelativeFacing(front, upwards);
        int half = edge(level, pos.relative(up), RIGHT.getRelativeFacing(front, upwards), 1, 5);
        int height = edge(level, pos, up, 2, 19);
        int depth = edge(level, pos, BACK.getRelativeFacing(front, upwards), 2, 10);
        if (half == 0 || height == 0 || depth == 0) return IntList.of();
        return IntArrayList.of(height, 0, half, half, 0, depth);
    }

    private static int edge(Level level, BlockPos origin, Direction direction, int min, int max) {
        for (int offset = min; offset <= max; offset++) {
            var pos = origin.relative(direction, offset);
            if (!level.hasChunkAt(pos)) break;
            if (level.getBlockState(pos).is(GTOBlocks.WIRELESS_ENERGY_TOWER_FRAME.get())) return offset;
        }
        return 0;
    }

    @Override
    public void formStructure(String name) {
        super.formStructure(name);
        if (!isFormed() || !(getLevel() instanceof ServerLevel level)) return;
        var glass = new TierCasings(GTORecipeDataKeys.GLASS_TIER);
        glass.read(getDefaultPatternState());
        var totals = new WirelessTowerUnit.Totals();
        for (var info : getDefaultPatternState().getCache().values()) {
            if (info.getBlockState().getBlock() instanceof WirelessTowerUnit unit) {
                totals.add(unit, glass.getTier(GTORecipeDataKeys.GLASS_TIER));
            }
        }
        supplyTier = totals.tier();
        throughput = totals.throughput();
        capacity = totals.capacity();
        WirelessGrid.get(level).connect(this);
    }

    @Override
    public void invalidateStructure(String name) {
        if (getLevel() instanceof ServerLevel level) WirelessGrid.get(level).disconnect(this);
        super.invalidateStructure(name);
    }

    @Override
    public void onUnload() {
        if (getLevel() instanceof ServerLevel level) WirelessGrid.get(level).disconnect(this);
        super.onUnload();
    }

    @Override public BlockPos position() { return getBlockPos(); }
    @Override public MachineOwner owner() {
        // A chunk can leave the live chunk map before the block entity receives onUnload.
        // Deny grid access in that interval without loading the chunk again.
        if (!(getLevel() instanceof ServerLevel level) || !isFormed() || isRemoved()) return null;
        var pos = getBlockPos();
        return level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null ? null : getOwner();
    }
    @Override public int tier() { return supplyTier; }
    @Override public long throughput() { return throughput; }
    @Override public BigInteger capacity() { return capacity; }
    @Override public WirelessGrid.Budget budget() { return budget; }
    @Override public BigInteger stored() { return getData(WirelessGrid.CHARGE); }

    @Override
    public void store(BigInteger amount) {
        setData(WirelessGrid.CHARGE, amount);
    }
}
