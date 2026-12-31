// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/item/UpgradeModuleItem.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use persisted GregTech recipe multipliers and refuse a capped upgrade before spending XP or items.
package dev.gtoceum.core.common.item;

import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;
import com.gregtechceu.gtceu.utils.FormattingUtil;
import dev.gtoceum.core.common.cover.PowerAmplifierCover;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;

public final class UpgradeModuleItem extends Item {
    private final boolean speed;

    public UpgradeModuleItem(Properties properties, boolean speed) {
        super(properties);
        this.speed = speed;
    }

    public static double upgraded(double previous, int levels, double roll) {
        double factor = 1 - Math.min(10, levels / 10) * roll / 20.0;
        return Math.max(0.5, previous >= 1 ? factor : previous * Math.sqrt(factor));
    }

    @Override public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        var level = context.getLevel();
        var pos = context.getClickedPos();
        var machine = MetaMachine.getMachine(level, pos);
        if (!(machine instanceof IRecipeLogicMachine host) || !PowerAmplifierCover.supported(machine)) return InteractionResult.PASS;
        if (!(context.getPlayer() instanceof ServerPlayer player)) return InteractionResult.SUCCESS;
        if (!level.mayInteract(player, pos) || !player.mayUseItemAt(pos, context.getClickedFace(), stack))
            return InteractionResult.FAIL;
        var logic = host.getRecipeLogic();
        double old = speed ? logic.getUpgradeDuration() : logic.getUpgradeEnergy();
        if (old <= 0.5 || player.experienceLevel < 10) {
            player.sendOverlayMessage(Component.translatable(old <= 0.5
                    ? "gtoceum_core.upgrade.capped" : "gtoceum_core.upgrade.levels"));
            return InteractionResult.FAIL;
        }
        double value = upgraded(old, player.experienceLevel, player.getRandom().nextDouble());
        logic.setUpgrades(speed ? value : logic.getUpgradeDuration(), speed ? logic.getUpgradeEnergy() : value);
        // The original checks level 10 but spends up to the total XP needed for level 100.
        player.giveExperiencePoints(-30970);
        stack.shrink(1);
        player.sendOverlayMessage(Component.translatable("gtoceum_core.upgrade.result",
                FormattingUtil.formatNumbers(100 * logic.getUpgradeDuration()),
                FormattingUtil.formatNumbers(100 * logic.getUpgradeEnergy())));
        return InteractionResult.SUCCESS;
    }
}
