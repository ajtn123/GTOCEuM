// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/generator/TurbineMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Built on GregTech Modern 8's large turbine: its recipe modifier, rotor holders and display. GregTech's own large
//   turbines keep GregTech's class; this one serves GTOCore's large and mega turbines.
// - The high speed mode is a toggle among the machine's buttons, and its output, rotor damage and fault multipliers
//   are GTOCore's normal preset. Its rotor damage and faults apply each working tick.
// - Left out until what they need is ported: the expert mode multiplier regulator and its glass tier, and the readouts
//   GTOCore adds to the display. Mending rotors with experience fluid is in the GregTech fork, for all large turbines.
// - The rotor hatch's refill is checked every second while the turbine is formed with one, not on inventory changes.
package dev.gtoceum.core.common.machine.multiblock.generator;

import dev.gtoceum.core.api.machine.part.ItemPartMachine;
import com.gregtechceu.gtceu.api.machine.TickableSubscription;
import net.minecraft.world.item.ItemStack;
import dev.gtoceum.core.api.machine.multiblock.IOwnRecipeModifier;
import dev.gtoceum.core.api.pattern.ParamKey;
import dev.gtoceum.core.api.pattern.StructureModules;
import dev.gtoceum.core.config.GTORules;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.block.ICoilType;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.data.chemical.material.Material;
import com.gregtechceu.gtceu.api.machine.mui.MachineUIPanelBuilder;
import com.gregtechceu.gtceu.api.machine.multiblock.part.MultiblockPartMachine;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.modifier.ModifierFunction;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.api.sync_system.annotations.SyncToClient;
import com.gregtechceu.gtceu.common.block.CoilBlock;
import com.gregtechceu.gtceu.common.machine.multiblock.generator.LargeTurbineMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.MaintenanceHatchPartMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.RotorHolderPartMachine;
import com.gregtechceu.gtceu.common.mui.GTGuiTextures;
import com.gregtechceu.gtceu.common.mui.GTMuiWidgets;

import net.minecraft.network.chat.Component;

import brachy.modularui.factory.PosGuiData;
import brachy.modularui.screen.UISettings;
import brachy.modularui.value.sync.PanelSyncManager;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * GTOCore's large and mega turbines. A mega turbine has many rotor holders, which must all hold rotors of one
 * material; its speed is their average. In high speed mode a turbine makes more power, wears its rotors faster and
 * has maintenance problems sooner.
 */
public class TurbineMachine extends LargeTurbineMachine implements IOwnRecipeModifier {

    public static final String EXTENSION_NAME = "gtoceum_core.multiblock.turbine.extension";
    public static final String EXTENSION_DESC = "gtoceum_core.multiblock.turbine.extension.desc";
    /** The auxiliary turbine array: more power and rotor wear, and more out of the fuel. */
    public static final ParamKey EXTENSION = ParamKey.of(EXTENSION_NAME, EXTENSION_DESC);

    public static final String HIGH_SPEED_MODE = "gtoceum_core.gui.turbine.high_speed_mode";
    public static final String ROTOR_MISMATCH = "gtoceum_core.machine.mega_turbine.expert.rotor_mismatch";

    private final long baseEUOutput;
    private final boolean mega;
    protected final List<RotorHolderPartMachine> rotorHolders = new ArrayList<>();

    @SaveField
    @SyncToClient
    private boolean highSpeedMode;
    private float accumulatedDamage;
    private @Nullable ItemPartMachine rotorHatch;
    private @Nullable TickableSubscription rotorSubs;

    public TurbineMachine(BlockEntityCreationInfo info, int tier, boolean special, boolean mega) {
        super(info, tier);
        this.mega = mega;
        this.baseEUOutput = (long) (GTValues.V[tier] * (mega ? 4 : 1) * (special ? 2.5 : 2));
    }

    public boolean isMega() {
        return mega;
    }

    public boolean isHighSpeedMode() {
        return highSpeedMode;
    }

    public void setHighSpeedMode(boolean highSpeedMode) {
        if (this.highSpeedMode == highSpeedMode) return;
        // As in GTOCore, switching modes stops the rotors
        for (var holder : rotorHolders) holder.setRotorSpeed(0);
        this.highSpeedMode = highSpeedMode;
        syncDataHolder.markClientSyncFieldDirty("highSpeedMode");
    }

    public static double highSpeedOutputMultiplier() {
        return GTORules.MEGA_TURBINE_OUTPUT.get();
    }

    public static int highSpeedRotorDamageMultiplier() {
        return GTORules.MEGA_TURBINE_ROTOR_DAMAGE.get();
    }

    public static double highSpeedFaultMultiplier() {
        return GTORules.MEGA_TURBINE_FAULT.get();
    }

    @Override
    public void formStructure(String substructureName) {
        super.formStructure(substructureName);
        rotorHolders.clear();
        rotorHatch = null;
        for (MultiblockPartMachine part : getParts()) {
            if (part instanceof RotorHolderPartMachine holder) rotorHolders.add(holder);
            else if (rotorHatch == null && part instanceof ItemPartMachine hatch) rotorHatch = hatch;
        }
        if (mega && rotorHatch != null && rotorSubs == null) rotorSubs = subscribeServerTick(this::rotorUpdate);
    }

    @Override
    public void invalidateStructure(String name) {
        super.invalidateStructure(name);
        rotorHolders.clear();
        rotorHatch = null;
        if (rotorSubs != null) {
            rotorSubs.unsubscribe();
            rotorSubs = null;
        }
    }

    /** While a mega turbine is idle, its rotor hatch refills the first empty rotor holder each second. */
    private void rotorUpdate() {
        if (getOffsetTimer() % 20 == 0 && !isActive()) refillRotor();
    }

    /** Moves the rotor hatch's rotor into the first empty rotor holder; whether it did. */
    public boolean refillRotor() {
        if (rotorHatch == null) return false;
        var storage = rotorHatch.getInventory().storage;
        ItemStack rotor = storage.getStackInSlot(0);
        if (rotor.isEmpty()) return false;
        for (var holder : rotorHolders) {
            if (holder.getRotorStack().isEmpty()) {
                holder.setRotorStack(rotor);
                storage.setStackInSlot(0, ItemStack.EMPTY);
                return true;
            }
        }
        return false;
    }

    /** What the extension multiplies power and rotor wear by. */
    public int extensionMultiplier() {
        if (!StructureModules.has(this, EXTENSION_NAME)) return 1;
        return mega ? 3 : 2;
    }

    /** What the extension multiplies the fuel's burn time by. */
    public double extensionEfficiency() {
        if (!StructureModules.has(this, EXTENSION_NAME)) return 1;
        return mega ? 1.3 : 1.2;
    }

    private @Nullable RotorHolderPartMachine firstHolder() {
        return rotorHolders.isEmpty() ? null : rotorHolders.getFirst();
    }

    /** Whether every rotor holder holds a rotor, all of one material. */
    public boolean hasMatchingRotors() {
        Material first = null;
        for (var holder : rotorHolders) {
            Material material = holder.hasRotor() ? holder.getRotorMaterial() : null;
            if (material == null) return false;
            if (first == null) first = material;
            else if (first != material) return false;
        }
        return first != null;
    }

    @Override
    public boolean hasRotor() {
        return mega ? hasMatchingRotors() : super.hasRotor();
    }

    @Override
    public long getOverclockVoltage() {
        var holder = firstHolder();
        if (holder == null || !holder.hasRotor()) return 0;
        double output = baseEUOutput * holder.getTotalPower() / 100.0;
        if (highSpeedMode) output *= highSpeedOutputMultiplier();
        return (long) (output * extensionMultiplier());
    }

    @Override
    public int getTotalEfficiency() {
        int efficiency = super.getTotalEfficiency();
        return efficiency < 0 ? efficiency : (int) (efficiency * extensionEfficiency());
    }

    @Override
    public int getRotorSpeed() {
        if (!mega) return super.getRotorSpeed();
        if (rotorHolders.isEmpty()) return 0;
        long speed = 0;
        for (var holder : rotorHolders) speed += holder.getRotorSpeed();
        return (int) (speed / rotorHolders.size());
    }

    @Override
    protected double productionBoost() {
        var holder = firstHolder();
        if (holder == null || !holder.hasRotor()) return 0;
        int maxSpeed = holder.getMaxRotorHolderSpeed();
        int speed = getRotorSpeed();
        if (speed >= maxSpeed) return 1;
        return Math.pow((double) speed / maxSpeed, 2);
    }

    @Override
    public ModifierFunction getOwnModifier(GTRecipe recipe) {
        if (mega && !hasMatchingRotors()) {
            return ModifierFunction.cancel(Component.translatable(ROTOR_MISMATCH));
        }
        var modifier = LargeTurbineMachine.recipeModifier(this, recipe);
        double efficiency = extensionEfficiency();
        // Composing would hide why GregTech's modifier turned the recipe down
        if (efficiency == 1 || modifier.apply(recipe) == null) return modifier;
        return modifier.andThen(ModifierFunction.builder().durationMultiplier(efficiency).build());
    }

    @Override
    public boolean onWorking() {
        if (!super.onWorking()) return false;
        // The rotor holders apply the normal wear every second and faults every tick; high speed and the extension add
        // the rest
        int extension = extensionMultiplier();
        if (getOffsetTimer() % 20 == 0) {
            accumulatedDamage += (highSpeedMode ? highSpeedRotorDamageMultiplier() : 1) * extension - 1;
            int damage = (int) accumulatedDamage;
            if (damage > 0) {
                accumulatedDamage -= damage;
                for (var holder : rotorHolders) holder.damageRotor(damage);
            }
        }
        if (highSpeedMode) {
            int extraFaultTicks = (int) Math.round(highSpeedFaultMultiplier() * extension - 1);
            if (extraFaultTicks > 0) {
                for (var part : getParts()) {
                    if (part instanceof MaintenanceHatchPartMachine maintenance) {
                        maintenance.calculateMaintenance(extraFaultTicks);
                    }
                }
            }
        }
        return true;
    }

    @Override
    public MachineUIPanelBuilder getPanelBuilder(PosGuiData data, PanelSyncManager syncManager, UISettings settings) {
        return super.getPanelBuilder(data, syncManager, settings)
                .rightConfigurators(flow -> flow.child(GTMuiWidgets.createToggleButton(this::isHighSpeedMode,
                        this::setHighSpeedMode, GTGuiTextures.BUTTON_THROTTLE_PLUS, HIGH_SPEED_MODE)));
    }

    /**
     * A mega turbine. Its heating coils spin its rotors up faster: each working tick adds 1.25 per coil tier plus 4
     * to every rotor's speed.
     */
    public static class MegaTurbine extends TurbineMachine {

        @SyncToClient
        private int coilTier;
        private float workAccumulation;

        public MegaTurbine(BlockEntityCreationInfo info, int tier, boolean special) {
            super(info, tier, special, true);
        }

        public int getCoilTier() {
            return coilTier;
        }

        @Override
        public void formStructure(String substructureName) {
            super.formStructure(substructureName);
            ICoilType coil = null;
            for (var info : getPatternState(substructureName).getCache().values()) {
                if (info.getBlockState().getBlock() instanceof CoilBlock block) {
                    coil = block.coilType;
                    break;
                }
            }
            coilTier = coil == null ? 0 : coil.getTier();
            syncDataHolder.markClientSyncFieldDirty("coilTier");
        }

        @Override
        public boolean onWorking() {
            if (coilTier > 0) {
                workAccumulation += coilTier * 1.25f + 4;
                int addition = (int) workAccumulation;
                workAccumulation -= addition;
                for (var holder : rotorHolders) {
                    if (!holder.hasRotor()) continue;
                    holder.setRotorSpeed(Math.min(holder.getRotorSpeed() + addition, holder.getMaxRotorHolderSpeed()));
                }
            }
            return super.onWorking();
        }
    }
}
