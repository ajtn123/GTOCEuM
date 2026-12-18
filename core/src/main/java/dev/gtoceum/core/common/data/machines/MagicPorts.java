// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.data.machines;

import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.api.registry.registrate.entry.MachineEntry;
import com.gregtechceu.gtceu.common.data.machines.GTMachineUtils;
import dev.gtoceum.core.api.machine.part.GTOPartAbility;
import dev.gtoceum.core.common.machine.mana.ManaHatchPartMachine;
import dev.gtoceum.core.common.machine.mana.ManaSourceConverter;
import dev.gtoceum.core.integration.magic.BotaniaHatches;
import dev.gtoceum.core.integration.magic.SourceHatches;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.minecraft.world.level.block.Block;

import java.util.Arrays;
import java.util.Objects;

import static com.gregtechceu.gtceu.api.GTValues.LV;
import static com.gregtechceu.gtceu.api.GTValues.VN;
import static dev.gtoceum.core.api.registry.MachineRegisterUtils.machine;
import static dev.gtoceum.core.api.registry.MachineRegisterUtils.registerTieredMachines;

public final class MagicPorts {
    public static final MachineEntry<MachineDefinition>[] SOURCE_INPUT_HATCH = sourceHatches(IO.IN);
    public static final MachineEntry<MachineDefinition>[] SOURCE_OUTPUT_HATCH = sourceHatches(IO.OUT);

    public static final MachineEntry<MachineDefinition> MANA_TO_SOURCE_CONVERTER = machine(
            "mana_to_source_converter", "魔力转源质转换器", ManaSourceConverter::new)
            .langValue("Mana-to-Source Converter")
            .tier(LV)
            .tooltips(Component.translatable("gtoceum_core.magic.mana_to_source_converter"))
            .allRotation()
            .overlayTieredHullRenderer("energy_hatch.output_64a")
            .register();

    public static void init(IEventBus bus) {
        bus.addListener(MagicPorts::registerCapabilities);
    }

    private static MachineEntry<MachineDefinition>[] sourceHatches(IO io) {
        boolean input = io == IO.IN;
        return registerTieredMachines(input ? "source_input_hatch" : "source_output_hatch", null,
                (info, tier) -> new ManaHatchPartMachine(info, tier, io, true),
                (tier, builder) -> builder.langValue(VN[tier] + (input ? " Source Input Hatch" : " Source Output Hatch"))
                        .allRotation()
                        .abilities(input ? GTOPartAbility.INPUT_MANA : GTOPartAbility.OUTPUT_MANA)
                        .overlayTieredHullRenderer(input ? "energy_hatch.input_64a" : "energy_hatch.output_64a")
                        .register(), GTMachineUtils.ELECTRIC_TIERS);
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        if (ModList.get().isLoaded("botania")) {
            BotaniaHatches.register(event, blocks(ManaMachine.MANA_INPUT_HATCH, ManaMachine.MANA_OUTPUT_HATCH,
                    ManaMachine.MANA_GENERATOR, ManaMachine.PRIMITIVE_MAGIC_ENERGY));
            BotaniaHatches.register(event, MANA_TO_SOURCE_CONVERTER.getBlock());
        }
        if (ModList.get().isLoaded("ars_nouveau")) {
            SourceHatches.register(event, blocks(SOURCE_INPUT_HATCH, SOURCE_OUTPUT_HATCH));
            SourceHatches.register(event, MANA_TO_SOURCE_CONVERTER.getBlock());
        }
    }

    @SafeVarargs
    private static Block[] blocks(MachineEntry<MachineDefinition>[]... groups) {
        return Arrays.stream(groups).flatMap(Arrays::stream).filter(Objects::nonNull)
                .map(MachineEntry::getBlock).toArray(Block[]::new);
    }
}
