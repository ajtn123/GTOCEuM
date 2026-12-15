// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/block/GelidCryotheumBlock.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core. Registrate passes the fluid to the constructor.
// - 26.1 API: entityInside takes the effect applier, damage is dealt with hurtServer on the server, and the slowness
//   effect is MobEffects.SLOWNESS.
package dev.gtoceum.core.common.block;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

public final class GelidCryotheumBlock extends LiquidBlock {

    public GelidCryotheumBlock(FlowingFluid fluid, BlockBehaviour.Properties properties) {
        super(fluid, properties.mapColor(MapColor.ICE).strength(100.0f).noCollision().noLootTable().liquid().pushReaction(PushReaction.DESTROY).sound(SoundType.EMPTY).replaceable());
    }

    @Override
    protected void entityInside(BlockState blockstate, Level world, BlockPos pos, Entity entity, InsideBlockEffectApplier effectApplier, boolean isPrecise) {
        super.entityInside(blockstate, world, pos, entity, effectApplier, isPrecise);
        if (entity instanceof LivingEntity livingEntity && world instanceof ServerLevel level) {
            livingEntity.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 5, 1));
            livingEntity.hurtServer(level, level.damageSources().freeze(), 5);
        }
    }
}
