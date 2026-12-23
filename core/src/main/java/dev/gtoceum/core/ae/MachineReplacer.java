// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/common/item/MEStorageHatchReplacer.java and PatternBufferUpgraderBehavior.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Move the contents through the machines instead of their saved data. Pushed ingredients return to the
// network first. Upgraded pattern buffers keep their linked proxies.
package dev.gtoceum.core.ae;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.common.machine.owner.MachineOwner;
import com.gregtechceu.gtceu.integration.ae2.machine.MEPatternBufferPartMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.fluids.FluidStack;

/** Sneak-use turns a placed machine into another of its kind and returns the old block. */
final class MachineReplacer extends Item {
    private final Supplier<? extends Block> target;
    private final boolean patterns;

    MachineReplacer(Properties properties, Supplier<? extends Block> target, boolean patterns) {
        super(properties);
        this.target = target;
        this.patterns = patterns;
    }

    static DiskBay storage(Level level, BlockPos pos) {
        var entity = level.getBlockEntity(pos);
        if (entity instanceof StorageHatch hatch) return hatch.disk;
        return entity instanceof NetworkMachine machine && machine.usesArray() ? machine.disk : null;
    }

    private static boolean allowed(ServerPlayer player, Level level, BlockPos pos) {
        var entity = level.getBlockEntity(pos);
        return entity instanceof NetworkMachine network ? network.authorized(player)
                : entity instanceof MetaMachine machine && MachineOwner.canBreakOwnerMachine(player, machine);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        var level = context.getLevel();
        var pos = context.getClickedPos();
        var old = level.getBlockState(pos);
        if (old.is(target.get()) || (patterns
                ? !(level.getBlockEntity(pos) instanceof MEPatternBufferPartMachine buffer) || !upgradable(buffer)
                : storage(level, pos) == null)) return InteractionResult.PASS;
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (!(context.getPlayer() instanceof ServerPlayer player) || !allowed(player, level, pos)
                || !level.mayInteract(player, pos)) return InteractionResult.FAIL;
        if (patterns) {
            var buffer = (MEPatternBufferPartMachine) level.getBlockEntity(pos);
            buffer.refundAll();
            if (buffer.canRefund()) {
                TerminalAction.tell(player, "replacer.busy");
                return InteractionResult.FAIL;
            }
        }
        Consumer<Level> restore = patterns ? takePatterns(level, pos) : takeStorage(level, pos);
        var state = target.get().withPropertiesOf(old);
        level.setBlockAndUpdate(pos, state);
        state.getBlock().setPlacedBy(level, pos, state, player, new ItemStack(target.get()));
        restore.accept(level);
        level.playSound(null, pos, state.getSoundType(level, pos, player).getPlaceSound(), SoundSource.BLOCKS, 1, 2);
        context.getItemInHand().consume(1, player);
        player.getInventory().placeItemBackInInventory(new ItemStack(old.getBlock()));
        return InteractionResult.SUCCESS;
    }

    /** Wildcard and catalyst buffers have their own rules, so only plain buffers change into larger ones. */
    private boolean upgradable(MEPatternBufferPartMachine buffer) {
        int slots = buffer.getPatternInventory().getSlots();
        return (buffer.getClass() == MEPatternBufferPartMachine.class || buffer instanceof ExtendedPatternBuffer)
                && slots < MEHatches.patternSlots(target.get());
    }

    private static Consumer<Level> takeStorage(Level level, BlockPos pos) {
        // This bay only carries the drive between the two blocks.
        var carried = storage(level, pos).detach();
        int priority = level.getBlockEntity(pos) instanceof StorageHatch hatch ? hatch.priority : 0;
        return world -> {
            storage(world, pos).attach(carried);
            if (world.getBlockEntity(pos) instanceof StorageHatch hatch) hatch.setPriority(priority);
        };
    }

    private static Consumer<Level> takePatterns(Level level, BlockPos pos) {
        var old = (MEPatternBufferPartMachine) level.getBlockEntity(pos);
        var patterns = take(old.getPatternInventory());
        var shared = take(old.getShareInventory().storage);
        var fluids = new ArrayList<FluidStack>();
        for (var tank : old.getShareTank().getStorages()) {
            fluids.add(tank.getFluid().copy());
            tank.setFluid(FluidStack.EMPTY);
        }
        var circuit = old.getCircuitSlot().storage.getStackInSlot(0).copy();
        var name = old.getCustomName();
        int color = old.getPaintingColor();
        var proxies = List.copyOf(old.getProxies());
        return world -> {
            var buffer = (MEPatternBufferPartMachine) world.getBlockEntity(pos);
            for (int i = 0; i < patterns.size(); i++) {
                buffer.getTerminalPatternInventory().setItemDirect(i, patterns.get(i));
            }
            for (int i = 0; i < shared.size(); i++) buffer.getShareInventory().storage.setStackInSlot(i, shared.get(i));
            for (int i = 0; i < fluids.size(); i++) buffer.getShareTank().getStorages()[i].setFluid(fluids.get(i));
            buffer.getCircuitSlot().storage.setStackInSlot(0, circuit);
            buffer.setCustomName(name);
            buffer.setPaintingColor(color);
            for (var proxy : proxies) proxy.setBuffer(pos);
        };
    }

    private static List<ItemStack> take(com.gregtechceu.gtceu.api.transfer.item.CustomItemStackHandler inventory) {
        var stacks = new ArrayList<ItemStack>();
        for (int i = 0; i < inventory.getSlots(); i++) {
            stacks.add(inventory.getStackInSlot(i));
            inventory.setStackInSlot(i, ItemStack.EMPTY);
        }
        return stacks;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
            Consumer<Component> lines, TooltipFlag flags) {
        lines.accept(Component.translatable("gtoceum_core.ae.replacer." + (patterns ? "patterns" : "storage")));
        super.appendHoverText(stack, context, display, lines, flags);
    }
}
