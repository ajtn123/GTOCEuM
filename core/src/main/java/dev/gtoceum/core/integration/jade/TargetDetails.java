// Adapted from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/integration/jade/provider/DestroyTimeProvider.java, AEItemAmountProvider.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Offer optional block information and a single authorized item or fluid count on the Jade detail key.
package dev.gtoceum.core.integration.jade;

import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import com.gregtechceu.gtceu.core.mixins.BlockPropertiesAccessor;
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

import static com.gregtechceu.gtceu.utils.FormattingUtil.formatNumbers;

final class TargetDetails {
    private static final Identifier BLOCK = GtoceumCore.id("block_properties");
    private static final Identifier NETWORK = GtoceumCore.id("network_diagnostics");
    private static final Identifier STOCK = GtoceumCore.id("wireless_stock");

    static void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(new GridData(), net.minecraft.world.level.block.entity.BlockEntity.class);
        registration.registerBlockDataProvider(new StockData<>(), Block.class);
        registration.registerEntityDataProvider(new StockData<>(), ItemEntity.class);
    }

    static void client(IWailaClientRegistration registration) {
        registration.registerBlockComponent(new Properties(), Block.class);
        registration.registerBlockComponent(new GridLine(), Block.class);
        registration.registerBlockComponent(new StockLine<>(), Block.class);
        registration.registerEntityComponent(new StockLine<>(), ItemEntity.class);
    }

    private static final class Properties implements IBlockComponentProvider {
        @Override public Identifier getUid() { return BLOCK; }
        @Override public boolean enabledByDefault() { return false; }

        @Override public void appendTooltip(ITooltip tooltip, BlockAccessor block, IPluginConfig config) {
            if (block.getBlock() instanceof LiquidBlock) return;
            var state = block.getBlockState();
            // Jade shows the base resistance. There is no explosion context while looking at a block.
            var properties = (BlockPropertiesAccessor) block.getBlock().properties();
            float hardness = state.getDestroySpeed(block.getLevel(), block.getPosition());
            tooltip.add(Component.translatable("gtoceum_core.jade.block_properties", hardness < 0
                    ? Component.translatable("gtoceum_core.jade.unbreakable") : formatNumbers(hardness),
                    formatNumbers(properties.getExplosionResistance())));
        }
    }

    private static final class GridData implements IServerDataProvider<BlockAccessor> {
        @Override public Identifier getUid() { return NETWORK; }
        @Override public boolean shouldRequestData(BlockAccessor target) { return target.showDetails(); }

        @Override public void appendServerData(CompoundTag data, BlockAccessor target) {
            if (!target.showDetails() || !(target.getPlayer() instanceof ServerPlayer viewer)) return;
            var readings = GridReadings.read(viewer, target.getPosition(), target.getSide());
            if (!readings.isEmpty()) data.put(NETWORK.toString(), readings);
        }
    }

    private static final class GridLine implements IBlockComponentProvider {
        @Override public Identifier getUid() { return NETWORK; }

        @Override public void appendTooltip(ITooltip tooltip, BlockAccessor target, IPluginConfig config) {
            if (!target.showDetails() || !(target.getServerData().get(NETWORK.toString()) instanceof CompoundTag data)) return;
            if (data.contains("nodes"))
                tooltip.add(Component.translatable("gtoceum_core.jade.nodes",
                        formatNumbers(data.getIntOr("nodes", 0))));
            if (data.contains("mounts")) tooltip.add(Component.translatable("gtoceum_core.jade.mounts",
                    formatNumbers(data.getIntOr("mounts", 0)), formatNumbers(data.getLongOr("changes", 0L))));
            if (data.contains("nanos")) tooltip.add(Component.translatable("gtoceum_core.jade.timing",
                    String.format(java.util.Locale.ROOT, "%.2f", data.getLongOr("nanos", 0L) / 1000.0)));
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
            tooltip.add(Component.translatable(fluid ? "gtoceum_core.jade.stock_fluid" : "gtoceum_core.jade.stock",
                    formatNumbers(amount)));
        }
    }
}
