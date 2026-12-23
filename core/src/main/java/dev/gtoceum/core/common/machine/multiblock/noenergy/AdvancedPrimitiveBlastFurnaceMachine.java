// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/machine/multiblock/noenergy/AdvancedPrimitiveBlastFurnaceMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use tower slice counts, persisted heat and Modern item parallel matching.
package dev.gtoceum.core.common.machine.multiblock.noenergy;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.modifier.ModifierFunction;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import dev.gtoceum.core.api.machine.multiblock.IOwnRecipeModifier;
import dev.gtoceum.core.api.machine.multiblock.IParallelMachine;
import dev.gtoceum.core.api.machine.multiblock.NoEnergyMultiblockMachine;
import dev.gtoceum.core.api.pattern.ParamKey;
import dev.gtoceum.core.api.pattern.Structure;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import java.util.HashSet;
import java.util.Set;

public final class AdvancedPrimitiveBlastFurnaceMachine extends NoEnergyMultiblockMachine
        implements IOwnRecipeModifier, IParallelMachine {
    private static final String KEY = "gtoceum_core.multiblock.leap_forward_one_blast_furnace.layers";
    public static final ParamKey LAYERS = ParamKey.of(KEY, KEY + ".desc");
    @SaveField private int temperature = 298;
    private int layers;
    private final Set<BlockPos> chamber = new HashSet<>();
    private AABB bounds;

    public AdvancedPrimitiveBlastFurnaceMachine(BlockEntityCreationInfo info) { super(info); }

    @Override public void formStructure(String name) {
        super.formStructure(name);
        layers = Structure.towerLayers(this);
        chamber.clear();
        bounds = null;
        for (var entry : getPatternState(name).getCellPredicates().long2ObjectEntrySet()) {
            if (!entry.getValue().isAir()) continue;
            var pos = BlockPos.of(entry.getLongKey());
            chamber.add(pos);
            bounds = bounds == null ? new AABB(pos) : bounds.minmax(new AABB(pos));
        }
    }

    @Override public void invalidateStructure(String name) {
        super.invalidateStructure(name);
        layers = 0;
        chamber.clear();
        bounds = null;
    }

    @Override public void onLoad() {
        super.onLoad();
        if (!isRemote()) subscribeServerTick(() -> {
            boolean active = isFormed() && getRecipeLogic().isWorking();
            int next = Math.clamp(temperature + (active ? 1 : -2), 298, 2000);
            if (next != temperature) {
                temperature = next;
                setChanged();
            }
            if (active && bounds != null && getOffsetTimer() % 40 == 0 && getLevel() instanceof ServerLevel level) {
                var job = getRecipeLogic().getLastRecipe();
                if (job == null) return;
                for (var entity : level.getEntitiesOfClass(LivingEntity.class, bounds)) {
                    if (BlockPos.betweenClosedStream(entity.getBoundingBox().deflate(1e-7)).anyMatch(chamber::contains))
                        entity.hurtServer(level, level.damageSources().inFire(), 5 * job.parallels);
                }
            }
        });
    }

    public int temperature() { return temperature; }
    public static double durationFactor(int kelvin) { return Math.min(1, 400.0 / kelvin); }
    public static int parallelFactor(int kelvin) { return Math.max(1, kelvin / 500); }
    @Override public long getParallelLimit() { return 2L * layers * parallelFactor(temperature); }
    @Override public ModifierFunction getOwnModifier(GTRecipe recipe) {
        return IParallelMachine.PARALLEL.getModifier(this, recipe).andThen(
                ModifierFunction.builder().durationMultiplier(durationFactor(temperature)).build());
    }
}
