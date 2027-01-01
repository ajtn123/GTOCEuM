// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/mixin/ftbu/ShapeContextMixin.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: use the normal preset, current GT tool types and vanilla tool components.
// Leave FTB's server cap in force and avoid a hard dependency on Ars Nouveau.
package dev.gtoceum.core.mixin;

import com.gregtechceu.gtceu.api.block.OreBlock;
import com.gregtechceu.gtceu.api.item.IGTTool;
import com.gregtechceu.gtceu.api.item.tool.GTToolType;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.config.ConfigHolder;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "dev.ftb.mods.ftbultimine.api.shape.ShapeContext", remap = false)
abstract class UltimineLimitMixin {
    @Shadow public abstract ServerPlayer player();
    @Shadow public abstract BlockPos origPos();
    @Shadow public abstract BlockState origState();

    @ModifyReturnValue(method = "maxBlocks", at = @At("RETURN"))
    private int gtoceum$limit(int maximum) {
        if (player().isCreative()) return maximum;
        var stack = player().getMainHandItem();
        int base = 32;
        if (stack.getItem() instanceof IGTTool tool) {
            var type = tool.getToolType();
            boolean drill = type == GTToolType.DRILL_LV || type == GTToolType.DRILL_MV
                    || type == GTToolType.DRILL_HV || type == GTToolType.DRILL_EV || type == GTToolType.DRILL_IV;
            if ((origState().getBlock() instanceof OreBlock && (drill || type == GTToolType.MINING_HAMMER))
                    || (type == GTToolType.CHAINSAW_LV
                    && origState().getSoundType(player().level(), origPos(), player()) == SoundType.WOOD)) {
                base *= 4;
            }
            if (tool.isElectric()) base <<= Math.clamp(tool.getElectricTier(), 0, 15);
        } else if (GTItems.INFINITE_SPRAY_CAN.isIn(stack)) {
            base = ConfigHolder.INSTANCE.tools.sprayCanChainLength;
        } else {
            base = switch (BuiltInRegistries.ITEM.getKey(stack.getItem()).toString()) {
                case "ars_nouveau:novice_spell_book" -> base * 2;
                case "ars_nouveau:apprentice_spell_book" -> base * 4;
                case "ars_nouveau:archmage_spell_book", "ars_nouveau:creative_spell_book" -> base * 8;
                default -> stack.has(DataComponents.TOOL) ? base / 2 : 1;
            };
        }
        int capped = Math.min(base, maximum);
        return net.neoforged.fml.ModList.get().isLoaded("apotheosis")
                ? dev.gtoceum.core.integration.apotheosis.MiningAffix.chainLimit(stack, capped, maximum) : capped;
    }
}
