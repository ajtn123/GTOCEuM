// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/mixin/farmersdelight/CuttingBoardBlockEntityMixin.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: wrap successful cuts in the NeoForge version without replacing recipe processing.
package dev.gtoceum.core.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Pseudo
@Mixin(targets = "vectorwing.farmersdelight.common.block.entity.CuttingBoardBlockEntity", remap = false)
abstract class CuttingBoardMixin {
    @Unique private static final TagKey<Item> GTO_ONIONS =
            TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("c", "crops/onion"));

    @Shadow public abstract ItemStack getStoredItem();
    @Shadow public abstract void playSound(SoundEvent sound, float volume, float pitch);

    @WrapMethod(method = "processStoredItemUsingTool")
    private boolean gtoceum$cutOnion(ItemStack tool, Player player, Operation<Boolean> original) {
        boolean onion = getStoredItem().is(GTO_ONIONS);
        boolean cut = original.call(tool, player);
        var board = (BlockEntity) (Object) this;
        if (cut && onion && board.getLevel() instanceof ServerLevel level) {
            playSound(SoundEvents.TRIDENT_RETURN, 1, 1);
            var below = board.getBlockPos().below();
            if (level.getBlockState(below).is(Blocks.OBSIDIAN) && level.getRandom().nextFloat() < 0.05F
                    && level.setBlockAndUpdate(below, Blocks.CRYING_OBSIDIAN.defaultBlockState())) {
                var bolt = EntityType.LIGHTNING_BOLT.create(level, EntitySpawnReason.TRIGGERED);
                if (bolt != null) {
                    bolt.setPos(board.getBlockPos().getCenter());
                    bolt.setVisualOnly(true);
                    level.addFreshEntity(bolt);
                }
            }
        }
        return cut;
    }
}
