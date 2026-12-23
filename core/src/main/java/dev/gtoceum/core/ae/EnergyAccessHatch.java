// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/common/machine/multiblock/part/ae/MEEnergyAccessPartMachine.java and
// src/main/java/com/gtocore/common/data/machines/MultiBlockG.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Build on GregTech Modern 8 parts and ModularUI. AE2's energy service reads the live capacity.
package dev.gtoceum.core.ae;

import java.util.EnumSet;

import appeng.api.config.AccessRestriction;
import appeng.api.config.Actionable;
import appeng.api.config.PowerMultiplier;
import appeng.api.config.PowerUnit;
import appeng.api.networking.IManagedGridNode;
import appeng.api.networking.energy.IAEPowerStorage;
import appeng.api.networking.events.GridPowerStorageStateChanged;
import appeng.api.networking.events.GridPowerStorageStateChanged.PowerEventType;
import appeng.core.definitions.AEBlocks;
import brachy.modularui.api.drawable.Text;
import brachy.modularui.factory.PosGuiData;
import brachy.modularui.screen.UISettings;
import brachy.modularui.value.sync.BooleanSyncValue;
import brachy.modularui.value.sync.LongSyncValue;
import brachy.modularui.value.sync.PanelSyncManager;
import brachy.modularui.widget.ParentWidget;
import brachy.modularui.widgets.ToggleButton;
import brachy.modularui.widgets.layout.Flow;
import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.machine.feature.IMuiMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.part.TieredPartMachine;
import com.gregtechceu.gtceu.api.misc.EnergyContainerList;
import com.gregtechceu.gtceu.api.registry.registrate.entry.MachineEntry;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.common.data.GCYMBlocks;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.integration.ae2.machine.feature.IGridConnectedMachine;
import com.gregtechceu.gtceu.integration.ae2.machine.trait.GridNodeHolder;
import com.gregtechceu.gtceu.utils.FormattingUtil;
import dev.gtoceum.core.api.machine.multiblock.TierCasingMultiblockMachine;
import dev.gtoceum.core.api.pattern.GTOPredicates;
import dev.gtoceum.core.api.pattern.Piece;
import dev.gtoceum.core.api.pattern.Slot;
import dev.gtoceum.core.api.pattern.Structure;
import dev.gtoceum.core.api.pattern.StructureModuleKeys;
import dev.gtoceum.core.api.pattern.StructureModules;
import dev.gtoceum.core.api.pattern.Symbols;
import dev.gtoceum.core.common.data.GTORecipeDataKeys;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;

import static com.gregtechceu.gtceu.api.machine.multiblock.PartAbility.*;
import static com.gregtechceu.gtceu.api.multiblock.Predicates.*;
import static com.gregtechceu.gtceu.api.multiblock.util.RelativeDirection.*;
import static com.gregtechceu.gtceu.common.data.GTRecipeTypes.DUMMY_RECIPES;
import static dev.gtoceum.core.api.registry.MachineRegisterUtils.multiblock;

/** Powers the network from the EU in the energy hatches of its multiblock. */
final class EnergyAccessHatch extends TieredPartMachine implements IGridConnectedMachine, IAEPowerStorage, IMuiMachine {
    @SaveField private final GridNodeHolder holder;
    @SaveField private boolean enabled = true;
    private EnergyContainerList energy;
    private double ratio;
    private boolean online;

    EnergyAccessHatch(BlockEntityCreationInfo info) {
        super(info, GTValues.EV);
        holder = attachTrait(new GridNodeHolder(this));
        getMainNode().addService(IAEPowerStorage.class, this);
    }

    @Override public IManagedGridNode getMainNode() { return holder.getMainNode(); }
    @Override public boolean isOnline() { return online; }
    @Override public void setOnline(boolean value) { online = value; }
    @Override public void saveChanges() { setChanged(); }

    @Override
    public void onLoad() {
        super.onLoad();
        if (!isRemote()) subscribeServerTick(() -> {
            if (getOffsetTimer() % 20 == 0) refresh();
        });
    }

    @Override
    public void onRotated(Direction oldFacing, Direction newFacing) {
        super.onRotated(oldFacing, newFacing);
        getMainNode().setExposedOnSides(EnumSet.of(newFacing));
    }

    @Override
    public void addedToController(MultiblockControllerMachine controller, String substructure) {
        super.addedToController(controller, substructure);
        refresh();
    }

    @Override
    public void removedFromController(MultiblockControllerMachine controller) {
        super.removedFromController(controller);
        refresh();
    }

    double ratio() {
        return ratio;
    }

    boolean isWorking() {
        return enabled;
    }

    void setWorking(boolean value) {
        enabled = value;
        setChanged();
        refresh();
    }

    void refresh() {
        energy = null;
        ratio = 0;
        if (!isRemote() && !getControllers().isEmpty()
                && getControllers().first() instanceof TierCasingMultiblockMachine tower && tower.isFormed()) {
            energy = tower.getEnergyContainer();
            ratio = PowerUnit.EU.convertTo(PowerUnit.AE, 1)
                    * (1 + 0.3 * tower.getTierCasings().getTier(GTORecipeDataKeys.GLASS_TIER));
            if (StructureModules.has(tower, StructureModuleKeys.ME_ENERGY_SUBSTATION_EXTENSION.nameKey())) ratio *= 2;
        }
        // The network drops an empty source and caches its capacity until this event.
        var grid = getMainNode().getGrid();
        if (grid != null) grid.postEvent(new GridPowerStorageStateChanged(this, PowerEventType.PROVIDE_POWER));
    }

    @Override
    public double injectAEPower(double amount, Actionable mode) {
        return amount;
    }

    @Override
    public double extractAEPower(double amount, Actionable mode, PowerMultiplier multiplier) {
        double taken = Math.min(multiplier.multiply(amount), getAECurrentPower());
        if (taken <= 0) return 0;
        if (mode == Actionable.MODULATE) energy.changeEnergy(-Math.min(energy.getEnergyStored(), (long) Math.ceil(taken / ratio)));
        return multiplier.divide(taken);
    }

    @Override public double getAEMaxPower() { return energy == null ? 0 : energy.getEnergyCapacity() * ratio; }
    @Override public double getAECurrentPower() { return energy == null || !enabled ? 0 : energy.getEnergyStored() * ratio; }
    @Override public boolean isAEPublicPowerStorage() { return true; }
    @Override public AccessRestriction getPowerFlow() { return AccessRestriction.READ; }
    @Override public int getPriority() { return 1 << 30; }

    @Override
    public void buildMainUI(ParentWidget<?> main, PosGuiData data, PanelSyncManager sync, UISettings settings) {
        var stored = new LongSyncValue(() -> energy == null ? 0 : energy.getEnergyStored(), value -> {});
        var capacity = new LongSyncValue(() -> energy == null ? 0 : energy.getEnergyCapacity(), value -> {});
        sync.syncValue("stored_energy", stored);
        sync.syncValue("energy_capacity", capacity);
        main.child(Flow.column().coverChildren().childPadding(4).margin(6)
                .child(Text.dynamic(() -> capacity.getLongValue() == 0
                        ? Component.translatable("gtoceum_core.ae.energy_access.detached")
                        : Component.translatable("gtoceum_core.ae.energy_access.stored",
                                FormattingUtil.formatNumbers(stored.getLongValue()),
                                FormattingUtil.formatNumbers(capacity.getLongValue()))).asWidget())
                .child(new ToggleButton().size(120, 18)
                        .value(new BooleanSyncValue(this::isWorking, this::setWorking).allowC2S())
                        .overlay(true, Text.lang("gtoceum_core.ae.energy_access.on"))
                        .overlay(false, Text.lang("gtoceum_core.ae.energy_access.off"))));
    }

    static MachineEntry<MultiblockMachineDefinition> registerSubstation() {
        return multiblock("me_energy_substation", "ME能源塔",
                TierCasingMultiblockMachine.createMachine(GTORecipeDataKeys.GLASS_TIER))
                .langValue("ME Energy Substation")
                .allRotation()
                .tooltips(Component.translatable("gtoceum_core.ae.energy_substation.0"),
                        Component.translatable("gtoceum_core.ae.energy_substation.1"),
                        Component.translatable("gtoceum_core.ae.energy_substation.2"),
                        Component.translatable("gtoceum_core.ae.energy_substation.3"))
                .moduleTooltips(INPUT_LASER)
                .recipeTypes(DUMMY_RECIPES)
                .block(GTBlocks.CASING_TUNGSTENSTEEL_ROBUST)
                .structure(definition -> Structure
                        .root(Piece.start(LEFT, UP, FRONT)
                                .aisle("AAAAA", "ABBBA", "ABCBA", "ABBBA", "AAAAA")
                                .aisle("ABBBA", "BDEDB", "BDFDB", "BDEDB", "ACCCA")
                                .aisle("ABCBA", "BEFEB", "CFHFC", "BEFEB", "ACCCA")
                                .aisle("ABBBA", "BDEDB", "BDFDB", "BDEDB", "ACCCA")
                                .aisle("AAGAA", "ABBBA", "ABCBA", "ABBBA", "AAAAA")
                                .port('G', StructureModuleKeys.MODULE_OUT, BACK)
                                .build())
                        .symbols(Symbols.create()
                                .wherePart('A', blocks(GTBlocks.CASING_TUNGSTENSTEEL_ROBUST.get())
                                        .or(blocks(MEHatches.ENERGY.getBlock()).setExactLimit(1))
                                        .or(abilities(INPUT_ENERGY).setMaxGlobalLimited(2).setPreviewCount(1)))
                                .where('B', blocks(GTBlocks.HIGH_POWER_CASING.get()))
                                .where('C', GTOPredicates.glass())
                                .where('D', blocks(GTBlocks.BATTERY_LAPOTRONIC_IV.get()))
                                .where('E', blocks(GTBlocks.BATTERY_EMPTY_TIER_II.get()))
                                .where('F', GTOPredicates.frame(GTMaterials.TungstenSteel))
                                .where('G', controller(definition))
                                .where('H', blocks(AEBlocks.ENERGY_ACCEPTOR.block()))
                                .where('a', blocks(GTBlocks.CASING_TUNGSTENSTEEL_ROBUST.get())
                                        .or(abilities(INPUT_LASER).setMaxGlobalLimited(4).setPreviewCount(1)))
                                .where('b', blocks(GTBlocks.COMPUTER_CASING.get()))
                                .where('c', GTOPredicates.glass())
                                .where('d', blocks(GTBlocks.ADVANCED_COMPUTER_CASING.get()))
                                .where('e', blocks(GTBlocks.CASING_PALLADIUM_SUBSTATION.get()))
                                .where('f', blocks(GTBlocks.HIGH_POWER_CASING.get()))
                                .where('g', blocks(GCYMBlocks.ELECTROLYTIC_CELL.get()))
                                .where('i', blocks(GTBlocks.BATTERY_LAPOTRONIC_ZPM.get()))
                                .where('j', blocks(AEBlocks.ENERGY_ACCEPTOR.block()))
                                .where('@', any()))
                        .atPort(StructureModuleKeys.MODULE_OUT, Slot.optional(Piece.start(LEFT, UP, FRONT)
                                .aisle(" bbbbb ", " bfffb ", " bfcfb ", " bfffb ", " bbbbb ", " ee ee ", "  e e  ")
                                .aisle(" bcdcb ", " cgegc ", " deied ", " cgegc ", " bcdcb ", "       ", "  e e  ")
                                .aisle(" bcdcb ", " cgegc ", " deied ", " cgegc ", " bcdcb ", "       ", "  e e  ")
                                .aisle("abcdcba", " cgegc ", " deied ", " cgegc ", " bcdcb ", "       ", "  e e  ")
                                .aisle("abbdbba", " bgegb ", " dejed ", " bgegb ", " bbdbb ", " ee ee ", "  e e  ")
                                .aisle("abbdbba", "abgegba", "adejeda", "abgegba", "abbebba", " eeeee ", "  e e  ")
                                .aisle("abcdcba", " cgegc ", " deied ", " cgegc ", " bcdcb ", "       ", "  e e  ")
                                .aisle("abcdcba", " cgegc ", " deied ", " cgegc ", " bcdcb ", "       ", "  e e  ")
                                .aisle("abcdcba", " cgegc ", " deied ", " cgegc ", " bcdcb ", "       ", "  e e  ")
                                .aisle("abbbbba", "abfffba", "abfcfba", "abfffba", "abbebba", " eeeee ", "  e e  ")
                                .aisle("a     a", "       ", "       ", "       ", "       ", " ee ee ", "  e e  ")
                                .aisle("a     a", "       ", "       ", "       ", "       ", "       ", "  e e  ")
                                .aisle("       ", "       ", "       ", "       ", "       ", "       ", "  e e  ")
                                .aisle("   @   ", "       ", "       ", "       ", "       ", "       ", "  e e  ")
                                .aisle("       ", "       ", "       ", "       ", "       ", " ee ee ", "  e e  ")
                                .port('@', StructureModuleKeys.MODULE_IN, FRONT)
                                .build(), StructureModuleKeys.MODULE_IN)
                                .count(StructureModuleKeys.ME_ENERGY_SUBSTATION_EXTENSION))
                        .build())
                .workableCasingRenderer(GTCEu.id("block/casings/solid/machine_casing_robust_tungstensteel"),
                        GTCEu.id("block/multiblock/fusion_reactor"))
                .register();
    }
}
