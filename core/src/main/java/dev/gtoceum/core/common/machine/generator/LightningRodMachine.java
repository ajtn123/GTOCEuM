// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/machine/generator/LightningRodMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use native energy emission, machine tick lifecycle and Minecraft's random source.
package dev.gtoceum.core.common.machine.generator;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.utils.GTUtil;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.TieredMachine;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableEnergyContainer;
import dev.gtoceum.core.config.GTORules;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightningRodBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

public final class LightningRodMachine extends TieredMachine {
    private final NotifiableEnergyContainer power;
    @SaveField private boolean powered;

    public LightningRodMachine(BlockEntityCreationInfo info, int tier) {
        super(info, tier);
        long charge = getCharge(tier);
        power = attachTrait(NotifiableEnergyContainer.emitterContainer(charge, GTValues.V[tier - 1], 256));
        power.setSideOutputCondition(side -> !hasFrontFacing() || side == getFrontFacing());
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (!isRemote()) subscribeServerTick(this::checkEnergy);
    }

    private void checkEnergy() {
        var level = getLevel();
        if (level == null) return;
        var rodPos = getBlockPos().above();
        var state = level.getBlockState(rodPos);
        boolean pulse = state.getBlock() instanceof LightningRodBlock &&
                state.getValue(BlockStateProperties.FACING) == Direction.UP && state.getValue(LightningRodBlock.POWERED);
        if (pulse == powered) return;
        powered = pulse;
        setChanged();
        if (pulse) {
            long charge = getCharge(tier);
            if (power.getEnergyStored() == charge) GTUtil.doExplosion(level, getBlockPos(), tier);
            else power.addEnergy(charge / 2 + (level.getRandom().nextLong() % charge) / 2);
            if (level.getRandom().nextDouble() < GTORules.LIGHTNING_ROD_BREAK.get()) {
                level.setBlockAndUpdate(rodPos, Blocks.AIR.defaultBlockState());
            }
        }
    }

    private static long getCharge(int tier) {
        return 24414L * (1L << (2 * tier));
    }

    @Override
    public int tintColor(int index) {
        return index == 2 ? GTValues.VC[tier] : super.tintColor(index);
    }

    public static double getBreakProbability() {
        return GTORules.LIGHTNING_ROD_BREAK.get();
    }
}
