// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 66e57625.
// Source: src/main/java/com/gtocore/common/machine/multiblock/electric/DigestionTankMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use Modern coil checks and fluid render, and mark the active pool with steam particles.
package dev.gtoceum.core.common.machine.multiblock.electric;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import dev.gtoceum.core.api.machine.multiblock.RecordedFluid;
import dev.gtoceum.core.api.pattern.GTOPredicates;
import dev.gtoceum.core.api.machine.multiblock.CoilMultiblockMachine;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;

public final class DigestionTankMachine extends CoilMultiblockMachine {
    public DigestionTankMachine(BlockEntityCreationInfo info) {
        super(info);
        checkTemperature(false);
    }

    private final RecordedFluid fluid = RecordedFluid.attach(this, GTOPredicates.DataKeys.A);

    @Override
    public void formStructure(String name) {
        super.formStructure(name);
        fluid.record(name);
    }

    @Override public boolean onWorking() {
        if (!super.onWorking()) return false;
        if (getOffsetTimer() % 20 == 0 && getLevel() instanceof ServerLevel level) {
            var center = getBlockPos().relative(getFrontFacing().getOpposite(), 3).above();
            level.sendParticles(ParticleTypes.CLOUD, center.getX() + 0.5, center.getY() + 2,
                    center.getZ() + 0.5, 12, 0.8, 0.15, 0.8, 0.02);
            // The two lower layers have clipped corners. The opening above is three blocks wide.
            var base = new AABB(center).expandTowards(0, 1, 0);
            var eastWest = base.inflate(2, 0, 1);
            var northSouth = base.inflate(1, 0, 2);
            var top = new AABB(center.above(2)).inflate(1, 0, 1);
            for (var entity : level.getEntitiesOfClass(LivingEntity.class, base.inflate(2, 0, 2).expandTowards(0, 1, 0))) {
                var box = entity.getBoundingBox();
                if (box.intersects(eastWest) || box.intersects(northSouth) || box.intersects(top))
                    entity.hurtServer(level, level.damageSources().hotFloor(), 2.0F);
            }
        }
        return true;
    }
}
