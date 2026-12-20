// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/common/item/misc/OverseerCoke.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Only the jump. It looks at each block in range instead of an index, and replaces the effect to shorten it.
package dev.gtoceum.core.common.effect;

import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.WorkableTieredMachine;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.common.data.GTOEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEvent;

/** Jumping with a Mysterious Boost advances the recipes of working single-block machines, and uses up its time. */
@EventBusSubscriber(modid = GtoceumCore.ID)
public final class BoostJump {
    private static final int RADIUS = 2, MAX_BOOST = 20 * 30;

    @SubscribeEvent
    public static void jumped(LivingEvent.LivingJumpEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        boost(player, GTOEffects.LARGE_MYSTERIOUS_BOOST, RADIUS);
        boost(player, GTOEffects.MYSTERIOUS_BOOST, 0);
    }

    private static void boost(ServerPlayer player, Holder<MobEffect> kind, int radius) {
        var effect = player.getEffect(kind);
        if (effect == null) return;
        var level = player.level();
        var center = player.getOnPos();
        int spent = 0;
        for (var pos : BlockPos.betweenClosed(center.offset(-radius, -radius, -radius), center.offset(radius, radius, radius))) {
            spent = Math.max(spent, boost(level, pos, effect.getAmplifier()));
        }
        if (spent == 0 || effect.isInfiniteDuration()) return;
        player.removeEffect(kind);
        if (spent < effect.getDuration()) {
            player.addEffect(new MobEffectInstance(kind, effect.getDuration() - spent, effect.getAmplifier(),
                    effect.isAmbient(), effect.isVisible(), effect.showIcon()));
        }
    }

    /** Returns by how many ticks the machine's recipe advanced. */
    private static int boost(ServerLevel level, BlockPos pos, int tier) {
        if (!(MetaMachine.getMachine(level, pos) instanceof WorkableTieredMachine machine)) return 0;
        var logic = machine.getRecipeLogic();
        var recipe = logic.getLastRecipe();
        if (!logic.isWorking() || recipe == null || RecipeHelper.getRecipeEUtTier(recipe) > tier) return 0;
        int max = logic.getMaxProgress();
        int gained = Math.min(Math.min(max / level.getRandom().nextInt(6, 10), MAX_BOOST), max - 1 - logic.getProgress());
        if (gained <= 0) return 0;
        logic.setProgressDelta(gained);
        level.sendParticles(ParticleTypes.FIREWORK, pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5, 3, 0.3, 0.2, 0.3, 0.02);
        return gained;
    }
}
