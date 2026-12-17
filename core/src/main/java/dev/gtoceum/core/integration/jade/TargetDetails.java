// Adapted from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/integration/jade/provider/DestroyTimeProvider.java, AEItemAmountProvider.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Offer optional block information and a single authorized item or fluid count on the Jade detail key.
package dev.gtoceum.core.integration.jade;

import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import dev.gtoceum.core.GtoceumCore;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import snownee.jade.api.Accessor;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.config.IPluginConfig;

final class TargetDetails {
    private static final Identifier BLOCK = GtoceumCore.id("block_properties");
    private static final Identifier STOCK = GtoceumCore.id("wireless_stock");

    static void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(new StockData<>(), Block.class);
        registration.registerEntityDataProvider(new StockData<>(), ItemEntity.class);
    }

    static void client(IWailaClientRegistration registration) {
        registration.registerBlockComponent(new Properties(), Block.class);
        registration.registerBlockComponent(new StockLine<>(), Block.class);
        registration.registerEntityComponent(new StockLine<>(), ItemEntity.class);
    }

    private static final class Properties implements IBlockComponentProvider {
        @Override public Identifier getUid() { return BLOCK; }
        @Override public boolean enabledByDefault() { return false; }

        @Override public void appendTooltip(ITooltip tooltip, BlockAccessor block, IPluginConfig config) {
            if (block.getBlock() instanceof LiquidBlock) return;
            var state = block.getBlockState();
            float hardness = state.getDestroySpeed(block.getLevel(), block.getPosition());
            tooltip.add(Component.translatable("gtoceum_core.jade.block_properties", hardness < 0
                    ? Component.translatable("gtoceum_core.jade.unbreakable") : Float.toString(hardness),
                    block.getBlock().getExplosionResistance()));
        }
    }

    private static final class StockData<T extends Accessor<?>> implements IServerDataProvider<T> {
        @Override public Identifier getUid() { return STOCK; }
        @Override public boolean shouldRequestData(T target) {
            return target.showDetails() && target.getPlayer() != null && WirelessStock.carrying(target.getPlayer());
        }

        @Override public void appendServerData(CompoundTag data, T target) {
            if (!target.showDetails() || !(target.getPlayer() instanceof ServerPlayer player)) return;
            AEKey key;
            if (target instanceof EntityAccessor entity && entity.getEntity() instanceof ItemEntity item) {
                key = AEItemKey.of(item.getItem());
            } else if (target instanceof BlockAccessor block && block.getBlock() instanceof LiquidBlock liquid) {
                key = AEFluidKey.of(liquid.fluid.getSource());
            } else if (target instanceof BlockAccessor block && block.getBlock().asItem() != Items.AIR) {
                key = AEItemKey.of(block.getBlock().asItem());
            } else return;
            long count = WirelessStock.count(player, key);
            if (count >= 0) data.putLong(STOCK.toString(), count);
        }
    }

    private static final class StockLine<T extends Accessor<?>> implements IComponentProvider<T> {
        @Override public Identifier getUid() { return STOCK; }

        @Override public void appendTooltip(ITooltip tooltip, T target, IPluginConfig config) {
            if (!target.showDetails()) return;
            long amount = target.getServerData().getLongOr(STOCK.toString(), -1L);
            if (amount < 0) return;
            boolean fluid = target instanceof BlockAccessor block && block.getBlock() instanceof LiquidBlock;
            tooltip.add(Component.translatable(fluid ? "gtoceum_core.jade.stock_fluid" : "gtoceum_core.jade.stock", amount));
        }
    }
}
