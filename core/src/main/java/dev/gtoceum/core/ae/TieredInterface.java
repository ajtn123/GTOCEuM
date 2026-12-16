// Adapted from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 66e57625.
// Source: src/main/java/com/gtocore/integration/ae/TieredInterfaces.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use native AE2 network services, four pages of nine slots and the core block registry.
package dev.gtoceum.core.ae;

import appeng.api.parts.IPartItem;
import appeng.parts.misc.InterfacePart;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.KeyCounter;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import appeng.api.behaviors.GenericSlotCapacities;
import appeng.block.misc.InterfaceBlock;
import appeng.blockentity.misc.InterfaceBlockEntity;
import appeng.helpers.InterfaceLogic;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

public final class TieredInterface extends InterfaceBlock {
    public static final IntegerProperty PAGE = IntegerProperty.create("page", 0, 3);
    private static final long[] SCALE = {4096L, 262144L, 16777216L, 1073741824L};
    private final long scale;

    TieredInterface(Properties properties, int index) {
        super(properties);
        scale = SCALE[index];
        registerDefaultState(defaultBlockState().setValue(PAGE, 0));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(PAGE);
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                         Player player, BlockHitResult hit) {
        if (!player.isShiftKeyDown()) return super.useWithoutItem(state, level, pos, player, hit);
        if (!level.isClientSide()) {
            var next = state.cycle(PAGE);
            level.setBlockAndUpdate(pos, next);
            player.sendOverlayMessage(Component.translatable("gtoceum_core.ae.interface_page", next.getValue(PAGE) + 1));
        }
        return InteractionResult.SUCCESS;
    }

    public static final class Part extends InterfacePart {
        private int page;

        public Part(IPartItem<?> item, int tier) { super(item, 36, SCALE[tier]); }

        @Override public int getInterfaceSlotOffset() { return page * 9; }
        @Override public int getInterfaceSlotCount() { return 9; }

        @Override
        public boolean onUseWithoutItem(Player player, Vec3 pos) {
            if (!player.isShiftKeyDown()) return super.onUseWithoutItem(player, pos);
            if (!isClientSide()) {
                page = (page + 1) % 4;
                getHost().markForUpdate();
                getHost().markForSave();
                player.sendOverlayMessage(Component.translatable("gtoceum_core.ae.interface_page", page + 1));
            }
            return true;
        }

        @Override
        public void readFromNBT(ValueInput input) {
            super.readFromNBT(input);
            page = input.getIntOr("InterfacePage", 0) & 3;
        }

        @Override
        public void writeToNBT(ValueOutput output) {
            super.writeToNBT(output);
            output.putInt("InterfacePage", page);
        }

        @Override
        public void writeToStream(RegistryFriendlyByteBuf data) {
            super.writeToStream(data);
            data.writeByte(page);
        }

        @Override
        public boolean readFromStream(RegistryFriendlyByteBuf data) {
            boolean changed = super.readFromStream(data);
            int newPage = data.readUnsignedByte() & 3;
            changed |= page != newPage;
            page = newPage;
            return changed;
        }

        @Override
        public void addAdditionalDrops(List<ItemStack> drops, boolean wrenched) {
            var storage = getInterfaceLogic().getStorage();
            var stock = new KeyCounter();
            boolean packageStock = false;
            for (int slot = 0; slot < storage.size(); slot++) {
                var stack = storage.getStack(slot);
                if (stack == null || stack.amount() <= 0) continue;
                stock.add(stack.what(), stack.amount());
                if (!(stack.what() instanceof AEItemKey item) || stack.amount() > item.getMaxStackSize()) {
                    packageStock = true;
                }
            }
            if (!packageStock) {
                super.addAdditionalDrops(drops, wrenched);
                return;
            }
            if (getHost().getBlockEntity().getLevel() instanceof ServerLevel world) {
                drops.add(DiskBay.recoveryDisk(world, stock));
            }
            for (var upgrade : getInterfaceLogic().getUpgrades()) if (!upgrade.isEmpty()) drops.add(upgrade.copy());
        }
    }

    public static final class Entity extends InterfaceBlockEntity {
        Entity(BlockEntityType<?> type, BlockPos pos, BlockState state) { super(type, pos, state); }

        @Override public int getInterfaceSlotOffset() { return 9 * getBlockState().getValue(PAGE); }
        @Override public int getInterfaceSlotCount() { return 9; }

        @Override protected InterfaceLogic createLogic() {
            var block = (TieredInterface) getBlockState().getBlock();
            var logic = new InterfaceLogic(getMainNode(), this, block.asItem(), 36);
            for (var inv : java.util.List.of(logic.getConfig(), logic.getStorage())) {
                inv.setItemStackMultiplier(block.scale);
                GenericSlotCapacities.getMap().forEach((type, base) ->
                        inv.setCapacity(type, base > Long.MAX_VALUE / block.scale ? Long.MAX_VALUE : base * block.scale));
            }
            return logic;
        }

        @Override public ItemStack getMainMenuIcon() { return new ItemStack(getBlockState().getBlock()); }

        @Override public void addAdditionalDrops(Level level, BlockPos pos, java.util.List<ItemStack> drops) {
            // AE2 discards loose items after 1,000 stacks. Recover large inventories and fluids on one disk.
            if (!(level instanceof net.minecraft.server.level.ServerLevel world)) return;
            var stock = new appeng.api.stacks.KeyCounter();
            boolean packageStock = false;
            for (int i = 0; i < getStorage().size(); i++) {
                var stack = getStorage().getStack(i);
                if (stack == null || stack.amount() <= 0) continue;
                stock.add(stack.what(), stack.amount());
                if (!(stack.what() instanceof appeng.api.stacks.AEItemKey item) ||
                        stack.amount() > item.getMaxStackSize()) packageStock = true;
            }
            if (!packageStock) {
                super.addAdditionalDrops(level, pos, drops);
                return;
            }
            drops.add(DiskBay.recoveryDisk(world, stock));
            for (var upgrade : getUpgrades()) if (!upgrade.isEmpty()) drops.add(upgrade.copy());
        }
    }
}
