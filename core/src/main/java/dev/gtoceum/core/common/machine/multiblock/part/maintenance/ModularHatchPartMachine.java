// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/machine/multiblock/part/maintenance/ModularHatchPartMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Keep the four modules in one inventory, which hands can also fill, and provide cleanrooms as GregTech
// Modern 8 does. Without a heater, the front face takes heat in as the core's heat interface does, and loses it slowly.
package dev.gtoceum.core.common.machine.multiblock.part.maintenance;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.TickableSubscription;
import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.CleanroomType;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.api.transfer.item.CustomItemStackHandler;
import com.gregtechceu.gtceu.common.machine.trait.CleanroomProviderTrait;
import com.gregtechceu.gtceu.common.machine.trait.CleanroomReceiverTrait;
import com.gregtechceu.gtceu.utils.ExtendedUseOnContext;
import com.gregtechceu.gtceu.utils.FormattingUtil;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;

import brachy.modularui.api.drawable.Text;
import brachy.modularui.value.sync.BooleanSyncValue;
import brachy.modularui.value.sync.IntSyncValue;
import brachy.modularui.value.sync.PanelSyncManager;
import brachy.modularui.widgets.TextWidget;
import brachy.modularui.widgets.layout.Flow;
import brachy.modularui.widgets.slot.ItemSlot;
import brachy.modularui.widgets.slot.ModularSlot;
import brachy.modularui.widgets.textfield.TextFieldWidget;
import dev.gtoceum.core.api.machine.feature.IGravityPartMachine;
import dev.gtoceum.core.api.machine.multiblock.SyncedText;
import dev.gtoceum.core.api.machine.part.IVacuumPartMachine;
import dev.gtoceum.core.api.space.SpaceEnvironment;
import dev.gtoceum.core.common.data.GTOMachines;
import dev.gtoceum.core.common.machine.multiblock.electric.processing.ProcessingPlantMachine;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

public final class ModularHatchPartMachine extends ACMHatchPartMachine implements IGravityPartMachine, IVacuumPartMachine {

    public static final String KEY = "gtoceum_core.machine.modular_maintenance.";
    private static final int HEATER = 0, GRAVITY = 1, VACUUM = 2, FILTER = 3;
    private static final String[] MODULES = { "temperature", "gravity", "vacuum", "cleanroom" };
    private static final int AMBIENT = 293, MIN_TEMPERATURE = 273, MAX_TEMPERATURE = 4800, MAX_GRAVITY = 100;
    private static final int VACUUM_TIER = 4, HEAT_CAPACITY = 4;

    /** Not attached to the hatch, because a cleanroom refuses machines that have this trait. */
    private final CleanroomProviderTrait provider = new CleanroomProviderTrait(Set.of());
    @SaveField
    private final CustomItemStackHandler modules = new CustomItemStackHandler(MODULES.length) {

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return fits(slot, stack);
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }
    };
    @SaveField
    private int kelvin = AMBIENT;
    @SaveField
    private int gravitySetting;
    /** What the front face took in, over the ambient temperature. */
    @SaveField
    private int heat;
    private @Nullable TickableSubscription cooling;

    public ModularHatchPartMachine(BlockEntityCreationInfo info) {
        super(info);
        modules.setOnContentsChanged(this::changed);
    }

    private static boolean fits(int slot, ItemStack stack) {
        return switch (slot) {
            case HEATER -> stack.is(GTOMachines.ELECTRIC_HEATER.asItem());
            case GRAVITY -> stack.is(GTOMachines.GRAVITY_CONFIGURATION_HATCH.asItem());
            case VACUUM -> stack.is(GTOMachines.VACUUM_CONFIGURATION_HATCH.asItem());
            default -> room(stack) != null;
        };
    }

    private static @Nullable CleanroomType room(ItemStack stack) {
        if (stack.is(GTOMachines.CLEANING_CONFIGURATION_MAINTENANCE_HATCH.asItem()))
            return CMHatchPartMachine.DUMMY_CLEANROOM;
        if (stack.is(GTOMachines.STERILE_CONFIGURATION_CLEANING_MAINTENANCE_HATCH.asItem()))
            return CMHatchPartMachine.STERILE_DUMMY_CLEANROOM;
        if (stack.is(GTOMachines.LAW_CONFIGURATION_CLEANING_MAINTENANCE_HATCH.asItem()))
            return CMHatchPartMachine.LAW_DUMMY_CLEANROOM;
        return null;
    }

    private boolean has(int module) {
        return !modules.getStackInSlot(module).isEmpty();
    }

    // What the modules control

    /** The temperature in K, or -1 without a heater or received heat. */
    public int temperature() {
        if (has(HEATER)) return kelvin;
        return heat > 0 ? AMBIENT + heat / HEAT_CAPACITY : -1;
    }

    public void setTemperature(int temperature) {
        if (!has(HEATER)) return;
        kelvin = Math.clamp(temperature, MIN_TEMPERATURE, MAX_TEMPERATURE);
        changed();
    }

    public boolean controlsGravity() {
        return has(GRAVITY);
    }

    @Override
    public int getCurrentGravity() {
        return gravitySetting;
    }

    public void setCurrentGravity(int gravity) {
        if (!controlsGravity()) return;
        gravitySetting = Math.clamp(gravity, 0, MAX_GRAVITY);
        changed();
    }

    @Override
    public int getVacuumTier() {
        return has(VACUUM) ? VACUUM_TIER : IVacuumPartMachine.super.getVacuumTier();
    }

    // Heat from outside

    /** Takes heat in through the front face and returns how much. A heater holds its own temperature instead. */
    public int receive(int sourceTemperature, int sourceCapacity, int available) {
        if (has(HEATER)) return 0;
        int temperature = AMBIENT + heat / HEAT_CAPACITY;
        int balance = (sourceTemperature - temperature) * sourceCapacity * HEAT_CAPACITY /
                (sourceCapacity + HEAT_CAPACITY);
        int room = (MAX_TEMPERATURE - AMBIENT) * HEAT_CAPACITY - heat;
        int accepted = Math.min(Math.min(HEAT_CAPACITY, room), Math.min(balance, available));
        if (accepted <= 0) return 0;
        changeHeat(accepted);
        return accepted;
    }

    private void changeHeat(int amount) {
        int old = temperature();
        heat += amount;
        setChanged();
        if (temperature() == old) return;
        for (var controller : getControllers())
            if (controller instanceof IRecipeLogicMachine machine) machine.getRecipeLogic().updateTickSubscription();
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (!isRemote()) cooling = subscribeServerTick(() -> {
            if (heat > 0 && getOffsetTimer() % 100 == 0) changeHeat(-1);
        });
    }

    @Override
    public void onUnload() {
        if (cooling != null) {
            cooling.unsubscribe();
            cooling = null;
        }
        super.onUnload();
    }

    // Cleanroom

    /** The Processing Plant refuses cleaning hatches. It takes this one for its other modules. */
    private static Optional<CleanroomReceiverTrait> receiver(MultiblockControllerMachine controller) {
        return controller instanceof ProcessingPlantMachine ? Optional.empty() :
                controller.getTraitOptional(CleanroomReceiverTrait.class);
    }

    private void updateCleanroom() {
        var type = room(modules.getStackInSlot(FILTER));
        provider.setProvidedTypes(type == null ? Set.of() : Set.of(type));
        provider.setActive(type != null);
    }

    @Override
    public void addedToController(MultiblockControllerMachine controller, String name) {
        super.addedToController(controller, name);
        updateCleanroom();
        receiver(controller).ifPresent(receiver -> receiver.setPartProvider(provider));
    }

    @Override
    public void removedFromController(MultiblockControllerMachine controller) {
        receiver(controller).ifPresent(receiver -> receiver.setPartProvider(null));
        super.removedFromController(controller);
    }

    private void changed() {
        if (isRemote()) return;
        setChanged();
        updateCleanroom();
        for (var controller : getControllers())
            if (controller instanceof IRecipeLogicMachine machine) machine.getRecipeLogic().markLastRecipeDirty();
    }

    // Modules by hand

    public boolean install(ItemStack module) {
        for (int slot = 0; slot < MODULES.length; slot++) {
            if (has(slot) || !fits(slot, module)) continue;
            modules.setStackInSlot(slot, module.split(1));
            return true;
        }
        return false;
    }

    /** Takes out the last module, or nothing. */
    public ItemStack removeModule() {
        for (int slot = MODULES.length - 1; slot >= 0; slot--) {
            if (!has(slot)) continue;
            var module = modules.getStackInSlot(slot);
            modules.setStackInSlot(slot, ItemStack.EMPTY);
            return module;
        }
        return ItemStack.EMPTY;
    }

    @Override
    public InteractionResult onUse(ExtendedUseOnContext context) {
        var player = context.getPlayer();
        if (player == null || !player.isShiftKeyDown()) return super.onUse(context);
        var held = context.getItemInHand();
        if (!isRemote()) {
            if (held.isEmpty()) player.setItemInHand(context.getHand(), removeModule());
            else if (!install(held)) return InteractionResult.PASS;
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void modifyDrops(List<ItemStack> drops) {
        super.modifyDrops(drops);
        for (int slot = 0; slot < MODULES.length; slot++) if (has(slot)) drops.add(modules.getStackInSlot(slot).copy());
    }

    // Window

    private static Component line(String label, Component value) {
        return FormattingUtil.labeled(label, value);
    }

    private Component gravityReadout() {
        var level = getLevel();
        if (level != null) {
            if (SpaceEnvironment.satisfiesGravity(level.dimension(), true)) return Component.literal("0");
            if (SpaceEnvironment.satisfiesGravity(level.dimension(), false))
                return Component.literal(Integer.toString(MAX_GRAVITY));
        }
        return Component.translatable(KEY + "gravity_default");
    }

    private Component cleanroomReadout() {
        CleanroomType best = null;
        for (var controller : getControllers()) {
            var receiver = controller.getTraitOptional(CleanroomReceiverTrait.class).orElse(null);
            if (receiver == null) continue;
            for (var type : CleanroomType.getAllTypes()) {
                if ((best == null || type.getTier() > best.getTier()) && receiver.hasActiveCleanroom(type)) best = type;
            }
        }
        return Component.translatable(best == null ? KEY + "no_cleanroom" : best.getTranslationKey());
    }

    @Override
    protected void addReadouts(Flow column, PanelSyncManager sync) {
        // A module's setting takes the place of its readout, which keeps the window short enough for small screens
        column.collapseDisabledChildren();
        column.child(SyncedText.line(sync, "temperature", () -> has(HEATER) ? null : line(KEY + "temperature",
                Component.literal(FormattingUtil.formatNumbers(Math.max(AMBIENT, temperature())) + " K"))));
        setting(column, sync, HEATER, () -> kelvin, this::setTemperature, MIN_TEMPERATURE, MAX_TEMPERATURE);
        column.child(SyncedText.line(sync, "gravity", () -> controlsGravity() ? null :
                line(READ_GRAVITY, gravityReadout())));
        setting(column, sync, GRAVITY, () -> gravitySetting, this::setCurrentGravity, 0, MAX_GRAVITY);
        column.child(SyncedText.line(sync, "vacuum", () -> line(READ_VACUUM,
                Component.literal(Integer.toString(getVacuumTier())))));
        column.child(SyncedText.line(sync, "cleanroom", () -> line(READ_CLEANROOM, cleanroomReadout())));

        var slots = Flow.row().coverChildren().childPadding(2).child(new TextWidget<>(Text.lang(KEY + "modules")));
        for (int slot = 0; slot < MODULES.length; slot++) {
            slots.child(new ItemSlot().slot(new ModularSlot(modules, slot))
                    .addTooltipElement(Text.lang(KEY + "slot." + MODULES[slot])));
        }
        column.child(slots);
    }

    /** A number that a module lets the player set. The row hides while its module is out. */
    private void setting(Flow column, PanelSyncManager sync, int module, IntSupplier get, IntConsumer set, int min,
                         int max) {
        var installed = new BooleanSyncValue(() -> has(module));
        sync.syncValue("module_" + MODULES[module], installed);
        column.child(Flow.row().coverChildren().childPadding(5)
                .setEnabledIf(row -> installed.getBoolValue())
                .child(new TextWidget<>(Text.lang(KEY + "set." + MODULES[module])))
                .child(new TextFieldWidget().setNumbers(min, max)
                        .value(new IntSyncValue(get, set).allowC2S())));
    }
}
