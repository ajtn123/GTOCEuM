// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.pattern;

import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.machine.multiblock.part.FluidHatchPartMachine;
import dev.gtoceum.core.common.chemistry.ChemicalPlantMachine;
import dev.gtoceum.core.common.data.GTOMachines;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.DyeColor;
import net.neoforged.neoforge.fluids.FluidStack;

import static com.gregtechceu.gtceu.api.GTValues.IV;
import static com.gregtechceu.gtceu.api.GTValues.UHV;

/** The integrated server owns both the feed and the final assertions. The window supplies every edit. */
public enum ChamberPanelFixture {
    PLANT(1, DyeColor.ORANGE), COMPLEX(8, DyeColor.BLUE);

    public static final String RECIPE = "dinitrogen_tetroxide_from_dioxide";
    public final int slot;
    public final DyeColor color;

    ChamberPanelFixture(int slot, DyeColor color) {
        this.slot = slot;
        this.color = color;
    }

    public ChemicalPlantMachine form(ServerLevel level, MultiblockMachineDefinition definition, BlockPos pos) {
        boolean complex = this == COMPLEX;
        var casing = GTBlocks.CASING_PTFE_INERT.get();
        var plant = (ChemicalPlantMachine) new FactoryLines(level).form(definition, pos,
                complex ? "chemical_complex" : "chemical_plant", complex ? 'L' : 'a', complex ? 'B' : 'b',
                GTMachines.ITEM_IMPORT_BUS[IV].get().getBlock(), GTMachines.ITEM_EXPORT_BUS[IV].get().getBlock(),
                GTMachines.FLUID_IMPORT_HATCH[IV].get().getBlock(), GTMachines.FLUID_EXPORT_HATCH_4X[IV].get().getBlock(),
                GTMachines.ENERGY_INPUT_HATCH[IV].get().getBlock(), GTMachines.AUTO_MAINTENANCE_HATCH.get().getBlock(),
                complex ? GTOMachines.THREAD_HATCH[UHV].get().getBlock() : casing, casing);
        var logic = plant.chambers();
        if (logic.installed() != (complex ? 16 : 2) || logic.color(slot) != color)
            throw new AssertionError("Unexpected chamber layout for " + this);
        // Pause before supplying a shared feed so no other chamber can take the first charge.
        for (int i = 0; i < logic.installed(); i++) logic.setEnabled(i, false);
        FactoryLines.bus(plant, IV, IO.IN).getCircuitSlot().setCurrentCircuit(2);
        // An incomplete second charge makes the capacity and the predicted residue observable.
        inlet(plant).tank.setFluidInTank(0, GTMaterials.NitrogenDioxide.getFluid(2500));
        plant.getEnergyContainer().changeEnergy(10000);
        return plant;
    }

    private static FluidHatchPartMachine inlet(ChemicalPlantMachine plant) {
        return plant.getParts().stream().filter(FluidHatchPartMachine.class::isInstance)
                .map(FluidHatchPartMachine.class::cast).filter(hatch -> hatch.tank.getHandlerIO() == IO.IN)
                .findFirst().orElseThrow();
    }

    public void verify(ServerLevel level, BlockPos pos) {
        var plant = (ChemicalPlantMachine) MetaMachine.getMachine(level, pos);
        var logic = plant.chambers();
        for (int i = 0; i < logic.installed(); i++) {
            boolean edited = i == slot;
            int link = edited && this == COMPLEX ? 1 : 0;
            String lock = edited ? "gtceu:large_chemical_reactor/" + RECIPE : "";
            if (logic.enabled(i) || logic.batch(i) != null || !logic.lock(i).equals(lock)
                    || logic.requested(i) != (edited ? 2 : 1) || logic.kelvin(i) != (edited ? 340 : 0)
                    || logic.kpa(i) != (edited ? 250 : 0) || logic.sharedInputs(i) == (edited && this == PLANT)
                    || logic.sharedOutputs(i) == (edited && this == COMPLEX) || logic.mode(i) != link || logic.source(i) != link)
                throw new AssertionError("Unexpected server settings on " + this + " chamber " + (char) ('A' + i));
        }
        if (!FluidStack.matches(inlet(plant).tank.getFluidInTank(0), GTMaterials.NitrogenDioxide.getFluid(2500))
                || plant.getEnergyContainer().getEnergyStored() != 10000 || logic.reservedNitrogen() != 0)
            throw new AssertionError("Editing a paused chamber changed feed, power or reserved nitrogen");
    }
}
