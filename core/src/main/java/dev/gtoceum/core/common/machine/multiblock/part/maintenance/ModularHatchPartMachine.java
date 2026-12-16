// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/machine/multiblock/part/maintenance/ModularHatchPartMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use four hand-installed modules, configurable environmental setpoints and Modern cleanroom providers.
package dev.gtoceum.core.common.machine.multiblock.part.maintenance;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import brachy.modularui.api.drawable.Text;
import brachy.modularui.value.sync.IntSyncValue;
import brachy.modularui.value.sync.PanelSyncManager;
import brachy.modularui.widgets.TextWidget;
import brachy.modularui.widgets.layout.Flow;
import brachy.modularui.widgets.textfield.TextFieldWidget;
import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.CleanroomType;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.common.machine.trait.CleanroomProviderTrait;
import com.gregtechceu.gtceu.common.machine.trait.CleanroomReceiverTrait;
import com.gregtechceu.gtceu.utils.ExtendedUseOnContext;
import dev.gtoceum.core.api.machine.feature.IGravityPartMachine;
import dev.gtoceum.core.api.machine.part.IVacuumPartMachine;
import dev.gtoceum.core.common.data.GTOMachines;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Set;

public final class ModularHatchPartMachine extends ACMHatchPartMachine implements IGravityPartMachine, IVacuumPartMachine {
    private final CleanroomProviderTrait provider = attachTrait(new CleanroomProviderTrait(Set.of()));
    @SaveField private ItemStack heater = ItemStack.EMPTY;
    @SaveField private ItemStack gravity = ItemStack.EMPTY;
    @SaveField private ItemStack vacuum = ItemStack.EMPTY;
    @SaveField private ItemStack filter = ItemStack.EMPTY;
    @SaveField private int kelvin = 293;
    @SaveField private int gravitySetting;

    public ModularHatchPartMachine(BlockEntityCreationInfo info) { super(info); }

    public int temperature() { return heater.isEmpty() ? -1 : kelvin; }
    public boolean controlsGravity() { return !gravity.isEmpty(); }
    @Override public int getCurrentGravity() { return gravitySetting; }
    @Override public int getVacuumTier() { return vacuum.isEmpty() ? IVacuumPartMachine.super.getVacuumTier() : 4; }

    private static CleanroomType room(ItemStack stack) {
        if (stack.is(GTOMachines.CLEANING_CONFIGURATION_MAINTENANCE_HATCH.asItem())) return CMHatchPartMachine.DUMMY_CLEANROOM;
        if (stack.is(GTOMachines.STERILE_CONFIGURATION_CLEANING_MAINTENANCE_HATCH.asItem())) return CMHatchPartMachine.STERILE_DUMMY_CLEANROOM;
        if (stack.is(GTOMachines.LAW_CONFIGURATION_CLEANING_MAINTENANCE_HATCH.asItem())) return CMHatchPartMachine.LAW_DUMMY_CLEANROOM;
        return null;
    }

    private void connect(MultiblockControllerMachine controller) {
        var type = room(filter);
        provider.setProvidedTypes(type == null ? Set.of() : Set.of(type));
        provider.setActive(type != null);
        if (type != null) controller.getTraitOptional(CleanroomReceiverTrait.class)
                .ifPresent(receiver -> receiver.setCleanroomProvider(provider));
    }

    @Override public void addedToController(MultiblockControllerMachine controller, String name) {
        super.addedToController(controller, name);
        connect(controller);
    }

    @Override public void removedFromController(MultiblockControllerMachine controller) {
        if (!filter.isEmpty()) controller.getTraitOptional(CleanroomReceiverTrait.class)
                .ifPresent(CleanroomReceiverTrait::removeCleanroom);
        super.removedFromController(controller);
    }

    private void changed() {
        setChanged();
        for (var controller : getControllers())
            if (controller instanceof IRecipeLogicMachine machine) machine.getRecipeLogic().markLastRecipeDirty();
    }

    public boolean install(ItemStack module) {
        if (heater.isEmpty() && module.is(GTOMachines.ELECTRIC_HEATER.asItem())) heater = module.split(1);
        else if (gravity.isEmpty() && module.is(GTOMachines.GRAVITY_CONFIGURATION_HATCH.asItem())) gravity = module.split(1);
        else if (vacuum.isEmpty() && module.is(GTOMachines.VACUUM_CONFIGURATION_HATCH.asItem())) vacuum = module.split(1);
        else if (filter.isEmpty() && room(module) != null) {
            filter = module.split(1);
            getControllers().forEach(this::connect);
        } else return false;
        changed();
        return true;
    }

    public ItemStack removeModule() {
        ItemStack removed;
        if (!filter.isEmpty()) {
            removed = filter;
            filter = ItemStack.EMPTY;
            provider.setActive(false);
            for (var controller : getControllers()) controller.getTraitOptional(CleanroomReceiverTrait.class)
                    .ifPresent(CleanroomReceiverTrait::removeCleanroom);
        } else if (!vacuum.isEmpty()) { removed = vacuum; vacuum = ItemStack.EMPTY; }
        else if (!gravity.isEmpty()) { removed = gravity; gravity = ItemStack.EMPTY; }
        else if (!heater.isEmpty()) { removed = heater; heater = ItemStack.EMPTY; }
        else return ItemStack.EMPTY;
        changed();
        return removed;
    }

    @Override public InteractionResult onUse(ExtendedUseOnContext context) {
        var player = context.getPlayer();
        if (player == null || !player.isShiftKeyDown()) return super.onUse(context);
        var held = context.getItemInHand();
        if (!isRemote()) {
            if (held.isEmpty()) player.setItemInHand(context.getHand(), removeModule());
            else if (!install(held)) return InteractionResult.PASS;
        }
        return InteractionResult.SUCCESS;
    }

    @Override public void modifyDrops(List<ItemStack> drops) {
        super.modifyDrops(drops);
        for (var module : List.of(heater, gravity, vacuum, filter)) if (!module.isEmpty()) drops.add(module.copy());
    }

    @Override protected void addReadouts(Flow column, PanelSyncManager sync) {
        var gravityValue = new IntSyncValue(() -> gravitySetting, n -> {
            gravitySetting = Math.clamp(n, 0, 100);
            changed();
        }).allowC2S();
        var heat = new IntSyncValue(() -> kelvin, n -> {
            kelvin = Math.clamp(n, 273, 4800);
            changed();
        }).allowC2S();
        column.child(Flow.row().coverChildren().childPadding(4)
                .child(new TextWidget<>(Text.lang(READ_GRAVITY)))
                .child(new TextFieldWidget().setNumbers(0, 100).value(gravityValue))
                .child(new TextWidget<>(Text.dynamic(() -> net.minecraft.network.chat.Component.literal("K"))))
                .child(new TextFieldWidget().setNumbers(273, 4800).value(heat)));
    }
}
