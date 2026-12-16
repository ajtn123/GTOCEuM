// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.machine.multiblock.part;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.capability.recipe.IRecipeHandler;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.RecipeCapability;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.part.MultiblockPartMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.part.TieredPartMachine;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeHandlerList;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.machine.multiblock.part.FluidHatchPartMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.ItemBusPartMachine;
import com.gregtechceu.gtceu.utils.ISubscription;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.api.research.TeamResearch;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** The stick carries a location only. A cached recipe must lose access immediately on removal or owner change. */
@EventBusSubscriber(modid = GtoceumCore.ID)
public final class MirrorHatchPartMachine extends TieredPartMachine {
    private static final String WORLD = "gto_mirror_world";
    private static final String TARGET = "gto_mirror_target";
    @SaveField private long position;
    @SaveField private boolean linked;
    private MultiblockPartMachine observed;

    public MirrorHatchPartMachine(BlockEntityCreationInfo info) { super(info, GTValues.HV); }

    private static boolean supported(MetaMachine machine) {
        return machine instanceof ItemBusPartMachine || machine instanceof FluidHatchPartMachine;
    }

    private static boolean owns(UUID owner, MetaMachine machine) {
        var team = TeamResearch.team(owner);
        return team != null && team.equals(TeamResearch.team(machine.getOwnerUUID()));
    }

    @SubscribeEvent
    public static void useStick(PlayerInteractEvent.RightClickBlock event) {
        var player = event.getEntity();
        var stack = event.getItemStack();
        if (!stack.is(GTItems.TOOL_DATA_STICK.asItem()) || stack.getCount() != 1) return;
        var level = event.getLevel();
        var target = MetaMachine.getMachine(level, event.getPos());
        boolean write = player.isShiftKeyDown() && supported(target);
        if (!write && !(target instanceof MirrorHatchPartMachine)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (level.isClientSide()) return;
        var world = level.dimension().identifier().toString();
        boolean success = owns(player.getUUID(), target);
        if (success && write) {
            CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
                tag.putString(WORLD, world);
                tag.putLong(TARGET, event.getPos().asLong());
            });
        } else if (success && target instanceof MirrorHatchPartMachine mirror) {
            var tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
            success = tag.contains(TARGET) && world.equals(tag.getStringOr(WORLD, "")) &&
                    mirror.bind(BlockPos.of(tag.getLongOr(TARGET, 0)));
        }
        player.sendOverlayMessage(Component.translatable("gtoceum_core.mirror." +
                (success ? write ? "recorded" : "connected" : "denied")));
    }

    private MultiblockPartMachine resolve(BlockPos pos) {
        if (!getLevel().hasChunkAt(pos)) return null;
        var target = MetaMachine.getMachine(getLevel(), pos);
        if (!supported(target) || !owns(getOwnerUUID(), target)) return null;
        return (MultiblockPartMachine) target;
    }

    private MultiblockPartMachine current() {
        return linked ? resolve(BlockPos.of(position)) : null;
    }

    public boolean bind(BlockPos pos) {
        var target = resolve(pos);
        if (target == null) return false;
        linked = true;
        position = pos.asLong();
        setChanged();
        refresh(target);
        return true;
    }

    private void refresh(MultiblockPartMachine target) {
        if (observed == target) return;
        observed = target;
        for (var controller : List.copyOf(getControllers())) {
            controller.invalidateStructure();
            controller.checkAndFormStructure();
        }
    }

    @Override public void onLoad() {
        super.onLoad();
        if (!isRemote()) subscribeServerTick(() -> {
            if (linked && isFormed() && getOffsetTimer() % 20 == 0) refresh(current());
        });
    }

    @Override public boolean canShared(MultiblockControllerMachine controller, String name) { return false; }

    @Override public List<RecipeHandlerList> getRecipeHandlers() {
        observed = current();
        if (observed == null) return List.of();
        var lists = new ArrayList<RecipeHandlerList>();
        for (var source : observed.getRecipeHandlers()) {
            var view = new RecipeHandlerList(source.getHandlerIO()) {
                @Override public ISubscription subscribe(Runnable listener) { return source.subscribe(listener); }
            };
            for (var cap : List.of(ItemRecipeCapability.CAP, FluidRecipeCapability.CAP))
                for (var handler : source.getCapability(cap)) view.addHandler(new Guard<>(observed, handler));
            if (!view.getCapabilities().isEmpty()) lists.add(view);
        }
        return lists;
    }

    private final class Guard<K> implements IRecipeHandler<K> {
        private final MultiblockPartMachine target;
        private final IRecipeHandler<K> handler;

        Guard(MultiblockPartMachine target, IRecipeHandler<K> handler) {
            this.target = target;
            this.handler = handler;
        }

        private boolean valid() {
            if (target != current()) return false;
            for (var controller : getControllers()) {
                if (!owns(controller.getOwnerUUID(), target) || target.hasController(controller.getBlockPos())) return false;
            }
            return true;
        }

        @Override public List<K> handleRecipeInner(IO io, GTRecipe recipe, List<K> left, boolean simulate) {
            return valid() ? handler.handleRecipeInner(io, recipe, left, simulate) : left;
        }
        @Override public RecipeCapability<K> getCapability() { return handler.getCapability(); }
        @Override public List<Object> getContents() { return valid() ? handler.getContents() : List.of(); }
        @Override public double getTotalContentAmount() { return valid() ? handler.getTotalContentAmount() : 0; }
        @Override public int getSize() { return valid() ? handler.getSize() : 0; }
        @Override public boolean shouldSearchContent() { return handler.shouldSearchContent(); }
        @Override public boolean isDistinct() { return handler.isDistinct(); }
        @Override public boolean test(K ingredient) { return valid() && handler.test(ingredient); }
        @Override public int getPriority() { return handler.getPriority(); }
    }
}
