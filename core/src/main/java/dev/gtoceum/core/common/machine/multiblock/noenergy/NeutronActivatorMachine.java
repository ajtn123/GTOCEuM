// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/noenergy/NeutronActivatorMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core and built on GregTech Modern 8's workable multiblock, with a recipe
//   logic that spends the kinetic energy each tick and waits while there is too little.
// - The layer count comes from the tower's repeatable slice; parallel comes from GregTech's parallel hatch modifier.
// - A moderator dust is used only while there is kinetic energy to absorb.
// - The status lines stand in for GTOCore's flow page; Jade's tick time monitor is not ported.
package dev.gtoceum.core.common.machine.multiblock.noenergy;

import dev.gtoceum.core.api.machine.multiblock.IOwnRecipeModifier;
import dev.gtoceum.core.api.pattern.ParamKey;
import dev.gtoceum.core.api.pattern.Structure;
import dev.gtoceum.core.common.data.GTORecipeDataKeys;
import dev.gtoceum.core.common.machine.multiblock.part.NeutronAcceleratorPartMachine;
import dev.gtoceum.core.common.machine.multiblock.part.SensorPartMachine;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.machine.ConditionalSubscriptionHandler;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableMultiblockMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.part.MultiblockPartMachine;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.ActionResult;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.modifier.ModifierFunction;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.GTRecipeModifiers;
import com.gregtechceu.gtceu.common.machine.multiblock.part.ItemBusPartMachine;
import com.gregtechceu.gtceu.utils.FormattingUtil;
import com.gregtechceu.gtceu.utils.GTUtil;
import com.gregtechceu.gtceu.utils.ISubscription;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.transaction.RootCommitJournal;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import brachy.modularui.api.drawable.Text;
import brachy.modularui.api.widget.IWidget;
import brachy.modularui.value.sync.DoubleSyncValue;
import brachy.modularui.value.sync.IntSyncValue;
import brachy.modularui.value.sync.PanelSyncManager;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * A neutron activator: neutron accelerators raise the neutron kinetic energy, which a recipe needs to be inside its
 * range to start and spends every tick it runs. It explodes above 1,200 MeV; moderator dust in its input buses
 * absorbs 10 MeV each, and without a working accelerator the energy decays.
 */
public class NeutronActivatorMachine extends WorkableMultiblockMachine implements IOwnRecipeModifier,
        dev.gtoceum.core.api.machine.multiblock.IDisplayWindow {

    public static final String LAYERS_NAME = "gtoceum_core.multiblock.neutron_activator.layers";
    public static final String LAYERS_DESC = "gtoceum_core.multiblock.neutron_activator.layers.desc";
    public static final ParamKey LAYERS = ParamKey.of(LAYERS_NAME, LAYERS_DESC);
    public static final String NOT_ENOUGH = "gtoceum_core.idle_reason.neutron_kinetic_energy_not_satisfies";

    static final int EXPLOSION_EV = 1200000000;
    static final int DECAY_EV_PER_SECOND = 72 * 1000;
    static final int MODERATOR_EV = 10 * 1000000;

    @SaveField
    protected int eV;
    protected int height;
    private final ConditionalSubscriptionHandler neutronEnergySubs;
    @Nullable
    private SensorPartMachine sensorMachine;
    private final List<ItemBusPartMachine> busMachines = new ArrayList<>(2);
    private final List<NeutronAcceleratorPartMachine> acceleratorMachines = new ArrayList<>(2);
    private final List<ISubscription> busSubscriptions = new ArrayList<>(2);
    private boolean absorbing;

    public NeutronActivatorMachine(BlockEntityCreationInfo info) {
        super(info, new ActivatorRecipeLogic());
        neutronEnergySubs = new ConditionalSubscriptionHandler(this, this::neutronEnergyUpdate,
                () -> isFormed() || eV > 0);
    }

    public int getEV() {
        return eV;
    }

    public void setEV(int eV) {
        this.eV = Math.max(eV, 0);
        neutronEnergySubs.updateSubscription();
    }

    public int getHeight() {
        return height;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (getLevel() instanceof ServerLevel serverLevel) {
            neutronEnergySubs.initialize(serverLevel);
        }
    }

    @Override
    public void formStructure(String substructureName) {
        super.formStructure(substructureName);
        height = Structure.towerLayers(this);
        clearParts();
        for (MultiblockPartMachine part : getParts()) {
            switch (part) {
                case ItemBusPartMachine bus -> {
                    IO io = bus.getInventory().getHandlerIO();
                    if (io == IO.IN || io == IO.BOTH) {
                        busMachines.add(bus);
                        busSubscriptions.add(bus.getInventory().addChangedListener(this::absorptionUpdate));
                    }
                }
                case NeutronAcceleratorPartMachine accelerator -> acceleratorMachines.add(accelerator);
                case SensorPartMachine sensor -> sensorMachine = sensor;
                default -> {}
            }
        }
        neutronEnergySubs.updateSubscription();
    }

    @Override
    public void invalidateStructure(String name) {
        super.invalidateStructure(name);
        height = 0;
        clearParts();
    }

    private void clearParts() {
        busSubscriptions.forEach(ISubscription::unsubscribe);
        busSubscriptions.clear();
        busMachines.clear();
        acceleratorMachines.clear();
        sensorMachine = null;
    }

    public double getEfficiencyFactor() {
        return Math.pow(0.95, Math.max(height - 4, 0));
    }

    double getEVtMultiplier() {
        long parallel = getParallelHatch().map(hatch -> (long) hatch.getCurrentParallel()).orElse(1L);
        return Math.max(1, Math.pow(parallel, 1.2) * getEfficiencyFactor());
    }

    /** A recipe starts only strictly inside its kinetic energy range, with the hatch's parallel. */
    @Override
    public ModifierFunction getOwnModifier(GTRecipe recipe) {
        long min = recipe.data.getIntOr(GTORecipeDataKeys.EV_MIN, 0) * 1000000L;
        long max = recipe.data.getIntOr(GTORecipeDataKeys.EV_MAX, 0) * 1000000L;
        if (eV <= min || eV >= max) return ModifierFunction.cancel(Component.translatable(NOT_ENOUGH));
        return ModifierFunction.builder().durationMultiplier(getEfficiencyFactor()).build()
                .compose(GTRecipeModifiers.hatchParallel(this, recipe));
    }

    /** The kinetic energy a tick of the recipe spends, in eV. */
    public int kineticEnergyPerTick(GTRecipe recipe) {
        return (int) (recipe.data.getIntOr(GTORecipeDataKeys.EVT, 0) * 1000 * getEVtMultiplier());
    }

    void neutronEnergyUpdate() {
        boolean active = false;
        if (isFormed()) {
            for (var accelerator : acceleratorMachines) {
                long increase = accelerator.consumeEnergy();
                if (increase > 0) {
                    active = true;
                    eV += (int) Math.round(Math.max(increase * getEfficiencyFactor(), 1));
                }
            }
            if (eV > EXPLOSION_EV) {
                GTUtil.doExplosion(getLevel(), getBlockPos(), 6);
                return;
            }
        }
        if (getOffsetTimer() % 20 == 0) {
            getRecipeLogic().updateTickSubscription();
            if (!active) eV = Math.max(eV - DECAY_EV_PER_SECOND, 0);
        }
        if (eV < 0) eV = 0;
        if (sensorMachine != null) sensorMachine.update((float) eV / 1000000);
        neutronEnergySubs.updateSubscription();
    }

    private void absorptionUpdate() {
        if (absorbing || eV <= 0) return;
        absorbing = true;
        int before = eV;
        try {
            for (ItemBusPartMachine bus : busMachines) {
                var storage = bus.getInventory().storage;
                for (int i = 0; i < storage.getSlots() && eV > 0; i++) {
                    ItemStack stack = storage.getStackInSlot(i);
                    if (stack.isEmpty() || !isModerator(stack.getItem())) continue;
                    int consume = (int) Math.clamp(eV / MODERATOR_EV, 1L, stack.getCount());
                    int used = storage.extractItem(i, consume, false).getCount();
                    eV = Math.max(eV - MODERATOR_EV * used, 0);
                }
            }
        } finally {
            if (before != eV && Transaction.getLifecycle() == Transaction.Lifecycle.ROOT_CLOSING) {
                // NeoForge queues the extraction's notifications behind this insertion callback. Release
                // the guard after them so one delivery cannot consume the remaining energy a second time.
                try (var tx = Transaction.openRoot()) {
                    new RootCommitJournal(() -> absorbing = false).updateSnapshots(tx);
                    tx.commit();
                }
            } else {
                absorbing = false;
            }
        }
    }

    static boolean isModerator(Item item) {
        return item == ChemicalHelper.get(TagPrefix.dust, GTMaterials.Beryllium).getItem() ||
                item == ChemicalHelper.get(TagPrefix.dust, GTMaterials.Graphite).getItem();
    }

    @Override
    public List<IWidget> getWidgetsForDisplay(PanelSyncManager syncManager) {
        var widgets = super.getWidgetsForDisplay(syncManager);
        var ev = new IntSyncValue(this::getEV);
        var multiplier = new DoubleSyncValue(this::getEVtMultiplier);
        var layers = new IntSyncValue(this::getHeight);
        var efficiency = new DoubleSyncValue(this::getEfficiencyFactor);
        syncManager.syncValue("neutronEV", ev);
        syncManager.syncValue("neutronMultiplier", multiplier);
        syncManager.syncValue("neutronLayers", layers);
        syncManager.syncValue("neutronEfficiency", efficiency);
        widgets.add(Text.dynamic(() -> Component.translatable("gtoceum_core.machine.neutron_activator.ev",
                FormattingUtil.formatNumbers(ev.getIntValue()))).asWidget());
        widgets.add(Text.dynamic(() -> Component.translatable("gtoceum_core.machine.neutron_activator.efficiency",
                FormattingUtil.formatNumbers(multiplier.getDoubleValue()))).asWidget());
        widgets.add(Text.dynamic(() -> Component.translatable("gtoceum_core.machine.height",
                layers.getIntValue())).asWidget());
        widgets.add(Text.dynamic(() -> Component.translatable("gtoceum_core.machine.duration_multiplier.tooltip",
                FormattingUtil.formatNumbers(efficiency.getDoubleValue() * 100))).asWidget());
        return widgets;
    }

    /** Spends the recipe's kinetic energy each tick, and waits while there is too little. */
    private static final class ActivatorRecipeLogic extends RecipeLogic {

        @Override
        public ActionResult handleTickRecipe(GTRecipe recipe) {
            if (!(getMachine() instanceof NeutronActivatorMachine activator)) return super.handleTickRecipe(recipe);
            int evt = activator.kineticEnergyPerTick(recipe);
            if (activator.eV < evt) {
                return ActionResult.fail(Component.translatable(NOT_ENOUGH), null, IO.IN);
            }
            var result = super.handleTickRecipe(recipe);
            if (result.isSuccess()) activator.eV -= evt;
            return result;
        }
    }
}
