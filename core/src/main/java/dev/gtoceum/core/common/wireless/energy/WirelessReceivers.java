// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.wireless.energy;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.api.registry.registrate.entry.MachineEntry;
import dev.gtoceum.core.api.registry.MachineRegisterUtils;
import dev.gtoceum.core.api.recipe.CoreRecipes;
import dev.gtoceum.core.common.data.GTOMachines;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.cover.CoverDefinition;
import com.gregtechceu.gtceu.api.item.ComponentItem;
import com.gregtechceu.gtceu.client.renderer.cover.SimpleCoverRenderer;
import com.gregtechceu.gtceu.common.item.behavior.CoverPlaceBehavior;
import com.tterrag.registrate.util.entry.ItemEntry;
import net.minecraft.core.Holder;

import java.util.ArrayList;
import java.util.List;

import static dev.gtoceum.core.CoreRegistration.REGISTRATE;

/** One series for each amperage, including MAX which GTO registers separately. */
public final class WirelessReceivers {
    public static final com.gregtechceu.gtceu.api.registry.registrate.entry.MachineEntry<
            com.gregtechceu.gtceu.api.machine.MachineDefinition> INTERFACE =
            dev.gtoceum.core.api.registry.MachineRegisterUtils.machine("wireless_energy_interface", null,
                    WirelessEnergyInterfaceMachine::new).tier(GTValues.MAX).allRotation()
                    .overlayTieredHullRenderer("energy_hatch.input").register();
    public static final MachineEntry<MachineDefinition>[] OUTPUT = MachineRegisterUtils.registerTieredMachines(
            "me_eu_output", null, (info, tier) -> new WirelessEnergyInterfaceMachine(info, tier, IO.OUT),
            (tier, builder) -> builder.allRotation().overlayTieredHullRenderer("energy_hatch.output").register(),
            java.util.stream.IntStream.rangeClosed(GTValues.LV, GTValues.MAX).toArray());
    public static final MachineEntry<MachineDefinition> SUPPLY = MachineRegisterUtils.machine("me_grid_supply", null,
            MEGridSupply::new).tier(GTValues.LV).allRotation().overlayTieredHullRenderer("energy_hatch.input").register();
    public static final MachineEntry<MachineDefinition> ENDPOINT = MachineRegisterUtils.machine("me_teleportation_endpoint", null,
            METeleportationEndpointMachine::new).tier(GTValues.HV).noneRotation().register();

    public static void recipes() {
        GTORecipeTypes.ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("me_teleportation_endpoint"))
                .inputItems(appeng.core.definitions.AEItems.FLUIX_PEARL.asItem(), 4)
                .inputItems(com.gregtechceu.gtceu.common.data.GTMachines.HULL[GTValues.HV].asItem())
                .inputItems(appeng.core.definitions.AEBlocks.INTERFACE.asItem())
                .inputItems(com.gregtechceu.gtceu.common.data.GTItems.EMITTER_HV.asItem())
                .inputItems(com.gregtechceu.gtceu.common.data.GTItems.SENSOR_HV.asItem())
                .outputItems(ENDPOINT.asItem()).duration(200).EUt(GTValues.VA[GTValues.HV]).save(CoreRecipes.output());
        for (int tier = GTValues.LV; tier <= GTValues.MAX; tier++) {
            GTORecipeTypes.ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("me_eu_output_" + tier))
                    .inputItems(GTOMachines.WIRELESS_INPUT_HATCH_2[tier].asItem())
                    .inputItems(appeng.core.definitions.AEItems.ENGINEERING_PROCESSOR.asItem())
                    .outputItems(OUTPUT[tier].asItem()).duration(100).EUt(GTValues.VA[GTValues.LV])
                    .save(CoreRecipes.output());
        }
        GTORecipeTypes.ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("me_grid_supply"))
                .inputItems(INTERFACE.asItem()).inputItems(appeng.core.definitions.AEBlocks.ENERGY_ACCEPTOR.asItem())
                .outputItems(SUPPLY.asItem()).duration(100).EUt(GTValues.VA[GTValues.LV]).save(CoreRecipes.output());
    }

    private record Receiver(ItemEntry<ComponentItem> item, Holder<CoverDefinition> cover) {}

    private static final List<Receiver> SINGLE = register(1);
    private static final List<Receiver> QUAD = register(4);

    private WirelessReceivers() {}

    public static void init() {}

    private static List<Receiver> register(int amps) {
        List<Receiver> entries = new ArrayList<>();
        for (int tier = GTValues.LV; tier <= GTValues.MAX; tier++) {
            int voltageTier = tier;
            String id = GTValues.VNL[tier] + (amps == 4 ? "_4a" : "") + "_wireless_energy_receive_cover";
            var cover = REGISTRATE.cover(id, (def, holder, side) ->
                    new WirelessReceiveCover(def, holder, side, voltageTier, amps),
                    () -> () -> new SimpleCoverRenderer(GTCEu.id("block/cover/wireless_transmitter")));
            var item = REGISTRATE.item(id, ComponentItem::new)
                    .onRegister(value -> value.attachComponents(new CoverPlaceBehavior(cover))).register();
            entries.add(new Receiver(item, cover));
        }
        return List.copyOf(entries);
    }

    private static Receiver receiver(int tier, int amps) {
        return switch (amps) {
            case 1 -> SINGLE.get(tier - GTValues.LV);
            case 4 -> QUAD.get(tier - GTValues.LV);
            default -> throw new IllegalArgumentException("Invalid receiver amperage " + amps);
        };
    }

    public static ItemEntry<ComponentItem> item(int tier, int amps) {
        return receiver(tier, amps).item();
    }

    public static CoverDefinition cover(int tier, int amps) {
        return receiver(tier, amps).cover().value();
    }
}
