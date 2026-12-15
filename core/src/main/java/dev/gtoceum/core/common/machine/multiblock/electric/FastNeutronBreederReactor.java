// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 66e57625.
// Source: src/main/java/com/gtocore/common/machine/multiblock/electric/FastNeutronBreederReactor.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use non-consuming reflectors in input buses, persisted flux, safe shutdown and native heat exchange.
package dev.gtoceum.core.common.machine.multiblock.electric;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.fluids.store.FluidStorageKeys;
import com.gregtechceu.gtceu.api.recipe.ActionResult;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.machine.multiblock.part.ItemBusPartMachine;
import dev.gtoceum.core.api.data.tag.GTOTagPrefix;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import dev.gtoceum.core.api.machine.multiblock.RecoverableRecipeLogic;
import dev.gtoceum.core.common.data.GTOMachines;
import dev.gtoceum.core.common.data.GTOMaterials;
import dev.gtoceum.core.common.data.GTORecipeDataKeys;
import dev.gtoceum.core.common.machine.multiblock.part.SensorPartMachine;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;

public final class FastNeutronBreederReactor extends ElectricMultiblockMachine {
    @SaveField private double flux;
    @SaveField private double temperature = 298;

    public FastNeutronBreederReactor(BlockEntityCreationInfo info) { super(info, new Breeding(), m -> 2048); }
    public double flux() { return flux; }
    public double temperature() { return temperature; }

    @Override public GTRecipe doModifyRecipe(GTRecipe recipe) {
        double needed = recipe.data.getFloatOr(GTORecipeDataKeys.NEUTRON_FLUX, 0);
        if (flux < needed || temperature > 2098) return null;
        var modified = super.doModifyRecipe(recipe);
        if (modified == null) return null;
        var result = modified.copy();
        double k = Math.max(0.1, 0.9 - (flux - needed) / 100000);
        result.duration = Math.max(1, (int) (modified.duration * Math.pow(k, Math.sqrt(modified.parallels))));
        return result;
    }

    private static final class Breeding extends RecoverableRecipeLogic {
        @Override public ActionResult handleTickRecipe(GTRecipe recipe) {
            var host = (FastNeutronBreederReactor) getMachine();
            if (host.flux < recipe.data.getFloatOr(GTORecipeDataKeys.NEUTRON_FLUX, 0) || host.temperature > 2098)
                return ActionResult.FAIL_NO_REASON;
            return super.handleTickRecipe(recipe);
        }
    }

    @Override public void onLoad() {
        super.onLoad();
        if (!isRemote()) subscribeServerTick(() -> {
            if (isFormed() && getOffsetTimer() % 20 == 0) updateFlux();
        });
    }

    private static int source(ItemStack stack) {
        var entry = ChemicalHelper.getMaterialEntry(stack.getItem());
        if (entry == null) return 0;
        if (entry.tagPrefix() == GTOTagPrefix.PARTICLE_SOURCE.get()) {
            if (entry.material() == GTOMaterials.AntinomyBerylliumSource.get()) return 10;
            if (entry.material() == GTOMaterials.PlutoniumBerylliumSource.get()) return 100;
            if (entry.material() == GTOMaterials.Californium252Source.get()) return 1000;
        }
        if (entry.material() != GTMaterials.Graphite.get()) return 0;
        return entry.tagPrefix() == TagPrefix.dust.get() ? -1000 :
                entry.tagPrefix() == TagPrefix.dustSmall.get() ? -250 :
                entry.tagPrefix() == TagPrefix.dustTiny.get() ? -100 : 0;
    }

    private void cool(Fluid from, Fluid to, int cooling, int expansion) {
        int amount = (int) Math.min(FissionReactorMachine.stored(this, from),
                Math.ceil((temperature - 298) / cooling));
        if (amount > 0 && FissionReactorMachine.exchange(this, from, amount, to, amount * expansion))
            temperature = Math.max(298, temperature - (double) amount * cooling);
    }

    public void updateFlux() {
        int reflectors = 0;
        for (var part : getParts()) {
            if (!(part instanceof ItemBusPartMachine bus) || bus.getInventory().getHandlerIO() != IO.IN) continue;
            var inv = bus.getInventory().storage;
            for (int i = 0; i < inv.getSlots(); i++) {
                var stack = inv.getStackInSlot(i);
                if (stack.isEmpty()) continue;
                if (stack.is(GTItems.NEUTRON_REFLECTOR.asItem())) reflectors = Math.min(64, reflectors + stack.getCount());
                int value = source(stack);
                if (value != 0 && (value > 0 || flux > 0))
                    flux += (double) value * inv.extractItem(i, stack.getCount(), false).getCount();
            }
        }
        flux = Math.max(0, flux - 10);
        flux += Math.floor(Math.sqrt(flux * reflectors));
        var logic = getRecipeLogic();
        var job = logic.getLastRecipe();
        if (logic.isWorking() && job != null) {
            flux = Math.max(0, flux + job.data.getFloatOr(GTORecipeDataKeys.NEUTRON_FLUX_CHANGE, 0));
            temperature += job.data.getFloatOr(GTORecipeDataKeys.HEAT, 0) * 1.27 * Math.pow(flux / 100, 1.88);
        }
        if (temperature > 298) {
            cool(GTMaterials.Helium.getFluid(FluidStorageKeys.LIQUID), GTMaterials.Helium.getFluid(), 80, 1);
            cool(GTOMaterials.LiquidNitrogen.getFluid(), GTMaterials.Nitrogen.getFluid(), 4, 1);
            cool(GTMaterials.DistilledWater.getFluid(), GTMaterials.Steam.getFluid(), 1, 160);
        }
        if (temperature > 2098 && logic.isActive()) logic.interruptRecipe();
        for (var part : getParts()) if (part instanceof SensorPartMachine sensor)
            sensor.update((float) (part.getDefinition() == GTOMachines.NEUTRON_SENSOR.get() ? flux / 1000 : temperature));
        setChanged();
    }
}
